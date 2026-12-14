# Resultados de la preparación del notebook

Comprobaciones realizadas el **4 de diciembre de 2026** en `C:\Users\marti\StudioProjects\evaluacion2_appsmoviles`. Los servicios reales y Supabase están accesibles desde el notebook. Las pruebas con un teléfono físico siguen pendientes porque no estaba conectado durante esta revisión.

Las secciones 1 a 8 corresponden a la preparación inicial. La sección 9 registra la prueba posterior desde Android, la corrección de red y el APK actualizado.

## 1 Instrucciones y guía de instalación

Se leyeron `AGENTS.md`, `documentacion/InstalarApk.md`, los scripts de comprobación y conexión y la configuración pública de los tres servicios. Se conservaron las convenciones del proyecto. Durante esa comprobación Android estaba en la raíz; su reorganización posterior está descrita en [Frontend Android](../frontend/LEEME.md).

La [guía para la presentación](PresentacionTelefono.md) contiene los pasos de arranque, autorización USB, instalación, prueba por roles, comprobación SQL y recuperación de la conexión.

## 2 Git y entrega

| Comprobación | Resultado observado |
| --- | --- |
| Rama local | `master` |
| Commit local y rama `master` de GitHub | Ambos en `835d02975a15f32902759bd955f5ba4cffcdbd87`; comprobado con `git ls-remote` |
| Cambios al comenzar la revisión | Solo `.gitignore`, para excluir la configuración privada en cualquier carpeta |
| APK existente | `entregables/apk/junta-vecinal-telefono.apk`, 14.740.082 bytes |
| SHA-256 del APK | `372f0f3275e4cd76473cdc3f579c5274635327368d9a3324a08cb6b1460c2c78`; coincide con el JSON y el archivo `.sha256` |
| Firma | `apksigner verify --verbose --print-certs` correcto; firma v2, un firmante |
| Certificado público SHA-256 | `aeb89896245407743d81b02f28c533acb38aeded5f4548770e06db99def23ceb`; coincide con el JSON |
| Aplicación | `com.example.juntavecinal_grupox.evaluacion`, versión `1.0-evaluacion`, Android mínimo API 24 |
| Depuración | `aapt dump badging` confirma ausencia de `application-debuggable` |

El APK no se recompiló ni reemplazó. Se usaron los JAR de los servicios presentes en la copia local, sin volver a compilarlos. Los resultados siguientes corresponden a su ejecución real en este notebook. Las nuevas herramientas y la documentación de esta revisión quedan como cambios locales para revisar y versionar.

## 3 Java SDK y configuración privada

| Comprobación | Resultado observado |
| --- | --- |
| Java de los servicios | Microsoft OpenJDK **17.0.15**, en `C:\Users\marti\.jdks\ms-17.0.15` |
| Variables de entorno | `JAVA_HOME`, `ANDROID_HOME` y `ANDROID_SDK_ROOT` no estaban definidas; se usaron rutas explícitas |
| ADB | **1.0.41**, Platform Tools **37.0.1-15733141**, en `C:\Users\marti\AppData\Local\Android\Sdk\platform-tools\adb.exe` |
| Build Tools para verificar el APK | **36.0.0** |
| Archivos `configuracion-local.properties` | Los tres existen, contienen los campos requeridos y no conservan los marcadores de ejemplo |
| Git de los tres archivos | Ignorados, fuera del índice y sin apariciones en el historial local disponible |
| Cuenta PostgreSQL de cada servicio | Coincide con su identidad de conexión específica, sin usar la cuenta administrativa |
| Supabase | Los tres archivos apuntan al mismo proyecto mediante HTTPS |
| JDBC | Session pooler en 5432 con `sslmode=require` |
| Claves internas | Coinciden entre Usuarios y Reservas, Usuarios y Finanzas, y Reservas y Finanzas; tienen al menos 32 caracteres |
| Credenciales de evaluación | Archivo privado presente con los tres campos; también ignorado por Git |
| Revisión de texto versionado | No se encontraron coincidencias literales con las contraseñas ni las claves internas leídas de los archivos privados |

La revisión de coincidencias se limitó al texto de los archivos versionados, excluyendo formatos binarios; no constituye una auditoría completa de secretos. No se mostraron contraseñas ni tokens. Los registros y los auxiliares locales están en `.ejecucion-local/`, también excluida de Git.

## 4 Servicios y conexiones reales

`herramientas/IniciarBackend.ps1` inició los tres servicios con Java 17, limitados a `127.0.0.1`. `herramientas/ComprobarBackend.ps1` informó:

```text
Usuarios: disponible en 8081.
Reservas: disponible en 8080.
Finanzas: disponible en 8082.
```

| Servicio | Puerto | Identificador inicial del proceso | Consulta PostgreSQL observada |
| --- | --- | --- | --- |
| Usuarios | 8081 | 23764 | 3 filas en `usuarios.perfiles` |
| Reservas | 8080 | 24584 | 0 filas en `reservas.solicitudes` |
| Finanzas | 8082 | 14924 | 0 filas en `finanzas.movimientos` |

Los identificadores corresponden a este arranque y cambian al reiniciar. Cada consulta directa se hizo con las credenciales propias del servicio y únicamente mediante `SELECT`. Se confirmó **TLS 1.3** en el socket JDBC entre el notebook y el pooler para los tres servicios. No se modificaron esquemas, contraseñas ni migraciones.

Se volvió a ejecutar el script de inicio con Windows PowerShell 5.1: detectó los tres puertos ocupados y no duplicó procesos. La comprobación posterior de salud volvió a informar los tres servicios disponibles. Los mensajes del script USB se mostraron correctamente en español después de ajustar su codificación. La sintaxis de ambos scripts y nueve enlaces locales de la documentación se verificaron sin errores.

Una comprobación inicial con `pg_stat_ssl` no permitió confirmar el tramo notebook-pooler: esa vista corresponde al servidor detrás del pooler. Se corrigió el diagnóstico local comprobando el socket JDBC cifrado; no fue necesario cambiar la configuración del proyecto. `sslmode=require` cifra la conexión, pero no valida la identidad del servidor como lo haría `verify-full`, según la [documentación del controlador PostgreSQL](https://jdbc.postgresql.org/documentation/ssl/).

### Sesiones y consultas entre servicios

Se realizaron **33 comprobaciones HTTP correctas**, once por cada cuenta real: `vecino`, `directiva` y `tesoreria`. Cada llamada recibió el estado esperado:

| Comprobación por cuenta | Vecino | Directiva | Tesorería |
| --- | --- | --- | --- |
| Inicio de sesión real | 200 | 200 | 200 |
| Perfil actual con rol correcto | 200 | 200 | 200 |
| Listado de reservas con validación en Usuarios | 200 | 200 | 200 |
| Disponibilidad con seis bloques | 200 | 200 | 200 |
| Resumen financiero y permisos del rol | 200 | 200 | 200 |
| Detalle de movimientos | 403 | 200 | 200 |
| Bandeja de avisos | 200 | 200 | 200 |
| Consulta de pago de una reserva UUID inexistente | 404 | 404 | 404 |
| Renovación de sesión | 200 | 200 | 200 |
| Cierre de la sesión temporal | 204 | 204 | 204 |
| Renovación posterior al cierre | 401 | 401 | 401 |

El 403 confirma la restricción del detalle contable para Vecino. El 404 de la reserva inexistente comprueba la consulta interna Finanzas → Reservas. El 401 final es el rechazo esperado de la renovación de una sesión cerrada. Se cerraron las sesiones temporales y no se crearon reservas ni movimientos para estas comprobaciones. Las bandejas pudieron consultarse; la entrega de avisos generados por nuevas operaciones queda pendiente del escenario de escritura.

La API real `https://date.nager.at/api/v3/PublicHolidays/2026/CL` respondió con **18 registros**, incluido el **25 de diciembre de 2026**. Esta consulta se realizó desde el notebook; la visualización y el acceso a internet desde el teléfono están pendientes.

El número histórico de **68 pruebas unitarias Android** pertenece a la entrega anterior y no se volvió a ejecutar en esta revisión. No se presenta ese resultado como una ejecución nueva.

## 5 Conexión y autorización del teléfono

Se ejecutó `herramientas/ConectarTelefono.ps1` con la ruta real del SDK. ADB respondió y `adb devices -l` mostró la lista vacía. El script rechazó continuar porque no había un teléfono conectado y autorizado, resultado esperado en esta etapa.

La autorización RSA y las tres redirecciones USB quedan pendientes del teléfono de tu compañero. La [guía](PresentacionTelefono.md) explica cómo resolver `unauthorized`, `offline` y una lista vacía.

## 6 Instalación y pruebas desde Android

El APK está listo para instalarse con `adb install -r`. No se ejecutó la instalación porque no había un dispositivo. No se solicitó ni creó una firma privada.

| Prueba en el teléfono | Estado actual | Evidencia que debe registrarse |
| --- | --- | --- |
| Modelo y versión de Android | Pendiente | Modelo, versión y API 24 o superior |
| Autorización USB y tres puertos | Pendiente | Estado `device` y salida de `reverse --list` |
| Instalación y arranque | Pendiente | `Success` y aplicación abierta |
| Acceso con cuentas de evaluación | Pendiente | Rol correcto y datos cargados, sin credenciales en capturas |
| Solicitud como Vecino | Pendiente | Motivo único, fecha, hora e identificador |
| Aprobación como Directiva | Pendiente | Misma solicitud aprobada y actualización para Vecino |
| Registro y consulta financiera | Pendiente | Pago de evaluación, importe, vínculo con reserva y permisos |
| Entrega y lectura de avisos | Pendiente | Aviso generado por la operación y estado leído |
| Feriados | Pendiente | Aviso consultado desde el teléfono con internet |
| Caché y reconexión | Pendiente | Modo de consulta sin USB y recuperación después de reconectar |

## 7 Escritura desde el teléfono y persistencia en Supabase

Pendiente. La lectura PostgreSQL real quedó comprobada, pero todavía no existe una solicitud originada en el teléfono que se pueda relacionar con una fila remota.

Durante la demostración se debe registrar el mismo motivo en la pantalla y en el `SELECT` de `reservas.solicitudes`, conservar su UUID y verificar el cambio de estado. Si se registra un pago, el `SELECT` de `finanzas.movimientos` debe devolver el mismo `id_reserva`. Ambos comandos de solo lectura están en la [guía de la presentación](PresentacionTelefono.md).

## 8 Ajustes y resultados para la presentación

- Se conserva la exclusión global de `configuracion-local.properties` y se agrega `.ejecucion-local/` para mantener fuera de Git los registros y auxiliares.
- Se agrega `herramientas/IniciarBackend.ps1` para usar Java 17 con los JAR existentes y evitar iniciar otro proceso en un puerto ocupado.
- Se documenta la ejecución de los scripts descargados con una excepción limitada al proceso, porque Windows bloqueó inicialmente `ConectarTelefono.ps1` al no estar firmado.
- Los scripts de inicio y conexión se guardan como UTF-8 con BOM para conservar el español al ejecutarlos con Windows PowerShell 5.1.
- Se agrega la guía específica del notebook y se enlaza desde `InstalarApk.md`.

Las comprobaciones iniciales no exigieron cambios en Android ni en la lógica de los servicios. La optimización selectiva de `evaluacion` sigue desactivada. La ejecución en el teléfono físico debe completarse cuando esté disponible el dispositivo.

## 9 Prueba del emulador con los servicios reales

Se inició el AVD `Medium_Phone_API_37.0` de Android Studio, con Android 17, como `emulator-5554`. El primer arranque no quedó disponible en ADB. El arranque en frío con gráficos SwiftShader y Vulkan desactivado completó correctamente, conservando los datos del dispositivo virtual.

Se instalaron los APK existentes de evaluación y desarrollo para comprobar, respectivamente, localhost mediante `adb reverse` y el acceso directo del emulador mediante `10.0.2.2`. El acceso real funcionó, pero se observaron fallos de lectura después de reutilizar conexiones y la aplicación pasó a modo de consulta. La disponibilidad respondió al reintentar. Los intentos anteriores a la corrección no crearon una reserva, según el `SELECT` realizado.

### Corrección de la recuperación HTTP

`ClienteHttp` permite ahora que las consultas `GET` recuperen una conexión cerrada mediante un cliente derivado que comparte el mismo conjunto de conexiones. Las escrituras mantienen desactivado el reintento automático y siguen informando un resultado desconocido cuando se pierde su respuesta. Se añadieron dos pruebas TCP: recuperación de una lectura tras el cierre del socket reutilizado y ausencia de reenvío automático de una escritura sin respuesta. El comportamiento de recuperación de conexiones cerradas está descrito en el [código oficial de OkHttp](https://github.com/square/okhttp/blob/master/okhttp/src/commonJvmAndroid/kotlin/okhttp3/OkHttpClient.kt).

Se conservan los límites de tiempo y el rechazo de redirecciones. Los diagnósticos nuevos registran solamente método, servicio y clase de excepción, sin cabeceras, cuerpos, tokens ni contraseñas. El recorrido con la corrección terminó correctamente usando el APK firmado y los tres servicios reales.

| Verificación posterior a la corrección | Resultado observado |
| --- | --- |
| Pruebas de `PruebasClienteHttp` | 6 correctas, sin omisiones |
| Suite unitaria Android completa | 72 casos: **70 correctos y 2 remotos optativos omitidos**, sin fallos ni errores |
| Compilación y `lintVitalEvaluacion` | Correctos |
| Firma privada recuperada | Coincide con el certificado original de la entrega; no se creó ninguna clave |
| Instalación del APK corregido | `adb install -r` correcto, conservando los datos |
| Sesión | Perfil real de Vecino de evaluación; restauración después de cerrar el proceso |
| Feriado | Se mostró Navidad para el 25/12/2026 mediante la API externa |
| Disponibilidad | Se mostraron los seis bloques disponibles desde Reservas |
| Escritura desde la interfaz Android | Solicitud enviada y listada como pendiente |
| Persistencia PostgreSQL | Confirmada por un `SELECT` independiente con la identidad del servicio de Reservas |
| Aviso real | Llegó «Reserva solicitada» con el mismo motivo y se confirmó «Aviso leído» |
| Reapertura de la aplicación | La solicitud volvió a aparecer después de detener y abrir el proceso |

La solicitud creada es un dato real de evaluación:

```text
id: 779e649a-34e3-4d66-8ddb-f21ca161c77a
motivo: EVAL-EMULADOR-20261204-113958
fecha: 2026-12-25
hora: 09:00:00
estado: PENDIENTE
version: 0
```

Se conserva pendiente para continuar el ensayo. No se aprobaron reservas ni se registraron movimientos contables en esta prueba. El teléfono físico, la aprobación y el pago desde Android siguen pendientes de verificación.

### APK local actualizado y herramientas

La entrega actual de `entregables/apk/junta-vecinal-telefono.apk` tiene **14.740.082 bytes** y SHA-256 **`8f8d4b467f9a97979931dd72a64aaa53f34df728f7cd5d333dedb8873b6e9b88`**. El certificado permanece en **`aeb89896245407743d81b02f28c533acb38aeded5f4548770e06db99def23ceb`**. La huella coincide con el JSON, el archivo `.sha256` y el APK compilado que se instaló en el emulador. La variante sigue siendo `evaluacion`, no depurable, para `TelefonoUsb`, con la optimización selectiva desactivada.

La entrega anterior se conserva en `.ejecucion-local/entrega-835d029/`. El APK actualizado, el código y la documentación siguen como cambios locales pendientes de commit y push; GitHub no se actualizó durante esta prueba.

Se ajustó la ruta del SDK en `local.properties`, excluido de Git. La compilación usó el JBR 25 de `D:\Android Studio\jbr`; los microservicios continúan usando Java 17. También se corrigió `GenerarApkFirmado.ps1`: Windows PowerShell trataba una advertencia nativa de Java 25 como fallo de firma. El generador captura esa salida y comprueba el código de salida real; la generación y verificación final completaron correctamente.

Las capturas locales están en `.ejecucion-local/emulador-reserva-recuperada.png` y `.ejecucion-local/emulador-aviso-real.png`, excluidas de Git junto con los auxiliares de diagnóstico.

La verificación final confirmó la coherencia de las tres huellas de entrega, el rechazo de un APK inválido por el generador y 18 enlaces locales correctos. La búsqueda de coincidencias literales con los valores privados no encontró resultados en el texto compartible ni en las entradas descomprimidas del APK, examinadas como UTF-8 y UTF-16. Esta comprobación no sustituye una auditoría completa de secretos.

### Incidente durante la automatización del formulario

En el primer intento, el foco de entrada fue incorrecto y una contraseña de evaluación terminó en el campo de usuario y en una salida de diagnóstico del chat. No se reproduce su valor en este registro. Se limpió el formulario y se corrigió el auxiliar para verificar el foco y la protección del campo, excluir campos editables de sus salidas y ocultar los valores privados. Conviene sustituir la contraseña de Vecino y actualizar su archivo privado por un medio local; no se cambió automáticamente ni se solicita por el chat.
