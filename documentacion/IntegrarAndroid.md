# Android conectado con el backend

La aplicación usa las APIs de Usuarios, Reservas y Finanzas. El acceso, los perfiles, las reservas, la disponibilidad, los pagos, los resúmenes y la bandeja de avisos proceden del servidor. Se retiraron las cuentas y listas de demostración del código principal. Android también consume la [API externa de feriados de Nager.Date](ApiFeriados.md), con avisos informativos al elegir la fecha de una reserva.

## Organización

- `frontend/app/src/main/java/com/example/juntavecinal_grupox/ui/`: pantallas Material 3 y navegación.
- `viewmodel/PrincipalViewModel.kt`: estado, carga, errores, permisos de presentación y operaciones asíncronas.
- `model/`: modelos de presentación, sesión y resultados paginados.
- `repository/`: transporte HTTP, conversión de respuestas y repositorios de acceso, datos y avisos.

El proyecto Android completo está en `frontend/`; su módulo está en `frontend/app/`. El backend permanece en `backend/`. Los comandos de esta guía se ejecutan desde la raíz del repositorio y usan `-p frontend` para seleccionar el proyecto Gradle.

## Configurar y ejecutar

Completa las configuraciones privadas de los tres microservicios y ejecútalos desde sus carpetas, cada uno en su terminal:

```powershell
.\mvnw.cmd spring-boot:run
```

Los puertos predeterminados son 8081 para Usuarios, 8080 para Reservas y 8082 para Finanzas. Comprueba `/actuator/health` en cada uno. La autenticación requiere las cuentas reales de evaluación de Supabase; las contraseñas anteriores de demostración ya no se utilizan.

En Android Studio abre **`frontend/`**, sincroniza Gradle y ejecuta la variante `debug`. Para compilar desde PowerShell utiliza el JBR de Android Studio y, desde la raíz del repositorio:

```powershell
.\frontend\gradlew.bat -p frontend :app:assembleDebug
```

La configuración de desarrollo usa `10.0.2.2`, que comunica el emulador Android con el computador anfitrión. Por defecto no hay que editar direcciones para ese emulador. El APK de desarrollo se genera en `frontend/app/build/outputs/apk/debug/app-debug.apk`. El APK firmado de evaluación para un teléfono por USB se entrega por separado en `entregables/apk/junta-vecinal-telefono.apk`; consulta [Instalar el APK](InstalarApk.md).

Para un teléfono conectado a la misma red utiliza la IP local del computador que ejecuta los servicios, por ejemplo:

```powershell
.\frontend\gradlew.bat -p frontend :app:assembleDebug '-PDIRECCION_BACKEND=192.168.1.20'
```

La IP es un ejemplo: utiliza la del equipo anfitrión. Los servicios deben escuchar en una interfaz accesible por el teléfono y el firewall debe permitir sus puertos en esa red. Los servidores temporales de las pruebas se vinculan exclusivamente a localhost; no sirven para conectar un teléfono externo.

También puedes fijar las tres direcciones por separado al compilar:

```powershell
.\frontend\gradlew.bat -p frontend :app:assembleDebug `
  '-PURL_USUARIOS=http://10.0.2.2:8081' `
  '-PURL_RESERVAS=http://10.0.2.2:8080' `
  '-PURL_FINANZAS=http://10.0.2.2:8082'
```

Estas direcciones se incorporan a `BuildConfig`; no son secretos. Android no contiene contraseñas PostgreSQL, claves internas de servicio ni claves administrativas de Supabase. No copies los archivos privados del backend a `frontend/app/`.

HTTP local se permite en las variantes de desarrollo y evaluación. El cliente valida que ese HTTP use localhost o una dirección IPv4 privada; rechaza credenciales, parámetros y rutas en la URL base. La variante `release` requiere configurar las tres direcciones HTTPS y no utiliza por defecto las direcciones HTTP de desarrollo. La variante `evaluacion` está firmada con una clave propia, no es depurable y utiliza localhost con `adb reverse` para el teléfono por USB. La publicación en una tienda se prepara por separado.

La app apunta a Android 17/API 37. Cuando el servidor está en la red local y el dispositivo usa esa versión o una superior, solicita el permiso de red local antes del acceso. Si se rechaza, explica por qué no puede conectarse. En versiones anteriores no solicita ese permiso. Los textos de entrada y las contraseñas no se guardan en los archivos de configuración de Android.

## Probar el APK firmado en el emulador con el backend real

El 4 de diciembre de 2026 se comprobó este recorrido con los tres microservicios reales y una solicitud persistida en Supabase. Los [resultados del notebook](ResultadosNotebook.md) registran la corrección de red, las pruebas y el identificador de la solicitud. Esta prueba es independiente del escenario posterior con servidores simulados.

1. Inicia los tres servicios con `herramientas/IniciarBackend.ps1` y comprueba su salud con `herramientas/ComprobarBackend.ps1`, siguiendo la [guía del notebook](PresentacionTelefono.md).
2. Abre el emulador desde Device Manager de Android Studio. En este notebook existe `Medium_Phone_API_37.0`. Si no arranca correctamente, el siguiente comando reproduce el arranque en frío que funcionó:

```powershell
Start-Process -FilePath "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -WindowStyle Normal -ArgumentList '-avd Medium_Phone_API_37.0 -no-snapshot -gpu swiftshader -feature -Vulkan -no-boot-anim'
```

3. Espera a que Android termine de iniciar. Desde la raíz del repositorio, conecta e instala el APK existente:

```powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb devices -l
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\herramientas\ConectarTelefono.ps1 -Dispositivo emulator-5554 -RutaSdk "$env:LOCALAPPDATA\Android\Sdk"
& $adb -s emulator-5554 install -r .\entregables\apk\junta-vecinal-telefono.apk
& $adb -s emulator-5554 shell am start -n com.example.juntavecinal_grupox.evaluacion/com.example.juntavecinal_grupox.ui.ActividadPrincipal
```

Si `devices -l` muestra otro identificador, sustituye `emulator-5554` por ese valor en los comandos. El parámetro explícito permite utilizar el script de conexión con un emulador.

4. Autoriza el acceso a la red local si Android lo solicita. Inicia sesión con una cuenta real, consulta Reservas y Transparencia y prueba una solicitud con un motivo único de evaluación.
5. Comprueba su fila en Supabase mediante el `SELECT` de la [guía de presentación](PresentacionTelefono.md). Las operaciones de este recorrido crean datos reales.

El APK firmado apunta a localhost y usa las tres redirecciones ADB también en el emulador. La variante `debug` descrita antes utiliza `10.0.2.2` de forma directa. El ensayo en un teléfono físico se comprueba por separado.

## Sesión y estado

La sesión se persiste cifrada en el dispositivo y se renueva al recibir 401. Un bloqueo coordina las renovaciones concurrentes para que utilicen un único token renovado. Si la renovación es rechazada, la app vuelve al acceso. Al actualizar datos también se consulta el perfil vigente; un cambio de rol retira los datos anteriores y un perfil inactivo cierra la sesión local.

Cerrar sesión elimina la sesión, la caché y su clave de cifrado, y solicita el cierre remoto. Si no hay conexión, informa que no pudo completar el cierre en el servidor. Las respuestas de una sesión anterior se descartan y no pueden reemplazar los datos de otra persona. La rotación conserva el ViewModel y al reabrir el proceso se intenta restaurar y validar la sesión guardada. Si falla la conexión y las copias y la última validación no superan 24 horas, se permite consultarlas en modo de consulta, con las escrituras bloqueadas. La [guía de almacenamiento local](AlmacenamientoLocal.md) describe límites, protección y pruebas.

Los formularios esperan la confirmación antes de mostrar éxito. Las operaciones de red se ejecutan fuera del hilo de interfaz; la navegación se realiza explícitamente en el hilo principal. Los estados distinguen carga y guardado, muestran errores y ofrecen actualizar o reintentar. Un error de comunicación durante una escritura no permite asegurar si el servidor la confirmó: se pide actualizar antes de repetir.

## Reservas y finanzas

La propiedad se comprueba por `idSolicitante`, no por el nombre. Las modificaciones envían la versión de la reserva; un conflicto 409 provoca una actualización de los datos. La disponibilidad se consulta por fecha en la API, incluyendo los bloques ocupados por otras personas. Una consulta cancelada no cambia el resultado ni el indicador de una consulta posterior.

El estado de pago se consulta en Finanzas para cada reserva aprobada. Si no puede consultarse, se muestra como pendiente de consulta y se desactiva el registro de pago. No se infiere el pago a partir de una página de movimientos descargada.

Pagos y movimientos manuales utilizan `Idempotency-Key`. Se conserva la misma clave en SQLite cuando falla la conexión o se renueva la sesión, siempre que se reintente el mismo contenido y operación dentro de esa sesión. Sobrevive a la reapertura del proceso y se retira al recibir confirmación o cerrar sesión. Un nuevo registro confirmado permite iniciar otra operación con otra clave. No se envían operaciones automáticamente al recuperar la conexión.

Los resúmenes y categorías proceden del mes completo calculado por el backend. Se interpretan como `BigInteger` para conservar totales mayores que `Long.MAX_VALUE`. El detalle se solicita únicamente para Directiva y Tesorería; Vecino obtiene el resumen agregado. Los importes individuales siguen siendo pesos enteros positivos representables como `Long`.

Reservas, movimientos y avisos se consultan por páginas de 20 elementos, con botones para cargar más. El contador de avisos no leídos procede del conteo completo del servidor. Los avisos se actualizan al abrir la bandeja o al pulsar Actualizar; no se generan avisos locales ni se incluyen notificaciones push. Una entrega diferida puede requerir actualizar de nuevo la bandeja.

## Pruebas reproducibles

Pruebas unitarias y APK de desarrollo, sin claves reales:

```powershell
.\frontend\gradlew.bat -p frontend :app:testDebugUnitTest :app:assembleDebug
```

Las pruebas comprueban permisos de presentación, conversión de fechas e importes exactos, paginación, renovación, cierre y cambios de sesión, disponibilidad y claves de reintento. El transporte se comprueba también con un servidor HTTP de pruebas y redirecciones rechazadas. Las pruebas antiguas dependientes de datos de demostración se sustituyeron por estas comprobaciones de la integración.

Para consultar los servicios reales, inicia los tres microservicios y completa el archivo privado de evaluación de Usuarios. Desde la raíz:

```powershell
$env:ANDROID_PROBAR_MICROSERVICIOS = 'true'
$env:ANDROID_USUARIOS_URL = 'http://127.0.0.1:8081'
$env:ANDROID_RESERVAS_URL = 'http://127.0.0.1:8080'
$env:ANDROID_FINANZAS_URL = 'http://127.0.0.1:8082'
.\frontend\gradlew.bat -p frontend :app:testDebugUnitTest --tests '*PruebasConexionBackend' --rerun-tasks
Remove-Item Env:ANDROID_PROBAR_MICROSERVICIOS
Remove-Item Env:ANDROID_USUARIOS_URL
Remove-Item Env:ANDROID_RESERVAS_URL
Remove-Item Env:ANDROID_FINANZAS_URL
```

Esta prueba utiliza los repositorios de producción en la JVM con las tres cuentas reales. Comprueba sesión, perfil, reservas, disponibilidad, resúmenes, detalle según rol, avisos y rechazos de escrituras. Cierra las sesiones y no crea reservas, movimientos ni avisos. Permanece desactivada por defecto.

Para el escenario de interfaz, utiliza un emulador y los servidores simulados. Detén antes los servicios que ocupen los puertos 8080, 8081 y 8082. En una terminal:

```powershell
python herramientas/ServidorPruebasAndroid.py
```

En otra terminal, desde la raíz y con el emulador iniciado:

```powershell
.\frontend\gradlew.bat -p frontend :app:connectedDebugAndroidTest `
  '-Pandroid.testInstrumentationRunnerArguments.class=com.example.juntavecinal_grupox.PruebasFlujoRemoto' `
  '-Pandroid.testInstrumentationRunnerArguments.apiSimulada=true'
```

El escenario usa exclusivamente `vecino` y `clave-prueba`, definidos en el servidor simulado; no son cuentas reales. Comprueba acceso, una solicitud, su aparición en Reservas, la lectura de un aviso y el cierre de sesión. Concede el permiso de red local únicamente a la aplicación bajo prueba en el emulador. Sin `apiSimulada=true`, el escenario se omite. Detén el servidor simulado con Ctrl+C al finalizar; sus datos solo existen en memoria.

La validación de reglas de negocio y PostgreSQL corresponde además a las pruebas del backend. El escenario automático de interfaz utiliza respuestas simuladas; la comprobación JVM con las cuentas reales consulta y rechaza escrituras. La prueba manual posterior con el APK firmado sí creó una solicitud desde el emulador y confirmó su fila en Supabase, según el registro del notebook.

## Resultado de la verificación

La integración inicial completó 35 pruebas unitarias, una prueba adicional de los repositorios con las tres cuentas reales y el recorrido de interfaz en Android 17. La etapa de almacenamiento añadió hasta 52 pruebas unitarias, ocho casos de SQLite y Keystore y un recorrido de interfaz sin conexión. La integración de feriados amplía la suite automática a **68 pruebas unitarias** y añade cuatro escenarios de interfaz; las comprobaciones con microservicios y proveedor reales son optativas y se omiten por defecto. Consulta [Almacenamiento local](AlmacenamientoLocal.md) y [API de feriados](ApiFeriados.md) para reproducirlas.

## Referencias técnicas

- [Red del emulador Android](https://developer.android.com/studio/run/emulator-networking).
- [Permiso de red local en Android 17](https://developer.android.com/privacy-and-security/local-network-permission).
- [Configuración de seguridad de red](https://developer.android.com/privacy-and-security/security-config).
- [Compatibilidad de bibliotecas Java en Android](https://developer.android.com/studio/write/java8-support).
- [OkHttp 5.3.0](https://github.com/square/okhttp/blob/master/README.md), [Gson 2.13.2](https://github.com/google/gson/releases) y [bibliotecas AndroidX Test](https://developer.android.com/jetpack/androidx/releases/test).
