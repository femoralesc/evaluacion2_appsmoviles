# Backend de Junta Vecinal

El backend comparte repositorio con Android y se organiza por microservicios Spring Boot 4.2.0, Java 17 y Maven Wrapper. PostgreSQL y la autenticación se alojan en Supabase.

| Servicio | Puerto local | Estado |
| --- | --- | --- |
| [Usuarios](servicio-usuarios/LEEME.md) | 8081 | Sesiones, perfiles, autorización, recepción idempotente de eventos y bandeja de avisos comprobados |
| [Reservas](servicio-reservas/LEEME.md) | 8080 | Solicitudes, disponibilidad, edición, cancelación y decisiones de Directiva implementadas; comunicación real con Usuarios comprobada |
| [Finanzas](servicio-finanzas/LEEME.md) | 8082 | Movimientos, pagos de reservas aprobadas y resúmenes implementados; persistencia y comunicación con Usuarios y Reservas comprobadas |

La entrega de eventos desde Reservas y Finanzas y la bandeja de avisos en Usuarios están implementadas y comprobadas. Android consume estas APIs y dispone de sesión y caché local cifradas para consulta sin conexión. La [API externa de feriados](../documentacion/ApiFeriados.md) se consume directamente desde Android. El [APK firmado de evaluación](../documentacion/InstalarApk.md) se entrega en `entregables/apk/`, para un teléfono conectado por USB al computador con los servicios. Android continúa en su ubicación actual; su traslado a `frontend/` se hará por separado.

## Ejecución

Se requiere Java 17 y acceso a internet. Maven Wrapper descarga sus dependencias sin necesitar Maven global. Cada servicio carga su propio `configuracion-local.properties`, excluido de Git. Las plantillas con `.ejemplo` se versionan y no contienen contraseñas ni claves internas reales.

Desde la raíz del repositorio, inicia Usuarios en una terminal:

```powershell
Set-Location backend/servicio-usuarios
.\mvnw.cmd spring-boot:run
```

En otra terminal inicia Reservas:

```powershell
Set-Location backend/servicio-reservas
.\mvnw.cmd spring-boot:run
```

En una tercera terminal inicia Finanzas:

```powershell
Set-Location backend/servicio-finanzas
.\mvnw.cmd spring-boot:run
```

La salud se consulta en `/actuator/health` de los puertos 8081, 8080 y 8082. El inicio de sesión se realiza en Usuarios y su token se utiliza para las operaciones de Reservas y Finanzas.

## Datos, seguridad y documentación

- [Arquitectura](documentacion/ArquitecturaBackend.md): responsabilidades, datos, permisos y contratos.
- [Base de datos](supabase/LEEME.md): migraciones, tablas y aislamiento por esquema.
- [Configuración de Usuarios](documentacion/ConfigurarServicioUsuarios.md): credenciales privadas y cuentas de evaluación.
- [Avisos y entrega de eventos](documentacion/ConfigurarAvisos.md): contratos, reintentos, revisión y reenvío de eventos agotados.
- Los LEEME de cada servicio detallan sus rutas, pruebas y configuración.

Cada servicio usa una identidad PostgreSQL limitada a su esquema. Usuarios y Reservas validan las tablas mediante Hibernate; Finanzas usa JDBC y comprueba su acceso restringido al arrancar. Las migraciones se administran únicamente desde `backend/supabase/`. La integración de GitHub debe usar `backend` como directorio de trabajo y la rama de producción correspondiente al repositorio.

Los perfiles Vecino, Directiva y Tesorería están vinculados a cuentas confirmadas de Supabase Auth. El registro público remoto se verificó desactivado; el acceso por correo está habilitado. La revisión de Supabase señala la protección contra contraseñas filtradas como configuración pendiente; se detalla en el LEEME de Reservas.

## Próximas etapas

1. Completar las pruebas de evaluación y la documentación operativa.
2. Probar el APK firmado en el teléfono físico del compañero y registrar la demostración de los servicios reales.

La compilación de cada servicio se verifica con `.\mvnw.cmd verify` desde su carpeta. Las pruebas remotas requieren activar explícitamente las variables indicadas en su documentación; no se necesitan contraseñas para ejecutar las pruebas automáticas por defecto.

La etapa de Finanzas completó 42 pruebas automáticas, 10 de persistencia real y 3 entre servicios. La etapa de avisos añade 48 pruebas automáticas y 18 con PostgreSQL real, además de un escenario controlado con los tres servicios, recuperación tras indisponibilidad y las cuentas reales. Los totales automáticos actuales son 63 en Usuarios, 44 en Reservas y 55 en Finanzas. Los tres JAR se generaron correctamente y se retiraron los datos temporales de la prueba completa; el alcance se detalla en la guía de avisos.

Android: consulta [Integrar Android](../documentacion/IntegrarAndroid.md) para las direcciones, el emulador, las cuentas reales y las pruebas. La [guía de almacenamiento local](../documentacion/AlmacenamientoLocal.md) detalla la copia privada, su vigencia y el modo de consulta. Los originales permanecen en Supabase. La [guía del APK firmado](../documentacion/InstalarApk.md) explica la instalación y conexión de un teléfono físico.
