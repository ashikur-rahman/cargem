#!/usr/bin/env bash
# bootstrap.sh - prepares the fresh Ubuntu 24.04 VM to run Cargem (guide step 5). Run once, as root:
#
#   sudo bash /opt/cargem/app/docs/deployment/server-2022/linux/bootstrap.sh
#
# Safe to run again: it never overwrites /etc/cargem/cargem.conf or the app's .env, and never touches data.
#
#  1. time zone Europe/London, security updates installed and then applied automatically every night
#  2. Docker Engine and the Compose plugin from Docker's own repository, with log rotation
#  3. firewall: SSH only (Docker publishes the app's own ports itself)
#  4. /etc/cargem/cargem.conf and the app's .env with generated passwords
#  5. cargemctl, and the timers: automatic deploy every 2 minutes, backup every night at 02:00

set -Eeuo pipefail
APP_DIR=/opt/cargem/app
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

step() { echo; echo "==> $*"; }
ok()   { echo "    OK   $*"; }

[[ $EUID -eq 0 ]] || { echo "Run with sudo."; exit 1; }
. /etc/os-release
[[ $ID == ubuntu ]] || { echo "This is for Ubuntu Server 24.04."; exit 1; }
[[ -d $APP_DIR/.git ]] || { echo "Clone the repository to $APP_DIR first (guide step 5)."; exit 1; }

step "Time zone and updates"
timedatectl set-timezone Europe/London
export DEBIAN_FRONTEND=noninteractive
apt-get update -q
apt-get -y -q upgrade
apt-get -y -q install ca-certificates curl git jq cifs-utils unattended-upgrades ufw
cat > /etc/apt/apt.conf.d/52cargem-unattended <<'EOF'
Unattended-Upgrade::Automatic-Reboot "true";
Unattended-Upgrade::Automatic-Reboot-Time "03:30";
EOF
systemctl enable --now unattended-upgrades >/dev/null
ok "Europe/London; security updates nightly, reboot at 03:30 only when an update needs it"

step "Docker Engine"
if ! command -v docker >/dev/null; then
  install -m 0755 -d /etc/apt/keyrings
  curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
  chmod a+r /etc/apt/keyrings/docker.asc
  echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu ${VERSION_CODENAME} stable" \
    > /etc/apt/sources.list.d/docker.list
  apt-get update -q
  apt-get -y -q install docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
fi
if [[ ! -f /etc/docker/daemon.json ]]; then
  echo '{ "log-driver": "json-file", "log-opts": { "max-size": "20m", "max-file": "5" } }' > /etc/docker/daemon.json
  systemctl restart docker
fi
systemctl enable --now docker >/dev/null
ok "$(docker --version); $(docker compose version)"

step "Firewall"
ufw allow OpenSSH >/dev/null
ufw --force enable >/dev/null
ok "SSH allowed. The app's ports (8089, or 80/443 in public mode) are published by Docker itself;"
ok "PostgreSQL, the backend and Mailpit listen on 127.0.0.1 inside the VM only."

step "Settings"
install -d -m 700 /etc/cargem
if [[ ! -f /etc/cargem/cargem.conf ]]; then
  install -m 600 "$HERE/cargem.conf.template" /etc/cargem/cargem.conf
  ok "/etc/cargem/cargem.conf created"
else ok "/etc/cargem/cargem.conf kept"; fi

if [[ ! -f $APP_DIR/.env ]]; then
  gen() { tr -dc 'A-HJ-NP-Za-km-z2-9' < /dev/urandom | head -c "$1"; }
  db_pw=$(gen 32); admin_pw=$(gen 20)
  sed -e "s/^DB_PASSWORD=__GENERATED__/DB_PASSWORD=$db_pw/" \
      -e "s/^BOOTSTRAP_ADMIN_PASSWORD=__GENERATED__/BOOTSTRAP_ADMIN_PASSWORD=$admin_pw/" \
      "$APP_DIR/docs/deployment/server.env.template" > "$APP_DIR/.env"
  chmod 600 "$APP_DIR/.env"
  ok "$APP_DIR/.env created with a generated database password"
  echo "    First administrator (only used if the database starts empty): admin / $admin_pw"
else ok "$APP_DIR/.env kept"; fi

step "cargemctl and timers"
install -m 755 "$HERE/cargemctl" /usr/local/bin/cargemctl
install -d /var/lib/cargem /var/log/cargem

cat > /etc/systemd/system/cargem-autodeploy.service <<'EOF'
[Unit]
Description=Cargem: deploy the newest commit on main that passed CI
After=network-online.target docker.service
Wants=network-online.target

[Service]
Type=oneshot
ExecStart=/usr/local/bin/cargemctl autodeploy
TimeoutStartSec=45min
EOF
cat > /etc/systemd/system/cargem-autodeploy.timer <<'EOF'
[Unit]
Description=Cargem: check GitHub for a new tested version every 2 minutes

[Timer]
OnBootSec=5min
OnUnitInactiveSec=2min
RandomizedDelaySec=15s

[Install]
WantedBy=timers.target
EOF
cat > /etc/systemd/system/cargem-backup.service <<'EOF'
[Unit]
Description=Cargem: nightly backup of the database and uploads
After=docker.service

[Service]
Type=oneshot
ExecStart=/usr/local/bin/cargemctl backup nightly
TimeoutStartSec=2h
EOF
cat > /etc/systemd/system/cargem-backup.timer <<'EOF'
[Unit]
Description=Cargem: nightly backup at 02:00

[Timer]
OnCalendar=*-*-* 02:00:00
Persistent=true

[Install]
WantedBy=timers.target
EOF
cat > /etc/logrotate.d/cargem <<'EOF'
/var/log/cargem/*.log {
  weekly
  rotate 12
  compress
  missingok
  notifempty
}
EOF
systemctl daemon-reload
systemctl enable --now cargem-autodeploy.timer cargem-backup.timer >/dev/null
ok "cargem-autodeploy.timer (every 2 minutes, acts only after the first deploy)"
ok "cargem-backup.timer (02:00 daily)"

echo
echo "Done. Next (guide step 6): connect the backup share:   sudo cargemctl setup-backup-share"
