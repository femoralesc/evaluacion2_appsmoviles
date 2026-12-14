# Configurar Supabase Auth y el servicio de Usuarios

> Para la ampliación final consulta [Registro de vecinos](../../documentacion/RegistroVecinos.md): se acordó permitir altas sin confirmación por correo para evaluación y exigir aprobación de Directiva. Las instrucciones de desactivar el registro que siguen corresponden a la entrega anterior.

La cuenta de GitHub utilizada para entrar al panel de Supabase administra el proyecto. Las cuentas Vecino, Directiva y Tesorería de la aplicación se crean aparte en Supabase Auth.

El servicio y sus pruebas están preparados. La verificación inicial encontró el acceso por correo habilitado, una clave de firma ES256, cero cuentas de Auth y cero perfiles. El registro público remoto ya se verificó desactivado; las instrucciones de configuración se conservan para reproducir el entorno.

Los pasos 1 y 2 fueron completados por el usuario y la prueba de PostgreSQL real pasó. Las instrucciones se conservan para reproducir la configuración en otro entorno; no hace falta volver a cambiar la contraseña del entorno actual.

Las tres cuentas de evaluación están creadas y confirmadas. Sus perfiles están vinculados a los UUID reales de Auth, activos y con los roles correspondientes. Los tres casos de sesiones reales pasaron usando el archivo privado de evaluación: inicio, consulta de perfil y rol, renovación, cierre y rechazo de renovación tras el cierre. Se verificó `disable_signup=true`; el acceso por correo sigue habilitado.

## 1. Habilitar la conexión exclusiva de Usuarios

Abre el proyecto `junta-vecinal` en Supabase y entra en **SQL Editor**. Crea una consulta nueva y pega este comando, reemplazando `TU_NUEVA_CONTRASENA` por una contraseña nueva, larga y exclusiva para el servicio:

```sql
ALTER ROLE conexion_usuarios WITH LOGIN PASSWORD 'TU_NUEVA_CONTRASENA';
```

Ejecuta la consulta con **Run**. La identidad ya está creada por la migración y solo tiene permisos sobre Usuarios. No necesitas modificar ni repetir las migraciones. No guardes la consulta con la contraseña en Git ni la envíes al chat. Si la contraseña contiene una comilla simple, debes duplicarla dentro del literal SQL; puedes usar una contraseña aleatoria de 32 o más caracteres alfanuméricos para evitar errores al copiarla.

## 2. Completar el archivo local

Abre `backend/servicio-usuarios/configuracion-local.properties` en tu editor. En la línea siguiente sustituye únicamente el valor de ejemplo por la misma contraseña que acabas de asignar:

```properties
USUARIOS_DB_CONTRASENA=COMPLETAR_LOCALMENTE
```

Guarda el archivo. El host y el puerto ya están preparados:

```properties
USUARIOS_DB_URL=jdbc:postgresql://aws-0-us-west-2.pooler.supabase.com:5432/postgres?sslmode=require
USUARIOS_DB_USUARIO=conexion_usuarios.bimieguphmedidadaskc
```

La contraseña corresponde a `conexion_usuarios`. La clave publicable de Supabase ya está configurada y no reemplaza esa contraseña. No hace falta proporcionar una clave secreta administrativa al servicio.

Este archivo local está excluido de Git. Su plantilla `configuracion-local.ejemplo.properties` sí se versiona; no copies la contraseña real a la plantilla. En formato `.properties`, una barra invertida debe escribirse como `\\`.

Cuando termines, basta con informar que el archivo está configurado, sin copiar su contenido. Podremos ejecutar la prueba de PostgreSQL real indicada en el LEEME del servicio.

## 3. Ajustar Auth en el panel

En **Authentication**, abre la configuración de inicio de sesión/proveedores y desactiva la opción que permite que usuarios nuevos se registren públicamente. Mantén habilitado el acceso por correo y contraseña. No es necesario cambiar ni rotar la clave ES256 existente.

Este ajuste se hace en el panel porque las herramientas conectadas no ofrecen una operación de configuración de Auth. El `enable_signup=false` de `config.jsonc` afecta al entorno local y no prueba que el proyecto remoto ya tenga ese valor.

## 4. Crear las tres cuentas de evaluación

En **Authentication → Users**, utiliza la opción de agregar un usuario para crear tres cuentas, con correos distintos y contraseñas privadas distintas. Si la creación administrativa ofrece confirmar el correo automáticamente, úsala para estas cuentas de evaluación; si no, completa la confirmación de cada correo antes de probar el acceso.

| Nombre que usará la aplicación | Rol del perfil |
| --- | --- |
| `vecino` | `VECINO` |
| `directiva` | `DIRECTIVA` |
| `tesoreria` | `TESORERIA` |

Estos nombres pertenecen a `usuarios.perfiles`; Supabase Auth identifica la cuenta por su correo y UUID. Se consultaron los UUID reales y se registraron los perfiles con el script parametrizado `supabase/aprovisionamiento/RegistrarPerfilesEvaluacion.sql`. El script no guarda correos reales ni UUID del entorno en el repositorio y no sobrescribe roles de perfiles existentes. No se crearon contraseñas mediante inserciones SQL en `auth.users` ni se almacenaron en `usuarios.perfiles`.

## Contraseñas locales para la prueba de sesiones

Abre `backend/servicio-usuarios/credenciales-evaluacion.properties`. Completa cada valor con la contraseña que elegiste al crear esa cuenta en Auth:

```properties
EVALUACION_CONTRASENA_VECINO=COMPLETAR_LOCALMENTE
EVALUACION_CONTRASENA_DIRECTIVA=COMPLETAR_LOCALMENTE
EVALUACION_CONTRASENA_TESORERIA=COMPLETAR_LOCALMENTE
```

Escribe los valores sin comillas, guarda y avisa que está listo. No copies el contenido al chat ni a la plantilla `credenciales-evaluacion.ejemplo.properties`. El archivo completado está excluido de Git y se usa únicamente para las pruebas, no para iniciar el servicio normalmente.

Desde la carpeta del servicio, la prueba se activa de forma explícita:

```powershell
$env:USUARIOS_PROBAR_SESIONES_REALES = 'true'
.\mvnw.cmd -B -ntp '-Dtest=PruebasSesionesSupabase' test
Remove-Item Env:USUARIOS_PROBAR_SESIONES_REALES
```

La prueba verifica inicio, perfil y rol, renovación, cierre y rechazo de la renovación posterior al cierre para cada cuenta. No imprime contraseñas ni tokens y cierra las sesiones que crea. No debe ejecutarse concurrentemente con otra prueba que use las mismas cuentas.

## 5. Estado de verificación

Resultado de las comprobaciones:

1. Completado: la prueba de conexión real confirmó `conexion_usuarios`, sin acceso a Reservas o Finanzas, consulta JPA y respuestas HTTP esperadas.
2. Completado: los tres perfiles están registrados con los UUID reales de Auth, activos y con sus roles.
3. Completado: los tres roles pasaron las pruebas reales de inicio, perfil, renovación y cierre, sin imprimir ni guardar tokens en Git.
4. Completado: se verificó `disable_signup=true` y la correspondencia de roles y perfiles.

La integración del frontend Android se hará después de validar estos flujos.
