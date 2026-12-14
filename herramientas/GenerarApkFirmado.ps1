param(
    [ValidateSet('TelefonoUsb','TelefonoWifi','Emulador','ServidorHttps')][string]$Destino = 'TelefonoUsb',
    [string]$DireccionBackend,
    [string]$UrlUsuarios,
    [string]$UrlReservas,
    [string]$UrlFinanzas,
    [string]$RutaJava = $env:JAVA_HOME,
    [string]$RutaSdk = $env:ANDROID_HOME,
    [ValidatePattern('^[a-z0-9][a-z0-9-]*\.apk$')][string]$NombreArchivoEntrega,
    [switch]$SoloVerificar
)
$ErrorActionPreference = 'Stop'
function EjecutarHerramientaSdk {
    param([string]$Ruta,[string[]]$Argumentos,[string]$MensajeError)
    if(-not (Test-Path -LiteralPath $Ruta)) { throw 'No se encontró una herramienta del SDK requerida para verificar el APK.' }
    # Windows PowerShell convierte los avisos de stderr de Java en errores nativos.
    # La salida se conserva y el éxito se decide por el código real del proceso.
    $ErrorActionPreference = 'Continue'
    $salida = @(& $Ruta @Argumentos 2>&1)
    if($LASTEXITCODE -ne 0) { throw $MensajeError }
    return $salida
}
$raizProyecto = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$carpetaFrontend = Join-Path $raizProyecto 'frontend'
if(-not (Test-Path -LiteralPath (Join-Path $carpetaFrontend 'gradlew.bat'))) { throw 'No se encontró el proyecto Android en frontend/.' }
if(-not $RutaJava) { $RutaJava = Join-Path $env:ProgramFiles 'Android/Android Studio/jbr' }
if(-not $RutaSdk) { $RutaSdk = Join-Path $env:LOCALAPPDATA 'Android/Sdk' }
if(-not (Test-Path -LiteralPath (Join-Path $RutaJava 'bin/java.exe'))) { throw 'Indica -RutaJava o configura JAVA_HOME con el JBR de Android Studio.' }
$herramientasSdk = Get-ChildItem -LiteralPath (Join-Path $RutaSdk 'build-tools') -Directory |
    Where-Object { Test-Path -LiteralPath (Join-Path $_.FullName 'apksigner.bat') } |
    Sort-Object { [version]$_.Name } -Descending | Select-Object -First 1
if(-not $herramientasSdk) { throw 'Instala Android SDK Build Tools o indica -RutaSdk.' }
if(-not (Test-Path -LiteralPath (Join-Path $raizProyecto 'configuracion-firma.properties'))) {
    throw 'Recupera la firma privada original y configuracion-firma.properties desde tu respaldo.'
}
$argumentosGradle = @(':app:assembleEvaluacion','--no-configuration-cache')
if($Destino -eq 'ServidorHttps') {
    foreach($direccionServicio in @($UrlUsuarios,$UrlReservas,$UrlFinanzas)) {
        $uriServicio = $null
        if(-not [Uri]::TryCreate($direccionServicio,[UriKind]::Absolute,[ref]$uriServicio) -or
            $uriServicio.Scheme -ne 'https' -or $uriServicio.UserInfo -or $uriServicio.Query -or $uriServicio.Fragment -or $uriServicio.AbsolutePath -ne '/') {
            throw 'Indica las tres URL HTTPS raíz, sin credenciales, parámetros ni rutas adicionales.'
        }
    }
    $argumentosGradle += @("-PURL_USUARIOS=$UrlUsuarios","-PURL_RESERVAS=$UrlReservas","-PURL_FINANZAS=$UrlFinanzas")
} else {
    if($Destino -eq 'TelefonoUsb') { $DireccionBackend = '127.0.0.1' }
    if($Destino -eq 'Emulador') { $DireccionBackend = '10.0.2.2' }
    if($Destino -eq 'TelefonoWifi') {
        $octetos = @($DireccionBackend -split '\.')
        if($octetos.Count -ne 4 -or @($octetos | Where-Object { $_ -notmatch '^\d{1,3}$' -or [int]$_ -gt 255 }).Count -gt 0) {
            throw 'Para Wi-Fi, indica -DireccionBackend con la IPv4 privada del computador que ejecutará Spring Boot.'
        }
        $privada = [int]$octetos[0] -eq 10 -or ([int]$octetos[0] -eq 192 -and [int]$octetos[1] -eq 168) -or
            ([int]$octetos[0] -eq 172 -and [int]$octetos[1] -ge 16 -and [int]$octetos[1] -le 31)
        if(-not $privada) { throw 'El APK local admite HTTP únicamente hacia una IPv4 privada.' }
    }
    $UrlUsuarios = "http://${DireccionBackend}:8081"
    $UrlReservas = "http://${DireccionBackend}:8080"
    $UrlFinanzas = "http://${DireccionBackend}:8082"
    $argumentosGradle += "-PDIRECCION_BACKEND=$DireccionBackend"
}
$javaAnterior = $env:JAVA_HOME
Push-Location $carpetaFrontend
try {
    $env:JAVA_HOME = $RutaJava
    & .\gradlew.bat @argumentosGradle
    if($LASTEXITCODE -ne 0) { throw 'Falló la compilación del APK firmado.' }
    $origenApk = Join-Path $carpetaFrontend 'app/build/outputs/apk/evaluacion/app-evaluacion.apk'
    $verificacion = EjecutarHerramientaSdk -Ruta (Join-Path $herramientasSdk.FullName 'apksigner.bat') `
        -Argumentos @('verify','--verbose','--print-certs',$origenApk) -MensajeError 'La firma del APK no es válida.'
    if(($verificacion -join "`n") -match 'CN=Android Debug') { throw 'El APK utiliza una firma de desarrollo.' }
    $datosApk = EjecutarHerramientaSdk -Ruta (Join-Path $herramientasSdk.FullName 'aapt.exe') `
        -Argumentos @('dump','badging',$origenApk) -MensajeError 'No se pudo verificar el APK.'
    if(($datosApk -join "`n") -match 'application-debuggable') { throw 'La aplicación es depurable.' }
    $metadatos = Get-Content -LiteralPath (Join-Path $carpetaFrontend 'app/build/outputs/apk/evaluacion/output-metadata.json') -Raw | ConvertFrom-Json
    if($SoloVerificar) {
        Write-Output "APK compilado y firma verificada: $origenApk"
        return
    }
    $nombreApk = if($Destino -eq 'Emulador') { 'junta-vecinal-emulador.apk' } else { 'junta-vecinal-telefono.apk' }
    if($NombreArchivoEntrega) { $nombreApk = $NombreArchivoEntrega }
    $carpetaEntrega = Join-Path $raizProyecto 'entregables/apk'
    New-Item -ItemType Directory -Path $carpetaEntrega -Force | Out-Null
    $archivoEntrega = Join-Path $carpetaEntrega $nombreApk
    Copy-Item -LiteralPath $origenApk -Destination $archivoEntrega -Force
    $huella = (Get-FileHash -LiteralPath $archivoEntrega -Algorithm SHA256).Hash.ToLowerInvariant()
    [IO.File]::WriteAllText("$archivoEntrega.sha256","$huella  $nombreApk`n",[Text.UTF8Encoding]::new($false))
    $certificado = @($verificacion | Where-Object { "$_" -match '^Signer #1 certificate SHA-256 digest:' }) -join ''
    $informacionEntrega = [ordered]@{
        archivo = $nombreApk
        variante = 'evaluacion'
        destino = $Destino
        identificadorAplicacion = $metadatos.applicationId
        version = $metadatos.elements[0].versionName
        codigoVersion = $metadatos.elements[0].versionCode
        androidMinimo = 24
        depurable = $false
        sha256 = $huella
        certificadoSha256 = ($certificado -replace '^Signer #1 certificate SHA-256 digest:\s*','').Trim()
        usuarios = $UrlUsuarios
        reservas = $UrlReservas
        finanzas = $UrlFinanzas
    }
    $informacionEntrega | ConvertTo-Json | Set-Content -LiteralPath "$archivoEntrega.json" -Encoding utf8
    Write-Output "APK firmado y verificado: $archivoEntrega"
    Write-Output 'Sube entregables/apk/ junto con el código y la documentación. La firma privada permanece excluida de Git.'
} finally {
    $env:JAVA_HOME = $javaAnterior
    Pop-Location
}
