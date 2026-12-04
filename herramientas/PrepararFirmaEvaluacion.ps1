param([string]$RutaJava = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
$raizProyecto = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
if(-not $RutaJava) { $RutaJava = Join-Path $env:ProgramFiles 'Android/Android Studio/jbr' }
$herramientaClaves = Join-Path $RutaJava 'bin/keytool.exe'
if(-not (Test-Path -LiteralPath $herramientaClaves)) { throw 'Configura JAVA_HOME o indica -RutaJava con el JBR de Android Studio.' }
$archivoConfiguracion = Join-Path $raizProyecto 'configuracion-firma.properties'
$carpetaFirma = Join-Path $raizProyecto 'firma'
$archivoAlmacen = Join-Path $carpetaFirma 'junta-vecinal-evaluacion.p12'
if((Test-Path -LiteralPath $archivoConfiguracion) -or (Test-Path -LiteralPath $archivoAlmacen)) {
    if((Test-Path -LiteralPath $archivoConfiguracion) -and (Test-Path -LiteralPath $archivoAlmacen)) {
        Write-Output 'La firma de evaluación ya está preparada.'
        return
    }
    throw 'La firma está incompleta. Recupera juntos el almacén y configuracion-firma.properties desde tu respaldo privado.'
}
if(Test-Path Env:JUNTA_FIRMA_TEMPORAL) { throw 'La variable temporal de firma ya está en uso.' }
$aleatorio = [Security.Cryptography.RandomNumberGenerator]::Create()
$bytesFirma = New-Object byte[] 32
try { $aleatorio.GetBytes($bytesFirma) } finally { $aleatorio.Dispose() }
$contrasenaFirma = [Convert]::ToBase64String($bytesFirma)
New-Item -ItemType Directory -Path $carpetaFirma -Force | Out-Null
try {
    $env:JUNTA_FIRMA_TEMPORAL = $contrasenaFirma
    & $herramientaClaves -genkeypair -noprompt -storetype PKCS12 -keystore $archivoAlmacen `
        -alias junta_vecinal_evaluacion -keyalg RSA -keysize 3072 -sigalg SHA256withRSA -validity 10000 `
        -dname 'CN=Junta Vecinal, OU=Evaluacion Academica, O=Proyecto Junta Vecinal, C=CL' `
        -storepass:env JUNTA_FIRMA_TEMPORAL -keypass:env JUNTA_FIRMA_TEMPORAL
    if($LASTEXITCODE -ne 0) { throw 'No se pudo crear el almacén privado de firma.' }
    $contenidoFirma = @(
        'FIRMA_ALMACEN=firma/junta-vecinal-evaluacion.p12',
        'FIRMA_ALIAS=junta_vecinal_evaluacion',
        "FIRMA_CONTRASENA_ALMACEN=$contrasenaFirma",
        "FIRMA_CONTRASENA_CLAVE=$contrasenaFirma"
    ) -join "`n"
    [IO.File]::WriteAllText($archivoConfiguracion,$contenidoFirma+"`n",[Text.UTF8Encoding]::new($false))
    Write-Output 'Firma creada. Respalda de forma privada firma/ y configuracion-firma.properties; ambos están excluidos de Git.'
} finally {
    Remove-Item Env:JUNTA_FIRMA_TEMPORAL -ErrorAction SilentlyContinue
    $contrasenaFirma = $null
}
