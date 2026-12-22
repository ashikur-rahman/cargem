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
