# Entrega de eventos y bandeja de avisos

Etapa verificada el 4 de diciembre de 2026. Reservas y Finanzas guardan sus eventos junto con la operación de negocio. Cada servicio entrega después sus propios eventos por HTTP a Usuarios, que registra los destinatarios y sus avisos en una sola transacción. Android ya consulta esta bandeja mediante la API; la guía de integración está en `documentacion/IntegrarAndroid.md` en la raíz del repositorio.

## Flujo de entrega

1. La reserva o el movimiento y su evento se confirman en la misma transacción local.
2. El programador del servicio emisor busca eventos vencidos y bloquea uno mediante `FOR UPDATE SKIP LOCKED`.
3. Envía `POST /interno/v1/avisos` a Usuarios con `X-Clave-Servicio`. El origen se deduce de esa clave, sin aceptarlo desde el cuerpo.
4. Usuarios comprueba el tipo y los datos. Inserta el evento recibido y los avisos para los perfiles activos que correspondan.
5. Usuarios devuelve `idEvento`, `origen` y `creado`. Responde 201 para una recepción nueva y 200 para una repetida con el mismo contenido.
6. El emisor comprueba el identificador y el origen de la confirmación. Solo entonces registra `entregado_en` e incrementa `intentos`.

Cada evento se procesa en una transacción independiente. Mientras espera la respuesta HTTP mantiene una conexión y el bloqueo de esa fila; los tiempos de espera del cliente HTTP son de 5 segundos para conectar y 10 segundos para leer. El lote procesa eventos secuencialmente. Otras instancias omiten filas bloqueadas. Si el proceso cae antes de confirmar su transacción, PostgreSQL la revierte y libera el bloqueo.

La entrega admite repeticiones. Si Usuarios recibe el evento pero su respuesta se pierde, el emisor lo reintentará. La clave `(origen, id_evento)` evita una segunda recepción; la comparación del tipo y el JSON almacenado rechaza reutilizar esa identidad con otro contenido mediante 409. El orden de las propiedades JSON no altera esa comparación. Los reintentos conservan los destinatarios resueltos en la primera recepción y no incorporan miembros nuevos de un rol. Una falla al crear cualquier aviso revierte también el evento recibido, permitiendo un reintento completo.

## Destinatarios

| Evento | Destinatarios activos |
| --- | --- |
| Reserva solicitada, editada o cancelada | Solicitante y Directiva |
| Reserva aprobada | Solicitante, quien aprobó y Tesorería |
| Reserva rechazada | Solicitante y quien rechazó |
| Pago registrado | Solicitante y quien registró |
| Movimiento manual registrado | Quien registró y Directiva |

Un perfil que coincide por identidad y por rol recibe un solo aviso. Los perfiles inexistentes o inactivos no reciben avisos. El emisor no puede incluir una lista de destinatarios. Reservas no puede emitir eventos financieros y Finanzas no puede emitir eventos de reservas. Los datos se validan antes de guardar el evento; los títulos financieros se miden en puntos de código para admitir los títulos Unicode válidos que genera Finanzas.

## Configuración

Las claves privadas existentes siguen sirviendo: `CLAVE_SERVICIO_USUARIOS` de cada emisor debe coincidir con su clave correspondiente en Usuarios. No se necesitan contraseñas, claves ni migraciones nuevas para esta etapa. Los esquemas privados y los permisos de los tres servicios se mantienen.

| Propiedad del emisor | Valor predeterminado |
| --- | --- |
| `avisos.entrega.habilitada` | `true`; puede sustituirse con `AVISOS_ENTREGA_HABILITADA` |
| `avisos.entrega.espera-inicial-ms` | 10000 |
| `avisos.entrega.intervalo-ms` | 5000 después de terminar el lote anterior |
| `avisos.entrega.lote` | Hasta 10 eventos por ciclo |
| `avisos.entrega.max-intentos` | 8 intentos por evento |
| `avisos.entrega.espera-base-segundos` | 5 |
| `avisos.entrega.espera-maxima-segundos` | 300 |

Un fallo conserva el evento sin `entregado_en`, incrementa `intentos` y programa una espera de 5, 10, 20, 40 segundos y así sucesivamente, limitada a 300. El programador lo volverá a consultar después de esa espera. Al alcanzar 8 intentos, el evento queda almacenado para revisión, fuera de la selección automática. Las pruebas transaccionales desactivan el programador para controlar cada entrega.

Las propiedades pueden establecerse como argumentos de Spring Boot. Para una ejecución sin envío automático:

```powershell
.\mvnw.cmd spring-boot:run '-Dspring-boot.run.arguments=--avisos.entrega.habilitada=false'
```

## Bandeja pública en Usuarios

Todas las rutas requieren un token de acceso válido y un perfil activo. El destinatario se obtiene del token. Se responde con `Cache-Control: no-store` y sin datos internos de entrega ni identidades de otros usuarios.

| Método | Ruta | Respuesta |
| --- | --- | --- |
| GET | `/api/v1/avisos?pagina=0&tamano=20&soloNoLeidos=false` | `elementos`, `pagina`, `tamano`, `totalElementos`, `noLeidos` |
| PATCH | `/api/v1/avisos/{id}/lectura` | Aviso propio actualizado; 404 si no existe o es ajeno |
| PATCH | `/api/v1/avisos/lectura` | `actualizados`: cantidad de avisos propios marcados |

Cada elemento contiene `id`, `titulo`, `mensaje`, `creadoEn` y `leidoEn`. La página comienza en cero y el tamaño admite de 1 a 100, con 20 por defecto. El orden es creación descendente y UUID como desempate. `totalElementos` respeta el filtro; `noLeidos` cuenta todos los avisos no leídos del usuario. Lista y conteos se consultan con una instantánea consistente.

Repetir la lectura individual conserva la fecha de la primera lectura. Marcar todos afecta únicamente a los propios avisos no leídos y devuelve cero cuando no hay cambios. Un perfil inactivo recibe 403. Esta bandeja se consulta por HTTP; no incluye notificaciones push.

## Revisión y reenvío

En el esquema del emisor consulta los eventos agotados; el ejemplo usa Reservas y el límite predeterminado de 8:

```sql
select id_evento, tipo, intentos, proximo_intento_en
from reservas.eventos_pendientes
where entregado_en is null and intentos >= 8
order by proximo_intento_en, id_evento;
```

Para Finanzas utiliza `finanzas.eventos_pendientes`. Ajusta el límite si cambiaste `max-intentos`. Los registros del servicio incluyen el identificador y número de intento, sin claves, tokens ni cuerpos privados.

Después de corregir la causa, utiliza [ReprogramarEventoReservas.sql](../supabase/operacion/ReprogramarEventoReservas.sql) o [ReprogramarEventoFinanzas.sql](../supabase/operacion/ReprogramarEventoFinanzas.sql). Sustituye el UUID nulo de ejemplo por el identificador revisado y ejecuta el archivo en el SQL Editor del entorno correspondiente. Solo reprograma una fila pendiente: pone `intentos=0` y `proximo_intento_en=now()`. No altera el identificador ni los datos del evento y no reprograma entregas ya confirmadas. Son herramientas de operación manual, no migraciones ni rutas públicas de Android.

## Verificación realizada

- **48 pruebas automáticas nuevas**: validación de los siete tipos de evento, destinatarios, seguridad HTTP, confirmaciones, lotes y espera progresiva. Los totales automáticos actuales son 63 en Usuarios, 44 en Reservas y 55 en Finanzas.
- **18 pruebas nuevas con PostgreSQL real**: 10 de recepción, bandejas, permisos, idempotencia y reversión en Usuarios; 4 de cola, reintentos y reprogramación por cada emisor. Sus datos se revierten en transacciones.
- **Escenario real con los tres servicios**: se crearon dos eventos identificados exclusivamente para la prueba. Usuarios permaneció inicialmente desconectado; Reservas y Finanzas conservaron sus eventos y luego completaron la entrega, con 8 y 9 intentos respectivamente usando límites y esperas de prueba. Las cuentas reales recibieron un aviso para Vecino, dos para Directiva y uno para Tesorería.
- La repetición del evento respondió 200 sin duplicados; cambiar su contenido respondió 409; emitirlo con la clave de otro origen respondió 403; marcar el aviso de otra persona respondió 404. La lectura propia y su repetición conservaron la primera fecha.
- Se cerraron las sesiones, se detuvieron únicamente los tres servidores auxiliares y se retiraron por UUID y marca exclusivos los dos eventos y sus cuatro avisos. Los conteos finales fueron cero avisos, cero eventos recibidos y cero eventos pendientes en ambos emisores; los tres perfiles originales permanecieron.

Desde cada carpeta de servicio, `mvnw.cmd verify` ejecuta las pruebas automáticas y genera su JAR sin requerir credenciales reales. Las pruebas remotas permanecen desactivadas por defecto. Para las nuevas pruebas de PostgreSQL, con la configuración privada completa:

```powershell
$env:AVISOS_PROBAR_CONEXION_REAL = 'true'

# Ejecutar desde backend/servicio-usuarios:
.\mvnw.cmd -B -ntp '-Dtest=PruebasPersistenciaAvisos' test

# Ejecutar desde backend/servicio-reservas y después backend/servicio-finanzas:
.\mvnw.cmd -B -ntp '-Dtest=PruebasPersistenciaEntregas' test

Remove-Item Env:AVISOS_PROBAR_CONEXION_REAL
```

El escenario con procesos externos fue una comprobación controlada adicional, no una prueba automática activada por `verify`. La carga con múltiples emisores simultáneos y las notificaciones push no se probaron en esta etapa. La consulta y lectura de la bandeja desde Android están integradas. Android también conserva una copia cifrada de consulta; marcar avisos como leídos requiere conexión. Consulta [Almacenamiento local](../../documentacion/AlmacenamientoLocal.md).
