param([string]$RutaJava = $env:JAVA_HOME)

$ErrorActionPreference = 'Stop'
$raiz = Split-Path -Parent $PSScriptRoot

if (-not $RutaJava) {
    $rutaPredeterminada = Join-Path $env:USERPROFILE '.jdks/ms-17.0.15'
    if (Test-Path -LiteralPath (Join-Path $rutaPredeterminada 'bin/java.exe')) {
        $RutaJava = $rutaPredeterminada
    } else {
        $comandoJava = Get-Command java.exe -ErrorAction SilentlyContinue
        if ($comandoJava) { $RutaJava = Split-Path -Parent (Split-Path -Parent $comandoJava.Source) }
    }
}
if (-not $RutaJava) { throw 'Indica la carpeta de Java 17 con -RutaJava o configura JAVA_HOME.' }
$java = Join-Path $RutaJava 'bin/java.exe'
if (-not (Test-Path -LiteralPath $java)) { throw 'La carpeta indicada no contiene bin/java.exe.' }
$versionJava = & $java --version
if ($LASTEXITCODE -ne 0 -or ($versionJava -join ' ') -notmatch '(?:openjdk|java) 17\.') {
    throw 'Los servicios requieren Java 17. Indica su carpeta con -RutaJava.'
}

$servicios = @(
    [pscustomobject]@{ Nombre = 'usuarios'; Puerto = 8081 },
    [pscustomobject]@{ Nombre = 'reservas'; Puerto = 8080 },
    [pscustomobject]@{ Nombre = 'finanzas'; Puerto = 8082 }
)
$carpetaRegistros = Join-Path $raiz '.ejecucion-local'
New-Item -ItemType Directory -Path $carpetaRegistros -Force | Out-Null

# Comprueba todos los archivos antes de iniciar el primer servicio.
foreach ($servicio in $servicios) {
    $carpeta = Join-Path $raiz "backend/servicio-$($servicio.Nombre)"
    if (-not (Test-Path -LiteralPath (Join-Path $carpeta 'configuracion-local.properties'))) {
        throw "Falta el archivo privado del servicio $($servicio.Nombre). Recupéralo por un medio privado."
    }
    $jar = Join-Path $carpeta "target/servicio-$($servicio.Nombre)-0.0.1-SNAPSHOT.jar"
    if (-not (Test-Path -LiteralPath $jar)) {
        throw "Falta el JAR de $($servicio.Nombre). Compila ese servicio con Java 17 y .\mvnw.cmd -B -ntp package antes de continuar."
    }
}

foreach ($servicio in $servicios) {
    $ocupado = @(Get-NetTCPConnection -State Listen -LocalPort $servicio.Puerto -ErrorAction SilentlyContinue)
    if ($ocupado.Count -gt 0) {
        Write-Output "El puerto $($servicio.Puerto) ya está ocupado; no se inicia otro proceso. Comprueba la salud y el proceso existente."
        continue
    }
    $carpeta = Join-Path $raiz "backend/servicio-$($servicio.Nombre)"
    $archivoRegistro = "$($servicio.Nombre)-$(Get-Date -Format 'yyyyMMdd-HHmmss-fff')"
    $proceso = Start-Process -FilePath $java -WorkingDirectory $carpeta -WindowStyle Hidden -PassThru `
        -ArgumentList @('-jar', "target/servicio-$($servicio.Nombre)-0.0.1-SNAPSHOT.jar", '--server.address=127.0.0.1', "--server.port=$($servicio.Puerto)") `
        -RedirectStandardOutput (Join-Path $carpetaRegistros "$archivoRegistro.salida.log") `
        -RedirectStandardError (Join-Path $carpetaRegistros "$archivoRegistro.errores.log")
    Write-Output "Iniciando $($servicio.Nombre) en $($servicio.Puerto), proceso $($proceso.Id)."
}

Write-Output 'Espera aproximadamente 30 segundos y ejecuta .\herramientas\ComprobarBackend.ps1.'
Write-Output 'Los registros quedan en .ejecucion-local/, excluida de Git. Los servicios siguen activos al cerrar esta terminal.'
