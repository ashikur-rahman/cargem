# 2026-12-22 — Windows server deployment guides and automatic deploys

**Goal.** Give the owner a step-by-step way to run Cargem on the office's Windows server, with every change
merged into `main` of `cargem/cargem` reaching the server by itself once CI passes (owner, 22 Dec 11:59).

**Inspected.** `docker/compose.yml`, `docker/Caddyfile`, both Dockerfiles, `application*.yml`, `.env.example`,
`scripts/start-local.ps1`, `.github/workflows/ci.yml`, the GitHub Actions API for `ci.yml` runs on `main`.
Classification (AGENTS §1a): deployment to a server was **absent**; the local Docker stack is the base reused.

**Decisions (owner's words where given).**
- Windows Server 2022 runs Cargem in an Ubuntu 24.04 VM on Hyper-V: Docker Desktop is not supported on Windows
  Server, and Linux containers need a Linux kernel. Windows 10/11 Pro keeps the Docker Desktop route.
- Continuous deployment is **pull-based**: a systemd timer in the VM asks GitHub for the newest `main` commit
  whose `ci` workflow succeeded and deploys it (build while running, backup, switch, health check, automatic
  rollback incl. database restore when migrations were involved). No self-hosted runner, because both
  repositories are public.
- The server follows `cargem/cargem` `main` only (owner, 12:07 and 12:10).
- Public-IP mode (`compose.public.yml`, `Caddyfile.public`) for the office block 81.145.237.80/29 (owner, 11:52);
  the gateway written as `.80` is the network address of that block and must be confirmed with the ISP.

**Files changed.** `docs/deployment/server-2022/` (guide, `host/New-CargemVm.ps1`,
`host/New-CargemBackupShare.ps1`, `linux/bootstrap.sh`, `linux/cargemctl`, `linux/cargem.conf.template`),
`docs/deployment/compose.public.yml`, `docs/deployment/Caddyfile.public`, `docs/deployment/server.env.template`,
`docs/deployment/scripts/Cargem.Common.ps1`, `docs/deployment/scripts/Install-Cargem.ps1`,
`docs/deployment/WINDOWS_SERVER_DEPLOYMENT.md`.

**Tested.** `cargemctl backup` against the live development database (61 MB dump, `pg_restore --list` OK, uploads
archived); the GitHub query returned `120e8a0`; deploy-window logic; ShellCheck clean (warning level);
`compose config` of base + server + public files; `caddy validate` of `Caddyfile.public`; PowerShell parser on
every `.ps1`. **Not run:** VM creation, `bootstrap.sh`, deploy/rollback and restore on a real VM.

**Status (AGENTS §9.1).** Implemented; partly Tested as listed. Not Deployed.

**Open.** Confirm the ISP gateway; disable the `e2e.*` and demo accounts in the copied database before go-live;
consider making the repositories private (guide §12.5); protect `main` on `cargem/cargem`.

**Next step.** Owner runs the Windows Server 2022 guide steps 2 to 8 on the server, then step 12.1's test deploy.

## Addendum, 22 Dec afternoon: first install on the real server

**Done on the server by the owner, guided in the thread.** Steps 1 to 9.4 of the guide: `bootstrap.sh` (second run
finished it), disk extended 72 GB to 147 GB with `lvextend`, backup share mounted writable, first automatic deploy
of `6eb508c` (all containers healthy), the PC's database (62 MB dump) and uploads restored. Server mail settings
`M365_ENABLED`, `M365_SEND_ENABLED`, `AUTOTRADER_POLL_ENABLED` confirmed `false` after `cargemctl apply`: the PC
stays the live system until switch-over (guide 9.5).

**Fixed.** `New-CargemBackupShare.ps1` failed: a local account description is limited to 48 characters.

**Changed.** Guide v1.1 rewritten from what worked (which-window table, step 6 prompts, `apply` after every
`.env` change, 9.5 switch-over, static IP with DNS at IONOS, troubleshooting rows); new read-only
`host/Get-CargemServerReport.ps1` (guide 1.1).

**Decided by the owner.** Keep all user accounts as they are for now (about 230 open leads sit with `e2e.*` and
`sales.*` accounts). Before the server is reachable from the internet, the `e2e.*` accounts need new passwords or
disabling: their password and TOTP secret are in the public repository (`frontend/e2e/support/`). The client
bought `dmsonline.co.uk` (DNS at GoDaddy, currently parked) as the public address.

**Next step.** ISP confirms the gateway; router forwards 80/443 to the VM; GoDaddy A record; `PUBLIC_DOMAIN`
on the server; test-account passwords first. Then switch-over (9.5) and the step 12.1 test deploy.
