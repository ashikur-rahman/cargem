# Cargem on Windows Server 2022: installation and automatic updates

**Version 1.1, 22 December 2026.** One guide, start to finish: prepare the Windows server, install Cargem,
bring over the current database, put it online, and have every change merged into `main` reach the server by
itself once GitHub's checks pass.

**Steps 1 to 9 of this version were carried out on the real Cargem server on 22 December 2026**, and the guide now
describes exactly what worked there, including the points where people got stuck. Steps 10 onwards have not yet
been run on the server (see section 16).

Read **section 0** once, then follow the steps in order. Each step says **where** you type the commands:

- 🪟 **Windows**: PowerShell on the Windows Server, opened with **Run as administrator**.
- 🐧 **VM**: the Ubuntu virtual machine, reached from the Windows PowerShell window with `ssh` (step 4).
- 💻 **PC**: the office PC that runs Cargem today.

**How to tell which window you are in.** Windows and the VM understand different commands, and a command typed
in the wrong one fails with "command not found" or "No such file or directory".

| The prompt looks like | You are in | Commands it takes |
|---|---|---|
| `PS C:\Users\Administrator>` (blue window) | 🪟 Windows or 💻 PC | The `powershell` boxes: paths like `C:\…`, scripts ending `.ps1` |
| `cargemadmin@cargem-server:~$` | 🐧 VM | The `bash` boxes: `sudo …`, paths like `/opt/…` |

Allow about **3 hours** for the first install, outside opening hours for steps 9 and 10.

---

## 0. How it fits together

```mermaid
flowchart LR
  dev[Developer merges<br/>into main] --> gh[GitHub]
  gh --> ci[CI checks<br/>tests, build, docs]
  subgraph server[Windows Server 2022]
    subgraph vm[Ubuntu VM 'cargem-app' on Hyper-V]
      timer[cargemctl autodeploy<br/>every 2 minutes] --> app[Docker: app, backend,<br/>PostgreSQL, Mailpit]
    end
    share[(C:\cargem-backups)]
  end
  timer -- "asks: newest commit<br/>that passed CI?" --> ci
  app -- nightly + before every deploy --> share
  users[Staff browsers] -- https --> app
```

**Why a virtual machine.** Cargem runs in Linux containers. Windows Server 2022 cannot run those by itself, and
Docker Desktop, which the development PC uses, is not supported on Windows Server. The supported, standard way is
a small Ubuntu Server machine inside the server's own Hyper-V (included in the Windows Server licence). Inside it
the same containers run exactly as on the PC. The VM starts with the server, shuts down cleanly with it, and its
backups land on the Windows side in `C:\cargem-backups`.

**How automatic updates work.** Every push to `main` already runs the project's CI on GitHub (tests, build,
document checks). Every two minutes the server asks GitHub one question: *which is the newest commit on `main`
whose CI passed?* If it is newer than what is running, the server:

1. downloads that commit and builds it **while the current version keeps running**;
2. takes a backup of the database and uploaded files;
3. switches to the new version (about one minute's interruption; people stay signed in);
4. checks it answers. If it does not within 10 minutes, it **puts the previous version back by itself**, restoring
   the database too if the new version had changed it, and does not try that commit again.

A commit whose CI failed is **never** deployed. The server pulls; nothing on GitHub can reach into the server, no
password or key of the server is stored at GitHub, and no port is opened for it. (A GitHub "self-hosted runner"
was deliberately not used: both repositories are **public**, and a runner on a public repository can run code
from strangers' pull requests on your server.)

**Only `cargem/cargem` deploys.** The server clones and watches **`github.com/cargem/cargem`, branch `main`, and
nothing else** (`GITHUB_REPO=cargem/cargem` and `BRANCH=main` in `/etc/cargem/cargem.conf`). Pushes to the
personal copy `ashikur-rahman/cargem`, or to any other branch, never reach the server, whatever their CI says.

**What this means for the team:** merging into `main` of `cargem/cargem` is releasing. Protect `main` on GitHub (step 12.4).

---

## 1. Before you start: checklist

| Need | Detail |
|---|---|
| Windows Server 2022 | Standard or Datacenter, fully updated, on a **physical** machine. If the server is itself a virtual machine, its host must allow nested virtualisation. |
| Hardware for Cargem | 4 CPU cores, 12 GB memory and 200 GB disk free for the VM (on top of what the server already uses). SSD strongly recommended. |
| Virtualisation on | Intel VT-x / AMD-V enabled in the BIOS. Check: `systeminfo` → "Hyper-V Requirements" all **Yes** (or "A hypervisor has been detected"). |
| Office network | A free fixed address for the VM on the office network, e.g. `192.168.1.20`, plus the gateway and DNS of that network. |
| Internet address | The office's static IP block `81.145.237.80/29` and access to the `cargem.co.uk` DNS at IONOS (step 11B). |
| Secrets to hand | Microsoft 365 mailbox values (tenant ID, client ID, client secret, mailbox), the EasyPostcodes key. |
| The current PC | Running Cargem with the database to bring over (step 9). |

### 1.1 🪟 Check the server's hardware (read-only, changes nothing)

Download and run the check script; it prints a report and copies it to the clipboard:

```powershell
Invoke-WebRequest https://raw.githubusercontent.com/cargem/cargem/main/docs/deployment/server-2022/host/Get-CargemServerReport.ps1 -OutFile $env:TEMP\Get-CargemServerReport.ps1
```

```powershell
powershell -ExecutionPolicy Bypass -File $env:TEMP\Get-CargemServerReport.ps1
```

Every line ends in **OK**, **CHECK** or **NO** against what Cargem needs: Windows edition, physical or virtual
machine, CPU cores, virtualisation enabled in the BIOS, Hyper-V, free memory, disks (size, free space, SSD or
HDD), network cards and addresses, GitHub reachable, clock synchronisation, pending restart. Fix every **NO**
before step 3. The report has no passwords; it does show the server name and office-network addresses.

---

## 2. 🪟 Prepare the Windows Server

1. Install all Windows Updates and restart.
2. Make sure the clock is right (two-factor codes depend on it):

   ```powershell
   w32tm /resync
   ```

3. Download this repository's deployment files to the server (the repository is public, so no sign-in is needed):

   ```powershell
   New-Item -ItemType Directory -Force C:\cargem\setup | Out-Null
   ```

   ```powershell
   Invoke-WebRequest https://github.com/cargem/cargem/archive/refs/heads/main.zip -OutFile C:\cargem\setup\cargem-main.zip
   ```

   ```powershell
   Expand-Archive C:\cargem\setup\cargem-main.zip -DestinationPath C:\cargem\setup -Force
   ```

   ```powershell
   Set-Location C:\cargem\setup\cargem-main\docs\deployment\server-2022\host
   ```

---

## 3. 🪟 Create the virtual machine

```powershell
Set-ExecutionPolicy -Scope Process Bypass
```

```powershell
.\New-CargemVm.ps1
```

What it does: installs Hyper-V if missing (the server **restarts once**; run the two commands above again
afterwards), creates a network switch so the VM gets its own office address, downloads Ubuntu Server 24.04 LTS
**and verifies its checksum**, creates the VM `cargem-app` (4 CPUs, 12 GB, 200 GB disk, Secure Boot), sets it to
start with the server and shut down cleanly with it, and starts the installer.

If the server has more than one network card the script lists them; run it again with the right one, e.g.
`.\New-CargemVm.ps1 -NetAdapterName 'Ethernet 2'`.

---

## 4. 🪟 Install Ubuntu in the VM

Open the VM's screen:

```powershell
vmconnect.exe localhost cargem-app
```

Answer the installer like this (Tab and Enter to move, Space to tick):

| Screen | Choose |
|---|---|
| Language / Keyboard | English / English (UK) |
| Type of install | **Ubuntu Server** (not minimized) |
| Network | Select the network card → **Edit IPv4** → **Manual**: Subnet `192.168.1.0/24`, Address `192.168.1.20`, Gateway `192.168.1.1`, Name servers `192.168.1.1`. Use **your** office values. |
| Proxy / Mirror | Leave as offered |
| Storage | **Use an entire disk**, keep **Set up this disk as an LVM group** |
| Storage summary | Select `ubuntu-lv` → **Edit** → set **Size** to the maximum shown → Save. (Otherwise Ubuntu only uses half the disk.) |
| Profile | Your name, server name `cargem-server`, username `cargemadmin`, a strong password (store it in the password manager) |
| Ubuntu Pro | Skip |
| SSH | **Tick "Install OpenSSH server"** |
| Featured snaps | None |

When it says **Reboot now**, press Enter. Then close the VM window; from now on you use SSH.

From the Windows PowerShell window:

```powershell
ssh cargemadmin@192.168.1.20
```

Type `yes` to trust it the first time, then the password. You are now in the 🐧 **VM**.

---

## 5. 🐧 Install Docker and the Cargem tools in the VM

```bash
sudo apt-get update && sudo apt-get install -y git
```

```bash
sudo git clone --branch main https://github.com/cargem/cargem.git /opt/cargem/app
```

```bash
sudo bash /opt/cargem/app/docs/deployment/server-2022/linux/bootstrap.sh
```

What it does: time zone Europe/London; installs security updates and applies them automatically every night;
installs Docker Engine from Docker's own repository; turns on the firewall (SSH only); creates the settings
files with a generated database password; installs the `cargemctl` command and two timers: automatic deploy
(every 2 minutes) and backup (02:00 daily).

It must end with **`Done. Next (guide step 6)…`**. If it stops earlier with an error, nothing is lost: fix what
the error says and run the same command again. It is safe to run any number of times; it never overwrites the
settings or the `.env` it made the first time.

> **`sudo: cargemctl: command not found` later on?** Then this step did not finish. Run the `bootstrap.sh`
> command above again until it ends with `Done.`

**Give Ubuntu the whole disk.** Ubuntu's installer often uses only about half of the virtual disk, even when
step 4 is followed. Check:

```bash
df -h /
```

If **Size** is clearly smaller than the VM's disk (on the Cargem server it showed 72G of a 150 GB disk), extend it.
This is safe while everything runs, and takes a few seconds:

```bash
sudo lvextend -r -l +100%FREE /dev/ubuntu-vg/ubuntu-lv
```

It ends with `Logical volume ubuntu-vg/ubuntu-lv successfully resized`; `df -h /` then shows the full size.

---

## 6. Backups go to `C:\cargem-backups` on the Windows Server

This step has two halves, in this order: first 🪟 Windows makes the shared folder, then the 🐧 VM connects to it.

**6.1 🪟 Windows: create the share.** This runs on the **Windows Server itself** (at its screen or over Remote
Desktop), **not** in the VM's ssh window. Start → type **PowerShell** → right-click **Windows PowerShell** →
**Run as administrator**, then:

```powershell
Set-Location C:\cargem\setup\cargem-main\docs\deployment\server-2022\host
```

```powershell
Set-ExecutionPolicy -Scope Process Bypass
```

```powershell
.\New-CargemBackupShare.ps1
```

It creates `C:\cargem-backups`, a Windows account `cargembackup` that can only write there, and an encrypted
share, then prints three lines:

```
Share:     //192.168.x.x/cargem-backups
Username:  cargembackup
Password:  ...   (shown once; store it in the password manager)
```

**Copy the password into the password manager now**: it is shown only this once. The share line uses the
server's office address; if it is missing or wrong, `ipconfig` shows it as **IPv4 Address**.

> If it stops with *"The character length of the 56 argument is too long"*, your copy of the script predates the
> fix of 22 December. Download the fixed one and run that instead:
>
> ```powershell
> Invoke-WebRequest https://raw.githubusercontent.com/cargem/cargem/main/docs/deployment/server-2022/host/New-CargemBackupShare.ps1 -OutFile .\New-CargemBackupShare.ps1
> ```

**6.2 🐧 VM: connect to the share.**

```bash
sudo cargemctl setup-backup-share
```

It asks three questions:

| Question | Type |
|---|---|
| `Share (e.g. //192.168.1.10/cargem-backups):` | The **Share** line from 6.1, with forward slashes, e.g. `//192.168.128.213/cargem-backups` |
| `Username (cargembackup):` | Just press **Enter** |
| `Password:` | The password from 6.1. Nothing appears while you type or paste; that is normal. |

It must end with **`OK    //…/cargem-backups mounted at /mnt/cargem-backups and writable`**. (If not: allow
"File and Printer Sharing (SMB-In)" in the Windows firewall for the VM's address.)

> If you are not ready to answer, press **Ctrl+C** to cancel. (Ctrl+Z only pauses it; if you did that, type
> `kill %1` before starting again.)

Now every backup is written to `C:\cargem-backups` on Windows, where the server's own backup (Windows Server
Backup, a NAS copy, etc.) should also pick it up. **Keep a second copy off the server**: a backup on the same
machine is lost with the machine.

---

## 7. 🐧 Settings

```bash
sudo nano /opt/cargem/app/.env
```

(Arrow keys to move, **Ctrl+O** Enter to save, **Ctrl+X** to close.)

| Setting | Value |
|---|---|
| `APP_BASE_URL` | The address people will open, e.g. `https://crm.cargem.co.uk` (step 11). Customer links in emails are built from it. |
| `PUBLIC_DOMAIN` | Empty for the Cloudflare tunnel (11A). The domain name for the office static IP (11B). |
| `EASYPOSTCODES_API_KEY` | The postcode lookup key. |
| `M365_EMAIL`, `M365_TENANT_ID`, `M365_CLIENT_ID`, `M365_CLIENT_SECRET` | The Microsoft 365 lead mailbox, same values as on the PC. |
| `M365_ENABLED` | **`false` until switch-over day** (step 9.5). |
| `M365_SEND_ENABLED` | **`false` until switch-over day** (step 9.5). |
| `AUTOTRADER_POLL_ENABLED` | **`false` until switch-over day** (add the line if it is not there). |
| `RESERVATION_BACKFILL_ENABLED` | `true` for the **first start on the server only**, then back to `false` (step 10.4). |
| `DB_PASSWORD` | Already generated. **Never change it** after the first deploy. |

**Why mail stays off on the server for now.** Until switch-over day the **PC is the live system**: it reads the
lead mailbox and sends staff emails. If the server did the same with a copy of the same data, every lead email
would be turned into a lead twice, once on each machine, the two would drift apart, and customers could receive
emails twice. **Only one machine may ever have mailbox reading and sending switched on.**

Never paste `.env` into email or chat. Keep a copy of its values in the company password manager.

> **After every change to `.env`, run `sudo cargemctl apply`.** The app reads `.env` only when its containers
> are recreated, and `apply` does exactly that. A restart, a restore or a reboot does **not** pick up the change.

Once the app is running (step 8), check which mail settings are really in effect (this shows names and on/off
only, no secrets):

```bash
sudo docker exec cargem-backend env | grep -E 'M365_ENABLED|M365_SEND_ENABLED|AUTOTRADER_POLL_ENABLED'
```

Before switch-over all three must show `false`.

Automatic-deploy settings are in `/etc/cargem/cargem.conf` (defaults are fine): `AUTODEPLOY=on`, and optionally
`DEPLOY_WINDOW=19:00-07:30` if updates should only go live outside opening hours.

---

## 8. 🐧 First deploy

```bash
sudo cargemctl deploy
```

It asks GitHub for the newest commit on `main` that passed CI, builds it (**10 to 20 minutes the first time**),
starts the four containers, creates the database tables, and waits until the app answers. It ends with
`OK    running 1a2b3c4`.

> **`OK    already running 1a2b3c4`** is also fine. The automatic-deploy timer from step 5 starts working at once,
> so the server has often deployed itself while you were doing steps 6 and 7. On the Cargem server this happened
> at 14:59, before `deploy` was typed.

If you changed `.env` after that automatic deploy (you usually have), apply it now, then confirm the mail
settings as in step 7:

```bash
sudo cargemctl apply
```

```bash
sudo docker exec cargem-backend env | grep -E 'M365_ENABLED|M365_SEND_ENABLED|AUTOTRADER_POLL_ENABLED'
```

Check the whole system:

```bash
sudo cargemctl status
```

What a healthy result looks like:

- **Containers:** `cargem-backend`, `cargem-postgres` and `cargem-mailpit` show `Up … (healthy)`, `cargem-frontend`
  shows `Up`.
- **Health:** `app answers on port 8089`.
- **Version:** `automatic deploys: on`, and the running commit equals `newest commit with CI passed on main`.
- **Disk:** `/` has plenty free, and `/mnt/cargem-backups` is listed (step 6).

From any office PC, open `http://<VM address>:8089` (find the address with `hostname -I` in the VM). You should
see the Cargem sign-in page. The database is still empty; step 9 brings the real data over.

From now on, automatic deploys are active.

---

## 9. Bring over the current database from the PC

The server starts with an empty database; this replaces it with the one the office uses today: users,
leads, customers, documents and uploaded files.

**Before you start:**

- The PC and `main` must be on the same database version (on 22 December both were at `V22.39`).
- The server's mail must be off (step 7): `M365_ENABLED`, `M365_SEND_ENABLED` and `AUTOTRADER_POLL_ENABLED` all
  `false`, **and `sudo cargemctl apply` run after setting them**. Check with the `docker exec … env` command from
  step 7. Do not restore until all three show `false`.

The first copy is a **trial**: the PC stays the live system and staff keep working on it. On switch-over day you
repeat 9.1 to 9.3 with a fresh backup (step 9.5).

**9.1 💻 PC: make the backup.** In PowerShell on the PC that runs Cargem today:

```powershell
Set-Location C:\cargem-platform\docs\deployment\scripts
```

```powershell
powershell -ExecutionPolicy Bypass -File .\Backup-Cargem.ps1
```

It ends with `Backup complete.` and writes two files to **`C:\cargem-backups` on the PC**:

- `cargem-db-YYYYMMDD-HHMM.dump`: the whole database, checked with `pg_restore --list` (about 60 MB today);
- `cargem-uploads-YYYYMMDD-HHMM.tgz`: every uploaded document and photo.

Anything entered on the PC after this moment is not in the copy.

**9.2 💻 PC: copy the two files to the server.** Open **File Explorer**, click the address bar, type the share
address from step 6 with **back**slashes, and press Enter:

```
\\192.168.128.213\cargem-backups
```

If it asks you to sign in: user name `192.168.128.213\cargembackup` (the server's address, a backslash, then
`cargembackup`) and the password from step 6. Then copy the **two new files** from `C:\cargem-backups` on the PC
into this window.

(If Cargem today runs on the Windows Server itself, just copy the files into its `C:\cargem-backups`.)

**9.3 🐧 VM: restore them.** Check the files arrived:

```bash
ls -lh /mnt/cargem-backups
```

Then restore, using the two file names you just copied:

```bash
sudo cargemctl restore /mnt/cargem-backups/cargem-db-YYYYMMDD-HHMM.dump /mnt/cargem-backups/cargem-uploads-YYYYMMDD-HHMM.tgz
```

Type `RESTORE` when asked. It takes about a minute. What you should see, in order:

1. `OK    database -> …-before-restore.dump (verified)`: the server's current database is saved first;
2. `cargem-backend Stopped`, then `OK    database restored from …`;
3. `cargem-backend Started`, then `OK    uploads restored from …`.

**9.4 Check it.** Sign in on `http://<VM address>:8089` with your usual username, password and authenticator
code: they all come over with the data, so nobody needs to enrol again (everyone just signs in once more). Check
a few recent leads and open one uploaded document.

**9.5 Switch-over day** (when the server becomes the live system). Outside opening hours, in this order:

1. **💻 PC:** in `C:\cargem-platform\.env` set `M365_ENABLED=false` and `M365_SEND_ENABLED=false` (add the
   first line if it is missing), then recreate the PC's backend so it reads them:

   ```powershell
   Set-Location C:\cargem-platform
   ```

   ```powershell
   docker compose --env-file .env -f docker/compose.yml up -d backend
   ```

   From now on the PC no longer reads or sends mail. Tell staff to stop using the PC.
2. Repeat **9.1 to 9.3** with a fresh backup.
3. **🐧 VM:** in `.env` set `M365_ENABLED=true` and `M365_SEND_ENABLED=true` (and `AUTOTRADER_POLL_ENABLED=true`
   if Autotrader is live), then:

   ```bash
   sudo cargemctl apply
   ```

4. Check that they show `true`:

   ```bash
   sudo docker exec cargem-backend env | grep -E 'M365_ENABLED|M365_SEND_ENABLED|AUTOTRADER_POLL_ENABLED'
   ```

5. Send a test email to the lead mailbox and see it arrive on the server's lead board within 10 minutes.

Leave the PC as it is otherwise (mail off): it is your fallback for the first days.

---

## 10. Clean up before it goes online

The PC's database contains **test and demo accounts** (the `e2e.*` accounts, `sales.jordan`, `sales.priya`,
`sales.tom`, and the demo administrators). **Decision of 22 December 2026: keep them all as they are for now**;
on that day they held about 230 open leads between them.

**Before the server is reachable from the internet (step 11), this is not optional:** the password and
authenticator secret of `e2e.sales`, `e2e.exec`, `e2e.admin` and `e2e.reception` are written in the browser-test
scripts in the public repository (`frontend/e2e/support/`), and `e2e.admin` is an administrator. Before opening
the router ports, either give each of those accounts a new strong password and reset its authenticator, which
keeps the accounts and their leads, or disable them as below.

To disable accounts, once their leads have been reassigned to real staff:

1. **🐧 VM:** list every active account:

   ```bash
   sudo docker exec cargem-postgres psql -U cargem -d cargem -c "SELECT username, status, last_login_at FROM users WHERE status = 'ACTIVE' ORDER BY username;"
   ```

2. In Cargem: **Administration → Users →** open each test or demo account → **Disable**. Disabling ends its
   sessions at once and keeps the history intact (do not delete). Keep only real staff accounts active.
3. Run the query again: only real people should be left.
4. If you set `RESERVATION_BACKFILL_ENABLED=true` in step 7, read the result, then turn it off:

   ```bash
   sudo cargemctl logs | grep "Reservation backfill"
   ```

   ```bash
   sudo sed -i 's/^RESERVATION_BACKFILL_ENABLED=.*/RESERVATION_BACKFILL_ENABLED=false/' /opt/cargem/app/.env && sudo cargemctl apply
   ```

---

## 11. Put it online with https

**Cargem uses 11B, the office's static IP**, because the `cargem.co.uk` DNS is at IONOS. 11A is kept only as an
alternative: it would mean moving the whole domain's DNS, email records included, to Cloudflare.

### 11A. Alternative, not used by Cargem: Cloudflare tunnel

1. **Cloudflare dashboard → Zero Trust → Networks → Tunnels → Create a tunnel → Cloudflared**, name `cargem-server`.
2. Choose **Debian** as the environment and copy the **token** (the long string in the commands shown).
3. **Public hostname:** `crm` · your domain · Service **HTTP** · URL **`localhost:8089`** → Save.
4. **🐧 VM** (the leading space keeps the token out of the command history):

   ```bash
   curl -fsSL https://pkg.cloudflare.com/cloudflare-main.gpg | sudo tee /usr/share/keyrings/cloudflare-main.gpg >/dev/null
   echo 'deb [signed-by=/usr/share/keyrings/cloudflare-main.gpg] https://pkg.cloudflare.com/cloudflared any main' | sudo tee /etc/apt/sources.list.d/cloudflared.list
   sudo apt-get update && sudo apt-get install -y cloudflared
   ```

   ```bash
    sudo cloudflared service install PASTE-THE-TOKEN-HERE
   ```

   (If the dashboard shows different install commands, use the dashboard's.)
5. Set `APP_BASE_URL=https://crm.yourdomain.co.uk` in `.env`, then `sudo cargemctl apply`.

### 11B. The office's own static IP (`81.145.237.80/29`)

1. **Confirm the gateway with the ISP.** The block is `.80` to `.87`; `.80` is the network address, so it cannot
   be the gateway written on the note. On most UK business lines the router uses `.86`.
2. **DNS at IONOS:** `crm.cargem.co.uk` is a free subdomain of the domain you already own; nothing is bought.
   In the IONOS account that holds `cargem.co.uk`: **Domains & SSL → cargem.co.uk → DNS → Add record**, type
   **A**, host name `crm`, points to the static IP you chose (e.g. `81.145.237.81`), TTL 1 hour. Add it only once
   steps 1 to 8 are done and the ISP has confirmed the gateway. Check it from any PC with `nslookup crm.cargem.co.uk`.
3. **Router:** forward **only** TCP 80, TCP 443 and UDP 443 from `81.145.237.81` to the VM, `192.168.1.20`.
   Never forward 22, 8089, 3389 or anything else.
4. **🐧 VM:** in `.env` set `PUBLIC_DOMAIN=crm.cargem.co.uk` and `APP_BASE_URL=https://crm.cargem.co.uk`, then:

   ```bash
   sudo cargemctl apply
   ```

   ```bash
   sudo cargemctl logs frontend
   ```

   Look for `certificate obtained successfully` (Let's Encrypt, renewed automatically).
5. If it works on mobile data but not on office PCs, the router lacks "NAT loopback": point `crm.cargem.co.uk` at
   `192.168.1.20` in the office DNS (or each PC's hosts file).

**Either way, test from a phone on mobile data:** padlock shown, sign-in with authenticator works.

---

## 12. Automatic updates (CI/CD) in daily use

### 12.1 What happens when a change is merged

| Time | What happens | Where to see it |
|---|---|---|
| 0 min | Change merged into `main` | GitHub |
| ~10 min | CI finishes. Red: nothing else happens. Green: continues. | GitHub → **Actions** → `ci` |
| +2 min | The server sees the new green commit and starts | `sudo cargemctl status` |
| +5 to 15 min | Built while the old version keeps running; backup taken; switch; health check | `sudo journalctl -u cargem-autodeploy -f` |
| done | `OK  1a2b3c4` in the history, or `ROLLBACK` if it failed | `sudo cargemctl history` |

### 12.2 Commands

```bash
sudo cargemctl status            # what runs, is it healthy, what GitHub has, last events
sudo cargemctl history           # every deploy, rollback, backup and restore
sudo cargemctl autodeploy-off    # pause automatic deploys (e.g. during a busy day)
sudo cargemctl autodeploy-on     # resume
sudo cargemctl deploy            # deploy the newest green commit now
sudo cargemctl deploy 1a2b3c4    # deploy one specific commit on main (it must have passed CI to be sensible)
sudo cargemctl rollback          # go back to the previous good version (pauses automatic deploys)
```

### 12.3 When a deploy fails

The server already put the previous version back; staff were interrupted for a few minutes at most. The failed
commit is never retried automatically; the next commit that passes CI is deployed as normal. The reason is in
`/var/log/cargem/failed-<commit>.log`. Fix it in the code, merge, and the fix deploys by itself.

### 12.4 Protect `main` on GitHub (do this once)

Because merging into `main` now means releasing, in **GitHub → `cargem/cargem` → Settings → Branches → Add rule**
for `main`: **Require a pull request before merging**, **Require status checks to pass** (select the `ci` jobs:
backend, frontend, docs), and **Do not allow bypassing**. The server never deploys a red commit anyway; this
stops a red commit reaching `main` in the first place.

### 12.5 If the repository becomes private

Recommended, since the code and planning documents are currently public. Then the server needs read access:

1. **GitHub → Settings → Deploy keys → Add**: paste the VM's public key, made with
   `sudo ssh-keygen -t ed25519 -f /root/.ssh/id_ed25519 -N ''` then `sudo cat /root/.ssh/id_ed25519.pub`.
   Leave **Allow write access** unticked.
2. 🐧 `sudo git -C /opt/cargem/app remote set-url origin git@github.com:cargem/cargem.git`
3. A fine-grained token with read-only **Actions** and **Contents** on this repository → `GITHUB_TOKEN=` in
   `/etc/cargem/cargem.conf`.

---

## 13. Backups and restore

| What | When | Where |
|---|---|---|
| Database + uploaded files | Every night at 02:00, and before every deploy | `C:\cargem-backups` (kept 30 days) |
| Whole VM | Your choice: Windows Server Backup of the host, or a weekly Hyper-V export | Another disk or NAS |

```bash
sudo cargemctl backup            # a backup now
ls -lh /mnt/cargem-backups       # what exists
```

Restore (replaces the database; asks you to type RESTORE and backs up first):

```bash
sudo cargemctl restore /mnt/cargem-backups/cargem-db-YYYYMMDD-HHMM-nightly.dump /mnt/cargem-backups/cargem-uploads-YYYYMMDD-HHMM-nightly.tgz
```

**Once a month, test a restore** on a spare machine. A backup that has never been restored is a hope.

**Before risky work** (e.g. Windows feature updates), a Hyper-V checkpoint of the VM is a quick safety net:
🪟 `Checkpoint-VM -Name cargem-app -SnapshotName before-update`; delete it afterwards, checkpoints grow.

---

## 14. Troubleshooting

| Symptom | Check |
|---|---|
| `-bash: cd: C:cargem…: No such file or directory` or `.ps1: command not found` | A Windows command was typed in the VM. Run it in 🪟 Windows PowerShell instead (see "How to tell which window you are in" at the top). |
| `sudo: cargemctl: command not found` | `bootstrap.sh` did not finish. Run step 5's `bootstrap.sh` command again until it ends with `Done.` |
| `New-CargemBackupShare.ps1`: *"character length … too long"* | Old copy of the script. Download the fixed one (step 6.1). |
| A `.env` change seems ignored | Run `sudo cargemctl apply`; a restart or restore does not reread `.env`. |
| `df -h /` shows far less than the VM's disk | Step 5, "Give Ubuntu the whole disk". |
| Nothing loads | 🪟 `Get-VM cargem-app` must be Running. 🐧 `sudo cargemctl status`. |
| Loads in the office, not outside | 11A: `systemctl status cloudflared`. 11B: DNS, router forwards, `sudo cargemctl logs frontend`. |
| Everyone's sign-in fails | Time: 🐧 `timedatectl` must show "System clock synchronized: yes". |
| Lead emails stop arriving | `sudo cargemctl logs | grep -i mailbox`; Microsoft 365 client secret expired? |
| A merged change did not arrive | GitHub → Actions: was `ci` green? 🐧 `sudo cargemctl status` (autodeploy on? window?) and `history` (failed?). |
| Backups missing on Windows | 🐧 `mountpoint /mnt/cargem-backups`; if not mounted, `sudo cargemctl setup-backup-share` again. |
| Disk filling up | 🐧 `df -h /` and `sudo docker system df`. |

**Never run** `docker compose down -v`, `docker volume prune` or `docker system prune --volumes`: they delete the
database.

---

## 15. Go-live checklist

- [ ] `https://crm…` works from a phone on mobile data, padlock shown.
- [ ] Sign-in with authenticator works for two different staff members.
- [ ] Only real staff accounts are active (step 10).
- [ ] A test lead email reaches the lead board; postcode lookup works.
- [ ] A document upload and download works; a customer link (IDD) opens from outside.
- [ ] The Windows Server was restarted once and Cargem came back by itself.
- [ ] The nightly backup is in `C:\cargem-backups` and a copy exists off the server.
- [ ] A small change merged to `main` reached the server by itself (step 12.1).
- [ ] `main` is protected on GitHub (step 12.4).
- [ ] Switch-over done (step 9.5): mail **off on the PC**, **on on the server**, test lead email arrived.

---

## 16. What was tested, and what was not

- **Done on the real Cargem server (22 Dec 2026, by hand, steps 1 to 9.4):** VM and Ubuntu install;
  `bootstrap.sh` (needed a second run to finish); disk extended from 72 GB to 147 GB with `lvextend`; backup share
  created and mounted writable (after fixing the account-description length in `New-CargemBackupShare.ps1`);
  first **automatic** deploy of `6eb508c` by the timer, all containers healthy; the PC's database (62 MB dump,
  checked with `pg_restore --list`) and uploads restored on the server.
- **Tested earlier against the development database:** `cargemctl backup`; the GitHub query that finds the newest
  green commit on `main`; the deploy-window logic; both shell scripts pass ShellCheck.
- **Not yet run on the server:** step 9.5 switch-over, step 10 clean-up, step 11 https, a deploy of a **new**
  commit merged after the install, and the automatic rollback path. Do step 12.1's test before go-live, with the
  PC still available as a fallback.
- **Carried over from the current setup:** the server runs the same Spring profile as the PC (`local`), which is
  the tested configuration; the `prod` profile has never been run.
