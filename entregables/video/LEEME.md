# Video de evidencia del examen final

Archivo principal: [ExamenFinalJuntaVecinal.mp4](ExamenFinalJuntaVecinal.mp4).

Video complementario del equipo: [VideoEjemploPublicable.mp4](VideoEjemploPublicable.mp4), de 02:14, grabado en un teléfono Android. Esta copia no tiene audio; las escenas de registro e ingreso de credenciales se sustituyeron por rótulos breves y se ocultó el correo en la revisión de la cuenta. Los tiempos de edición y la huella del archivo se documentan en `EdicionVideoEquipo.json`.

El original `Video Ejemplo.mp4` contiene credenciales visibles y queda excluido mediante `.gitignore`. Se conserva únicamente como archivo privado local; no forma parte de la entrega para GitHub.

El video principal dura aproximadamente 05:53. Resolución: 1920 × 1080, 25 fotogramas por segundo, H.264 en MP4. Incluye rótulos en español dentro de la imagen y no tiene pista de audio. El archivo SRT contiene el mismo texto como subtítulos opcionales.

## Recorrido grabado

| Minuto | Contenido |
| --- | --- |
| 00:00 | Una comunidad conectada |
| 00:14 | Entorno de esta evidencia |
| 00:28 | Crear un vecino de prueba |
| 01:01 | Directiva revisa las cuentas |
| 01:38 | El vecino aprobado ya puede ingresar |
| 02:14 | Directiva revisa el arriendo |
| 02:34 | Tesorería registra el pago |
| 03:12 | El vecino consulta su reserva |
| 03:48 | Consulta sin conexión |
| 04:03 | Conexión restablecida |
| 04:16 | Los datos quedaron en Supabase |
| 04:28 | Comprobación SQL real en Supabase |
| 05:37 | Recorrido completo verificado |

## Entorno y método

Se grabó la aplicación real en un emulador Android, con la variante `debug` del código del proyecto (base `fbab65b`) y los servicios reales Usuarios (8081), Reservas (8080) y Finanzas (8082). El APK firmado de entrega permanece intacto.

El registro de vecino, las decisiones de Directiva, la solicitud de reserva, el registro del pago y la lectura de avisos se ejecutaron desde sus pantallas con una automatización de interfaz. Al cambiar de rol se autenticó contra la API real mediante el repositorio de acceso y se abrió la sesión normal de la aplicación; se omitió introducir las credenciales en pantalla. No se insertaron filas SQL para simular el recorrido.

El modo de evaluación permite correos ficticios sin confirmación por correo; la cuenta debe ser aprobada por Directiva. La reserva del 25/12/2026 a las 13:00 muestra la consulta de feriados de Chile mediante Nager.Date.

Para comprobar el caché se interrumpió la conexión del emulador con los tres puertos del backend. La aplicación recuperó sus datos locales cifrados en modo de consulta; después se restablecieron los puertos y se validaron los datos con el servidor.

La parte de base de datos utiliza un **visor local de consultas**, identificado en pantalla. Cada botón ejecutó un SELECT real en PostgreSQL de Supabase, mediante una conexión TLS con verificación del certificado. No se presenta ese visor como el panel administrativo de Supabase. Las credenciales permanecieron en el servidor local y fuera de los entregables.

## Resultados persistidos

| Comprobación | Resultado real |
| --- | --- |
| Vecino ficticio | `examen.vecino.202612142309` |
| Identidad de Supabase Auth | Existe, con el mismo UUID del perfil |
| Perfil | APROBADA, activo, rol VECINO; revisado por Directiva de evaluación |
| UUID del vecino | `08a31817-ff9d-460c-beb8-551fa6bb60ad` |
| Reserva | `1550ca9f-696a-4bea-8959-251d3487d6cf`, APROBADA |
| Motivo | Examen final - Taller vecinal 202612142309 |
| Fecha y bloque | 25/12/2026, 13:00 |
| Pago contable | `73d57a2a-ffb9-4112-84b4-3e95dd60f608`, INGRESO de $15.000 |
| Rol que registró el pago | TESORERIA |
| Avisos del vecino | 3; los 3 tienen fecha de lectura |
| Etapas de interfaz comprobadas | 8 de 8 correctas |

Los datos ficticios permanecen en el proyecto de Supabase. El ingreso de $15.000 es un asiento de evaluación, sin cobro ni transferencia bancaria. No acredita un pago real.

## Evidencias incluidas

- `ExamenFinalJuntaVecinal.mp4`: video listo para presentar.
- `VideoEjemploPublicable.mp4`: demostración complementaria del equipo en un teléfono, editada para ocultar los datos de acceso y sin audio.
- `EdicionVideoEquipo.json`: intervalos de la edición y huella SHA-256 de esa copia.
- `ExamenFinalJuntaVecinal.srt`: texto de los rótulos con tiempos.
- `Capitulos.json`: tiempos y explicaciones de cada sección.
- `ConsultasEvidencia.sql`: consultas de solo lectura, con los identificadores concretos de esta demostración.
- `ResultadosEvidencia.json`: resultados reales y fecha de cada consulta del visor.
- `PerfilAntesDeAprobacion.json`: perfil inicialmente PENDIENTE, inactivo y con versión 0.
- `ComprobacionCruzadaSupabase.json`: consulta independiente del conector Supabase; cruza Auth, perfil, reserva, pago y avisos.

Para repetir la comprobación ante el profesor, abre el proyecto existente en Supabase → SQL Editor y ejecuta los SELECT de `ConsultasEvidencia.sql`. No requieren recrear el proyecto ni aplicar migraciones.

La preparación, los archivos de credenciales, las capturas originales y la automatización temporal permanecen en `.ejecucion-local/`, excluida de Git. La entrega pública contiene el montaje y los resultados filtrados a esta cuenta ficticia.

SHA-256 del video:

`168dee95f8239a3624fa2e05b1048d6caae6210c3af5157fe3621f452ae2e837`
