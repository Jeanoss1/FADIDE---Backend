#!/bin/bash
# VM-Backend (Ubuntu Server 24.04): IP fija 192.168.56.20, OpenJDK 17 y Apache Tomcat 11 portable.
# Espera en /tmp: sisco.war, setenv.sh (con credenciales reales) y datos-demo.sql.
# Uso (como root):  bash provisionar-backend.sh
set -euo pipefail
IFACE=$(ip -o link show | awk -F': ' '{print $2}' | grep -E '^(enp0s8|eth1)$' | head -1)

echo ">> IP fija ${IFACE:-enp0s8} = 192.168.56.20"
cat > /etc/netplan/60-hostonly.yaml <<EOF
network:
  version: 2
  ethernets:
    ${IFACE:-enp0s8}:
      dhcp4: false
      addresses: [192.168.56.20/24]
EOF
chmod 600 /etc/netplan/60-hostonly.yaml
netplan apply
hostnamectl set-hostname vm-backend

echo ">> OpenJDK 17, fuentes (PDF/Excel) y cliente de PostgreSQL"
export DEBIAN_FRONTEND=noninteractive
apt-get update
apt-get install -y openjdk-17-jre-headless fontconfig fonts-dejavu-core postgresql-client curl
java -version

echo ">> Apache Tomcat 11 portable en /opt/tomcat"
if [ ! -x /opt/tomcat/bin/startup.sh ]; then
  TOMCAT_VER=$(curl -s https://dlcdn.apache.org/tomcat/tomcat-11/ | grep -o 'v11\.[0-9]*\.[0-9]*' | sort -V | tail -1 | tr -d v)
  echo "Tomcat $TOMCAT_VER"
  curl -fsSLO "https://dlcdn.apache.org/tomcat/tomcat-11/v$TOMCAT_VER/bin/apache-tomcat-$TOMCAT_VER.tar.gz"
  id tomcat >/dev/null 2>&1 || useradd -r -m -U -d /opt/tomcat -s /bin/false tomcat
  tar xzf "apache-tomcat-$TOMCAT_VER.tar.gz" -C /opt/tomcat --strip-components=1
  rm -f "apache-tomcat-$TOMCAT_VER.tar.gz"
  rm -rf /opt/tomcat/webapps/{ROOT,docs,examples,host-manager,manager}
fi
mkdir -p /var/lib/sisco/evidencias

echo ">> setenv.sh (credenciales en el servidor, no en el repositorio) y sisco.war"
install -m 750 /tmp/setenv.sh /opt/tomcat/bin/setenv.sh
cp /tmp/sisco.war /opt/tomcat/webapps/sisco.war
chown -R tomcat:tomcat /opt/tomcat /var/lib/sisco
chmod +x /opt/tomcat/bin/*.sh

echo ">> Firewall: SSH y 8080"
ufw allow OpenSSH
ufw allow 8080/tcp
ufw --force enable

echo ">> Arranque con bin/startup.sh"
sudo -u tomcat /opt/tomcat/bin/shutdown.sh >/dev/null 2>&1 || true
sleep 3
sudo -u tomcat /opt/tomcat/bin/startup.sh
for i in $(seq 1 90); do
  c=$(curl -s -o /dev/null -w '%{http_code}' http://localhost:8080/sisco/api/dashboard || true)
  if [ "$c" = "401" ] || [ "$c" = "403" ]; then echo ">> Backend desplegado (HTTP $c)"; break; fi
  sleep 3
done

echo ">> Datos de demostración (idempotente)"
. /opt/tomcat/bin/setenv.sh
PGPASSWORD="$DB_PASSWORD" psql -h 192.168.56.10 -U "$DB_USERNAME" -d sisco_db -f /tmp/datos-demo.sql

curl -i -s http://192.168.56.20:8080/sisco/api/auth/me | head -1
echo ">> VM-Backend lista"
