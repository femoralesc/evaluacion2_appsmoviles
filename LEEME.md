# Junta Vecinal

Aplicación Android con Material 3 para reservas de sede, finanzas y avisos. El backend tiene tres microservicios Spring Boot; Supabase proporciona autenticación y PostgreSQL, y Nager.Date el calendario de feriados.

La [guía integral de la entrega final](entregables/README.md) reúne funcionalidades, arquitectura, explicación del código, instalación, recorrido para el profesor, pruebas y evidencias SQL y de video.

## APK para Android

La entrega vigente está en [entregables/apk](entregables/apk/LEEME.md), con `junta-vecinal-registro-vecinos.apk` (**1.2-evaluacion**, código 3), firmado con la clave original. Incluye el registro de vecinos, aprobación de Directiva y el logo de la aplicación. Las instrucciones explican la conexión USB al computador que ejecuta los servicios.

Descarga e instalación: [Instalar el APK y demostrar el backend](documentacion/InstalarApk.md).

## Código y documentación

- [Frontend Android](frontend/LEEME.md): abre **`frontend/`** en Android Studio. El módulo está en `frontend/app/`, con pantallas en `ui/`, presentación en `viewmodel/`, modelos en `model/` y datos en `repository/`.
- [Backend](backend/LEEME.md): Usuarios (8081), Reservas (8080) y Finanzas (8082).
- [Arquitectura y contratos](backend/documentacion/ArquitecturaBackend.md).
- [Integración de Android](documentacion/IntegrarAndroid.md).
- [Almacenamiento local cifrado y caché](documentacion/AlmacenamientoLocal.md).
- [API externa de feriados](documentacion/ApiFeriados.md).
- [Avisos y entrega entre servicios](backend/documentacion/ConfigurarAvisos.md).

Las configuraciones privadas de los servicios y la firma del APK están excluidas de Git. Las plantillas `.ejemplo.properties` permiten identificar los campos necesarios sin publicar sus contraseñas.

## Estructura del repositorio

```text
frontend/       Proyecto Android, Gradle y configuración de Android Studio
backend/        Usuarios, Reservas, Finanzas y migraciones existentes de Supabase
herramientas/   Compilación, conexión USB, comprobaciones y recursos del logo
documentacion/  Guías técnicas y resultados de las verificaciones
entregables/    APK firmado, metadatos y recursos de identidad
```

Desde la raíz, con el JBR de Android Studio configurado en `JAVA_HOME`:

```powershell
.\frontend\gradlew.bat -p frontend :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Los scripts de `herramientas/` se siguen ejecutando desde la raíz. `firma/` y `configuracion-firma.properties` conservan su ubicación privada en esa raíz; los tres `configuracion-local.properties` permanecen dentro de sus servicios.
