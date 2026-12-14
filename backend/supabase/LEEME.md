# Base de datos de Junta Vecinal

> Ampliación final: se aplicó la quinta migración `20261214202335_agregar_aprobacion_vecinos.sql`, que conserva las cuentas existentes y añade aprobación de vecinos. La [guía de registro](../../documentacion/RegistroVecinos.md) describe el modo de evaluación acordado: altas permitidas, sin confirmación de correo y con aprobación de Directiva. Las menciones a registro desactivado de la entrega inicial se conservan como historial.

La migración inicial está aplicada al proyecto `junta-vecinal`, referencia `bimieguphmedidadaskc`. La carpeta `migrations/` es la fuente versionada del esquema de los tres servicios. El servicio de Usuarios ya conecta a PostgreSQL y las tres cuentas de evaluación están provisionadas, con sus sesiones reales verificadas. El registro público de Auth se verificó desactivado.

La segunda migración, `20261204000412_preparar_conexion_usuarios.sql`, prepara la identidad `conexion_usuarios` sin contraseña y sin permiso de inicio de sesión, limitada al esquema `usuarios`. La activación privada y la comprobación real están descritas en [Configurar Usuarios](../documentacion/ConfigurarServicioUsuarios.md).

La tercera migración, `20261204010416_preparar_conexion_reservas.sql`, prepara del mismo modo `conexion_reservas`, limitada al esquema `reservas`. El usuario activó ambas conexiones y sus pruebas reales verificaron el aislamiento entre esquemas. Las claves y contraseñas están en archivos privados excluidos de Git.

La cuarta migración, `20261204013316_preparar_conexion_finanzas.sql`, prepara `conexion_finanzas` con los mismos límites, exclusivamente para el esquema `finanzas`. También fue activada de forma privada. La conexión, las restricciones y las transacciones del servicio se comprobaron contra PostgreSQL real.

## Estructura creada

| Esquema | Tablas | Función |
| --- | --- | --- |
| `usuarios` | `perfiles`, `eventos_recibidos`, `avisos` | Perfiles, recepción idempotente de eventos y bandeja de avisos |
| `reservas` | `solicitudes`, `eventos_pendientes` | Solicitudes, disponibilidad y entrega pendiente de avisos |
| `finanzas` | `movimientos`, `eventos_pendientes` | Registro contable, pagos y entrega pendiente de avisos |

Las relaciones entre servicios se representan por UUID y se validarán mediante sus APIs. Las únicas claves foráneas están dentro de Usuarios: cada aviso pertenece a un perfil y a un evento recibido. No se agregaron usuarios ficticios ni contraseñas.

## Reglas incluidas

- Nombre de usuario normalizado de 3 a 50 caracteres; nombre de persona hasta 120 y correo de autenticación normalizado hasta 254. Roles: Vecino, Directiva y Tesorería.
- Motivo de reserva de 1 a 300 caracteres, fecha vigente al solicitar o aprobar y bloques iguales a los de Android.
- Las solicitudes comienzan pendientes. Una decisión no puede alterar los datos de la solicitud y los estados finales no se pueden modificar. El disparador incrementa `version` en cada actualización; Spring Boot deberá incluir la versión anterior en el criterio de escritura para detectar concurrencia.
- Un índice único parcial impide aprobar dos solicitudes de la misma fecha y hora.
- Los importes son pesos enteros positivos, almacenados como `bigint`. Título hasta 120 caracteres y categoría hasta 80.
- Un pago es un ingreso vinculado a una reserva. Otro índice único impide registrar dos pagos para la misma reserva.
- La clave de idempotencia es un UUID, único por registrador. `huella_solicitud` guarda un SHA-256 que Finanzas compara antes de devolver el resultado anterior en un reintento.
- Cada combinación de origen, evento y destinatario produce como máximo un aviso. La recepción del evento y la expansión de destinatarios deberán guardarse en una sola transacción en Usuarios.

Los permisos por persona, la creación conjunta de cada reserva o movimiento y su evento, y la comprobación de que una reserva esté aprobada antes de pagar están implementados en Spring Boot. Las referencias externas se consultan mediante APIs. La entrega de avisos, la recepción idempotente y la bandeja privada también están implementadas. La base de datos no sustituye esas comprobaciones.

## Acceso y seguridad

Las siete tablas tienen RLS habilitado. Los roles `rol_servicio_usuarios`, `rol_servicio_reservas` y `rol_servicio_finanzas` tienen permisos exclusivamente en su esquema; no son propietarios de las tablas, no inician sesión y no pueden omitir RLS. No se crearon credenciales.

Las políticas permiten al servicio acceder a sus datos; no son políticas por vecino. Las reglas por usuario se aplicarán en el backend después de validar el token y el perfil. `anon`, `authenticated` y `service_role` no reciben permisos en estos esquemas. Los movimientos financieros y los eventos recibidos no pueden actualizarse ni borrarse con los permisos de sus servicios.

El propietario administrativo de la base conserva acceso para migraciones. Las tres identidades de conexión heredan únicamente el rol del servicio correspondiente. La aplicación no utiliza la cuenta administrativa.

`config.jsonc` es configuración de desarrollo local, no una copia del proyecto remoto. Usa PostgreSQL 17, no expone los esquemas de negocio por la Data API y desactiva el registro público local. El ajuste remoto de registro público también se verificó desactivado mediante la API de configuración de Auth.

## Migraciones y GitHub

Se usó la CLI oficial fijada en `3.5.0` para inicializar esta carpeta y generar la primera migración. La aplicación remota se hizo mediante el plugin Supabase; el archivo local conserva la versión asignada por el historial remoto: `20261203232514_crear_esquemas_iniciales.sql`.

En la integración de GitHub configura **Working directory** como **`backend`**, porque contiene la carpeta `supabase/`. Comprueba que la rama de producción corresponda a `master`, la rama actual del repositorio. Esa configuración del panel aún no se ha verificado con las herramientas disponibles.

No ejecutes de nuevo el SQL inicial manualmente: ya está registrado en el historial. Guarda este archivo en Git sin cambiar su número de versión; las siguientes modificaciones deben ir en migraciones nuevas. Los tres servicios compartirán este historial de despliegue: no se ejecutará la misma migración también desde Flyway ni mediante generación automática de tablas de Hibernate.

Para crear la próxima migración desde la raíz del repositorio:

```powershell
npx.cmd --yes supabase@3.5.0 migration new nombre_del_cambio --workdir backend
```

Ese comando solo genera el archivo local; no despliega cambios. Antes de usar otros comandos consulta su ayuda: la CLI v3 distingue explícitamente operaciones locales y remotas. No es necesario instalarla globalmente ni ejecutar `login` para generar archivos.

## Verificación realizada

`pruebas/PruebasEsquemaInicial.sql` ejecutó **23 comprobaciones correctas** en el PostgreSQL remoto de desarrollo: altas válidas, normalización, roles, avisos duplicados, bloques y fechas inválidos, versión, aprobación duplicada, estados finales, cambio de solicitante, importes, doble pago, idempotencia, inmutabilidad contable, permisos declarados y RLS.

Las pruebas usan UUID aleatorios y terminan con `ROLLBACK`. Después se contó cada tabla y las siete quedaron con cero filas. Se verificó una migración registrada y RLS en todas las tablas.

El conector no permite asumir los roles recién creados mediante `SET ROLE`; la comprobación inicial usó los privilegios del catálogo. Después se probaron las conexiones reales de los tres servicios con identidades propias, sin ampliar sus permisos. Reservas comprobó versiones y reversión transaccional con datos temporales. Finanzas comprobó importes, doble pago, reintentos, sumas exactas, paginación, inmutabilidad contable y reversión conjunta de movimiento y evento. Los datos de estas pruebas se revierten; las pruebas de carga con aprobaciones y pagos simultáneos siguen pendientes.

La revisión inicial señaló índices aún sin uso, esperables en una base vacía; se revisarán con carga real antes de eliminarlos. [Detalle del aviso de índices sin uso](https://supabase.com/docs/guides/database/database-linter?lint=0005_unused_index). La revisión posterior señaló la protección contra contraseñas filtradas de Auth como desactivada; se debe revisar su disponibilidad y configuración en el proyecto. [Detalle de la protección de contraseñas](https://supabase.com/docs/guides/auth/password-security#password-strength-and-leaked-password-protection).

## Siguiente etapa

Comprobar la entrega en el teléfono físico. El [APK firmado](../../documentacion/InstalarApk.md) ya tiene su guía para la conexión USB. Android consume las APIs, dispone de almacenamiento local de consulta e integra la API de feriados sin cambiar las tablas de Supabase. Los tres servicios ya se conectan a PostgreSQL y se comprobó su comunicación con las cuentas reales, incluida la entrega de eventos y la bandeja de avisos. Esta etapa no requirió tablas ni permisos nuevos. Los guiones de `operacion/` reprograman únicamente un evento pendiente identificado por UUID; su uso y las pruebas están en [Configurar avisos](../documentacion/ConfigurarAvisos.md).

Fuentes: [integración con GitHub y directorio de trabajo](https://supabase.com/docs/guides/deployment/branching/github-integration), [roles PostgreSQL](https://supabase.com/docs/guides/database/postgres/roles) y [RLS](https://supabase.com/docs/guides/database/postgres/row-level-security).
