# Frontend Android de Junta Vecinal

Esta carpeta contiene el proyecto que se abre en **Android Studio → File → Open → frontend/**. Sincroniza Gradle y selecciona la variante `debug` para el emulador o `evaluacion` para la entrega firmada. Usa el JBR de Android Studio para Gradle; los servicios Spring Boot utilizan Java 17 por separado.

## Estructura

- `app/`: módulo Android y sus pruebas. El código está en `app/src/main/java/com/example/juntavecinal_grupox/`.
- `ui/`, `viewmodel/`, `model/` y `repository/`: pantalla y navegación, presentación, modelos y acceso a datos, dentro del paquete anterior.
- `gradle/`: catálogo de versiones y wrapper.
- `settings.gradle.kts`, `build.gradle.kts` y `gradle.properties`: configuración de Gradle.
- `.idea/`: configuración compartida de Android Studio. Los archivos personales y las cachés siguen ignorados.
- `local.properties`: ruta privada del SDK de este equipo, excluida de Git. Android Studio puede generarlo al abrir esta carpeta en otro equipo.

El repositorio Git está en la carpeta superior. Backend, herramientas, documentación y entregables conservan su ubicación en esa raíz.

## Compilar y comprobar

Desde la raíz del repositorio, con `JAVA_HOME` apuntando al JBR:

```powershell
.\frontend\gradlew.bat -p frontend :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Desde una terminal situada dentro de `frontend/`:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

El APK de desarrollo queda en `frontend/app/build/outputs/apk/debug/app-debug.apk`, tomando como referencia la raíz del repositorio. Las carpetas de compilación y las cachés están excluidas de Git.

## Firma y entrega

La firma original permanece en **`firma/` y `configuracion-firma.properties` de la raíz del repositorio**. Gradle lee esa configuración desde la carpeta superior y resuelve allí la ruta del almacén. No hace falta trasladar claves ni cambiar contraseñas.

Desde la raíz, para compilar y verificar la firma sin sustituir los APK entregados:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File herramientas/GenerarApkFirmado.ps1 -RutaJava "D:/Android Studio/jbr" -SoloVerificar
```

Para actualizar el entregable vigente con la firma original:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File herramientas/GenerarApkFirmado.ps1 -Destino TelefonoUsb -RutaJava "D:/Android Studio/jbr" -NombreArchivoEntrega junta-vecinal-registro-vecinos.apk
```

En otro equipo sustituye `-RutaJava` por su carpeta de JBR o configura `JAVA_HOME`. El generador busca el proyecto en `frontend/` y copia los APK a `entregables/apk/` de la raíz. Para regenerar imágenes del logo sigue funcionando `herramientas/GenerarRecursosLogo.ps1` desde esa raíz.

## Servicios y teléfono

Los servicios siguen en `backend/servicio-usuarios`, `backend/servicio-reservas` y `backend/servicio-finanzas`, en los puertos 8081, 8080 y 8082. Las direcciones de compilación, el identificador de la aplicación, la versión y la firma se mantienen.

Desde la raíz:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File herramientas/IniciarBackend.ps1
powershell.exe -NoProfile -ExecutionPolicy Bypass -File herramientas/ComprobarBackend.ps1
powershell.exe -NoProfile -ExecutionPolicy Bypass -File herramientas/ConectarTelefono.ps1
```

Consulta [Integrar Android](../documentacion/IntegrarAndroid.md), [Instalar el APK](../documentacion/InstalarApk.md) y [Registro de vecinos](../documentacion/RegistroVecinos.md).

Los [resultados de la reorganización](../documentacion/ResultadosReorganizacion.md) registran la compilación limpia, las pruebas, la conexión real y la preservación de los archivos privados y los APK entregados.
