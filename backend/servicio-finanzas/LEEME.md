# Servicio de Finanzas

Aplicación Spring Boot 4.2.0 y Java 17, puerto local **8082**. Registra ingresos, gastos y pagos de reservas; entrega resúmenes mensuales y consulta el perfil en Usuarios antes de autorizar cada operación. Su conexión PostgreSQL usa únicamente el esquema `finanzas` de Supabase.

## Funcionalidad y permisos

| Operación | Vecino | Directiva | Tesorería |
| --- | --- | --- | --- |
| Resumen mensual agregado | Sí | Sí | Sí |
| Detalle de movimientos | No | Sí | Sí |
| Registrar ingresos, gastos y pagos | No | No | Sí |
| Consultar estado de pago de una reserva | Solo propia | Todas | Todas |

Los roles y la identidad proceden del perfil activo consultado en Usuarios y del token firmado por Supabase. El cliente no decide su rol ni el registrador. El resumen para Vecino contiene totales y categorías, sin movimientos ni identidades. El estado de pago solo devuelve `idReserva` y `pagada`; una reserva ajena para Vecino responde 404.

## Contratos HTTP

Todas las rutas requieren `Authorization: Bearer TOKEN_DE_ACCESO`. Cada alta requiere además `Idempotency-Key` con un UUID que el cliente debe conservar al reintentar la misma operación.

| Método | Ruta | Entrada o resultado |
| --- | --- | --- |
| POST | `/api/v1/movimientos` | Movimiento manual, sin vínculo con una reserva |
| POST | `/api/v1/reservas/{id}/pago` | Pago de una reserva aprobada |
| GET | `/api/v1/reservas/{id}/pago` | Estado de pago |
| GET | `/api/v1/finanzas/resumen?mes=2026-12` | Totales, saldo, categorías y permisos de presentación |
| GET | `/api/v1/movimientos?mes=2026-12&pagina=0&tamano=20` | Detalle paginado para Directiva y Tesorería |

Movimiento manual:

```json
{
  "titulo": "Agua de la sede",
  "categoria": "Servicios básicos",
  "montoEnPesos": 15000,
  "tipo": "GASTO"
}
```

Pago de reserva:

```json
{
  "montoEnPesos": 20000
}
```

Se aceptan importes enteros positivos representables como `long`. Los importes con decimales, los campos desconocidos y los datos inválidos responden 400. Los títulos admiten hasta 120 caracteres y las categorías hasta 80. El servidor fija la fecha de negocio en `America/Santiago`. El tipo manual admite `INGRESO` y `GASTO`.

El mes es obligatorio y usa `yyyy-MM`, con año entre 1900 y 9998. La página comienza en cero; el tamaño admite de 1 a 100 elementos, con 20 por defecto. La respuesta contiene `elementos`, `pagina`, `tamano` y `totalElementos`, ordenados por creación descendente y UUID como desempate. Los resúmenes suman el mes completo, independientemente de la paginación, usando `BigInteger` para evitar desbordamiento del total.

Una nueva alta responde 201. Repetir la misma clave por el mismo registrador y con el mismo contenido responde 200 y devuelve el movimiento anterior. Reutilizarla con otro contenido responde 409. Ni la clave interna de idempotencia ni su huella SHA-256 se devuelven en el movimiento público.

## Pagos y transacciones

Finanzas consulta `GET /interno/v1/reservas/{id}` en Reservas y exige estado `APROBADA`. El pago se registra como un ingreso, con categoría `Pago de arriendo` y título derivado del motivo. Una reserva inexistente responde 404 y una no aprobada, 409. Si no puede validarse el perfil o la reserva por indisponibilidad de otro servicio, responde 503 sin registrar el pago.

El índice único por `id_reserva` impide un segundo pago incluso con otra clave. La restricción única por registrador y clave, junto con `INSERT ... ON CONFLICT`, resuelve los reintentos. La huella distingue contenidos diferentes. En el registro contable, las consultas HTTP a dependencias ocurren antes de abrir la transacción de escritura.

JDBC guarda el movimiento y su evento pendiente en la misma transacción. Si falla cualquiera, ambos se revierten. Los eventos son `MOVIMIENTO_REGISTRADO` y `PAGO_REGISTRADO`. Su entrega posterior a Usuarios ya está implementada mediante un programador con reintentos y confirmación. El libro contable no ofrece modificación ni eliminación y su identidad PostgreSQL tampoco tiene esos permisos. La [guía de avisos](../documentacion/ConfigurarAvisos.md) detalla el proceso y los guiones para revisar y reprogramar eventos agotados.

Las reservas aprobadas son inmutables en esta versión, por lo que su aprobación no puede desaparecer entre la comprobación y el registro del pago. La arquitectura detalla esta decisión y sus límites. Este pago representa un registro contable, sin procesar tarjetas ni transferencias bancarias.

## Configuración privada

Desde la carpeta de este servicio, copia `configuracion-local.ejemplo.properties` como `configuracion-local.properties` y completa únicamente el archivo privado. El archivo privado y `target/` están excluidos de Git; la plantilla se versiona sin contraseñas ni claves reales.

| Variable | Uso |
| --- | --- |
| `FINANZAS_DB_URL` | Conexión JDBC al Session pooler con SSL |
| `FINANZAS_DB_USUARIO` | `conexion_finanzas.REFERENCIA_DEL_PROYECTO` |
| `FINANZAS_DB_CONTRASENA` | Contraseña privada de esa identidad |
| `SUPABASE_URL` | URL HTTPS para validar los tokens |
| `USUARIOS_URL` | Usuarios; por defecto `http://localhost:8081` |
| `RESERVAS_URL` | Reservas; por defecto `http://localhost:8080` |
| `CLAVE_SERVICIO_USUARIOS` | Debe coincidir con `CLAVE_INTERNA_FINANZAS` de Usuarios |
| `CLAVE_SERVICIO_RESERVAS` | Debe coincidir con `CLAVE_INTERNA_FINANZAS` de Reservas |

La migración `20261204013316_preparar_conexion_finanzas.sql` prepara la identidad inicialmente con `NOLOGIN`, sin contraseña. Ya está aplicada y la conexión de evaluación fue activada de forma privada. No contiene credenciales. En otro entorno debe provisionarse una identidad equivalente y mantener las claves de servicio coincidentes en ambos extremos.

Al arrancar se verifica el acceso al esquema propio y se rechaza una identidad con acceso a Usuarios o Reservas. No se genera ni modifica el esquema automáticamente. Los clientes HTTP tienen tiempos de espera y no siguen redirecciones; solo admiten HTTPS o HTTP de localhost para desarrollo. El despliegue debe usar HTTPS y restringir el acceso a las rutas internas. Las claves internas y contraseñas de PostgreSQL permanecen en el backend.

## Ejecución

Con Java 17, inicia Usuarios, Reservas y Finanzas en terminales separadas, cada una situada en la carpeta correspondiente:

```powershell
.\mvnw.cmd spring-boot:run
```

Mantén como directorio de trabajo la carpeta del servicio para cargar su configuración privada. La salud de Finanzas se consulta sin sesión en `http://localhost:8082/actuator/health`, sin detalles internos. El token de acceso obtenido en Usuarios sirve para los tres servicios.

## Pruebas

La etapa de avisos añade 13 pruebas automáticas y 4 de persistencia de la cola a este servicio; el total automático actual es **55**. Las nuevas pruebas remotas se ejecutan con `AVISOS_PROBAR_CONEXION_REAL=true` y `-Dtest=PruebasPersistenciaEntregas`. El escenario completo comprobó la entrega real de un evento financiero después de recuperar Usuarios, sus destinatarios y la ausencia de duplicados. Los datos temporales se retiraron.

Desde `backend/servicio-finanzas`:

```powershell
# Pruebas automáticas y generación del JAR; no requiere credenciales reales.
.\mvnw.cmd -B -ntp verify

# Persistencia real: requiere el archivo privado de conexión completo.
$env:FINANZAS_PROBAR_CONEXION_REAL = 'true'
.\mvnw.cmd -B -ntp '-Dtest=PruebasPersistenciaFinanzas' test
Remove-Item Env:FINANZAS_PROBAR_CONEXION_REAL

# Usuarios y Reservas deben estar ejecutándose en sus URL configuradas.
# Requiere ../servicio-usuarios/credenciales-evaluacion.properties privado.
$env:FINANZAS_PROBAR_MICROSERVICIOS = 'true'
.\mvnw.cmd -B -ntp '-Dtest=PruebasMicroserviciosFinanzas' test
Remove-Item Env:FINANZAS_PROBAR_MICROSERVICIOS
```

Las pruebas remotas se desactivan por defecto. Las pruebas de PostgreSQL revierten sus datos en transacciones, incluidos los movimientos y sus eventos. Las pruebas entre servicios usan las tres cuentas reales, consultan el resumen y los permisos, comprueban rechazos de escrituras y consultan una reserva inexistente en la API real de Reservas. Cierran las sesiones temporales y no registran pagos permanentes. El registro válido de un pago y el rechazo del duplicado se comprueban con PostgreSQL real y la respuesta de Reservas simulada; no se ha creado un pago completo por HTTP contra los tres servicios.

Resultados de la etapa inicial de Finanzas, anterior a la entrega de avisos: **42 pruebas automáticas correctas**, **10 pruebas de persistencia real correctas** y **3 pruebas entre microservicios correctas**, una por rol. `mvnw.cmd verify` terminó correctamente y generó `target/servicio-finanzas-0.0.1-SNAPSHOT.jar`. El conteo posterior de movimientos y eventos de Finanzas fue cero; los servidores auxiliares fueron detenidos.

Las comprobaciones de unicidad en PostgreSQL son transaccionales y secuenciales; no se ha ejecutado una prueba de carga con pagos simultáneos. La restricción única es la garantía frente a concurrencia.

## Estado y siguiente etapa

El registro contable, la validación de reservas para pagos, los resúmenes, las consultas de estado y la entrega de eventos a Usuarios están implementados. Android consume las APIs y conserva copias cifradas de consulta y claves de reintento; los pagos y movimientos requieren conexión. Consulta [Almacenamiento local](../../documentacion/AlmacenamientoLocal.md). Supabase mantiene pendiente la configuración de [protección frente a contraseñas filtradas](https://supabase.com/docs/guides/auth/password-security#password-strength-and-leaked-password-protection), según su revisión de seguridad.

Referencias: [arquitectura y permisos](../documentacion/ArquitecturaBackend.md), [base de datos y migraciones](../supabase/LEEME.md) y [conexiones a PostgreSQL en Supabase](https://supabase.com/docs/guides/database/connecting-to-postgres).
