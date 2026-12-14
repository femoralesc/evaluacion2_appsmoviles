# Registro y aprobación de vecinos

## Funcionamiento

Android permite solicitar una cuenta desde **Crear cuenta de vecino**, en el acceso. Solicita nombre completo, nombre de usuario, correo, contraseña de 12 a 128 caracteres y confirmación de contraseña. El servidor valida los datos, normaliza usuario y correo y asigna exclusivamente el rol `VECINO`.

Para esta evaluación se eligió **no confirmar el correo**. Se pueden usar direcciones ficticias con formato válido, como `vecino.demostracion@example.com`. Directiva comprueba la pertenencia a la comunidad. El correo ficticio no acredita identidad ni permite recuperar contraseñas. No se incorporó recuperación de contraseña a esta entrega.

Una cuenta nueva queda `PENDIENTE`, con `activo=false`. Directiva entra en **Perfil → Solicitudes de vecinos** y aprueba o rechaza. Rechazar exige un motivo de hasta 300 caracteres. La aprobación habilita el acceso; el rechazo mantiene la cuenta bloqueada. Se guardan responsable, fecha, motivo de rechazo y versión. Las decisiones son finales en esta interfaz.

El vecino puede intentar ingresar para conocer si sigue pendiente o fue rechazado. Ese estado solo se revela después de validar la contraseña. Las cuentas pendientes y rechazadas no reciben una sesión de la aplicación.

## Configuración de Supabase para evaluación

En el proyecto existente abre [Authentication → Sign In / Providers](https://supabase.com/dashboard/project/bimieguphmedidadaskc/auth/providers):

1. Activa **Allow new users to sign up** y guarda.
2. Abre **Email** y conserva **Enable Email provider** activado.
3. Desactiva **Confirm email** y guarda.

No hace falta SMTP en este modo. No cambies las claves de firma, las contraseñas de las conexiones ni los roles existentes. El conector disponible no permite modificar la configuración de Auth: estos ajustes se guardan en el panel. `backend/supabase/config.jsonc` reproduce este modo únicamente para desarrollo local.

Si más adelante se activa **Confirm email**, el flujo también lo admite: solicita el correo, el usuario abre el enlace y vuelve al formulario para **Completar solicitud**. Antes de eso no se crea el perfil pendiente. Habrá que configurar envío y redirección de correo. Supabase marca el correo como confirmado automáticamente cuando se desactiva la confirmación; esa marca no acredita posesión del correo en el modo de evaluación. [Referencia oficial](https://supabase.com/docs/guides/auth/general-configuration).

## Conexión entre capas

| Capa | Archivos principales | Responsabilidad |
| --- | --- | --- |
| Android, interfaz | `PantallaRegistroVecino.kt`, `PantallaRegistrosVecinos.kt`, `PantallaPerfil.kt` | Formulario, solicitudes y confirmación de decisiones |
| Android, presentación | `PrincipalViewModel.kt`, `EstadoAplicacion.kt` | Validación inicial, progreso, resultados y recarga |
| Android, datos | `RepositorioRegistros.kt`, `RepositorioAcceso.kt` | Registro público y revisión autenticada sin caché |
| Usuarios, HTTP | `ControladorRegistros.java` | Contrato validado y respuestas sin caché |
| Usuarios, lógica | `ServicioRegistros.java`, `ServicioRegistroPerfiles.java` | Alta Auth, identidad, perfil pendiente y revisión transaccional |
| Usuarios, seguridad | `ClienteAutenticacionSupabase.java`, `ServicioSesiones.java` | REST Auth y bloqueo de cuentas no aprobadas |
| PostgreSQL | `usuarios.perfiles` | Estado, actividad, auditoría de revisión y versión |

Usuarios primero intenta autenticar las credenciales del formulario para poder retomar registros interrumpidos. Si no son válidas, solicita el alta con la clave publicable existente. Cuando Auth entrega una sesión, valida su JWT y consulta `/auth/v1/user`; exige coincidencia de UUID y correo antes de crear el perfil.

El UUID devuelto por `signup` sin sesión se ignora porque Auth puede ocultar identidades existentes. Los metadatos editables de Auth no deciden roles. No se añade clave administrativa. Las contraseñas solo viajan al backend y Auth; no se guardan en perfiles, caché ni logs. Android las mantiene solo en memoria durante el formulario.

Auth y PostgreSQL no comparten transacción. Si Auth crea la cuenta y falla el perfil, repetir el formulario con las mismas credenciales permite completarlo. Si ya existe, devuelve su estado sin modificar nombre, usuario, rol ni una decisión anterior. Los tokens del registro se revocan al terminar y no se entregan a Android.

## API y permisos

| Método y ruta | Acceso | Contenido o resultado |
| --- | --- | --- |
| `POST /api/v1/registros` | Público, limitado por dirección | `nombre`, `nombreUsuario`, `correo`, `contrasena`; resultado `estado`, `mensaje`, `nombreUsuario` cuando corresponde |
| `GET /api/v1/registros?pagina=0` | Directiva activa | Hasta 20 pendientes; `elementos`, `pagina`, `hayMas` |
| `PATCH /api/v1/registros/{idUsuario}/decision` | Directiva activa | `estado`: `APROBADA` o `RECHAZADA`, `version`, `motivo` al rechazar |

El backend comprueba el rol y la actividad. Vecino y Tesorería no pueden listar ni revisar registros. Se rechazan campos desconocidos como `rol` o `activo`. Registro, acceso y renovación comparten el límite de 20 intentos por minuto y dirección.

`@Version` evita sobrescribir una decisión con datos antiguos: devuelve `409` y Android recarga. La lista no se guarda en caché y las decisiones requieren conexión. Reservas y Finanzas siguen consultando Usuarios; los perfiles pendientes o rechazados responden `activo=false`, incluso si se obtiene un JWT directamente de Auth.

## Migración y cuentas existentes

Se aplicó únicamente `20261214202335_agregar_aprobacion_vecinos.sql`. El archivo se generó con la CLI y se alineó con la versión asignada por el historial remoto. No se repitieron las cuatro migraciones anteriores.

Las cuentas existentes quedan aprobadas y conservan UUID, nombre, correo, rol y actividad. Las altas nuevas tienen por defecto `PENDIENTE` y `activo=false`. Las restricciones impiden actividad sin aprobación, pendientes con roles privilegiados, autorrevisión y rechazos sin motivo o responsable. Se conservan RLS y los permisos privados del servicio.

## Prueba manual

1. Inicia los servicios y ejecuta `herramientas/ComprobarBackend.ps1`.
2. Instala el APK actualizado. En USB conserva los tres `adb reverse`; en el emulador usa una compilación dirigida a `10.0.2.2`.
3. Abre **Crear cuenta de vecino**, completa los campos con datos ficticios y guarda la contraseña por un medio privado.
4. Envía: debe quedar pendiente y sin acceso. Con contraseña incorrecta el error debe ser genérico.
5. Ingresa con Directiva y abre **Perfil → Solicitudes de vecinos**. Actualiza y aprueba.
6. Cierra sesión e ingresa con la nueva cuenta: debe tener rol Vecino y poder solicitar una reserva.
7. Repite con otra cuenta y recházala indicando un motivo: debe seguir bloqueada.
8. Consulta la evidencia en Supabase sin seleccionar contraseñas ni datos de `auth.users`:

```sql
select p.nombre_usuario, p.nombre, p.rol, p.estado_registro,
       p.activo, p.creado_en, p.revisado_en,
       d.nombre_usuario as revisado_por, p.motivo_rechazo, p.version
from usuarios.perfiles p
left join usuarios.perfiles d on d.id_usuario = p.revisado_por
order by p.creado_en desc;
```

## Verificación automatizada

Usuarios prueba las dos configuraciones de correo, identidad, duplicados, reintentos, permisos, validación, límites y versiones. Android prueba registro sin sesión, validación, fallos de red, restricciones de navegación y versiones. Las pruebas reales de persistencia usan filas temporales y rollback; no crean cuentas Auth.

Desde `backend/servicio-usuarios`, con Java 17 y los archivos privados locales:

```powershell
./mvnw.cmd test
# Opcional: persistencia real con rollback y sesiones existentes.
$env:USUARIOS_PROBAR_REGISTROS_REALES='true'
$env:USUARIOS_PROBAR_SESIONES_REALES='true'
./mvnw.cmd test
```

Desde la raíz, con el JBR de Android Studio:

```powershell
./frontend/gradlew.bat -p frontend :app:testDebugUnitTest :app:lintDebug
```

La prueba de una cuenta nueva y la prueba visual deben registrarse por separado: los dobles de Auth y las transacciones revertidas no acreditan ese recorrido completo.

Los [resultados reales de esta implementación](ResultadosRegistroVecinos.md) incluyen el alta completa con dos cuentas ficticias y su evidencia persistida.
