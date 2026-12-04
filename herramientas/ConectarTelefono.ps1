param([string]$Dispositivo,[string]$RutaSdk = $env:ANDROID_HOME)
$ErrorActionPreference = 'Stop'
if(-not $RutaSdk) { $RutaSdk = Join-Path $env:LOCALAPPDATA 'Android/Sdk' }
$adb = Join-Path $RutaSdk 'platform-tools/adb.exe'
if(-not (Test-Path -LiteralPath $adb)) { throw 'Instala Android SDK Platform Tools o indica -RutaSdk.' }
$listaDispositivos = & $adb devices
if($LASTEXITCODE -ne 0) { throw 'No se pudo consultar los dispositivos Android.' }
$dispositivos = @($listaDispositivos | Where-Object { $_ -match '^\S+\s+device$' } | ForEach-Object { ($_ -split '\s+')[0] })
if(-not $Dispositivo) {
    $telefonos = @($dispositivos | Where-Object { $_ -notmatch '^emulator-' })
    if($telefonos.Count -ne 1) { throw 'Conecta un teléfono, autoriza la depuración USB o indica -Dispositivo con el identificador mostrado por adb devices.' }
    $Dispositivo = $telefonos[0]
}
if($Dispositivo -notin $dispositivos) { throw 'El dispositivo no está conectado y autorizado para depuración USB.' }
foreach($puerto in @(8081,8080,8082)) {
    & $adb -s $Dispositivo reverse "tcp:$puerto" "tcp:$puerto"
    if($LASTEXITCODE -ne 0) { throw "No se pudo conectar el puerto $puerto por USB." }
}
Write-Output 'Teléfono conectado a Usuarios (8081), Reservas (8080) y Finanzas (8082). Mantén conectado el cable USB.'
