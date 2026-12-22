# Installing Cargem on a Windows server

**On Windows Server 2022 use [server-2022/WINDOWS_SERVER_2022_GUIDE.md](server-2022/WINDOWS_SERVER_2022_GUIDE.md) instead** (Hyper-V VM, automatic deploys from `main`). This guide is for a Windows 10/11 Pro machine with Docker Desktop.

**Version 1.1, 22 December 2026** (adds section 8b, the office's own static IP, and the port-reservation fix). Step-by-step guide for putting the Cargem platform on one of the office's
Windows machines so staff use it every day. It installs **exactly the stack that runs on the development
machine today** (four Docker containers from `docker/compose.yml`), plus a small server override, scripts for
backups and updates, and a Cloudflare tunnel for a secure `https://` address.

Status (AGENTS §9.1): **Specified and Implemented**. The backup script was **tested** against the running
development stack (25 MB dump, verified with `pg_restore --list`, then restored cleanly into a scratch
PostgreSQL container: 76 tables). The install, update, restore, tunnel and scheduled-task scripts were
syntax-checked and the server compose override was rendered with `docker compose config`, but they have
**not yet been run on a real server**. Public-IP mode (8b): the merged compose file was rendered and
`Caddyfile.public` passed `caddy validate`; getting a real certificate needs the DNS record and router, so it is untested. Do the first install outside opening hours and keep the old machine
running until section 10's checks pass.

---

## 0. What ends up on the server

```
 Staff browser ──https──> Cloudflare ──tunnel──> cloudflared (Windows service)
                                                      │
                                                      ▼  http://localhost:8089
 ┌────────────────────────── Docker (project "cargem") ──────────────────────────┐
 │  cargem-frontend  :8089  screens + passes /api to the backend                  │
 │  cargem-backend   :8080  Spring Boot API, runs database migrations on start    │  127.0.0.1 only
 │  cargem-postgres  :55433 PostgreSQL 16, data in volume cargem_pgdata           │  127.0.0.1 only
 │  cargem-mailpit   :8025  catches outgoing mail unless Microsoft 365 sending is on │  127.0.0.1 only
 │  volume cargem_uploads   uploaded documents, signed PDFs, photos               │
 └─────────────────────────────────────────────────────────────────────────────────┘
 C:\cargem\cargem-platform   the code (a Git clone) and the .env settings file
 C:\cargem-backups           nightly database + uploads backups
```

Only port 8089 is published to the network. PostgreSQL, the backend and Mailpit answer on the server
itself only, so nobody on the office Wi-Fi or the internet can reach the database directly.

| File in `docs/deployment/` | What it does |
|---|---|
| `compose.server.yml` | Adds auto-restart and the 127.0.0.1 port bindings on top of `docker/compose.yml` |
| `server.env.template` | The settings file the installer copies to `.env` |
| `scripts/Install-Cargem.ps1` | Checks prerequisites, clones the code, creates `.env`, builds, starts, waits for health |
| `scripts/Backup-Cargem.ps1` | Database dump + uploads archive to `C:\cargem-backups`, verified, with retention |
| `scripts/Restore-Cargem.ps1` | Puts a backup back (takes a safety backup first, asks you to type RESTORE) |
| `scripts/Update-Cargem.ps1` | Backup, pull the latest code, rebuild, restart, health check |
| `scripts/Register-CargemTasks.ps1` | Nightly backup as a Windows scheduled task |
| `compose.public.yml`, `Caddyfile.public` | Public-IP mode only (section 8b): https on ports 80/443 with a Let's Encrypt certificate |
| `scripts/Install-CloudflareTunnel.ps1` | Installs cloudflared as a Windows service with your tunnel token |
| `scripts/Cargem-Control.ps1` | Status, apply settings, restart, stop, start, logs |

---

## 1. Choose the machine

| | Minimum | Recommended |
|---|---|---|
| CPU | 4 cores | 6 to 8 cores |
| Memory | 16 GB | 32 GB |
| Disk | 100 GB SSD free | 250 GB SSD, plus a second disk or NAS for backups |
| Windows | Windows 11 Pro or Windows 10 Pro 22H2 | Windows 11 Pro |
| Network | Wired, fixed internal IP | Wired, fixed internal IP, UPS |

**Which Windows matters.** The development machine runs **Docker Desktop**, and Docker states that Docker
Desktop is **not supported on Windows Server** (2019, 2022, 2025). So:

- **Windows 11 Pro / 10 Pro (recommended).** Same setup as the development machine. Follow this guide as written.
- **Windows Server 2022 / 2025.** Docker Desktop is not an option. Use one of:
  - **(a) Hyper-V virtual machine with Ubuntu Server 24.04**, Docker Engine inside it, and the same
    `docker/compose.yml`. Most robust; the scripts here would need their Linux equivalents. Ask for them if you take this route.
  - **(b) Docker Engine inside WSL2** on the server. The scripts support this: set
    `$env:CARGEM_DOCKER_MODE = 'wsl'` before running them (section 2b). Untested on Server so far.

Docker Desktop's licence is free for small businesses (fewer than 250 employees **and** under $10 million
annual revenue); check the current terms at docker.com before installing.

---

## 2. Install the prerequisites

Open **PowerShell as Administrator** on the server.

### 2a. Windows 11 / 10 Pro (Docker Desktop)

```powershell
winget install --id Git.Git -e
```

```powershell
wsl --install --no-distribution
```

Restart the server when WSL asks, then:

```powershell
winget install --id Docker.DockerDesktop -e
```

Start Docker Desktop once, accept its terms, and in **Settings**:

- **General:** tick **Start Docker Desktop when you sign in to your computer**; keep **Use the WSL 2 based engine** ticked.
- **Resources → Advanced:** give it at least 8 GB memory and 4 CPUs.

Check it from a normal PowerShell window:

```powershell
docker compose version
```

It must print 2.24 or later.

### 2b. Windows Server (Docker Engine inside WSL2), only if you chose option (b)

```powershell
wsl --install -d Ubuntu
```

Restart, open **Ubuntu** from the Start menu, create the Linux user, then inside Ubuntu:

```bash
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER
printf '[boot]\nsystemd=true\n' | sudo tee /etc/wsl.conf
```

Back in PowerShell: `wsl --shutdown`, reopen Ubuntu, check `docker compose version`. Then in every
PowerShell window where you run the Cargem scripts:

```powershell
$env:CARGEM_DOCKER_MODE = 'wsl'
```

(To make it permanent: `[Environment]::SetEnvironmentVariable('CARGEM_DOCKER_MODE','wsl','User')`.)

---

## 3. Make the server run on its own

Docker Desktop runs inside a signed-in Windows session, so the server must sign in by itself after a power
cut or Windows Update restart.

1. Create a dedicated local Windows user, e.g. `cargemsvc`, with a strong password. Do the whole install
   signed in as this user (Docker Desktop and the scheduled backup belong to it).
2. Add it to the **docker-users** group (Computer Management → Local Users and Groups), sign out and in.
3. Turn on automatic sign-in with Microsoft's **Sysinternals Autologon** (`winget install --id Microsoft.Sysinternals.Autologon -e`),
   which stores the password encrypted. Then lock the screen with **Win+L**: it stays signed in.
4. **Power:** Settings → System → Power → Screen and sleep → **Sleep: Never** (when plugged in).
5. **Windows Update:** set Active hours to opening hours, so restarts happen at night.
6. If the BIOS offers **Restore on AC power loss → Power On**, turn it on.

After a reboot the order is: Windows signs in → Docker Desktop starts → the four containers start by
themselves (`restart: unless-stopped`) → cloudflared (a Windows service) is already running.

---

## 4. Make sure the code to deploy is pushed

The server clones from GitHub, so **it only gets what is pushed**. Decide which branch is the live one
(`main`, which carries all released work), and make sure it contains the `docs/deployment` folder. On the development machine:

```powershell
git -C C:\cargem-platform log --oneline -1 origin/main
```

The server needs a GitHub sign-in that can read the private repository. Git for Windows opens a browser
window to sign in on the first clone; use an account with **read** access only if you can.

---

## 5. Install

Still signed in as `cargemsvc`, in a normal PowerShell window. Copy the scripts from the repository first
(they are in the clone, but the clone does not exist yet):

```powershell
git clone --branch main https://github.com/cargem/cargem.git C:\cargem\cargem-platform
```

```powershell
Set-ExecutionPolicy -Scope CurrentUser RemoteSigned
```

```powershell
cd C:\cargem\cargem-platform\docs\deployment\scripts
```

**First run** (creates `.env`, prints the first administrator password **once**: write it down):

```powershell
.\Install-Cargem.ps1 -Branch main
```

Edit the settings (section 6):

```powershell
notepad C:\cargem\cargem-platform\.env
```

**Second run** (builds the images, 5 to 15 minutes the first time, starts everything, creates all database
tables, waits until the app answers):

```powershell
.\Install-Cargem.ps1 -Branch main
```

Add `-OpenFirewall` (in an Administrator window) if office PCs should open `http://SERVERNAME:8089`
directly as well as through the tunnel.

It ends with **"Cargem is running."** Open `http://localhost:8089` on the server.

---

## 6. Settings (`C:\cargem\cargem-platform\.env`)

`.env` holds passwords and keys. It is readable only by the install user and administrators, is never
committed to Git, and should never be emailed or pasted into chat. Keep a copy of its values in the
company password manager: a database backup without the matching keys is harder to bring back.

| Setting | What to put |
|---|---|
| `DB_PASSWORD` | Generated by the installer. Do not change it after the first start (the database already uses it). |
| `APP_BASE_URL` | The address people open, e.g. `https://crm.cargem.co.uk` once the tunnel exists. Customer links in IDD and document emails are built from it. |
| `APP_BIND` | `0.0.0.0` = office PCs can use port 8089; `127.0.0.1` = only through the tunnel. |
| `BOOTSTRAP_ADMIN_USERNAME` / `_PASSWORD` | The first administrator, created only on the very first start. |
| `BOOTSTRAP_PLATFORM_ADMINS` | Later: the two platform-administrator usernames, e.g. `ashikur,rabbani`. |
| `EASYPOSTCODES_API_KEY` | The postcode lookup key. Empty = addresses typed by hand. |
| `M365_EMAIL`, `M365_TENANT_ID`, `M365_CLIENT_ID`, `M365_CLIENT_SECRET` | The Microsoft 365 lead mailbox, same values as on the development machine (setup: `docs/engineering/M365_MAILBOX_SETUP.md`). |
| `PUBLIC_DOMAIN`, `PUBLIC_BIND` | Only for the office's static IP (section 8b). Leave `PUBLIC_DOMAIN` empty with the Cloudflare tunnel. |
| `RESERVATION_BACKFILL_ENABLED` | `true` for the **first start only** when the server takes over the lead mailbox, so reservation emails received before the reservation release are applied once (`ADR-136`). Read the `Reservation backfill:` log line, then set it back to `false` and Apply. |
| `M365_SEND_ENABLED` | `true` sends staff emails (finance, IDD, documents) through Microsoft 365. **`false` keeps them in Mailpit on the server and no customer receives anything.** |

**Important:** if the development machine is still running with the same Microsoft 365 settings, **both**
will read the lead mailbox. Switch the old one off (`M365_ENABLED=false` in its `.env`) when the server goes live.

After any change to `.env`:

```powershell
.\Cargem-Control.ps1 -Action Apply
```

---

## 7. First sign-in

1. Open the app, sign in as `admin` with the password from the first run.
2. You are asked to **enrol an authenticator app** (Microsoft or Google Authenticator): scan the code, enter
   the six digits. Sign-in is always username + password + authenticator code.
3. Change the password if you are not already asked to (the **My account** page, `/account`).
4. Under **Administration → Users**, create the staff accounts and give each its privilege set. Each person
   enrols their own authenticator on their first sign-in.
5. Remove `BOOTSTRAP_ADMIN_PASSWORD` from `.env` (it is only used on the first start).

If you are moving the existing data from the development machine (section 9), do that **before** creating
users: the restored database already contains them.

---

## 8. Secure https address with a Cloudflare tunnel

A named tunnel gives a proper `https://` address with no port opened on the office router and no
certificate to renew. It needs the company domain to be on Cloudflare (the free plan is enough).

**In the Cloudflare dashboard:**

1. **Zero Trust → Networks → Tunnels → Create a tunnel → Cloudflared.** Name it `cargem-server`.
2. On the install page choose **Windows** and copy the **token**: the long string in the command shown.
   Treat it like a password.
3. **Public hostname:** subdomain `crm` (or what you prefer), your domain, **Service type HTTP**, **URL `localhost:8089`**. Save.

**On the server, in PowerShell as Administrator:**

```powershell
cd C:\cargem\cargem-platform\docs\deployment\scripts
```

```powershell
.\Install-CloudflareTunnel.ps1
```

Paste the token when asked (it is not shown). The script installs cloudflared with winget if needed and
registers the **cloudflared** Windows service, which starts at boot without anyone signed in.

Then set `APP_BASE_URL=https://crm.yourdomain.co.uk` in `.env`, run `.\Cargem-Control.ps1 -Action Apply`,
and open the https address from a phone on mobile data to prove it works from outside.

Optional extra lock: **Zero Trust → Access → Applications** can require a Cloudflare sign-in (e.g. a code
sent to `@cargem.co.uk` addresses) before the Cargem sign-in page even loads. Customer links (IDD,
document upload) must stay reachable, so add those paths as a bypass if you turn this on.

---

## 8b. Or: https on the office's own static IP (public-IP mode)

Use this **instead of** section 8 when the address should point straight at the office's own internet line.
The app container then answers on ports 80 and 443 itself and gets a free Let's Encrypt certificate, renewed
automatically. Pick one route; do not set up both.

**The office's address block (from the ISP, 22 Dec 2026):**

| | |
|---|---|
| Block | `81.145.237.80` with subnet mask `255.255.255.248` (a /29: eight addresses, `.80` to `.87`) |
| Usable for devices | `81.145.237.81` to `.86` (`.80` is the network address, `.87` the broadcast) |
| Static IPs listed | `.81`, `.82`, `.83`, `.84`, `.85` |
| Gateway | Written as `81.145.237.80`. **Check this with the ISP**: in a /29 that starts at `.80`, `.80` is the network address and cannot be the gateway. On most UK business lines the router holds the last usable address (`.86`). Copy the exact values from the ISP's welcome letter or router page before configuring anything. |

**Why a name and not the bare IP.** The certificate is issued to a name such as `crm.cargem.co.uk`. Let's Encrypt
can now issue certificates for a bare IP, but only 6-day ones, and support for them in the web server used
here is not confirmed. And `http://81.145.237.81:8089` must never be opened to the internet: passwords,
authenticator codes and customer details would travel unencrypted.

**Steps:**

1. **Choose the address**, e.g. `81.145.237.81`, one that no other device or the router itself uses.
2. **DNS:** at whoever hosts `cargem.co.uk`, add an **A record** `crm` → `81.145.237.81`. If the DNS is on
   Cloudflare, set it to **DNS only** (grey cloud). Check from any PC: `nslookup crm.cargem.co.uk`.
3. **Give the server a fixed office (LAN) address**, e.g. `192.168.1.20`, in the router's DHCP reservations.
4. **Router:** forward from `81.145.237.81` **TCP 80, TCP 443 and UDP 443** to the server's LAN address (or a
   1:1 NAT of `.81` to the server, with only those ports allowed). **Forward nothing else**: never 8089, 8080,
   55433, 8025 or Remote Desktop (3389).
5. **Settings** in `.env`:

   ```
   PUBLIC_DOMAIN=crm.cargem.co.uk
   APP_BASE_URL=https://crm.cargem.co.uk
   PUBLIC_BIND=0.0.0.0
   ```

6. **Install or apply**, in PowerShell **as Administrator** (adds the firewall rules for 80 and 443):

   ```powershell
   .\Install-Cargem.ps1 -Branch main -OpenFirewall
   ```

   The scripts see `PUBLIC_DOMAIN` and add `compose.public.yml` and `Caddyfile.public` by themselves. On the server
   itself the app still answers on `http://localhost:8089`, for the health checks and backups.
7. **Watch the certificate arrive** (normally under a minute):

   ```powershell
   .\Cargem-Control.ps1 -Action Logs -Service frontend
   ```

   Look for `certificate obtained successfully`. If it says the challenge failed, DNS or the port forward
   for 80 is not right yet.
8. **Test from outside:** a phone on mobile data, `https://crm.cargem.co.uk`, padlock shown, sign in.
9. **Test from inside the office.** Some routers cannot send office PCs out to the office's own public IP and
   back in ("NAT loopback"). If the address works on mobile data but not on office PCs, point the name at the
   server's LAN address inside the office: in the router's local DNS if it has one, or on each PC in
   `C:\Windows\System32\drivers\etc\hosts` add `192.168.1.20  crm.cargem.co.uk`.

**What this route changes about security.** Ports 80 and 443 are open to the whole internet, so the sign-in
page is scanned and probed like any public site. The defences are the app's own username + password +
authenticator, Windows Update on the server, and the router forwarding nothing but 80 and 443. The Cloudflare
route (section 8) opens no port at all, hides the office IP, and can put a Cloudflare sign-in in front of the
app; it remains the safer default.

---

## 9. Move the existing data from the development machine (optional)

Do this when the server should start with today's leads, customers and documents.

1. Stop staff using the old machine (outside opening hours).
2. On the **development machine**, from a clone of the same branch:

   ```powershell
   C:\cargem-platform\docs\deployment\scripts\Backup-Cargem.ps1 -AppRoot C:\cargem-platform -BackupRoot C:\cargem-backups -Label move
   ```

3. Copy the two new files (`cargem-db-…-move.dump` and `cargem-uploads-…-move.tgz`) to the server's
   `C:\cargem-backups` (USB disk or network share).
4. On the **server**:

   ```powershell
   .\Restore-Cargem.ps1 -DumpFile C:\cargem-backups\cargem-db-YYYYMMDD-HHMM-move.dump -UploadsFile C:\cargem-backups\cargem-uploads-YYYYMMDD-HHMM-move.tgz
   ```

   Type `RESTORE` when asked. Users, passwords and authenticator enrolments come across with the database.
5. Switch the old machine's Microsoft 365 reader off (section 6) and stop its containers.

---

## 10. Backups

Register the nightly backup (02:00, keeps 30 days). Give it a second place, a NAS share or a OneDrive
folder, so a dead server disk does not take the backups with it:

```powershell
.\Register-CargemTasks.ps1 -CopyTo '\\NAS\backups\cargem'
```

Run it once now and check the log:

```powershell
Start-ScheduledTask -TaskPath '\Cargem\' -TaskName 'Cargem nightly backup'
```

```powershell
Get-Content C:\cargem-backups\backup.log -Tail 5
```

Each night produces `cargem-db-YYYYMMDD-HHMM.dump` (the whole database, checked with `pg_restore --list`)
and `cargem-uploads-YYYYMMDD-HHMM.tgz` (every uploaded file). A manual backup any time:

```powershell
.\Backup-Cargem.ps1
```

**Once a month, prove a backup can be restored**: restore the latest one on a spare PC with the same
install, sign in, and look at a few recent records. A backup that has never been restored is a hope, not a backup.

**Go-live checks before switching the old machine off:**

- [ ] The https address works from outside the office, sign-in with authenticator works.
- [ ] A test lead email reaches the lead board (Microsoft 365 reader).
- [ ] Postcode lookup returns addresses.
- [ ] A document upload and download works.
- [ ] The server was restarted once and everything came back on its own.
- [ ] The nightly backup ran and the second copy exists on the NAS / OneDrive.

---

## 11. Updates

When new work is pushed to the live branch, outside opening hours:

```powershell
.\Update-Cargem.ps1
```

It takes a backup labelled `before-update`, pulls the code (fast-forward only), rebuilds, restarts, and
waits for health. New database migrations run by themselves when the backend starts. Staff are signed out
for one or two minutes.

**If an update goes wrong**, the script prints the previous commit. To go back:

1. `git -C C:\cargem\cargem-platform reset --hard <previous commit>`
2. `.\Install-Cargem.ps1 -Branch main` (rebuilds and starts the previous version)
3. If the update included database migrations, restore the `before-update` backup with
   `Restore-Cargem.ps1`. Data entered after the update is lost, so decide quickly.

Never edit files in `C:\cargem\cargem-platform` by hand: the update refuses to run over local edits.
`.env` is the only file you change there.

---

## 12. Day-to-day and troubleshooting

```powershell
.\Cargem-Control.ps1 -Action Status
```

Shows the containers, whether the app answers, the deployed commit, the last backup and the tunnel service.

| Symptom | Check |
|---|---|
| Page does not load at all | `Cargem-Control.ps1 -Action Status`. Is Docker Desktop running (whale icon)? Did the server sign in by itself? |
| https address shows a Cloudflare error 1033 / 502 | `Get-Service cloudflared` must be Running; the app must answer on `http://localhost:8089`. |
| App loads, sign-in fails for everyone | `.\Cargem-Control.ps1 -Action Logs`; check the server clock is right (authenticator codes depend on it). |
| Lead emails stop arriving | Logs, search for `mailbox`. Set `M365_LOG_LEVEL=DEBUG`, Apply, read again. Client secret expired? |
| Database will not start: `ports are not available ... 55433` / `access permissions` | Windows (winnat) has reserved a port range that includes 55433; it happened on the development machine on 22 Dec. In PowerShell as Administrator: `net stop winnat`, then `netsh int ipv4 add excludedportrange protocol=tcp startport=55433 numberofports=1`, then `net start winnat`, then `.\Cargem-Control.ps1 -Action Start`. The exclusion survives reboots, so it is worth doing once during the install. The same applies to 8089, 8080, 80 and 443 if one of them is reported. |
| Public-IP mode: browser warns about the certificate | `-Action Logs -Service frontend`. DNS must point at the static IP and port 80 must reach the server for Let's Encrypt to check it. |
| Disk filling up | `docker system df`. Old backups beyond 30 days are removed by the backup itself; old images by each update. |
| Backend restarts in a loop after an update | A migration failed: logs show the Flyway error. Go back as in section 11. |

**Never run** `docker compose down -v`, `docker volume prune` or `docker system prune --volumes` on the
server: they delete the database. Also do not use the development scripts (`scripts\start-local.ps1`,
`stop-local.ps1`) on the server: they use a different Docker project name and would start an **empty** database.

---

## 13. Known limits of this setup

These are carried over from how the system runs today; each is a decision for later, not a fault of the install.

- **Spring profile `local`.** The server runs the same profile as the development machine because that is
  the configuration that has been tested end to end. The `prod` profile exists but has never been run (it
  has no mail settings yet and needs the https-only cookie checked). Switching is a separate, tested change.
- **Outgoing mail goes to Mailpit unless `M365_SEND_ENABLED=true`.** Production SMTP is still open (`OD-009`).
- **One server, no standby.** If the machine dies, recovery is: new machine, sections 2 to 5, then restore
  the latest backup (section 9 step 4). Expect about two hours with a backup on the NAS.
- **Windows Server route (2b) is untested.** The Windows 11 Pro route matches the development machine.
