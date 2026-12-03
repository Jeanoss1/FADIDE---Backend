#!/bin/bash
# VM-BD (Rocky Linux 9): IP fija 192.168.56.10 y PostgreSQL 18 que solo acepta al backend.
# Uso (como root):  DB_PASSWORD='...' bash provisionar-bd.sh
set -euo pipefail
: "${DB_PASSWORD:?Defina DB_PASSWORD}"
IFACE=$(ip -o link show | awk -F': ' '{print $2}' | grep -E '^(enp0s8|eth1)$' | head -1)

echo ">> IP fija ${IFACE:-enp0s8} = 192.168.56.10"
nmcli -t -f NAME con show | grep -qx hostonly || nmcli con add type ethernet ifname "${IFACE:-enp0s8}" con-name hostonly ipv4.method manual ipv4.addresses 192.168.56.10/24
nmcli con up hostonly
hostnamectl set-hostname vm-bd

echo ">> PostgreSQL 18 (repositorio oficial PGDG)"
dnf install -y https://download.postgresql.org/pub/repos/yum/reporpms/EL-9-x86_64/pgdg-redhat-repo-latest.noarch.rpm
dnf -qy module disable postgresql
dnf install -y postgresql18-server
[ -s /var/lib/pgsql/18/data/PG_VERSION ] || /usr/pgsql-18/bin/postgresql-18-setup initdb
systemctl enable --now postgresql-18

echo ">> Usuario y base de la aplicación"
sudo -u postgres psql -tc "SELECT 1 FROM pg_roles WHERE rolname='sisco'" | grep -q 1 \
  || sudo -u postgres psql -c "CREATE USER sisco WITH PASSWORD '${DB_PASSWORD}';"
sudo -u postgres psql -tc "SELECT 1 FROM pg_database WHERE datname='sisco_db'" | grep -q 1 \
  || sudo -u postgres psql -c "CREATE DATABASE sisco_db OWNER sisco;"

echo ">> Escuchar en la red host-only y aceptar solo a VM-Backend (192.168.56.20)"
sed -i "s/^#\?listen_addresses = .*/listen_addresses = 'localhost,192.168.56.10'/" /var/lib/pgsql/18/data/postgresql.conf
grep -q '192.168.56.20/32' /var/lib/pgsql/18/data/pg_hba.conf \
  || echo "host  sisco_db  sisco  192.168.56.20/32  scram-sha-256" >> /var/lib/pgsql/18/data/pg_hba.conf
systemctl restart postgresql-18

echo ">> Firewall: 5432 solo para el backend"
firewall-cmd --permanent --add-rich-rule='rule family="ipv4" source address="192.168.56.20/32" port port="5432" protocol="tcp" accept'
firewall-cmd --reload

ss -tlnp | grep 5432
firewall-cmd --list-rich-rules
echo ">> VM-BD lista"
