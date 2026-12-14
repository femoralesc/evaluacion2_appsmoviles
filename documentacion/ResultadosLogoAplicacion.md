# Integración del logo en Android

Comprobación del 14 de diciembre de 2026. Versión **1.2-evaluacion**, código **3**.

## Cambios

- Logo en la pantalla de acceso y junto al saludo de la pantalla principal.
- Componente `ui/componentes/LogoAplicacion.kt`, con descripción accesible y fondo claro para conservar contraste en ambos temas.
- Iconos normal y redondo en las cinco densidades de Android; capas adaptables y máscara para iconos temáticos.
- Sustitución de los recursos del icono de plantilla por `icono_aplicacion` e `icono_aplicacion_redondo`.
- Recursos derivados del PNG original mediante `herramientas/GenerarRecursosLogo.ps1`; se conserva el diseño y su transparencia.
- Opción `-NombreArchivoEntrega` en `GenerarApkFirmado.ps1` para actualizar el APK vigente y sus metadatos con el mismo comando.

## Verificación real

| Comprobación | Resultado |
| --- | --- |
| Pruebas unitarias Android | 78 casos: 76 correctos, 2 optativos omitidos, 0 fallos y 0 errores |
| Android Lint | 0 errores y 42 advertencias, sin nuevas advertencias de los iconos |
| Compilación firmada | Correcta; optimización selectiva de evaluación desactivada |
| Instalación mediante `adb install -r` | Correcta, como actualización de la instalación existente |
| Acceso en modo claro y oscuro | Logo visible, completo y con contraste en Android 17 del emulador |
| Icono instalado | Logo visible en la información de la aplicación de Android |
| Firma | Certificado original verificado, identificador conservado |
| Revisión de secretos conocidos | Cero coincidencias en los archivos publicables y en el contenido del APK |

Las capturas no contienen contraseñas ni datos de cuentas:

- [Acceso claro](../entregables/identidad/capturas/acceso-claro.png).
- [Acceso oscuro](../entregables/identidad/capturas/acceso-oscuro.png).
- [Icono instalado](../entregables/identidad/capturas/icono-instalado.png).

## Entregable

Archivo: `entregables/apk/junta-vecinal-registro-vecinos.apk`.

- Identificador: `com.example.juntavecinal_grupox.evaluacion`.
- Versión: `1.2-evaluacion`, código 3, no depurable, Android mínimo API 24.
- SHA-256: `380a2d4a4cec4cf6d514409d492be569c08bb09269fb7e2cd0fb6d600a141419`.
- Certificado SHA-256: `aeb89896245407743d81b02f28c533acb38aeded5f4548770e06db99def23ceb`.

Conserva la conexión USB de evaluación mediante los puertos 8081, 8080 y 8082. El APK original `junta-vecinal-telefono.apk` conserva su huella anterior. Las comprobaciones visuales se realizaron en emulador; no se registran como prueba en teléfono físico.

Para instalar:

```powershell
adb install -r entregables/apk/junta-vecinal-registro-vecinos.apk
```
