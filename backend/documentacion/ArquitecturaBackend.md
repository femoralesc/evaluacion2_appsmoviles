# Arquitectura del backend de Junta Vecinal

Fecha: 4 de diciembre de 2026.

Este documento define el backend por etapas. Usuarios implementa sesiones, perfiles y consulta interna de autorización. Reservas implementa solicitudes, disponibilidad, edición, cancelación y decisiones de Directiva. Finanzas implementa movimientos, pagos de reservas aprobadas, estado de pago y resúmenes mensuales. Los tres servicios usan identidades PostgreSQL separadas; las pruebas verifican persistencia y llamadas HTTP reales con las cuentas de evaluación. El registro público de Auth se verificó desactivado. La entrega de avisos y la bandeja en Usuarios están implementadas. Android consume las APIs y dispone de sesión y caché locales cifradas. El detalle y el alcance de las pruebas están en [Base de datos](../supabase/LEEME.md), [Usuarios](../servicio-usuarios/LEEME.md), [Reservas](../servicio-reservas/LEEME.md) y [Finanzas](../servicio-finanzas/LEEME.md).

## Separación de responsabilidades

Se implementaron tres aplicaciones Spring Boot independientes, cada una con su propio `pom.xml`, configuración, pruebas y conexión de datos. Un solo repositorio permite versionarlas juntas; cada servicio puede arrancar por separado.

| Servicio | Puerto local previsto | Responsabilidad | Datos propios en PostgreSQL |
| --- | --- | --- | --- |
| `servicio-usuarios` | 8081 | Sesiones, perfiles, roles y bandeja de avisos | Esquema `usuarios`: `perfiles`, `eventos_recibidos`, `avisos` |
| `servicio-reservas` | 8080 | Solicitudes, disponibilidad y decisiones de la directiva | Esquema `reservas`: `solicitudes`, `eventos_pendientes` |
| `servicio-finanzas` | 8082 | Ingresos, gastos, pagos de arriendo y resumen mensual | Esquema `finanzas`: `movimientos`, `eventos_pendientes` |

Los avisos se reúnen en Usuarios porque pertenecen a la bandeja de una persona. Reservas y Finanzas originan los eventos que producen esos avisos. No se creará un cuarto servicio para esa función en esta etapa.

```mermaid
flowchart LR
    A[Aplicación Android] --> U[Servicio de Usuarios]
    A --> R[Servicio de Reservas]
    A --> F[Servicio de Finanzas]
    U --> AU[Supabase Auth]
    R -->|Consulta de perfil y entrega de avisos| U
    F -->|Consulta de perfil y entrega de avisos| U
    F -->|Validación de reserva para pago| R
    U --> DU[(Esquema usuarios)]
    R --> DR[(Esquema reservas)]
    F --> DF[(Esquema finanzas)]
```

Los tres esquemas estarán inicialmente en el mismo proyecto PostgreSQL de Supabase. Cada servicio usará un usuario de base de datos con permisos exclusivamente sobre su esquema. No se harán consultas, escrituras ni claves foráneas entre esquemas de servicios; las referencias externas serán UUID y se comprobarán mediante APIs. Compartir la instancia simplifica el despliegue académico, aunque mantiene una dependencia común de disponibilidad.

Las rutas públicas usarán `/api/v1`; las llamadas entre servicios usarán `/interno/v1`. Android configurará las tres direcciones mediante su configuración de compilación. Una puerta de enlace y un registro de servicios quedan fuera de la primera implementación.

## Usuarios y autenticación

Se adopta Supabase Auth para verificar contraseñas, emitir y renovar tokens. El servicio de Usuarios mantiene el perfil y el rol del negocio; no guarda contraseñas. Cada perfil tiene `idUsuario` igual al identificador `sub` de Supabase Auth.

Se conservará el formulario actual de nombre de usuario y contraseña. Usuarios resolverá internamente el nombre normalizado a un correo de autenticación y enviará las credenciales a Supabase Auth por HTTPS. Ese correo no se devuelve como parte del perfil público. Los errores de usuario inexistente y contraseña incorrecta mostrarán el mismo mensaje; el acceso tendrá límites de intentos y no registrará contraseñas ni tokens en los logs.

La respuesta de sesión tendrá `tokenAcceso`, `tokenRenovacion`, `expiraEnSegundos` y el perfil público. La renovación respetará la rotación de tokens de Supabase y reemplazará el token guardado por Android. Cerrar sesión revocará la renovación y eliminará los tokens locales; un token de acceso ya emitido podrá ser válido hasta su vencimiento. La desactivación del perfil se comprobará en el servidor.

Cada servicio Spring Boot validará los tokens con Spring Security: firma asimétrica y claves públicas de Supabase, emisor, audiencia esperada y vencimiento. Después resolverá el perfil activo en Usuarios para comprobar el rol y la pertenencia de los recursos. La clave pública y el emisor se configurarán explícitamente; no se supondrá que existe descubrimiento automático del proveedor.

`VECINO`, `DIRECTIVA` y `TESORERIA` serán los roles de negocio. No se tomarán del cuerpo de una solicitud, de metadatos editables por el cliente ni del claim genérico `role` de Supabase. Si Usuarios no está disponible y no se puede comprobar el permiso, la operación responderá 503 sin modificar datos.

La primera entrega provisionó tres cuentas de evaluación mediante un procedimiento administrativo. La ampliación para la entrega final incorpora [registro de vecinos y revisión por Directiva](../../documentacion/RegistroVecinos.md). Las solicitudes crean exclusivamente Vecinos pendientes. Para evaluación se acordó desactivar la confirmación por correo, manteniendo la aprobación obligatoria de Directiva.

Esta decisión se apoya en la [autenticación por contraseña de Supabase](https://supabase.com/docs/guides/auth/passwords), sus [tokens JWT](https://supabase.com/docs/guides/auth/jwts) y la [validación JWT de Spring Security](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html). La distribución de responsabilidades es una decisión de este proyecto.

## Datos y reglas de negocio

| Entidad o dato | Campos principales previstos | Restricciones |
| --- | --- | --- |
| Perfil | `idUsuario`, `nombreUsuario`, `nombre`, `correoAutenticacion`, `rol`, `activo` | Nombre de usuario normalizado y único; correo de autenticación privado; roles fijos |
| Solicitud | `id`, `idSolicitante`, `nombreSolicitante`, `fecha`, `hora`, `motivo`, `estado`, `creadaEn`, `version` | Solicitante obtenido del token; nombre como copia informativa, nunca como criterio de autorización |
| Movimiento | `id`, `titulo`, `categoria`, `montoEnPesos`, `fecha`, `tipo`, `idReserva`, `idRegistrador`, `claveIdempotencia` | Pesos enteros positivos; `INGRESO` o `GASTO`; registrador derivado de la sesión |
| Aviso | `id`, `idEvento`, `origen`, `idDestinatario`, `titulo`, `mensaje`, `creadoEn`, `leidoEn` | Una entrega por evento, origen y destinatario; solo el destinatario puede leerlo o marcarlo |
| Evento pendiente | `idEvento`, `tipo`, `datos`, `creadoEn`, `intentos`, `proximoIntentoEn`, `entregadoEn` | Guardado en la misma transacción que la operación que lo origina |

Se utilizarán UUID, fechas ISO `yyyy-MM-dd`, horas `HH:mm` y marcas de tiempo UTC. Las fechas de negocio se interpretarán en `America/Santiago`; Android formateará su presentación en español. El importe viajará como número entero en JSON, y PostgreSQL lo almacenará como `bigint` con una restricción mayor que cero. El formato `15.000` pertenece a la entrada y presentación en Android.

Los bloques iniciales serán los existentes en el frontend: `09:00`, `11:00`, `13:00`, `15:00`, `16:00` y `18:30`. Para esta versión se reserva una sola sede y cada bloque dura una hora. El servidor validará fecha real no pasada, bloque permitido y motivo no vacío. Los límites de longitud se fijarán en los DTO y en las migraciones antes de implementar los formularios remotos.

### Estados de reserva

```mermaid
stateDiagram-v2
    [*] --> PENDIENTE: Solicitud del vecino
    PENDIENTE --> PENDIENTE: Edición del solicitante
    PENDIENTE --> CANCELADA: Cancelación del solicitante
    PENDIENTE --> APROBADA: Aprobación de la directiva
    PENDIENTE --> RECHAZADA: Rechazo de la directiva
```

`APROBADA`, `RECHAZADA` y `CANCELADA` serán estados finales en esta entrega. No se editarán ni cancelarán reservas aprobadas; esa ampliación exigiría definir devoluciones y coordinación con Finanzas.

Una aprobación exige que el bloque siga disponible. PostgreSQL garantizará como máximo una solicitud aprobada por fecha y hora mediante un índice único parcial. La comprobación de disponibilidad en Java mejora el mensaje de error, pero la restricción de la base de datos resuelve aprobaciones simultáneas. La edición o decisión utilizará la versión de la solicitud para detectar cambios concurrentes y responder 409.

### Pagos y movimientos

Un pago de arriendo será un movimiento de tipo `INGRESO` con `idReserva`. No habrá una segunda tabla de pagos duplicando ese importe. Solo Tesorería podrá registrarlo, para una reserva aprobada y una sola vez. Los movimientos manuales no aceptarán `idReserva`; deberán usar el endpoint específico de pagos para esa relación.

Finanzas mantendrá una restricción única sobre `idReserva` cuando no sea nulo y una restricción que exija `INGRESO` para esos registros. Cada alta financiera requerirá `Idempotency-Key` con formato UUID, única por registrador: repetir la misma clave y el mismo contenido devolverá el resultado anterior; reutilizarla con otro contenido producirá 409. Se guardará una huella SHA-256 del contenido canónico para comparar reintentos. Claves distintas tampoco permitirán pagar dos veces la misma reserva.

No se almacenará un booleano `pagada` en Reservas. Finanzas será la fuente del estado de pago y Android combinará las respuestas por `idReserva`. El pago representa registro contable por Tesorería; no procesa tarjetas ni transferencias bancarias.

## Permisos

| Acción | Vecino | Directiva | Tesorería |
| --- | --- | --- | --- |
| Consultar perfil y avisos propios | Sí | Sí | Sí |
| Consultar reservas | Propias | Todas | Todas |
| Consultar bloques ocupados sin datos personales | Sí | Sí | Sí |
| Solicitar una reserva | Sí | No | No |
| Editar o cancelar una solicitud pendiente | Solo propia | No | No |
| Aprobar o rechazar una solicitud pendiente | No | Sí | No |
| Consultar resumen financiero agregado | Sí | Sí | Sí |
| Consultar detalle financiero | No | Sí | Sí |
| Registrar movimientos o pagos | No | No | Sí |
| Consultar si una reserva tiene pago | Solo propia | Sí | Sí |

Los permisos se comprobarán en cada servicio, aunque Android también oculte las acciones. El resumen para vecinos contendrá totales y categorías agregadas, sin títulos de movimientos ni identificadores personales. La consulta de pago para vecinos devolverá solo `idReserva` y `pagada` después de comprobar la pertenencia de la reserva.

## Contratos HTTP iniciales

Las rutas de los tres servicios y de avisos están implementadas; sus LEEME y la guía de avisos detallan los contratos y verificaciones. Todas las rutas públicas exigen sesión salvo crear y renovar una sesión. La salud está en `/actuator/health` sin detalles privados.

| Servicio | Método y ruta | Uso |
| --- | --- | --- |
| Usuarios | `POST /api/v1/sesiones` | Autenticar `nombreUsuario` y `contrasena` |
| Usuarios | `POST /api/v1/sesiones/renovaciones` | Renovar mediante `tokenRenovacion` |
| Usuarios | `DELETE /api/v1/sesiones/actual` | Cerrar la sesión autenticada |
| Usuarios | `GET /api/v1/usuarios/actual` | Obtener el perfil público propio |
| Usuarios | `GET /api/v1/avisos` | Listar los avisos propios con paginación |
| Usuarios | `PATCH /api/v1/avisos/{id}/lectura` | Marcar un aviso propio como leído |
| Usuarios | `PATCH /api/v1/avisos/lectura` | Marcar todos los avisos propios como leídos |
| Reservas | `GET /api/v1/reservas` | Listar según permisos con paginación |
| Reservas | `GET /api/v1/disponibilidad?fecha=yyyy-MM-dd` | Consultar bloques y disponibilidad |
| Reservas | `POST /api/v1/reservas` | Solicitar con `fecha`, `hora` y `motivo` |
| Reservas | `PUT /api/v1/reservas/{id}` | Editar fecha, hora y motivo de una solicitud pendiente propia; incluir `version` |
| Reservas | `PATCH /api/v1/reservas/{id}/cancelacion` | Cancelar solicitud pendiente propia; incluir `version` |
| Reservas | `PATCH /api/v1/reservas/{id}/estado` | Directiva envía `APROBADA` o `RECHAZADA` y `version` |
| Finanzas | `GET /api/v1/finanzas/resumen?mes=yyyy-MM` | Obtener el resumen mensual autorizado |
| Finanzas | `GET /api/v1/movimientos?mes=yyyy-MM` | Obtener detalle para Directiva o Tesorería con paginación |
| Finanzas | `POST /api/v1/movimientos` | Registrar `titulo`, `categoria`, `montoEnPesos`, `tipo`; fecha asignada por el servidor |
| Finanzas | `GET /api/v1/reservas/{id}/pago` | Consultar el estado de pago según pertenencia y rol |
| Finanzas | `POST /api/v1/reservas/{id}/pago` | Registrar el pago con `montoEnPesos` e `Idempotency-Key` |

Las listas usarán `pagina` desde cero y `tamano` entre 1 y 100, con valor por defecto 20. Las respuestas incluirán `elementos`, `pagina`, `tamano` y `totalElementos`. Se ordenarán por fecha de creación descendente y UUID como desempate. El resumen mensual agregará todos los movimientos del mes, no solo una página.

Al crear recursos se responderá 201; las lecturas y modificaciones con representación, 200; el cierre de sesión, 204. Errores: 400 para datos inválidos, 401 para sesión inválida, 403 para rol insuficiente, 404 para recursos inexistentes o ajenos cuando corresponda ocultarlos, 409 para conflictos y 503 para dependencias no disponibles. Se usará un cuerpo común con `codigo`, `mensaje`, `erroresCampos` e `idSeguimiento`, sin trazas internas ni credenciales.

## Comunicación entre servicios

| Ruta interna | Consumidor autorizado | Datos mínimos |
| --- | --- | --- |
| Usuarios: `GET /interno/v1/usuarios/{id}/autorizacion` | Reservas y Finanzas | `idUsuario`, `nombre`, `rol`, `activo` |
| Usuarios: `POST /interno/v1/avisos` | Reservas y Finanzas | `idEvento`, `tipoEvento` y datos del evento; Usuarios decide destinatarios |
| Reservas: `GET /interno/v1/reservas/{id}` | Finanzas | `id`, `idSolicitante`, `motivo`, `fecha`, `hora`, `estado` |

Las llamadas internas tendrán identidad de servicio mediante una clave aleatoria diferente por consumidor, almacenada en variables de entorno y enviada en `X-Clave-Servicio`. Cada ruta verificará qué servicio llama y qué operación tiene permitida. Es una solución acotada a esta entrega; no se reutilizarán claves administrativas de Supabase ni se enviarán estas claves a Android. En despliegue se usarán HTTPS y restricción de red para las rutas internas; la ruta `/interno` por sí sola no protege nada.

Las llamadas tendrán tiempo de espera y errores controlados. Solo las consultas y entregas idempotentes tendrán reintentos automáticos acotados. Las escrituras que provienen de Android se resolverán con claves de idempotencia y restricciones de datos.

### Flujo de registro de pago

1. Tesorería envía un pago a Finanzas con token de acceso, importe e `Idempotency-Key`.
2. Finanzas valida el token y consulta en Usuarios que el perfil esté activo y tenga el rol Tesorería.
3. Finanzas consulta la reserva mediante la API interna de Reservas; verifica que exista y esté aprobada. Ante indisponibilidad no registra nada y devuelve 503.
4. En una transacción local, Finanzas guarda el ingreso y su evento pendiente. La unicidad por reserva y clave resuelve solicitudes simultáneas o reintentos.
5. Finanzas confirma el pago al cliente. Un proceso de entrega envía posteriormente el evento a Usuarios.
6. Usuarios registra los avisos del solicitante y de quien registró el pago, descartando entregas repetidas del mismo evento.

No se necesita una transacción que abarque los tres servicios: una reserva aprobada no puede cambiar de estado en esta versión y el pago es propiedad exclusiva de Finanzas. Una futura cancelación de reservas aprobadas requeriría revisar este flujo antes de habilitarse.

### Entrega de avisos

Reservas y Finanzas guardan sus eventos pendientes junto con la operación de negocio. Después de confirmar la transacción, un proceso programado los envía por HTTP a Usuarios y reintenta los fallidos con espera progresiva. Los eventos agotados quedan registrados para revisión y reenvío; un fallo de avisos no revierte una reserva o un pago ya confirmado. La guía [Configurar avisos](ConfigurarAvisos.md) describe bloqueos, límites, operación y pruebas reales.

| Evento | Destinatarios |
| --- | --- |
| Reserva solicitada, editada o cancelada | Solicitante y perfiles activos de Directiva |
| Reserva aprobada | Solicitante, quien aprobó y perfiles activos de Tesorería |
| Reserva rechazada | Solicitante y quien rechazó |
| Pago registrado | Solicitante y quien registró |
| Movimiento manual registrado | Quien registró y perfiles activos de Directiva |

Usuarios resuelve y persiste los destinatarios en la primera recepción válida del evento; los reintentos no vuelven a expandir la lista. La bandeja se actualiza al consultar la API; las notificaciones push quedan fuera de esta entrega. Los avisos pueden aparecer después de la operación por esta entrega diferida.

## Relación con Android y la API externa

`RepositorioAcceso` consume Usuarios y `RepositorioAvisos` su API de bandeja. `RepositorioJuntaVecinal` consume Reservas y Finanzas. El ViewModel mantiene el estado de carga, guardado, datos y errores; las reglas y los permisos definitivos permanecen en el backend. La guía [Integrar Android](../../documentacion/IntegrarAndroid.md) detalla configuración y pruebas.

La propiedad de una reserva se comprueba por `idSolicitante`. Android consulta pagos en Finanzas al mostrar reservas, sin depender de la lista de movimientos. La sesión y las consultas se guardan cifradas en SQLite privado; las copias vigentes permiten consultar sin conexión y bloquean escrituras. Los datos oficiales permanecen en Supabase. Consulta [Almacenamiento local](../../documentacion/AlmacenamientoLocal.md).

Android consulta directamente la API externa de Nager.Date para mostrar feriados de Chile al seleccionar una fecha. El cliente y la reutilización de respuestas viven en `repository/`, su estado en el ViewModel y su presentación en `ui/`. Un feriado es informativo y no bloquea reservas; se distingue el alcance nacional del regional. Esta integración es independiente de Supabase Auth y no requiere modificar Spring Boot. La [guía de feriados](../../documentacion/ApiFeriados.md) describe el contrato y las pruebas.

## Pruebas previstas

| Área | Casos mínimos |
| --- | --- |
| Usuarios | Credenciales erróneas; perfil inactivo; usuario ajeno no puede leer avisos; eventos repetidos no duplican avisos |
| Seguridad | Token vencido o con firma, audiencia o emisor incorrectos; manipular el rol o identificador en el cuerpo no otorga permisos; claves internas incorrectas |
| Reservas | Solicitante por UUID; fecha o bloque inválidos; edición ajena; estados finales; dos aprobaciones simultáneas del mismo bloque |
| Finanzas | Importe inválido; usuario sin permiso; reserva no aprobada; doble pago concurrente; reintentos con igual y distinto contenido; resumen sin datos privados para Vecino |
| Dependencias | Usuarios o Reservas no disponibles; pago no se registra si no puede validarse; entrega de avisos se recupera tras un fallo |
| Persistencia | Restricciones e índices ejecutados sobre PostgreSQL de pruebas, separado de los datos de evaluación |

Las reglas puras tendrán pruebas unitarias. Las rutas tendrán pruebas HTTP y los índices, transacciones y concurrencia tendrán pruebas de integración con PostgreSQL; una base en memoria no sustituirá esos casos. La prueba de salud existente sigue siendo una comprobación inicial y no cubre estas reglas.

## Orden de implementación

1. Diseño inicial: este documento fija los tres servicios, la propiedad de datos, los permisos y los flujos.
2. Crear el proyecto de Supabase, configurar Auth y las conexiones; preparar esquemas, usuarios de base de datos y migraciones por servicio.
3. Crear Usuarios e implementar sesión, validación de perfil y permisos. Provisionar cuentas de evaluación.
4. Implementar Reservas y comprobar disponibilidad, estados y concurrencia.
5. Crear Finanzas, conectar la validación de reservas e implementar pagos y resúmenes.
6. Entrega fiable y bandeja de avisos implementadas; Android consume las APIs y dispone de almacenamiento local con modo de consulta.
7. API externa de feriados integrada en Android y APK de evaluación firmado; completar la comprobación de entrega en el teléfono físico y la evidencia operativa.

El proyecto Android está organizado en [frontend/](../../frontend/LEEME.md), separado de los servicios de `backend/`. La reorganización conserva los servicios, sus archivos privados y el historial de migraciones existente.
