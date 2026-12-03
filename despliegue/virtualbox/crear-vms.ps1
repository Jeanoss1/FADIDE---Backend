<#
  SISCO / FADIDE · Escenario 2: crea las 3 máquinas virtuales en VirtualBox desde la terminal
  (VBoxManage) y lanza la instalación DESATENDIDA de cada sistema operativo, sin interfaz gráfica.

    VM-BD        Rocky Linux 9 (familia Red Hat)   192.168.56.10   PostgreSQL 18
    VM-Backend   Ubuntu Server 24.04 LTS           192.168.56.20   OpenJDK 17 + Tomcat 11 (WAR)
    VM-Frontend  AlmaLinux 9                       192.168.56.30   Apache HTTP Server

  Red: adaptador 1 NAT (Internet para instalar paquetes) + adaptador 2 host-only 192.168.56.0/24
  (las VM se ven entre sí y el anfitrión las alcanza por IP fija). Durante el aprovisionamiento,
  el SSH de cada VM también se reenvía al anfitrión: 127.0.0.1:2210 / 2220 / 2230.

  Uso (PowerShell):
    .\crear-vms.ps1 -Iso C:\Users\LENOVO\VMs-SISCO\iso -Clave '<contraseña del usuario fadide>'
    .\crear-vms.ps1 ... -Solo VM-BD        # crear/instalar solo una VM

  Las instalaciones se hacen de una en una (cada instalador necesita ~1.5 GB de RAM). Al terminar,
  ajuste-memoria reduce la RAM a su valor final (BD 1 GB, Backend 1.5 GB, Frontend 512 MB).
#>
param(
    [Parameter(Mandatory)] [string]$Iso,
    [Parameter(Mandatory)] [string]$Clave,
    [string]$Carpeta = (Join-Path $HOME 'VirtualBox VMs'),
    [string]$Solo
)
$ErrorActionPreference = 'Continue'
$vbox = Join-Path $env:ProgramFiles 'Oracle\VirtualBox\VBoxManage.exe'
if (-not (Test-Path $vbox)) { throw 'VirtualBox no está instalado (no se encontró VBoxManage.exe).' }

$VMS = @(
    @{ Nombre = 'VM-BD';       Os = 'RedHat9_64'; Iso = 'Rocky-9-latest-x86_64-minimal.iso';       Host = 'vm-bd.sisco.local';       Ssh = 2210; DiscoMB = 12288 },
    @{ Nombre = 'VM-Backend';  Os = 'Ubuntu24_LTS_64'; Iso = 'ubuntu-24.04.5-live-server-amd64.iso';    Host = 'vm-backend.sisco.local';  Ssh = 2220; DiscoMB = 12288 },
    @{ Nombre = 'VM-Frontend'; Os = 'RedHat9_64'; Iso = 'AlmaLinux-9-latest-x86_64-minimal.iso';  Host = 'vm-frontend.sisco.local'; Ssh = 2230; DiscoMB = 10240 }
)

# ---------- Red host-only 192.168.56.1/24 ----------
$hostonly = (& $vbox list hostonlyifs | Select-String '^Name:\s+(.+)$' | Select-Object -First 1)
if (-not $hostonly) {
    & $vbox hostonlyif create | Out-Null
    $hostonly = (& $vbox list hostonlyifs | Select-String '^Name:\s+(.+)$' | Select-Object -First 1)
}
$adaptador = $hostonly.Matches[0].Groups[1].Value.Trim()
& $vbox hostonlyif ipconfig "$adaptador" --ip 192.168.56.1 --netmask 255.255.255.0
Write-Host "Red host-only: $adaptador (192.168.56.1/24)"

foreach ($vm in $VMS) {
    if ($Solo -and $vm.Nombre -ne $Solo) { continue }
    $n = $vm.Nombre
    if (& $vbox list vms | Select-String "`"$n`"") { Write-Host "$n ya existe; se omite."; continue }
    Write-Host "`n==> Creando $n" -ForegroundColor DarkYellow

    & $vbox createvm --name $n --ostype $vm.Os --basefolder $Carpeta --register
    & $vbox modifyvm $n --memory 1536 --cpus 1 --vram 16 --graphicscontroller vmsvga --audio-driver none `
        --nic1 nat --natpf1 "ssh,tcp,127.0.0.1,$($vm.Ssh),,22" `
        --nic2 hostonly --hostonlyadapter2 "$adaptador" --boot1 dvd --boot2 disk

    $disco = Join-Path $Carpeta "$n\$n.vdi"
    & $vbox createmedium disk --filename $disco --size $vm.DiscoMB --format VDI
    & $vbox storagectl $n --name SATA --add sata --controller IntelAhci --portcount 2
    & $vbox storageattach $n --storagectl SATA --port 0 --device 0 --type hdd --medium $disco

    # Instalación desatendida: VirtualBox genera el kickstart (Rocky/Alma) o el autoinstall (Ubuntu)
    & $vbox unattended install $n --iso (Join-Path $Iso $vm.Iso) `
        --user fadide --password $Clave --full-user-name 'Administrador FADIDE' `
        --hostname $vm.Host --locale es_ES --country PE --time-zone America/Lima `
        --start-vm headless
    Write-Host "$n instalándose en segundo plano (sin ventana). SSH: ssh -p $($vm.Ssh) fadide@127.0.0.1"
}
