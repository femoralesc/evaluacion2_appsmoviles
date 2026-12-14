# Almacenamiento local y caché de Android

Supabase conserva los datos oficiales y Spring Boot aplica permisos y reglas de negocio. Android guarda una copia privada de las consultas para poder revisarlas cuando la red no responde. Esta etapa no modifica tablas ni permisos de Supabase.

## Comportamiento de la aplicación

1. El primer acceso requiere conexión y credenciales válidas. La contraseña nunca se persiste.
2. Se guardan la sesión y las respuestas correctas de reservas, avisos, resúmenes mensuales, movimientos y estado de pago. Las páginas y meses se guardan por separado; solo están disponibles los que se hayan descargado.
3. Al reabrir la aplicación se restaura la sesión y se consulta el perfil vigente. Si la red falla, se permite consultar las copias que tengan como máximo 24 horas, siempre que la última validación de la sesión también esté dentro de ese plazo.
4. El aviso **Modo de consulta** muestra la fecha de la copia más antigua utilizada. Solicitar, editar, cancelar, aprobar, registrar movimientos, pagar y marcar avisos como leídos quedan deshabilitados. No existe una cola de escrituras automáticas.
5. Al recuperar la conexión, pulsa **Actualizar con conexión** o el icono de actualización. También se intenta actualizar al volver a primer plano. Se vuelve a validar el perfil y se sustituyen las consultas correctas por datos del servidor.
6. **Cerrar sesión** elimina la sesión, las copias, las claves de reintento y la clave de cifrado del dispositivo. Se intenta además el cierre remoto; si falla, se informa en el acceso. La eliminación local no depende de la respuesta del servidor.

Una consulta que nunca se descargó o cuya copia venció muestra que no hay datos guardados vigentes. No se transforma ese fallo en una lista vacía oficial ni en un saldo de cero. La disponibilidad de horarios siempre requiere conexión y no se guarda en caché.

El modo de consulta también se activa ante una indisponibilidad temporal de los servicios (502, 503 o 504). Los rechazos de permisos no se sustituyen por copias locales. Un perfil inactivo o una renovación de sesión rechazada retiran el acceso y eliminan la copia del dispositivo.

## Organización técnica

| Carpeta y clase | Responsabilidad |
| --- | --- |
| `model/ClaveCache`, `EntradaCache`, `EstadoCache`, `SesionGuardada` | Identidad de las copias, fechas y estado de persistencia |
| `repository/AlmacenamientoLocal` | Contrato de persistencia, sustituible en pruebas |
| `repository/BaseDatosLocal` | SQLite privado mediante `SQLiteOpenHelper`, esquema versión 2 |
| `repository/CifradoLocal` | AES de 256 bits con GCM y clave en Android Keystore |
| `repository/AlmacenamientoAndroid` | Transacciones, cifrado, separación de cuentas y límites |
| `repository/PoliticaCache` | Consultas admitidas y vigencia de 24 horas |
| `repository/RepositorioAcceso` | Restauración, validación remota, renovación y selección de red o caché |
| `viewmodel/FabricaPrincipalViewModel` | Construcción de los repositorios con el contexto de aplicación |
| `viewmodel/PrincipalViewModel` | Carga, modo de consulta y protección de acciones |
| `ui/componentes/AvisoCache` | Aviso Material 3, fecha y actualización |

SQLite es el almacenamiento local nativo; no se añadieron dependencias de Room. Las operaciones de persistencia y cifrado se ejecutan en `Dispatchers.IO` y se serializan con un `Mutex`. El ViewModel publica el estado mediante `StateFlow`.

## Datos guardados y protección

La base `junta_local.db` se crea dentro de `noBackupFilesDir`, en el espacio privado de la aplicación. Se deshabilitaron las copias de seguridad y se excluyeron explícitamente los dominios de datos de la transferencia y la copia en la nube de Android.

| Tabla | Contenido |
| --- | --- |
| `sesion` | Una sesión activa: tokens de acceso y renovación, perfil y última validación dentro de un contenido cifrado |
| `cache` | Respuesta JSON cifrada y fecha de actualización de cada consulta |
| `reintentos` | Operación, huella SHA-256 del contenido y UUID utilizado como `Idempotency-Key` |

El cifrado protege los contenidos de sesión y consultas; no cifra el archivo SQLite completo. Los identificadores, el rol, las rutas, las fechas y los metadatos de reintento están en columnas de la base privada. No se guardan contraseñas, claves PostgreSQL, claves administrativas de Supabase ni claves internas de los servicios.

Cada cifrado usa un IV aleatorio y autentica el contexto del registro. Una copia de una cuenta no puede descifrarse como otra entrada. La clave criptográfica pertenece al Keystore del dispositivo y no se incluye en el repositorio.

Las consultas se separan por una huella de las tres URL del backend, UUID de usuario, rol y ruta completa, incluidos mes y página. La identidad de la sesión se comprueba antes de guardar y recuperar datos, evitando que una respuesta tardía de la sesión anterior repueble la caché. Un cambio de servidor o un nuevo acceso descartan las copias anteriores; un cambio de rol retira las copias y el estado de presentación anterior.

Una sesión corrupta se elimina y requiere volver a ingresar. Un registro de caché que no se puede descifrar no se utiliza. Si el almacenamiento falla, se informa sin impedir las consultas remotas; un registro financiero que no pueda conservar su clave de reintento no se envía.

## Vigencia y límites

- Máximo 100 consultas guardadas, con 512 KiB por respuesta antes del cifrado.
- Al guardar se retiran las consultas más antiguas que exceden el límite y las vencidas respecto de la nueva fecha.
- Para leer sin conexión, tanto la copia como la validación del perfil deben tener una antigüedad máxima de 24 horas. Un reloj atrasado no amplía ese plazo.
- Las escrituras confirmadas invalidan las páginas guardadas y la interfaz vuelve a consultarlas.
- Una versión incompatible de este esquema de caché se descarta y se reconstruye; no contiene los originales del negocio.

Sin red no se puede conocer una revocación o cambio de rol ocurrido en el servidor después de la última validación. El acceso sin conexión es de consulta, limitado a ese plazo; las autorizaciones y las escrituras siempre requieren al backend. No se implementó una sincronización que combine ediciones sin conexión.

## Reintentos financieros

La misma operación y contenido conservan su `Idempotency-Key` aunque se reconstruyan los repositorios o se cierre el proceso. La clave se retira después de recibir confirmación y se conserva si el resultado es incierto. No se almacena el formulario ni se reenvía automáticamente: primero se actualiza con conexión y el usuario decide reintentar. Cerrar sesión elimina también estas claves.

## Pruebas reproducibles

Desde la raíz, con el JBR de Android Studio configurado como `JAVA_HOME`:

```powershell
.\frontend\gradlew.bat -p frontend :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Las pruebas unitarias cubren restauración, vencimiento, reloj atrasado, separación de cuentas y servidores, permisos, eliminación, invalidación, recuperación de red, bloqueo de escrituras y persistencia de reintentos. Las pruebas de cambios de sesión comprueban además que un cambio de rol retire reservas anteriores aunque falle la recarga.

Para verificar SQLite y Keystore en un emulador o dispositivo de pruebas:

```powershell
.\frontend\gradlew.bat -p frontend :app:connectedDebugAndroidTest `
  '-Pandroid.testInstrumentationRunnerArguments.class=com.example.juntavecinal_grupox.PruebasAlmacenamientoAndroid'
```

Son ocho casos con una base y una clave de prueba de nombre único: reapertura, ausencia de contenidos privados en texto, separación, respuesta tardía, contexto de cifrado, corrupción, reintentos, eliminación y límite de entradas. No usan la base habitual de la aplicación.

Para el recorrido de interfaz, detén antes cualquier proceso que ocupe 8080, 8081 y 8082. Inicia en una terminal el servidor simulado:

```powershell
python herramientas/ServidorPruebasAndroid.py --permitir-control
```

En otra terminal, con el emulador predeterminado y la configuración de desarrollo:

```powershell
.\frontend\gradlew.bat -p frontend :app:connectedDebugAndroidTest `
  '-Pandroid.testInstrumentationRunnerArguments.class=com.example.juntavecinal_grupox.PruebasCacheInterfaz' `
  '-Pandroid.testInstrumentationRunnerArguments.cacheSinConexion=true'
```

El escenario accede con una cuenta simulada, descarga reservas y avisos, corta las conexiones HTTP, reconstruye el ViewModel y los repositorios, verifica la copia y los botones bloqueados, cambia un dato en el servidor, reconecta y comprueba la actualización. Finalmente cierra sesión sin conexión y verifica que ya no se restaure. La reapertura real de SQLite se comprueba por separado en las ocho pruebas de almacenamiento. No se simula la terminación del proceso de Android en este recorrido.

Los controles de fallo solo se habilitan con `--permitir-control` en el servidor de pruebas, vinculado a localhost; no forman parte de Spring Boot ni del APK principal. El escenario se omite sin el argumento explícito. Detén el servidor con Ctrl+C al terminar. No utiliza Supabase ni crea datos de evaluación en la nube.

## Resultado de la verificación

El 4 de diciembre de 2026 se completaron 52 pruebas unitarias correctas (una adicional con servicios reales omitida por ser optativa), ocho pruebas de almacenamiento en Android 17 y los dos recorridos de interfaz: reservas y avisos, y recuperación sin conexión. `assembleDebug` y `lintDebug` finalizaron correctamente. Lint informó 38 advertencias y ningún error; entre las advertencias hay versiones de dependencias, recursos sin uso y comprobaciones de Lifecycle incompatibles con la versión de lint, que no se ejecutaron. Las pruebas de esta etapa utilizaron datos simulados y no modificaron Supabase.

## Referencias técnicas

- [SQLite en Android](https://developer.android.com/training/data-storage/sqlite).
- [Android Keystore](https://developer.android.com/privacy-and-security/keystore).
- [Copias de seguridad y exclusiones](https://developer.android.com/identity/data/autobackup).
