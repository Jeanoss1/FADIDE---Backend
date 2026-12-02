#!/bin/bash
# SISCO / FADIDE · Escenario 2: aprovisiona las 3 VM ya instaladas, desde el anfitrión (Git Bash).
# Copia los artefactos por SSH (scp) y ejecuta los scripts provisionar-*.sh con sudo en cada VM.
#
# Uso:
#   export VM_CLAVE='<contraseña del usuario fadide>'  DB_PASSWORD='...'  JWT_SECRET='...'  ADMIN_PASSWORD='Admin123.'
#   bash despliegue/virtualbox/desplegar-vms.sh [bd|backend|frontend|todo]  /ruta/al/FADIDE---Frontend
#
# Requisitos previos en el anfitrión: target/sisco.war compilado y el frontend con "ng build" (producción).
set -euo pipefail
: "${VM_CLAVE:?Defina VM_CLAVE}" "${DB_PASSWORD:?Defina DB_PASSWORD}" "${JWT_SECRET:?Defina JWT_SECRET}"
ADMIN_PASSWORD="${ADMIN_PASSWORD:-Admin123.}"
QUE="${1:-todo}"
FRONT="${2:-$HOME/Documents/8vo Ciclo/Soluciones Web y Aplicaciones Distribuidas/FADIDE---Frontend}"
AQUI="$(cd "$(dirname "$0")" && pwd)"
BACK="$(cd "$AQUI/../.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

# SSH con contraseña sin interacción (SSH_ASKPASS) a través de los puertos reenviados por NAT
printf '#!/bin/sh\necho "%s"\n' "$VM_CLAVE" > "$TMP/askpass.sh"; chmod +x "$TMP/askpass.sh"
export SSH_ASKPASS="$TMP/askpass.sh" SSH_ASKPASS_REQUIRE=force DISPLAY=:0
OPC=(-o StrictHostKeyChecking=no -o UserKnownHostsFile="$TMP/known_hosts" -o LogLevel=ERROR)
vm_ssh() { ssh "${OPC[@]}" -p "$1" fadide@127.0.0.1 "${@:2}"; }
vm_scp() { scp "${OPC[@]}" -P "$1" -r "${@:2}"; }
vm_root() { local p=$1 script=$2; shift 2
  vm_scp "$p" "$script" fadide@127.0.0.1:/tmp/provisionar.sh
  vm_ssh "$p" "echo '$VM_CLAVE' | sudo -S -p '' env $* bash /tmp/provisionar.sh"; }

if [[ $QUE == bd || $QUE == todo ]]; then
  echo "==================== VM-BD (Rocky Linux 9) ===================="
  vm_root 2210 "$AQUI/provisionar-bd.sh" "DB_PASSWORD='$DB_PASSWORD'"
fi

if [[ $QUE == backend || $QUE == todo ]]; then
  echo "==================== VM-Backend (Ubuntu 24.04) ===================="
  sed -e "s|CAMBIAR_password_de_la_bd|$DB_PASSWORD|" -e "s|CAMBIAR_clave_secreta_de_32_o_mas_caracteres|$JWT_SECRET|" \
      -e "s|CAMBIAR_password_del_admin|$ADMIN_PASSWORD|" "$BACK/despliegue/tomcat/setenv.sh.example" > "$TMP/setenv.sh"
  vm_scp 2220 "$BACK/target/sisco.war" "$TMP/setenv.sh" "$BACK/despliegue/postgresql/datos-demo.sql" fadide@127.0.0.1:/tmp/
  vm_root 2220 "$AQUI/provisionar-backend.sh"
fi

if [[ $QUE == frontend || $QUE == todo ]]; then
  echo "==================== VM-Frontend (AlmaLinux 9) ===================="
  vm_ssh 2230 "rm -rf /tmp/sisco"
  vm_scp 2230 "$FRONT/dist/sisco-frontend/browser" fadide@127.0.0.1:/tmp/sisco
  vm_scp 2230 "$BACK/despliegue/apache/sisco.conf" fadide@127.0.0.1:/tmp/sisco.conf
  vm_root 2230 "$AQUI/provisionar-frontend.sh"
fi

echo
echo "Sistema:  http://192.168.56.30      API: http://192.168.56.20:8080/sisco/swagger-ui/index.html"
