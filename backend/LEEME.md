# Backend de Junta Vecinal

El backend comparte repositorio con Android y se organiza por microservicios Spring Boot 4.2.0, Java 17 y Maven Wrapper. PostgreSQL y la autenticación se alojan en Supabase.

| Servicio | Puerto local | Estado |
| --- | --- | --- |
| [Usuarios](servicio-usuarios/LEEME.md) | 8081 | Sesiones, perfiles y consulta interna de autorización implementados y comprobados con Auth y PostgreSQL reales |
| [Reservas](servicio-reservas/LEEME.md) | 8080 | Solicitudes, disponibilidad, edición, cancelación y decisiones de Directiva implementadas; comunicación real con Usuarios comprobada |
| Finanzas | 8082 previsto | Pendiente: movimientos, pagos y resúmenes |

La entrega de avisos, el almacenamiento local de Android, su conexión con estas APIs, la API externa y el APK firmado siguen pendientes. Android continúa en su ubicación actual; su traslado a `frontend/` se hará por separado.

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

La salud se consulta en `http://localhost:8081/actuator/health` y `http://localhost:8080/actuator/health`. El inicio de sesión se realiza en Usuarios y su token se utiliza para las operaciones de Reservas.

## Datos, seguridad y documentación

- [Arquitectura](documentacion/ArquitecturaBackend.md): responsabilidades, datos, permisos y contratos.
- [Base de datos](supabase/LEEME.md): migraciones, tablas y aislamiento por esquema.
- [Configuración de Usuarios](documentacion/ConfigurarServicioUsuarios.md): credenciales privadas y cuentas de evaluación.
- Los LEEME de cada servicio detallan sus rutas, pruebas y configuración.

Cada servicio usa una identidad PostgreSQL limitada a su esquema. Hibernate valida las tablas; las migraciones se administran únicamente desde `backend/supabase/`. La integración de GitHub debe usar `backend` como directorio de trabajo y la rama de producción correspondiente al repositorio.

Los perfiles Vecino, Directiva y Tesorería están vinculados a cuentas confirmadas de Supabase Auth. El registro público remoto se verificó desactivado; el acceso por correo está habilitado. La revisión de Supabase señala la protección contra contraseñas filtradas como configuración pendiente; se detalla en el LEEME de Reservas.

## Próximas etapas

1. Implementar Finanzas y su validación de reservas aprobadas para registrar pagos.
2. Completar la entrega fiable de eventos y la bandeja de avisos en Usuarios.
3. Integrar Android con las APIs y su almacenamiento local.
4. Incorporar una API externa útil para la aplicación.
5. Completar las pruebas de evaluación, documentación operativa y generación del APK firmado.

La compilación de cada servicio se verifica con `.\mvnw.cmd verify` desde su carpeta. Las pruebas remotas requieren activar explícitamente las variables indicadas en su documentación; no se necesitan contraseñas para ejecutar las pruebas automáticas por defecto.
