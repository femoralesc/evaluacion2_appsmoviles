# Resultados de registro y aprobación de vecinos

Fecha de comprobación: **14 de diciembre de 2026**, notebook del proyecto, Java 17 y Supabase existente. Se eligió el modo de evaluación sin confirmación de correo, con aprobación obligatoria de Directiva.

## Cambios y configuración comprobada

- Registro Android desde el acceso y revisión desde **Perfil → Solicitudes de vecinos** para Directiva.
- Nuevos perfiles con rol fijo `VECINO`, estado `PENDIENTE` y actividad deshabilitada.
- Aprobación y rechazo con responsable, fecha y control de versión. Rechazo con motivo obligatorio.
- Quinta migración aplicada: `20261214202335_agregar_aprobacion_vecinos.sql`. Las cuatro anteriores no se repitieron.
- Consulta pública de Auth: `disable_signup=false`, `mailer_autoconfirm=true`. No se necesita SMTP para esta evaluación.
- Las tres cuentas originales conservaron UUID, nombre, correo, rol y actividad; su huella agregada antes y después coincidió.

## Pruebas realizadas

| Comprobación | Resultado real |
| --- | --- |
| Suite de Usuarios con conexión, sesiones, avisos y registros reales habilitados | 108 casos: 107 correctos, 0 fallos, 0 errores, 1 optativo omitido |
| Alta completa contra Auth, HTTP y PostgreSQL, ejecutada aparte | 1 caso correcto; crea dos cuentas ficticias persistentes |
| Persistencia de registro con rollback | 5 casos correctos, incluidos datos de revisión y conflicto de versión |
| Integración de los tres servicios con las tres cuentas anteriores | 33 comprobaciones HTTP correctas; no crea reservas ni movimientos |
| Android, pruebas unitarias | 78 casos: 76 correctos, 0 fallos, 0 errores, 2 conexiones optativas omitidas |
| Android Lint | 0 errores, 42 advertencias |
| Compilación | JAR Usuarios, APK debug y APK evaluacion generados correctamente |
| Instalación y arranque del APK firmado en emulador | Correctos; conserva los datos de la instalación anterior |
| Firma | Certificado idéntico al APK anterior |

La suite completa y el alta optativa se ejecutaron por separado para no crear cuentas nuevas en cada comprobación rutinaria. La prueba completa de alta verificó:

1. Registro sin entrega de tokens a Android.
2. Bloqueo de una cuenta pendiente con contraseña correcta y error genérico con contraseña incorrecta.
3. Rechazo del acceso al perfil y a revisión usando un JWT obtenido directamente de Auth antes de la aprobación.
4. Listado y decisión por Directiva; rechazo del intento de autoaprobación de un Vecino.
5. Aprobación que conserva el rol Vecino y permite iniciar sesión.
6. Rechazo que mantiene el acceso bloqueado.
7. Conflicto `409` al repetir una decisión y persistencia de responsable, fecha y versión 1.
8. Repetición del registro que conserva la decisión anterior.

## Evidencia persistida

Estas son cuentas ficticias creadas por la prueba optativa, no cuentas originales ni personas reales:

| Usuario | UUID | Estado | Activo | Revisión |
| --- | --- | --- | --- | --- |
| `registro.aprobado.a68c048b` | `2fb8246f-b822-4bfe-8042-934a18bb89c0` | APROBADA | Sí | Directiva, versión 1 |
| `registro.rechazado.a68c048b` | `0b3fe957-a113-44b3-9e64-a5fa0f03ed70` | RECHAZADA | No | Directiva, versión 1 |

Las credenciales de prueba están únicamente en `.ejecucion-local/cuentas-registro-a68c048b.properties`, ignorado por Git. No se reproducen en esta guía. La evidencia se consulta con el SQL de [Registro de vecinos](RegistroVecinos.md).

## APK de la comprobación de registro: versión 1.1

Los datos y la huella de esta sección corresponden al APK 1.1 comprobado durante el registro. El mismo archivo entregable se actualizó después a **1.2-evaluacion**, código 3, para incorporar el logo. La versión y huella vigentes están en `entregables/apk/junta-vecinal-registro-vecinos.apk.json` y `.sha256`; la evidencia funcional anterior se conserva como historial.

- Archivo: `entregables/apk/junta-vecinal-registro-vecinos.apk`.
- Identificador: `com.example.juntavecinal_grupox.evaluacion`.
- Versión: `1.1-evaluacion`, código 2; Android mínimo API 24; no depurable.
- Conexión: `127.0.0.1` y puertos 8081, 8080 y 8082 mediante `adb reverse`.
- SHA-256: `5a368b1a64ba5e3912b9b9a19e4d6d52cc574b2e1cb46388eb03e3f789606af1`.
- Certificado SHA-256: `aeb89896245407743d81b02f28c533acb38aeded5f4548770e06db99def23ceb`.

El APK anterior `junta-vecinal-telefono.apk` conserva su huella original. No se creó otra clave de firma y la optimización selectiva de `evaluacion` sigue desactivada.

## Alcance y observaciones

El recorrido completo de alta, aprobación y rechazo se verificó mediante HTTP real y consulta de PostgreSQL. La instalación y el arranque se revisaron en el emulador; no se registra como realizada una prueba manual completa en teléfono físico.

La ampliación de pruebas encontró agotamiento de conexiones por contextos de Spring retenidos en la caché de pruebas. Se corrigió cerrando cada contexto real al finalizar su clase. La suite final pasó sin ampliar límites ni privilegios del proyecto.

La revisión de Supabase completó sus comprobaciones de seguridad, rendimiento y salud. Sigue señalando la advertencia previa de [protección contra contraseñas filtradas desactivada](https://supabase.com/docs/guides/auth/password-security#password-strength-and-leaked-password-protection). No se modificaron permisos de RLS ni se expusieron las tablas de negocio.

La reorganización posterior de Android está descrita en [Frontend Android](../frontend/LEEME.md). Este documento conserva los resultados de la etapa de registro; los cambios de aquella sesión quedaron preparados para revisión y publicación por el usuario.
