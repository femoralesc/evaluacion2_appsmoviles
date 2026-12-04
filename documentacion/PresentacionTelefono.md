# Preparar el teléfono para la presentación

Esta guía permite instalar el APK existente en el teléfono Android de tu compañero y conectarlo al notebook por USB durante la presentación del 4 de diciembre de 2026, entre las 14:00 y las 15:00 de Chile. Reserva unos 15 a 20 minutos antes de exponer para conectar y probar el dispositivo.

Los servicios y las cuentas reales ya se comprobaron desde este notebook. La instalación y las operaciones desde el teléfono quedan pendientes hasta disponer del cable y del dispositivo. Consulta el [registro de resultados reales](ResultadosNotebook.md).

## 1 Abrir el proyecto y preparar el notebook

Necesitas el notebook conectado a internet y a la corriente, un teléfono Android 7.0 o superior y un cable USB que transfiera datos. El teléfono necesita internet por Wi-Fi o datos móviles para consultar feriados. Mantén desactivada la suspensión del notebook durante la demostración.

Abre PowerShell desde el menú Inicio. Copia este comando y presiona Enter:

```powershell
Set-Location 'C:\Users\marti\StudioProjects\evaluacion2_appsmoviles'
```

El APK ya está en `entregables/apk/junta-vecinal-telefono.apk`. Instalarlo no requiere la firma privada, Android Studio abierto ni compilar Android. Mantén los archivos privados en sus carpetas actuales.

## 2 Iniciar Usuarios Reservas y Finanzas

Desde esa misma ventana ejecuta:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\herramientas\IniciarBackend.ps1 -RutaJava "$env:USERPROFILE\.jdks\ms-17.0.15"
```

El comando usa el Java 17 instalado en este notebook y los JAR existentes en `target/`. Inicia Usuarios en 8081, Reservas en 8080 y Finanzas en 8082. Los procesos quedan en segundo plano y sus registros se guardan en `.ejecucion-local/`, excluida de Git. Si un puerto ya está ocupado, no inicia otro proceso sobre ese puerto; comprueba la salud en el paso siguiente.

La opción `-ExecutionPolicy Bypass` se aplica solo al proceso de PowerShell que ejecuta el script. Resuelve el bloqueo de los scripts descargados de GitHub sin cambiar la política permanente de Windows.

Espera unos 30 segundos y ejecuta:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\herramientas\ComprobarBackend.ps1
```

Debes ver las tres líneas:

```text
Usuarios: disponible en 8081.
Reservas: disponible en 8080.
Finanzas: disponible en 8082.
```

Si falta alguna, espera otros 30 segundos y repite la comprobación. Si sigue fallando, consulta la tabla de problemas del final. No continúes con el acceso en Android hasta que los tres estén disponibles.

Si el notebook se reinició, vuelve a iniciar los servicios. No necesitas repetir migraciones ni crear otro proyecto de Supabase.

## 3 Activar y autorizar la depuración USB

Estos pasos los realiza tu compañero en su teléfono desbloqueado:

1. Abre **Ajustes** y entra en **Acerca del teléfono**. En algunos modelos, entra después en **Información de software**.
2. Busca **Número de compilación** y púlsalo siete veces. Algunos fabricantes usan otro nombre, como versión del sistema. Introduce el PIN del teléfono si se solicita.
3. Vuelve a Ajustes y busca **Opciones de desarrollador**. Puede estar dentro de **Sistema** o **Ajustes adicionales**.
4. Activa **Depuración USB** y acepta el aviso.
5. Conecta el cable al notebook. Mantén el teléfono desbloqueado. Si aparece una selección de conexión USB, elige **Transferencia de archivos**.
6. Cuando el teléfono pregunte **¿Permitir depuración USB?**, acepta. Marca **Permitir siempre desde este ordenador** solo si tu compañero confía en este notebook.

Ahora vuelve a PowerShell y ejecuta:

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb devices -l
```

Debajo de `List of devices attached` debe aparecer una línea con el identificador del teléfono y el estado **device**. `unauthorized` significa que falta aceptar la autorización en la pantalla del teléfono. Una lista vacía significa que Windows todavía no detecta el dispositivo para ADB.

## 4 Conectar los tres puertos del teléfono

Con el teléfono autorizado ejecuta:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\herramientas\ConectarTelefono.ps1 -RutaSdk "$env:LOCALAPPDATA\Android\Sdk"
```

Debe indicar que el teléfono está conectado a Usuarios, Reservas y Finanzas. Comprueba los puertos:

```powershell
& $adb -d reverse --list
```

Deben figurar `tcp:8081`, `tcp:8080` y `tcp:8082`. El cable conecta las direcciones `127.0.0.1` del APK con los servicios del notebook. No hace falta compartir la misma red Wi-Fi.

Si hay varios teléfonos, desconecta los que no usarás o indica el identificador mostrado por `devices -l`:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\herramientas\ConectarTelefono.ps1 -RutaSdk "$env:LOCALAPPDATA\Android\Sdk" -Dispositivo IDENTIFICADOR_DEL_TELEFONO
```

En ese caso, reemplaza `-d` en los comandos ADB de esta guía por `-s IDENTIFICADOR_DEL_TELEFONO`. Si solo hay un teléfono y un emulador, `-d` selecciona el teléfono físico.

## 5 Instalar y abrir el APK existente

Ejecuta desde la raíz del proyecto:

```powershell
& $adb -d install -r .\entregables\apk\junta-vecinal-telefono.apk
```

Espera el mensaje **Success**. El parámetro `-r` permite actualizar una instalación con la misma firma conservando sus datos. No necesita la contraseña de firma.

Abre **Junta Vecinal** desde el teléfono. También puedes abrirla desde PowerShell:

```powershell
& $adb -d shell am start -n com.example.juntavecinal_grupox.evaluacion/com.example.juntavecinal_grupox.ui.ActividadPrincipal
```

Si el fabricante pide permitir **Instalación por USB**, tu compañero debe autorizarla. Si aparece `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, la instalación anterior tiene otra firma: no la desinstales automáticamente, porque se perderían sus datos locales. Comprueba primero cuál es la aplicación anterior.

## 6 Probar acceso reservas aprobación y avisos

Usa las contraseñas reales de evaluación compartidas por un medio privado. En este notebook también están en `backend/servicio-usuarios/credenciales-evaluacion.properties`; consúltalas de forma privada, sin proyectar el archivo ni copiar su contenido a capturas, terminales o chats.

Puedes hacer todo con el mismo teléfono, cerrando la sesión desde la aplicación antes de cambiar de usuario:

1. Entra con **vecino**. Comprueba que carga sus reservas y el resumen financiero.
2. En Reservas, inicia una nueva solicitud. Selecciona una fecha futura y un bloque marcado como disponible. Para mostrar feriados puedes elegir **25/12/2026**: la consulta real de Nager.Date devolvió esa fecha. El aviso es informativo.
3. Usa un motivo identificable y único, por ejemplo **EVAL-TELEFONO-20261204-1430**, reemplazando la hora por la real de la demostración. Anota el motivo, la fecha y la hora elegidas.
4. Pulsa **Enviar solicitud** una sola vez. Espera la confirmación y comprueba que aparece como pendiente. Si hay un error o un tiempo de espera, actualiza el listado antes de volver a enviarla.
5. Cierra sesión desde la aplicación y entra como **directiva**. Actualiza Reservas, localiza el mismo motivo y pulsa **Aprobar** si el bloque sigue disponible.
6. Cierra sesión, vuelve a entrar como **vecino** y actualiza. La misma solicitud debe aparecer aprobada.
7. Entra en Avisos y actualiza. Comprueba el aviso sobre la solicitud y su aprobación. La entrega es asíncrona: espera unos segundos y vuelve a actualizar si aún no aparece. Pulsa **Marcar como leído** y comprueba el cambio.

Las operaciones crean datos reales del proyecto. Conserva el mismo motivo para relacionar la pantalla con la fila de Supabase.

## 7 Probar Finanzas

1. Entra como **tesoreria** y abre Finanzas. Comprueba el mes actual y el acceso al detalle.
2. En Reservas, busca la solicitud aprobada y pulsa **Registrar pago**. Introduce un importe de evaluación acordado con el equipo, por ejemplo **1000** pesos, y pulsa **Guardar pago** una vez. Esto registra un ingreso real del libro contable de evaluación; no procesa un cobro bancario.
3. Actualiza Finanzas y comprueba el ingreso, el saldo y el detalle. En Reservas debe figurar **Pagada**.
4. Como **directiva**, comprueba que puedes consultar el detalle financiero y que no se ofrece registrar movimientos.
5. Como **vecino**, comprueba que se muestra el resumen agregado y el estado de pago de su reserva, sin acceso al detalle contable ni a registrar movimientos. Revisa también los avisos que le correspondan.

Si necesitan mostrar el formulario manual, Tesorería dispone de **Registrar ingreso o gasto**. Usa una descripción identificable de evaluación y un importe acordado. Los movimientos y pagos son inmutables: no existe una opción para borrarlos después de la demostración. El pago anterior ya permite probar una escritura financiera sin crear un movimiento manual adicional.

## 8 Confirmar la persistencia en Supabase

Esta comprobación la realiza quien ya tenga acceso autorizado al panel del proyecto existente:

1. Abre el proyecto actual de Supabase. No crees uno nuevo ni ejecutes migraciones.
2. En **SQL Editor**, abre una consulta nueva y ejecuta únicamente este `SELECT`, reemplazando el motivo por el usado en el teléfono:

```sql
select id, fecha, hora, motivo, estado, creada_en, version
from reservas.solicitudes
where motivo = 'EVAL-TELEFONO-20261204-1430'
order by creada_en desc;
```

3. Debe aparecer la solicitud con la misma fecha, hora y motivo. Después de la aprobación su estado debe ser `APROBADA`. Anota su `id`.
4. Si se registró el pago, consulta su vínculo usando ese identificador:

```sql
select id, id_reserva, tipo, monto_en_pesos, fecha
from finanzas.movimientos
where id_reserva = 'IDENTIFICADOR_UUID_DE_LA_RESERVA';
```

5. Guarda una captura de la reserva en el teléfono y otra del resultado del `SELECT`. Deben permitir relacionar el mismo motivo o identificador. Evita mostrar contraseñas, tokens o archivos privados.
6. Cierra y vuelve a abrir la aplicación con conexión, actualiza y comprueba que se recupera la solicitud. El `SELECT` de Supabase es la evidencia de persistencia remota; una pantalla con caché por sí sola no la demuestra.

Si aún no tienes acceso al panel, registra la comprobación SQL como pendiente. No compartas la contraseña administrativa ni solicites otra por el chat.

## 9 Probar caché y recuperar la conexión

Hazlo al final, con el usuario Vecino conectado y sus datos ya cargados:

1. Anota o captura la reserva visible mientras hay conexión.
2. Desconecta el cable USB y pulsa **Actualizar**. Espera a que termine el intento. La aplicación debe conservar los datos consultados y mostrar **Modo de consulta** con la fecha de la copia local. El inicio de sesión nuevo requiere conexión: no cierres sesión en este paso.
3. Comprueba que las acciones de escritura quedan deshabilitadas o no disponibles mientras se usa la copia.
4. Reconecta el cable y acepta la autorización si vuelve a aparecer.
5. Ejecuta otra vez el comando de **ConectarTelefono.ps1** del paso 4.
6. En la aplicación pulsa **Actualizar con conexión**. Comprueba que se cargan los datos actuales y desaparece el modo de consulta.

Los feriados se consultan por internet directamente desde Android. Desconectar el USB interrumpe los microservicios, pero no necesariamente la conexión del teléfono a Nager.Date.

## Problemas habituales

| Qué ves | Qué hacer |
| --- | --- |
| PowerShell dice que el script no está firmado | Usa el comando completo con `powershell.exe -NoProfile -ExecutionPolicy Bypass -File` de esta guía. |
| Falta un JAR en `target/` | Compila solo el servicio indicado: establece `$env:JAVA_HOME = "$env:USERPROFILE\.jdks\ms-17.0.15"`, entra en su carpeta y ejecuta `.\mvnw.cmd -B -ntp package`. Vuelve a la raíz e inicia los servicios. Esto no regenera Android. La primera compilación requiere descargar dependencias. |
| Algún backend no está disponible | Comprueba internet, espera el arranque y revisa de forma privada el registro de ese servicio en `.ejecucion-local/`. No copies el registro completo al chat sin revisar sus datos. No restablezcas contraseñas ni repitas migraciones para intentar solucionarlo. |
| Un puerto ya estaba ocupado y su salud falla | Identifica el proceso con `Get-NetTCPConnection -State Listen -LocalPort 8081,8080,8082`. No cierres procesos ajenos sin comprobarlos. Los procesos iniciados en esta revisión figuran en el registro de resultados. |
| `adb devices -l` no muestra el teléfono | Prueba otro cable de datos o puerto, desbloquea el teléfono, activa depuración USB y selecciona transferencia de archivos. En Windows algunos fabricantes requieren su controlador USB oficial. |
| Aparece `unauthorized` | Mira la pantalla del teléfono y acepta la huella del ordenador. Si no aparece, desconecta y vuelve a conectar. Como último recurso, revoca las autorizaciones USB en Opciones de desarrollador y vuelve a autorizar este notebook. |
| Aparece `offline` | Desconecta y reconecta el cable. Si persiste, ejecuta `& $adb kill-server`, después `& $adb start-server`, consulta los dispositivos y repite la conexión de puertos. |
| Hay varios dispositivos | Usa `-Dispositivo` en el script y `-s` en los comandos ADB con el identificador correcto. |
| La app abre, pero no conecta | Comprueba las tres líneas de salud y ejecuta de nuevo `ConectarTelefono.ps1`. Mantén conectado el cable. |
| No se inicia sesión | Comprueba que escribes `vecino`, `directiva` o `tesoreria` y su contraseña real, sin espacios añadidos. Las cuentas no se registran desde la app. |
| No aparece un aviso de feriado | Comprueba internet en el teléfono y reintenta la fecha. La fecha y el nombre deben venir de la API o indicar su estado de consulta. |
| La app se cierra al abrir | Anota la hora, versión de Android y modelo. Conserva el APK actual. No actives la optimización selectiva ni generes otra firma. Revisa el fallo antes de recompilar. |

## Registrar lo que ocurrió durante la presentación

Completa la tabla de pruebas pendientes en [Resultados del notebook](ResultadosNotebook.md) con el modelo del teléfono, versión de Android, hora, resultado, motivo e identificador de reserva y capturas. Marca como correcto solo lo observado. Una comprobación desde PowerShell no sustituye una prueba desde el teléfono.

## Referencias

- [Configurar un dispositivo Android y autorizar USB](https://developer.android.com/studio/run/device).
- [ADB e instalación de aplicaciones](https://developer.android.com/tools/adb).
- [Guía general del APK y conservación de la firma](InstalarApk.md).
