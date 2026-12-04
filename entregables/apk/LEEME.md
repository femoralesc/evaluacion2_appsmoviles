# APK para el teléfono Android

Descarga [junta-vecinal-telefono.apk](junta-vecinal-telefono.apk) en el teléfono. En GitHub, abre el archivo y utiliza la opción de descargar el archivo original. Estará disponible en el repositorio después de incluir esta carpeta en el commit y hacer push.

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

La firma y la huella del archivo se documentan en `junta-vecinal-telefono.apk.json` y `junta-vecinal-telefono.apk.sha256`. Estos archivos son públicos y no contienen contraseñas. La clave privada de firma no se incluye en esta carpeta.
