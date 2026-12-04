# Junta Vecinal

Aplicación Android con Material 3 para reservas de sede, finanzas y avisos. El backend tiene tres microservicios Spring Boot; Supabase proporciona autenticación y PostgreSQL, y Nager.Date el calendario de feriados.

## APK para Android

La entrega está en [entregables/apk](entregables/apk/LEEME.md), con el archivo `junta-vecinal-telefono.apk`, firmado para evaluación. Incluye instrucciones para usar un teléfono real conectado por USB al computador que ejecuta los servicios. Para que aparezca en GitHub, incluye esa carpeta en el commit y haz push.

Descarga e instalación: [Instalar el APK y demostrar el backend](documentacion/InstalarApk.md).

## Código y documentación

- Android está en `app/`, con pantallas en `ui/`, presentación en `viewmodel/`, modelos en `model/` y datos en `repository/`.
- [Backend](backend/LEEME.md): Usuarios (8081), Reservas (8080) y Finanzas (8082).
- [Arquitectura y contratos](backend/documentacion/ArquitecturaBackend.md).
- [Integración de Android](documentacion/IntegrarAndroid.md).
- [Almacenamiento local cifrado y caché](documentacion/AlmacenamientoLocal.md).
- [API externa de feriados](documentacion/ApiFeriados.md).
- [Avisos y entrega entre servicios](backend/documentacion/ConfigurarAvisos.md).

Las configuraciones privadas de los servicios y la firma del APK están excluidas de Git. Las plantillas `.ejemplo.properties` permiten identificar los campos necesarios sin publicar sus contraseñas.
