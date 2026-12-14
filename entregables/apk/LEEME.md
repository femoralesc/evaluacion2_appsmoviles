# APK para el teléfono Android

Descarga [junta-vecinal-registro-vecinos.apk](junta-vecinal-registro-vecinos.apk), versión **1.2-evaluacion**, código 3. Incluye el logo en el acceso, el inicio y el icono instalado, además del registro de vecinos y revisión desde **Perfil → Solicitudes de vecinos** para Directiva. En GitHub estará disponible después del commit y push.

**Esta entrega usa conexión por USB.** El teléfono ejecuta la aplicación y el computador ejecuta los tres microservicios Spring Boot. Supabase conserva la base de datos y la autenticación. Descargar el APK no pone en marcha el backend.

Necesitas Android 7.0 o posterior y un computador con Android SDK Platform Tools, Java 17 y los tres servicios configurados. El teléfono también necesita internet para consultar los feriados; el computador necesita internet para acceder a Supabase.

1. Instala el APK y permite la instalación desde el navegador o la aplicación de archivos cuando Android lo solicite.
2. Inicia Usuarios, Reservas y Finanzas en el computador.
3. Conecta el teléfono con un cable USB que permita transferir datos, activa la depuración USB y autoriza ese computador en el teléfono.
4. Desde la raíz del proyecto, ejecuta:

```powershell
.\herramientas\ComprobarBackend.ps1
.\herramientas\ConectarTelefono.ps1
```

5. Abre **Junta Vecinal** e inicia sesión con una cuenta real de evaluación. Mantén los servicios y el cable conectados. Si Android solicita acceso a la red local, autorízalo para comunicarte con los servicios.

La [guía de instalación y demostración](../../documentacion/InstalarApk.md) explica la configuración del computador, la evidencia para el profesor, los reintentos y las otras opciones de conexión.

La firma y la huella se documentan en `junta-vecinal-registro-vecinos.apk.json` y `junta-vecinal-registro-vecinos.apk.sha256`. Son públicos y no contienen contraseñas. La clave privada sigue fuera de Git. La firma y el identificador coinciden con los del APK anterior.

Instala la actualización sin borrar los datos:

```powershell
adb install -r entregables/apk/junta-vecinal-registro-vecinos.apk
```

La [guía de registro](../../documentacion/RegistroVecinos.md) explica los ajustes de Auth y la prueba. `junta-vecinal-telefono.apk` conserva la entrega anterior, versión 1.0.
