# APK firmado: instalación y demostración

> Actualización final: para probar registro, aprobación y el nuevo logo instala `entregables/apk/junta-vecinal-registro-vecinos.apk` (**1.2-evaluacion**, código 3) con `adb install -r`. Conserva la firma y el identificador anteriores. Sigue también [Registro de vecinos](RegistroVecinos.md). El APK `junta-vecinal-telefono.apk` descrito en esta guía corresponde a la entrega 1.0 anterior.

Para la presentación desde el notebook de marti, sigue la [guía paso a paso para el teléfono](PresentacionTelefono.md). Las comprobaciones realizadas con los servicios reales están en [Resultados del notebook](ResultadosNotebook.md).

## Archivo que se comparte

La entrega descargable se encuentra en `entregables/apk/junta-vecinal-telefono.apk`. Esta carpeta se versiona para que el compañero pueda descargar el APK desde GitHub después del commit y push. El directorio temporal `frontend/app/build/` sigue excluido de Git.

Junto al APK hay un JSON con la versión, el tipo de conexión y la huella pública del certificado, y un archivo SHA-256 para comprobar que la descarga coincide. El almacén de firma y sus contraseñas permanecen fuera de Git.

Es la variante **evaluacion**, firmada con una clave propia de evaluación y no depurable. Usa el identificador `com.example.juntavecinal_grupox.evaluacion`, versión `1.0-evaluacion` y Android mínimo 7.0/API 24. Se instala independientemente de la variante de desarrollo. No se publicó en Google Play.

La optimización selectiva heredada de `release` se deshabilita en esta variante: durante la verificación provocó un `IllegalAccessError` entre Kotlin y OkHttp que cerraba la aplicación al arrancar. La entrega conserva las bibliotecas sin esa transformación; la firma y la desactivación de depuración se mantienen. La optimización de una futura versión pública deberá revisarse y probarse por separado.

## Conexión recomendada: teléfono por USB

```mermaid
flowchart LR
    Telefono[Teléfono Android con APK firmado] -->|USB: adb reverse| Computador[Computador con Spring Boot]
    Computador --> Usuarios[Usuarios: 8081]
    Computador --> Reservas[Reservas: 8080]
    Computador --> Finanzas[Finanzas: 8082]
    Usuarios --> Supabase[Supabase Auth y PostgreSQL]
    Reservas --> Supabase
    Finanzas --> Supabase
    Telefono -->|HTTPS e internet| Feriados[API de feriados Nager.Date]
```

El APK del teléfono consulta `127.0.0.1:8081`, `:8080` y `:8082`. `adb reverse` conecta esos puertos del teléfono con los del computador. El teléfono y el computador no necesitan compartir una red Wi-Fi; el cable debe permanecer conectado. Esto es consumo real de los microservicios desde el dispositivo físico. La base de datos continúa en Supabase.

## Preparar el computador del compañero

Instala Java 17 para los servicios y Android SDK Platform Tools para `adb`. Android Studio también permite instalar estas herramientas desde su administrador del SDK. Los scripts localizan por defecto el SDK en `%LOCALAPPDATA%/Android/Sdk`; admiten `-RutaSdk` si se instaló en otra ubicación.

Actualiza o clona el repositorio. Recupera por un medio privado los archivos ya configurados del equipo original, conservando estas ubicaciones:

- `backend/servicio-usuarios/configuracion-local.properties`.
- `backend/servicio-reservas/configuracion-local.properties`.
- `backend/servicio-finanzas/configuracion-local.properties`.

Las contraseñas de las cuentas de evaluación también se comparten por un medio privado. Los archivos `.ejemplo.properties` contienen plantillas y no sustituyen las configuraciones reales. No hay que volver a ejecutar migraciones ni cambiar las contraseñas de PostgreSQL para usar el entorno existente. Consulta [Configuración de Usuarios](../backend/documentacion/ConfigurarServicioUsuarios.md) y los LEEME de cada servicio.

En tres terminales distintas, desde la carpeta de cada servicio y con `JAVA_HOME` apuntando a Java 17:

```powershell
# Terminal 1, desde la raíz del repositorio
Set-Location backend/servicio-usuarios
.\mvnw.cmd spring-boot:run
```

```powershell
# Terminal 2, desde la raíz del repositorio
Set-Location backend/servicio-reservas
.\mvnw.cmd spring-boot:run
```

```powershell
# Terminal 3, desde la raíz del repositorio
Set-Location backend/servicio-finanzas
.\mvnw.cmd spring-boot:run
```

Mantén las tres terminales abiertas. En una cuarta, desde la raíz:

```powershell
.\herramientas\ComprobarBackend.ps1
```

Debe informar que Usuarios, Reservas y Finanzas están disponibles. El APK no arranca estos procesos ni lleva sus contraseñas incorporadas.

## Instalar y conectar el teléfono

1. En GitHub abre `entregables/apk/junta-vecinal-telefono.apk`, descarga el archivo original y ábrelo en Android. Autoriza la instalación desde la aplicación que lo abra cuando Android lo solicite.
2. Activa las opciones de desarrollador y la depuración USB. La ubicación exacta depende del fabricante. Conecta el teléfono con un cable de datos y acepta la autorización del computador en la pantalla del teléfono.
3. Desde la raíz del proyecto en el computador:

```powershell
.\herramientas\ConectarTelefono.ps1
```

Si hay varios dispositivos conectados, consulta `adb devices` e indica el correspondiente:

```powershell
.\herramientas\ConectarTelefono.ps1 -Dispositivo IDENTIFICADOR_DEL_TELEFONO
```

El script configura tres conexiones, equivalentes a:

```powershell
adb reverse tcp:8081 tcp:8081
adb reverse tcp:8080 tcp:8080
adb reverse tcp:8082 tcp:8082
```

Abre Junta Vecinal e inicia sesión con `vecino`, `directiva` o `tesoreria` y su contraseña real. Si Android solicita acceso a la red local, autorízalo. Al desconectar y volver a conectar el cable, vuelve a ejecutar `ConectarTelefono.ps1`.

## Evidencia ante el profesor

1. Muestra las tres comprobaciones de salud del backend en el computador y la aplicación instalada en el teléfono físico.
2. Desde el teléfono, entra como Vecino y envía una solicitud con un motivo identificable de evaluación y una fecha y hora disponibles.
3. Actualiza las reservas desde otro dispositivo o emulador conectado al mismo backend. La solicitud debe aparecer allí. En el panel de Supabase, comprueba la fila correspondiente en `reservas.solicitudes` mediante el acceso autorizado al proyecto.
4. Desde una cuenta de Directiva aprueba o rechaza la solicitud y actualiza el teléfono del Vecino. Muestra que el estado y el aviso proceden del backend.
5. Muestra un feriado futuro en el formulario. Este aviso se consulta a Nager.Date y es informativo; la aprobación depende de la Directiva y la disponibilidad del servicio de Reservas.
6. Tras cargar datos, puedes desconectar el USB y pulsar Actualizar para mostrar el modo de consulta de la caché. Reconecta, ejecuta el script USB y vuelve a actualizar para recuperar la conexión.

Las operaciones de esta demostración crean datos reales del proyecto. Usa motivos y cantidades reconocibles de evaluación. El libro de Finanzas es inmutable y sus movimientos no tienen una opción de eliminación.

## Regenerar y conservar la firma

Para compilar Android utiliza el JBR de Android Studio en `JAVA_HOME`; es independiente del Java 17 usado para Spring Boot. La clave de evaluación ya creada está en `firma/junta-vecinal-evaluacion.p12` y sus datos en `configuracion-firma.properties`. Ambos están excluidos de Git. Conserva un respaldo privado de los dos archivos para generar futuras actualizaciones con la misma firma. Quien solo instala el APK no necesita estos archivos.

En otro computador, recupera ese respaldo antes de generar actualizaciones. `PrepararFirmaEvaluacion.ps1` solo crea una firma cuando no existe ninguna y no sobrescribe una firma ya preparada. Crear una clave distinta exige desinstalar la aplicación existente antes de instalar la nueva, perdiendo su caché local.

```powershell
# Solo al crear una firma nueva por primera vez
.\herramientas\PrepararFirmaEvaluacion.ps1

# Regenerar el APK del teléfono con la firma existente
.\herramientas\GenerarApkFirmado.ps1 -Destino TelefonoUsb
```

El generador compila con `--no-configuration-cache`, verifica la firma con `apksigner`, comprueba que el APK no sea depurable y actualiza el archivo, su JSON y su SHA-256 en `entregables/apk/`. El APK no incluye contraseñas de firma ni de Supabase.

Para comprobar una descarga desde PowerShell:

```powershell
Get-FileHash entregables/apk/junta-vecinal-telefono.apk -Algorithm SHA256
```

Compara la huella con el archivo `.sha256`. Con Android SDK Build Tools también puedes ejecutar `apksigner verify --verbose --print-certs` sobre el APK. La huella del certificado está en el JSON público.

## Otras conexiones

Para un teléfono y un computador en la misma red Wi-Fi se necesita regenerar el APK con la IP privada real del computador; los puertos deben ser accesibles en esa red. La IP siguiente es solo un ejemplo:

```powershell
.\herramientas\GenerarApkFirmado.ps1 -Destino TelefonoWifi -DireccionBackend 192.168.1.20
```

Esta opción reemplaza `junta-vecinal-telefono.apk` y registra `TelefonoWifi` en el JSON. No utiliza `adb reverse` y depende de esa IP y red. Para volver a la opción USB, regenera con `-Destino TelefonoUsb`.

Un APK específico de emulador se genera con `-Destino Emulador` y se guarda como `junta-vecinal-emulador.apk`, con las direcciones `10.0.2.2`. Si en el futuro se publican los tres servicios, el generador admite `-Destino ServidorHttps -UrlUsuarios ... -UrlReservas ... -UrlFinanzas ...` con las tres URL HTTPS raíz. La variante `release` conserva su requisito de HTTPS y se prepara por separado para un despliegue público.

La variante de evaluación admite HTTP solo hacia localhost o direcciones IPv4 privadas mediante la validación del cliente. Su excepción de red se limita a la configuración de evaluación; no añade una excepción HTTP a `release`.

## Verificación inicial de la entrega

La entrega local se actualizó después de una prueba adicional contra los microservicios reales desde el emulador. Incorpora la recuperación de conexiones de lectura y conserva el certificado original. Su huella actual y las 70 pruebas unitarias correctas están en [Resultados del notebook](ResultadosNotebook.md). El registro siguiente corresponde al APK inicial.

El 4 de diciembre de 2026 se generó y verificó con `apksigner` el APK de 14.740.082 bytes, con certificado propio y sin depuración habilitada. Se instaló como aplicación normal en un emulador Android 17 y se comprobó mediante su interfaz el inicio de sesión, la carga de datos, la selección de fecha, el aviso de un feriado de la API real, la creación de una reserva, la lectura del aviso y el cierre de sesión. Para Usuarios, Reservas, Finanzas y avisos se usaron servidores simulados en el computador, conectados a los puertos del dispositivo mediante `adb reverse`; esta comprobación no creó datos en Supabase.

La suite completó 68 pruebas unitarias correctas, con dos comprobaciones remotas omitidas por ser optativas. `lintDebug` y `lintEvaluacion` finalizaron sin errores y con 42 advertencias cada una. También se comprobó que el archivo y el JSON tienen la misma huella SHA-256 y que el APK no contiene las contraseñas privadas de los servicios ni de la firma.

La ejecución en el teléfono físico del compañero y la demostración con sus microservicios reales quedan por realizar siguiendo los pasos de esta guía. Las pruebas instrumentadas habituales de interfaz corresponden a `debug`; la verificación del APK firmado se hizo como instalación normal para evitar interferencias del ejecutor de pruebas con las bibliotecas de fechas.

## Referencias

- [Firma de aplicaciones Android](https://developer.android.com/studio/publish/app-signing).
- [Verificación con apksigner](https://developer.android.com/tools/apksigner).
- [Conexión de un dispositivo físico y depuración USB](https://developer.android.com/studio/run/device).
