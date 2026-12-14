# Logo de Junta Vecinal

Archivo: `logo-junta-vecinal-v1.png`, con fondo transparente.

El símbolo reúne una sede vecinal, tres personas y una curva de unión. Está basado en el azul marino `#1D3557` y el verde agua `#2A9D8F` de `Colores.kt`. No incluye texto para conservar legibilidad en tamaños pequeños.

Se generó con la herramienta integrada de generación de imágenes. Las instrucciones completas están en `IndicacionesGeneracionLogo.txt`. Es una imagen PNG; su aspecto gráfico no implica que sea un archivo vectorial.

El logo está integrado en el acceso y en la cabecera de la pantalla principal. `LogoAplicacion.kt` lo presenta sobre una superficie clara para que mantenga contraste en ambos temas.

El manifiesto utiliza `icono_aplicacion` e `icono_aplicacion_redondo`. Se incluyen PNG para las cinco densidades de Android 7 y capas adaptables para Android 8 o posterior. La capa transparente también sirve como máscara de los iconos temáticos. El diseño original se conserva; solo se cambia su tamaño y se añade margen.

Para regenerar los recursos desde la raíz del proyecto, en Windows:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File herramientas/GenerarRecursosLogo.ps1
```

La capa adaptable mide 108 dp y el logo ocupa 60 dp dentro de la zona segura de 66 dp. [Especificaciones oficiales de iconos adaptables](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive).

La versión Android **1.2-evaluacion**, código 3, incluye el logo. El APK actualizado se entrega en `entregables/apk/junta-vecinal-registro-vecinos.apk` y conserva el identificador y la firma anteriores. Para regenerarlo con la firma privada original ya configurada:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File herramientas/GenerarApkFirmado.ps1 -Destino TelefonoUsb -RutaJava "D:/Android Studio/jbr" -NombreArchivoEntrega junta-vecinal-registro-vecinos.apk
```

La comprobación del acceso en ambos temas y del icono instalado está documentada en [Resultados del logo](../../documentacion/ResultadosLogoAplicacion.md), con capturas del emulador.
