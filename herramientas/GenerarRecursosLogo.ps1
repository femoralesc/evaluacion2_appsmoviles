param([string]$RutaLogo)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$raizProyecto = Split-Path -Parent $PSScriptRoot
if(-not $RutaLogo) { $RutaLogo = Join-Path $raizProyecto 'entregables/identidad/logo-junta-vecinal-v1.png' }
$carpetaRecursos = Join-Path $raizProyecto 'frontend/app/src/main/res'
$logo = [System.Drawing.Bitmap]::FromFile((Resolve-Path -LiteralPath $RutaLogo).Path)

function GuardarRecursoLogo {
    param([string]$Ruta,[int]$Lado,[double]$Proporcion,[bool]$ConFondo = $false,[bool]$Redondo = $false)
    $imagen = [System.Drawing.Bitmap]::new($Lado, $Lado, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $dibujo = [System.Drawing.Graphics]::FromImage($imagen)
    $brocha = $null
    try {
        $dibujo.Clear([System.Drawing.Color]::Transparent)
        $dibujo.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
        $dibujo.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
        $dibujo.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
        $dibujo.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
        if($ConFondo) {
            $brocha = [System.Drawing.SolidBrush]::new([System.Drawing.ColorTranslator]::FromHtml('#F8F9FA'))
            if($Redondo) { $dibujo.FillEllipse($brocha, 0, 0, $Lado, $Lado) }
            else {
                $contorno = [System.Drawing.Drawing2D.GraphicsPath]::new()
                try {
                    $diametro = [int][Math]::Round($Lado * 0.36)
                    $contorno.AddArc(0, 0, $diametro, $diametro, 180, 90)
                    $contorno.AddArc($Lado-$diametro, 0, $diametro, $diametro, 270, 90)
                    $contorno.AddArc($Lado-$diametro, $Lado-$diametro, $diametro, $diametro, 0, 90)
                    $contorno.AddArc(0, $Lado-$diametro, $diametro, $diametro, 90, 90)
                    $contorno.CloseFigure()
                    $dibujo.FillPath($brocha, $contorno)
                } finally { $contorno.Dispose() }
            }
        }
        $escala = $Lado * $Proporcion / [Math]::Max($logo.Width, $logo.Height)
        $ancho = [int][Math]::Round($logo.Width * $escala)
        $alto = [int][Math]::Round($logo.Height * $escala)
        $destino = [System.Drawing.Rectangle]::new([int](($Lado-$ancho)/2), [int](($Lado-$alto)/2), $ancho, $alto)
        $dibujo.DrawImage($logo, $destino)
        $carpeta = Split-Path -Parent $Ruta
        New-Item -ItemType Directory -Path $carpeta -Force | Out-Null
        $imagen.Save($Ruta, [System.Drawing.Imaging.ImageFormat]::Png)
    } finally {
        if($brocha) { $brocha.Dispose() }
        $dibujo.Dispose()
        $imagen.Dispose()
    }
}

try {
    # Solo se cambia el tamaño y se añade el margen requerido; el diseño original se conserva.
    GuardarRecursoLogo -Ruta (Join-Path $carpetaRecursos 'drawable-nodpi/logo_junta_vecinal.png') -Lado 512 -Proporcion 0.94
    # 432 px representan 108 dp a xxxhdpi; el logo ocupa 60 dp dentro de la zona segura de 66 dp.
    GuardarRecursoLogo -Ruta (Join-Path $carpetaRecursos 'drawable-nodpi/capa_icono_aplicacion.png') -Lado 432 -Proporcion (60.0/108.0)
    $densidades = [ordered]@{mdpi=48;hdpi=72;xhdpi=96;xxhdpi=144;xxxhdpi=192}
    foreach($densidad in $densidades.Keys) {
        $carpeta = Join-Path $carpetaRecursos "mipmap-$densidad"
        GuardarRecursoLogo -Ruta (Join-Path $carpeta 'icono_aplicacion.png') -Lado $densidades[$densidad] -Proporcion 0.78 -ConFondo $true
        GuardarRecursoLogo -Ruta (Join-Path $carpeta 'icono_aplicacion_redondo.png') -Lado $densidades[$densidad] -Proporcion 0.72 -ConFondo $true -Redondo $true
    }
    Write-Output 'Logo e iconos Android generados en frontend/app/src/main/res.'
} finally { $logo.Dispose() }
