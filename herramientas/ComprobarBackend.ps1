$ErrorActionPreference = 'Stop'
$servicios = @(
    [pscustomobject]@{Nombre='Usuarios';Puerto=8081},
    [pscustomobject]@{Nombre='Reservas';Puerto=8080},
    [pscustomobject]@{Nombre='Finanzas';Puerto=8082}
)
$fallos = 0
foreach($servicio in $servicios) {
    try {
        $salud = Invoke-RestMethod -Uri "http://127.0.0.1:$($servicio.Puerto)/actuator/health" -TimeoutSec 10
        if($salud.status -ne 'UP') { throw 'El servicio no está disponible.' }
        Write-Output "$($servicio.Nombre): disponible en $($servicio.Puerto)."
    } catch {
        $fallos++
        Write-Output "$($servicio.Nombre): no disponible. Inícialo y revisa su configuración local."
    }
}
if($fallos -gt 0) { throw 'Los tres servicios deben estar disponibles para la demostración desde el teléfono.' }
