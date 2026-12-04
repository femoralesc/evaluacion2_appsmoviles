# Servicio de Reservas

Microservicio Spring Boot 4.2.0, Java 17 y Maven Wrapper, con puerto local `8080`. Administra solicitudes y disponibilidad en PostgreSQL de Supabase. Valida los tokens de Auth y consulta el perfil activo mediante la API interna del servicio de Usuarios.

## Rutas implementadas

| Método y ruta | Función y permisos |
| --- | --- |
| `GET /api/v1/reservas?pagina=0&tamano=20` | Vecino consulta sus solicitudes; Directiva y Tesorería consultan todas |
| `GET /api/v1/disponibilidad?fecha=yyyy-MM-dd` | Bloques disponibles sin nombres ni identificadores de otras personas |
| `POST /api/v1/reservas` | Vecino solicita con `fecha`, `hora` y `motivo`; responde 201 |
| `PUT /api/v1/reservas/{id}` | Vecino edita una pendiente propia con `fecha`, `hora`, `motivo` y `version` |
| `PATCH /api/v1/reservas/{id}/cancelacion` | Vecino cancela una pendiente propia enviando `version` |
| `PATCH /api/v1/reservas/{id}/estado` | Directiva envía `estado` igual a `APROBADA` o `RECHAZADA`, y `version` |
| `GET /interno/v1/reservas/{id}` | Consulta reservada a Finanzas con su clave interna |
| `GET /actuator/health` | Salud HTTP y de PostgreSQL, sin detalles privados |

La paginación devuelve `elementos`, `pagina`, `tamano` y `totalElementos`; admite tamaños entre 1 y 100 y ordena por creación descendente y UUID de desempate. Las fechas se reciben como `yyyy-MM-dd` y las horas como `HH:mm`.

Los bloques son `09:00`, `11:00`, `13:00`, `15:00`, `16:00` y `18:30`, para una sede y con duración de una hora. La fecha vigente se calcula en `America/Santiago`. El motivo debe tener entre 1 y 300 caracteres después de validar la entrada.

## Permisos y persistencia

El solicitante se obtiene del identificador del JWT y del perfil verificado en Usuarios. Un nombre coincidente no concede propiedad sobre una reserva. El rol tampoco se toma del cuerpo de la solicitud ni del claim genérico `role` de Supabase.

Los estados finales no se pueden editar. La versión enviada debe coincidir con la almacenada; `@Version` genera una actualización condicionada por la versión anterior y el disparador de PostgreSQL mantiene el incremento. La unicidad parcial del bloque aprobado resuelve conflictos que ocurran después de consultar disponibilidad.

Cada escritura y su evento pendiente se guardan en la misma transacción. JPA administra la reserva y `JdbcClient` inserta el evento usando el mismo DataSource y la misma transacción. Se probó que un fallo del evento revierte también la reserva. El programador entrega los eventos a Usuarios después de confirmar la operación, con reintentos acotados y confirmación del identificador y origen. La [guía de avisos](../documentacion/ConfigurarAvisos.md) explica su configuración y revisión.

Las respuestas de error son JSON: 400 para datos inválidos, 401 para ausencia o invalidez de sesión, 403 para rol insuficiente o perfil inactivo, 404 para una reserva inexistente o ajena, 409 para versiones, estados o bloques en conflicto, y 503 si Usuarios o los datos no están disponibles.

## Configuración local

`configuracion-local.properties` está excluido de Git. La plantilla versionada es `configuracion-local.ejemplo.properties`. La conexión real usa Session pooler, SSL obligatorio y `conexion_reservas`, que solo tiene permisos sobre el esquema `reservas`. Las tablas se validan con Hibernate, sin generarlas ni modificarlas automáticamente.

La migración `20261204010416_preparar_conexion_reservas.sql` prepara esa identidad inicialmente sin contraseña y con `NOLOGIN`. El usuario ya la activó y configuró su contraseña local; la conexión real quedó verificada. Para reproducirlo en otro entorno, la activación y contraseña se configuran de forma privada, fuera de Git.

`CLAVE_SERVICIO_USUARIOS` debe coincidir con `CLAVE_INTERNA_RESERVAS` de Usuarios. Se generaron y sincronizaron claves aleatorias de 32 bytes en los dos archivos privados, sin incluirlas en el código. `CLAVE_INTERNA_FINANZAS` coincide con la clave de su cliente en Finanzas; la consulta interna entre ambos ya fue comprobada. Una copia en otro computador necesitará los archivos privados correspondientes o recrear estas claves coincidentes.

El cliente de Usuarios tiene tiempos de espera y no sigue redirecciones. Su dirección debe ser HTTPS o HTTP de localhost durante el desarrollo. Para despliegue se requieren HTTPS y restricción de red de las rutas internas. Si Usuarios no responde o no puede comprobarse el perfil, Reservas rechaza la operación sin escribir datos.

## Ejecutar los dos servicios

Con Java 17 y las configuraciones privadas completas, abre dos terminales desde la raíz del repositorio. Primero inicia Usuarios:

```powershell
Set-Location backend/servicio-usuarios
.\mvnw.cmd spring-boot:run
```

En otra terminal inicia Reservas:

```powershell
Set-Location backend/servicio-reservas
.\mvnw.cmd spring-boot:run
```

Mantén el directorio de trabajo en la carpeta del servicio para que encuentre su archivo privado. El inicio de sesión se hace en Usuarios, puerto 8081, y el token devuelto se envía a Reservas, puerto 8080, en `Authorization: Bearer TOKEN_DE_ACCESO`.

## Pruebas y resultados

La etapa de avisos añade 13 pruebas automáticas y 4 de PostgreSQL real a este servicio. El total automático actual es **44**. Las nuevas pruebas remotas se activan con `AVISOS_PROBAR_CONEXION_REAL=true` y `-Dtest=PruebasPersistenciaEntregas`; cubren confirmación, recuperación, agotamiento de intentos y reprogramación con el guion operativo. El escenario con los tres servicios comprobó una entrega real tras recuperar Usuarios y no dejó datos temporales.

- **31 pruebas automáticas correctas** de reglas, formularios, permisos, respuestas HTTP y cliente de Usuarios simulado.
- **6 pruebas reales de arranque y persistencia correctas**: salud, aislamiento del esquema, guardado de reserva con eventos, versiones, rechazo de bloque duplicado y reversión por fallo del evento.
- **3 pruebas entre microservicios correctas**, una por rol, con Usuarios y Reservas en ejecución y las cuentas reales de Auth. Verificaron autenticación, consulta de perfil por la API interna, listado, disponibilidad y rechazo de operaciones no permitidas. Las sesiones temporales se cerraron.

Las pruebas de persistencia se ejecutan en transacciones que se revierten. Las pruebas entre servicios solo consultan o envían solicitudes que deben rechazarse; no generan altas permanentes. Al finalizar se contaron cero solicitudes y cero eventos en el entorno de evaluación. El servidor temporal de Usuarios fue detenido.

Desde la carpeta de Reservas:

```powershell
# Pruebas automáticas y JAR; las pruebas remotas quedan desactivadas por defecto.
.\mvnw.cmd -B -ntp verify

# Arranque y persistencia reales contra el PostgreSQL configurado.
$env:RESERVAS_PROBAR_CONEXION_REAL = 'true'
.\mvnw.cmd -B -ntp verify
Remove-Item Env:RESERVAS_PROBAR_CONEXION_REAL

# Usuarios debe estar ejecutándose en USUARIOS_URL para esta prueba.
# Usa el archivo privado de cuentas de evaluación del servicio de Usuarios.
$env:RESERVAS_PROBAR_MICROSERVICIOS = 'true'
.\mvnw.cmd -B -ntp '-Dtest=PruebasMicroservicios' test
Remove-Item Env:RESERVAS_PROBAR_MICROSERVICIOS
```

Las restricciones y las versiones se comprobaron en PostgreSQL real; las pruebas todavía no ejecutan dos transacciones de aprobación simultáneas en conexiones distintas. Ese caso requiere un entorno de pruebas separado que permita confirmar y limpiar sus fixtures sin modificar datos de evaluación.

## Estado y siguientes etapas

Usuarios, Reservas y Finanzas están implementados y conectados, incluida la entrega de avisos. Android consume las APIs, dispone de almacenamiento local de consulta y consulta directamente la [API externa de feriados](../../documentacion/ApiFeriados.md). Los avisos de feriados no alteran las reglas de disponibilidad de este servicio. El registro público de Auth ya se verificó desactivado y el acceso por correo permanece habilitado.

Los asesores de Supabase completaron las revisiones y señalaron una configuración pendiente de Auth: la protección frente a contraseñas filtradas está desactivada. Se debe revisar su disponibilidad y configuración en el proyecto antes de habilitarla; no se contrataron servicios ni se cambiaron planes. [Detalle de la protección de contraseñas](https://supabase.com/docs/guides/auth/password-security#password-strength-and-leaked-password-protection).

Referencias: [conexión Spring Boot y Supabase](https://supabase.com/docs/guides/getting-started/quickstarts/spring-boot), [JPA y JDBC en una transacción](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/orm/jpa/JpaTransactionManager.html) y [contratos de arquitectura](../documentacion/ArquitecturaBackend.md).
