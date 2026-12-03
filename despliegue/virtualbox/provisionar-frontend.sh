#!/bin/bash
# VM-Frontend (AlmaLinux 9): IP fija 192.168.56.30 y Apache HTTP Server con el build de Angular.
# Espera en /tmp: sisco/ (build con su .htaccess) y sisco.conf.
# Uso (como root):  bash provisionar-frontend.sh
set -euo pipefail
IFACE=$(ip -o link show | awk -F': ' '{print $2}' | grep -E '^(enp0s8|eth1)$' | head -1)

echo ">> IP fija ${IFACE:-enp0s8} = 192.168.56.30"
nmcli -t -f NAME con show | grep -qx hostonly || nmcli con add type ethernet ifname "${IFACE:-enp0s8}" con-name hostonly ipv4.method manual ipv4.addresses 192.168.56.30/24
nmcli con up hostonly
hostnamectl set-hostname vm-frontend

echo ">> Apache HTTP Server"
dnf install -y httpd
systemctl enable --now httpd
firewall-cmd --permanent --add-service=http
firewall-cmd --reload

echo ">> Publicar el build de Angular"
rm -rf /var/www/html/*
cp -r /tmp/sisco/. /var/www/html/          # el "." copia también el .htaccess oculto
restorecon -Rv /var/www/html >/dev/null      # contexto SELinux correcto para httpd
cp /tmp/sisco.conf /etc/httpd/conf.d/sisco.conf
apachectl configtest
systemctl restart httpd
ls -la /var/www/html | head
curl -s -o /dev/null -w 'Frontend local: HTTP %{http_code}\n' http://localhost/
echo ">> VM-Frontend lista"
