# Servicio de Usuarios

También implementa [registro de vecinos y aprobación por Directiva](../../documentacion/RegistroVecinos.md). Requiere la quinta migración y los ajustes de Auth descritos en esa guía. Las cuentas nuevas quedan bloqueadas hasta la aprobación.

Aplicación Spring Boot 4.2.0, Java 17 y Maven Wrapper. Su puerto local es `8081`. Implementa sesiones mediante Supabase Auth, perfiles mediante Spring Data JPA y recepción de eventos y bandeja de avisos mediante JDBC sobre su esquema privado.

## Rutas implementadas

| Método y ruta | Entrada | Resultado |
| --- | --- | --- |
| `POST /api/v1/sesiones` | `nombreUsuario`, `contrasena` | Tokens de acceso y renovación, vencimiento y perfil público |
| `POST /api/v1/sesiones/renovaciones` | `tokenRenovacion` | Ambos tokens actualizados y perfil activo |
| `DELETE /api/v1/sesiones/actual` | Token de acceso en `Authorization: Bearer ...` | 204; revoca la renovación de la sesión actual |
| `GET /api/v1/usuarios/actual` | Token de acceso | Perfil público; no incluye el correo de autenticación |
| `GET /interno/v1/usuarios/{id}/autorizacion` | `X-Clave-Servicio` | Identificador, nombre, rol y estado activo para Reservas o Finanzas |
| `POST /interno/v1/avisos` | `X-Clave-Servicio`; `idEvento`, `tipoEvento`, `datos` | Recepción transaccional; 201 nueva o 200 repetida |
| `GET /api/v1/avisos` | Token; `pagina`, `tamano`, `soloNoLeidos` opcionales | Bandeja propia y conteos |
| `PATCH /api/v1/avisos/{id}/lectura` | Token | Aviso propio leído; 404 para un aviso ajeno |
| `PATCH /api/v1/avisos/lectura` | Token | Cantidad de avisos propios marcados |
| `GET /actuator/health` | Sin credenciales | Estado del servicio y su conexión de datos, sin detalles privados |

Las rutas de avisos y su recepción idempotente están implementadas. La [guía de avisos](../documentacion/ConfigurarAvisos.md) detalla destinatarios, validación, reintentos y pruebas. Las cuentas se provisionan administrativamente: no existe registro público ni endpoint para asignarse roles.

Las tres cuentas de evaluación están confirmadas y vinculadas a los perfiles `vecino`, `directiva` y `tesoreria`. Los tres casos de sesiones reales pasaron: inicio, perfil y rol, renovación, cierre y rechazo de renovación posterior al cierre. El archivo privado `credenciales-evaluacion.properties` está excluido de Git. El registro público remoto se verificó desactivado y el acceso por correo permanece habilitado.

## Configuración privada

Consulta [la guía de configuración](../documentacion/ConfigurarServicioUsuarios.md) antes del primer arranque. El archivo `configuracion-local.properties` está excluido de Git; `configuracion-local.ejemplo.properties` es la plantilla versionada. También se pueden definir las mismas claves como variables de entorno.

La conexión comprobada usa el host Session pooler `aws-0-us-west-2.pooler.supabase.com:5432`, SSL obligatorio y el usuario `conexion_usuarios.bimieguphmedidadaskc`. La contraseña fue asignada y guardada localmente por el usuario. No se utiliza la contraseña administrativa de PostgreSQL para ejecutar el servicio.

El rol de conexión se prepara con la migración `20261204000412_preparar_conexion_usuarios.sql`: nace sin contraseña y con `NOLOGIN`, hereda únicamente los permisos de Usuarios y admite hasta tres conexiones. No tiene acceso a los esquemas de Reservas o Finanzas. Su activación con contraseña es una operación privada fuera del historial de migraciones.

## Compilación y ejecución

Desde PowerShell, en la carpeta de este servicio:

```powershell
$env:JAVA_HOME = 'C:\Users\Kain913\.jdks\ms-17.0.15'
.\mvnw.cmd -B -ntp verify
.\mvnw.cmd spring-boot:run
```

Mantén el directorio de trabajo en `backend/servicio-usuarios` para que se encuentre `configuracion-local.properties`. El primer comando ejecuta las pruebas automáticas y genera `target/servicio-usuarios-0.0.1-SNAPSHOT.jar`. El segundo requiere credenciales reales de PostgreSQL.

Hibernate usa `ddl-auto=validate`: verifica la estructura existente y no crea ni modifica tablas. Las migraciones permanecen centralizadas en `backend/supabase/`.

Para activar la prueba adicional que arranca el servicio con PostgreSQL real:

```powershell
$env:USUARIOS_PROBAR_CONEXION_REAL = 'true'
.\mvnw.cmd -B -ntp '-Dtest=PruebasConexionPostgreSQL' test
Remove-Item Env:USUARIOS_PROBAR_CONEXION_REAL
```

Esa prueba comprueba la identidad PostgreSQL, el aislamiento de esquemas, la consulta JPA, la salud HTTP y el rechazo de una consulta de perfil sin token. No inserta datos ni inicia sesiones de personas.

## Seguridad y errores

La aplicación valida firma ES256 o RS256 mediante las claves públicas de Supabase, emisor, audiencia `authenticated`, vencimiento e identificador UUID. No acepta firmas simétricas. El proyecto remoto ya publica una clave ES256. Las conexiones HTTP salientes tienen tiempos de espera y no siguen redirecciones.

El rol se obtiene del perfil PostgreSQL, no de un campo enviado por Android ni del claim `role` del token. Un perfil desactivado no puede iniciar sesión, renovar o consultar sus datos. Cerrar sesión revoca la renovación; el token de acceso puede conservar validez hasta su vencimiento, como establece Supabase Auth.

La API usa tokens en cabeceras y no utiliza cookies de sesión. Las respuestas de sesión y perfil no se almacenan en caché. Los DTO con contraseñas o tokens ocultan esos valores en `toString()`; los errores no devuelven cuerpos privados de Supabase, trazas ni cadenas de conexión.

El inicio y la renovación están limitados a veinte intentos por minuto y dirección IP, en memoria y con un máximo de diez mil direcciones activas. El filtro no confía en `X-Forwarded-For` enviado por el cliente. Esta versión supone una sola instancia; un despliegue con proxy o varias réplicas requerirá un límite compartido y configurar explícitamente qué proxies son de confianza. Los mensajes de usuario inexistente y contraseña incorrecta coinciden, aunque no se garantiza tiempo de respuesta idéntico.

Las claves internas de Reservas y Finanzas deben ser distintas, aleatorias y de al menos 32 caracteres. Si están vacías, las rutas internas rechazan el acceso. No se comparten con Android. Ya se configuraron en los archivos privados y se comprobaron las consultas de ambos servicios; en despliegue deberán protegerse además con HTTPS y restricción de red.

Se devuelven errores JSON con `codigo`, `mensaje`, `erroresCampos` e `idSeguimiento`: 400 para formularios inválidos, 401 para acceso o token inválido, 403 para perfil desactivado o permiso insuficiente, 404 para perfil ausente, 429 para demasiados intentos y 503 para indisponibilidad de Auth o datos.

## Verificación de esta etapa

La etapa de avisos eleva el total a **63 pruebas automáticas correctas**. Añade **10 pruebas transaccionales de PostgreSQL correctas**, activadas con `AVISOS_PROBAR_CONEXION_REAL=true` y `-Dtest=PruebasPersistenciaAvisos`. Se verificaron además las bandejas con las tres cuentas reales y la recepción de eventos de ambos emisores, incluyendo entregas repetidas, contenido alterado y lectura de avisos ajenos. Los datos temporales se retiraron y las sesiones se cerraron. La guía de avisos detalla el escenario completo y sus límites.

En la etapa inicial de Usuarios, la compilación y el empaquetado finalizaron correctamente. Se ejecutaron **41 pruebas automáticas correctas** y después **la prueba adicional de conexión real también pasó**, usando el archivo privado configurado por el usuario. Esa prueba sigue desactivada por defecto para no exigir credenciales remotas en cada compilación. Las pruebas cubren:

- Inicio de sesión, normalización del nombre, contraseña incorrecta y perfil inactivo.
- Identidad del token frente al perfil y lectura del rol desde PostgreSQL mediante dobles de prueba.
- Renovación, cierre y formato real de las solicitudes HTTP al proveedor simulado.
- Formularios, rutas públicas e internas, respuestas sin correo privado y fallos de datos.
- Límites de intentos, incluido el filtro HTTP.
- Tokens firmados criptográficamente y rechazo de firma, emisor, audiencia, identidad, algoritmo o vencimiento inválidos.

La conexión real comprobó la identidad `conexion_usuarios`, el acceso exclusivo al esquema `usuarios`, la consulta JPA, la respuesta HTTP de salud y el rechazo de una consulta de perfil sin token. Además, los tres casos de `PruebasSesionesSupabase` finalizaron sin errores ni omisiones, usando Auth, JWT y perfiles reales de cada rol. Cada caso cerró su sesión de prueba. Estas pruebas remotas permanecen desactivadas por defecto; las demás pruebas HTTP usan servicios simulados y las pruebas criptográficas usan claves efímeras y un servidor local.

Fuentes: [Supabase con Spring Boot](https://supabase.com/docs/guides/getting-started/quickstarts/spring-boot), [contrato REST de Auth](https://github.com/supabase/auth/blob/master/openapi.yaml), [validación JWT de Spring Security](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html) y [cierre de sesión](https://supabase.com/docs/guides/auth/signout).
