# Junta Vecinal — entrega final del proyecto

<img src="identidad/logo-junta-vecinal-v1.png" alt="Logo de Junta Vecinal: una comunidad bajo el techo de su sede" width="180">

**Aplicación Android para la gestión de la sede comunitaria de la Población Zaror.** Integra registro y aprobación de vecinos, solicitudes de arriendo, gestión financiera y avisos, con tres microservicios Spring Boot y persistencia en Supabase.

Este documento reúne la explicación funcional y técnica, las instrucciones para ejecutar la entrega y las evidencias que permiten evaluarla. Está preparado para leerlo sin conocer las conversaciones de desarrollo.

| Dato de la entrega | Referencia |
| --- | --- |
| Fecha de esta guía | 15 de diciembre de 2026 |
| Repositorio | [evaluacion2_appsmoviles](https://github.com/femoralesc/evaluacion2_appsmoviles) |
| Base de código y evidencias revisada | Commit `149eb2e`, posterior a la reorganización `fbab65b` |
| Aplicación vigente para instalar | [junta-vecinal-registro-vecinos.apk](apk/junta-vecinal-registro-vecinos.apk) |
| Versión de la aplicación | `1.2-evaluacion`, código de versión `3` |
| Android mínimo declarado | Android 7.0 / API 24 |
| Modalidad de la entrega | Backend en el computador; Auth y PostgreSQL en Supabase; teléfono por USB o emulador |
| Video principal | [Demostración completa, 05:53](video/ExamenFinalJuntaVecinal.mp4) |
| Video del equipo en teléfono | [Copia publicable, 02:14](video/VideoEjemploPublicable.mp4) |
| Comprobaciones de base de datos | [Consultas SQL](video/ConsultasEvidencia.sql) y [resultados registrados](video/ResultadosEvidencia.json) |

> **Para evaluar rápidamente:** revise primero el video principal, instale el APK indicado y siga las secciones de instalación y recorrido de evaluación. Para revisar la implementación, consulte la arquitectura, los archivos de código enlazados y las reglas de cada módulo.
>
> El APK necesita los servicios Spring Boot para operar con datos nuevos. Descargar el repositorio o instalar la aplicación no inicia automáticamente el backend. Los archivos privados se entregan por un canal separado; este README no contiene contraseñas ni claves.

## Contenido

1. [Contexto y objetivos](#1-contexto-y-objetivos)
2. [Alcance funcional y perfiles](#2-alcance-funcional-y-perfiles)
3. [Archivos de la entrega](#3-archivos-de-la-entrega)
4. [Tecnologías y versiones](#4-tecnologías-y-versiones)
5. [Arquitectura e integración](#5-arquitectura-e-integración)
6. [Organización del repositorio](#6-organización-del-repositorio)
7. [Frontend Android y explicación del código](#7-frontend-android-y-explicación-del-código)
8. [Backend Spring Boot y reglas de negocio](#8-backend-spring-boot-y-reglas-de-negocio)
9. [Supabase y modelo de datos](#9-supabase-y-modelo-de-datos)
10. [API externa de feriados](#10-api-externa-de-feriados)
11. [Sesión, almacenamiento local y caché](#11-sesión-almacenamiento-local-y-caché)
12. [Seguridad y protección de credenciales](#12-seguridad-y-protección-de-credenciales)
13. [Preparar y ejecutar el backend](#13-preparar-y-ejecutar-el-backend)
14. [Instalar y conectar Android](#14-instalar-y-conectar-android)
15. [Compilar el frontend y conservar la firma](#15-compilar-el-frontend-y-conservar-la-firma)
16. [Recorrido de evaluación para el profesor](#16-recorrido-de-evaluación-para-el-profesor)
17. [Comprobar la persistencia con SQL](#17-comprobar-la-persistencia-con-sql)
18. [Pruebas y resultados registrados](#18-pruebas-y-resultados-registrados)
19. [Videos y alcance de las evidencias](#19-videos-y-alcance-de-las-evidencias)
20. [Problemas frecuentes](#20-problemas-frecuentes)
21. [Evolución del proyecto y límites de esta entrega](#21-evolución-del-proyecto-y-límites-de-esta-entrega)
22. [Documentación y ruta sugerida de lectura](#22-documentación-y-ruta-sugerida-de-lectura)

## 1. Contexto y objetivos

La aplicación reúne tareas que una junta vecinal necesita coordinar entre vecinos, Directiva y Tesorería: solicitar la sede, decidir qué solicitudes se autorizan, registrar ingresos y gastos y comunicar los resultados a las personas involucradas.

El proyecto aborda la relación entre esas tareas. Una solicitud pertenece a un vecino identificado; su aprobación habilita el registro del pago; el pago produce un movimiento contable asociado a esa reserva; y los cambios generan avisos que el vecino puede consultar. Los datos deben mantenerse al cerrar la aplicación y ser consistentes al acceder desde otro dispositivo.

Los objetivos implementados son:

- Proporcionar una interfaz Android en español, con formularios, navegación y estados de carga, éxito y error.
- Permitir que una persona solicite una cuenta de Vecino, con aprobación obligatoria de Directiva.
- Separar los permisos de Vecino, Directiva y Tesorería tanto en la interfaz como en el servidor.
- Gestionar solicitudes de la sede con disponibilidad real, estados y control de cambios concurrentes.
- Registrar movimientos financieros y pagos sin duplicar el pago de una reserva.
- Conservar los datos oficiales en PostgreSQL de Supabase y utilizar Supabase Auth para la autenticación.
- Consultar una API externa de feriados de Chile al elegir la fecha de una reserva.
- Permitir consultar una copia local cifrada cuando temporalmente no se puede contactar al backend.
- Entregar un APK firmado, código organizado, pruebas y evidencias reproducibles de persistencia.

## 2. Alcance funcional y perfiles

### 2.1. Matriz de permisos

Las cuentas no son intercambiables. El rol procede del perfil de negocio guardado en Usuarios; no se elige libremente desde Android.

| Operación | Vecino | Directiva / Secretaría | Tesorería |
| --- | --- | --- | --- |
| Solicitar una cuenta desde el acceso | Solicitud pública con rol fijo Vecino | No permite solicitar este rol | No permite solicitar este rol |
| Revisar y aprobar o rechazar cuentas pendientes | No | Sí | No |
| Consultar disponibilidad de la sede | Sí | Sí | Sí |
| Crear una solicitud de arriendo | Sí | No | No |
| Ver reservas | Solo las propias | Todas las consultadas | Todas las consultadas |
| Editar o cancelar una reserva propia pendiente | Sí | No | No |
| Aprobar o rechazar una reserva pendiente | No | Sí | No |
| Consultar el estado de pago | De sus propias reservas | Sí | Sí |
| Registrar el pago de una reserva aprobada | No | No | Sí |
| Consultar resumen financiero por mes y categoría | Sí, como Transparencia | Sí | Sí |
| Consultar el detalle de movimientos | No | Sí | Sí |
| Registrar ingresos y gastos manuales | No | No | Sí |
| Consultar y marcar sus propios avisos como leídos | Sí | Sí | Sí |
| Consultar una copia local vigente sin backend | Sí, si se descargó previamente | Sí, si se descargó previamente | Sí, si se descargó previamente |

Las escrituras de todos los perfiles requieren conexión. Ocultar un botón en Android mejora la experiencia, pero la autorización definitiva se ejecuta de nuevo en Spring Boot.

### 2.2. Pantallas disponibles

| Pantalla | Qué permite evaluar |
| --- | --- |
| Acceso | Inicio de sesión, validaciones y mensajes de error |
| Registro de Vecino | Nombre, usuario, correo, contraseña y confirmación; resultado pendiente de revisión |
| Inicio | Identificación del perfil, accesos a reservas y finanzas y resumen de los datos descargados |
| Reservas de la sede | Solicitudes, estados, edición y cancelación cuando corresponde, aprobación y pago según el rol |
| Formulario de reserva | Fecha, disponibilidad, feriados, bloque y motivo |
| Finanzas / Transparencia | Mes, ingresos, gastos, saldo y totales por categoría; detalle según el perfil |
| Formulario de movimiento | Ingreso o gasto, descripción, categoría y monto para Tesorería |
| Mis avisos | Bandeja del usuario, contador y lectura individual o conjunta |
| Perfil | Identidad, rol, cierre de sesión y acceso de Directiva a solicitudes de vecinos |
| Solicitudes de vecinos | Listado actualizado de pendientes y confirmación de aprobación o rechazo |

## 3. Archivos de la entrega

Las rutas de esta tabla son relativas a la carpeta `entregables/`, donde se encuentra este README.

| Archivo o carpeta | Uso |
| --- | --- |
| [README.md](README.md) | Guía integral para la evaluación |
| [apk/junta-vecinal-registro-vecinos.apk](apk/junta-vecinal-registro-vecinos.apk) | **APK vigente** con registro, aprobación y logo |
| [Metadatos del APK](apk/junta-vecinal-registro-vecinos.apk.json) | Variante, versión, identificador, direcciones y huellas públicas |
| [Huella del APK](apk/junta-vecinal-registro-vecinos.apk.sha256) | Integridad de la descarga mediante SHA-256 |
| [apk/LEEME.md](apk/LEEME.md) | Explicación de los APK entregados |
| [video/ExamenFinalJuntaVecinal.mp4](video/ExamenFinalJuntaVecinal.mp4) | Recorrido completo con backend y Supabase reales |
| [video/VideoEjemploPublicable.mp4](video/VideoEjemploPublicable.mp4) | Prueba complementaria del equipo en teléfono físico, sin audio ni escenas de ingreso de credenciales |
| [video/ExamenFinalJuntaVecinal.srt](video/ExamenFinalJuntaVecinal.srt) | Texto de los rótulos con tiempos; el video principal ya los contiene en la imagen |
| [video/Capitulos.json](video/Capitulos.json) | Índice temporal del video principal |
| [video/ConsultasEvidencia.sql](video/ConsultasEvidencia.sql) | Consultas de solo lectura para verificar los registros concretos de la demostración |
| [video/ResultadosEvidencia.json](video/ResultadosEvidencia.json) | Resultados obtenidos y momento de las consultas |
| [video/PerfilAntesDeAprobacion.json](video/PerfilAntesDeAprobacion.json) | Perfil pendiente e inactivo antes de la decisión |
| [video/ComprobacionCruzadaSupabase.json](video/ComprobacionCruzadaSupabase.json) | Verificación independiente que relaciona Auth, perfil, reserva, pago y avisos |
| [video/EdicionVideoEquipo.json](video/EdicionVideoEquipo.json) | Intervalos y huella de la copia publicable del video del equipo |
| [video/LEEME.md](video/LEEME.md) | Método, capítulos y alcance de las grabaciones |
| [identidad/](identidad/LEEME.md) | Logo, criterios de identidad y capturas de su integración |

`apk/junta-vecinal-telefono.apk` se conserva como entrega anterior de la versión 1.0. Para evaluar el estado final se debe instalar **`junta-vecinal-registro-vecinos.apk`**, versión 1.2.

El original privado `video/Video Ejemplo.mp4` está ignorado por Git porque mostraba credenciales. La entrega pública utiliza su copia protegida. Las compilaciones temporales, los registros locales y las claves privadas tampoco forman parte del material publicado.

## 4. Tecnologías y versiones

Estas versiones corresponden a los archivos del proyecto revisado; no pretenden indicar las versiones más recientes del mercado.

| Área | Tecnología declarada o utilizada | Función |
| --- | --- | --- |
| Lenguaje Android | Kotlin; plugin Compose `2.2.10` | Código de interfaz, presentación, modelos y repositorios |
| Interfaz | Jetpack Compose y Material 3; BOM `2026.02.01` | Componentes declarativos y tema visual |
| Navegación | Navigation Compose | Rutas, pantallas y regreso entre formularios |
| Estado y concurrencia | ViewModel, StateFlow y corrutinas | Operaciones asíncronas y estado observable |
| Transporte del backend en Android | OkHttp `5.3.0`, Gson `2.13.2` | HTTP/JSON de los tres servicios |
| API externa en Android | Retrofit `2.11.0`, conversor Gson | Consulta de feriados |
| Persistencia del dispositivo | SQLite y Android Keystore | Sesión, copias de consultas y protección criptográfica del contenido |
| Herramientas Android | AGP `9.5.0`, Gradle Wrapper `9.6.0` | Sincronización y compilación |
| Entorno de Gradle | Toolchain JVM `25`; JBR de Android Studio usado en las comprobaciones | Ejecución de las herramientas Android |
| Android | `minSdk 24`, `compileSdk 37`, `targetSdk 37` | Compatibilidad mínima y plataforma de compilación |
| Backend | Java `17`, Spring Boot `4.2.0`, Maven Wrapper | Tres aplicaciones HTTP independientes |
| Backend: seguridad y validación | Spring Security OAuth2 Resource Server, Jakarta Validation | JWT, acceso a rutas y validación de solicitudes |
| Backend: datos | Spring Data JPA en Usuarios y Reservas; JDBC en Finanzas | Acceso transaccional a PostgreSQL |
| Autenticación remota | Supabase Auth | Credenciales, tokens y renovación |
| Base de datos remota | PostgreSQL de Supabase | Datos oficiales y restricciones de integridad |
| API pública | Nager.Date, API v3 | Feriados de Chile |
| Herramientas operativas | PowerShell y Android SDK Platform Tools / ADB | Inicio de servicios, salud, instalación y USB |

**Java 17 del backend y la JVM de Gradle son configuraciones distintas.** No debe cambiarse todo Android a Java 17 por el solo hecho de que los microservicios lo utilicen. La configuración de Gradle se consulta en [gradle-daemon-jvm.properties](../frontend/gradle/gradle-daemon-jvm.properties), y las dependencias en [libs.versions.toml](../frontend/gradle/libs.versions.toml) y [app/build.gradle.kts](../frontend/app/build.gradle.kts).

## 5. Arquitectura e integración

### 5.1. Vista general

```mermaid
flowchart TB
    A[Android: Compose y ViewModel]
    A --> RA[RepositorioAcceso y RepositorioRegistros]
    A --> RJ[RepositorioJuntaVecinal]
    A --> RV[RepositorioAvisos]
    A --> RF[RepositorioFeriados]
    RA --> U[Usuarios :8081]
    RV --> U
    RJ --> R[Reservas :8080]
    RJ --> F[Finanzas :8082]
    U --> AU[Supabase Auth]
    U --> DU[(PostgreSQL: usuarios)]
    R --> DR[(PostgreSQL: reservas)]
    F --> DF[(PostgreSQL: finanzas)]
    R -->|Autorizar perfil y entregar avisos| U
    F -->|Autorizar perfil y entregar avisos| U
    F -->|Validar reserva aprobada| R
    RF --> N[Nager.Date: HTTPS]
    RA --> L[SQLite privado y Android Keystore]
```

Android consume las APIs de negocio de Spring Boot. No lleva credenciales PostgreSQL y no escribe directamente en las tablas de negocio de Supabase. La consulta de feriados utiliza un cliente externo independiente.

Supabase aporta dos servicios distintos: **Auth** verifica las credenciales y emite tokens; **PostgreSQL** conserva los perfiles y datos de negocio. La existencia de una identidad en Auth no concede por sí sola acceso a la aplicación: Usuarios también exige un perfil activo y aprobado.

### 5.2. Servicios independientes y propiedad de los datos

| Servicio | Puerto | Datos que administra | Dependencias de negocio |
| --- | --- | --- | --- |
| Usuarios | 8081 | Perfiles, registros de recepción de eventos y avisos | Supabase Auth y su esquema PostgreSQL |
| Reservas | 8080 | Solicitudes y eventos de reservas | Usuarios para verificar al usuario |
| Finanzas | 8082 | Movimientos, pagos y eventos financieros | Usuarios para verificar al usuario y Reservas para validar el pago |

Los tres esquemas comparten el proyecto de Supabase, pero cada servicio se conecta con una identidad limitada a su propio esquema. Las relaciones entre servicios se comprueban por HTTP y UUID; no se crean claves foráneas entre sus esquemas de negocio. Las consultas cruzadas del profesor sirven como evidencia administrativa, no como mecanismo habitual del backend.

### 5.3. Ejemplo completo: de la reserva al pago

```mermaid
sequenceDiagram
    actor V as Vecino
    participant A as Android
    participant R as Reservas
    participant U as Usuarios
    participant F as Finanzas
    participant D as PostgreSQL en Supabase
    V->>A: Solicitar sede con fecha, bloque y motivo
    A->>R: POST reserva con JWT
    R->>U: Verificar perfil activo y rol
    R->>D: Guardar solicitud pendiente y evento
    R-->>A: Solicitud creada
    Note over A,R: Directiva revisa y aprueba desde otra sesión
    A->>R: PATCH estado con versión
    R->>D: Guardar aprobación y evento
    Note over A,F: Tesorería registra el pago
    A->>F: POST pago con JWT e Idempotency-Key
    F->>U: Verificar rol Tesorería
    F->>R: Comprobar reserva aprobada
    F->>D: Guardar ingreso asociado y evento
    F-->>A: Pago registrado
    R->>U: Entregar eventos pendientes
    F->>U: Entregar evento de pago
    U->>D: Guardar avisos sin duplicar entregas
    V->>A: Actualizar reserva y avisos
    A-->>V: Aprobada, pagada y notificaciones
```

Cada servicio confirma sus propias transacciones. Los avisos se entregan de forma diferida; un fallo temporal de esa entrega no revierte una reserva o un pago ya guardados.

## 6. Organización del repositorio

```text
evaluacion2_appsmoviles/
├── AGENTS.md
├── LEEME.md
├── frontend/                         Proyecto que se abre en Android Studio
│   ├── app/
│   │   └── src/
│   │       ├── main/java/com/example/juntavecinal_grupox/
│   │       │   ├── ui/               Pantallas, componentes, navegación y tema
│   │       │   ├── viewmodel/        Presentación y coordinación
│   │       │   ├── model/            Modelos, DTO y estados
│   │       │   └── repository/       HTTP, sesión, almacenamiento y feriados
│   │       ├── test/                 Pruebas de JVM
│   │       └── androidTest/          Pruebas instrumentadas
│   ├── gradle/                      Catálogo, wrapper y JVM de herramientas
│   ├── gradlew.bat
│   └── settings.gradle.kts
├── backend/
│   ├── servicio-usuarios/            Spring Boot independiente
│   ├── servicio-reservas/            Spring Boot independiente
│   ├── servicio-finanzas/            Spring Boot independiente
│   ├── documentacion/               Arquitectura y operación del backend
│   └── supabase/
│       ├── migrations/              Cinco migraciones de la estructura existente
│       ├── pruebas/                 Comprobaciones del esquema
│       ├── operacion/               Guiones para eventos pendientes
│       └── aprovisionamiento/       Referencias para perfiles de evaluación
├── herramientas/                    Inicio, salud, USB, firma y logo
├── documentacion/                   Guías de integración y resultados por etapa
└── entregables/                     Este README, APK, videos e identidad
```

`frontend/` y `backend/` ya están separados. El repositorio Git sigue siendo uno solo, en la raíz. En Android Studio debe abrirse **`frontend/`** y ejecutarse el módulo **`app`**.

Los nombres propios de clases, funciones, archivos, comentarios y textos de la aplicación se escriben en español. Se conservan los identificadores requeridos por Kotlin, Android, Spring y sus bibliotecas, siguiendo [AGENTS.md](../AGENTS.md).

## 7. Frontend Android y explicación del código

### 7.1. Distribución de responsabilidades

Se utiliza una organización por capas con presentación mediante ViewModel, habitualmente descrita como MVVM.

| Capa | Archivos representativos | Responsabilidad |
| --- | --- | --- |
| Entrada de Android | [ActividadPrincipal.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/ui/ActividadPrincipal.kt) | Crea el contenido Compose y solicita actualización al volver a primer plano |
| Construcción de dependencias | [FabricaPrincipalViewModel.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/viewmodel/FabricaPrincipalViewModel.kt) | Conecta el cliente HTTP, almacenamiento Android y repositorio de acceso |
| Navegación | [NavegacionAplicacion.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/ui/navegacion/NavegacionAplicacion.kt) | Muestra acceso o sesión, rutas, barras y formularios |
| Presentación | [PrincipalViewModel.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/viewmodel/PrincipalViewModel.kt) | Coordina acceso, consultas, escrituras, permisos visuales y mensajes |
| Estado de pantalla | [EstadoAplicacion.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/model/EstadoAplicacion.kt) | Perfil, reservas, pagos, avisos, páginas, carga, errores y modo de consulta |
| Sesión | [RepositorioAcceso.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/repository/RepositorioAcceso.kt) | Autenticación, restauración, renovación, perfil y política de acceso a la red o caché |
| Datos de negocio | [RepositorioJuntaVecinal.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/repository/RepositorioJuntaVecinal.kt) | Contratos de Reservas y Finanzas y claves para reintentos financieros |
| Registro y bandeja | [RepositorioRegistros.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/repository/RepositorioRegistros.kt), [RepositorioAvisos.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/repository/RepositorioAvisos.kt) | Alta pública, revisión autenticada y consulta o lectura de avisos |
| Transporte | [ClienteHttp.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/repository/ClienteHttp.kt), [ConfiguracionBackend.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/repository/ConfiguracionBackend.kt) | Direcciones, JSON, cabeceras, tiempos de espera y errores HTTP |

Un DTO representa los datos que llegan de una API. Los modelos representan lo que utiliza la aplicación. El ViewModel organiza cuándo solicitarlos y qué debe ver el usuario; las pantallas se encargan de dibujarlos y recibir sus acciones.

### 7.2. Cómo se actualiza una pantalla

`PrincipalViewModel` mantiene un `MutableStateFlow<EstadoAplicacion>` privado y expone su lectura. La navegación lo observa con:

```kotlin
val estado by modeloPrincipal.estadoAplicacion.collectAsStateWithLifecycle()
```

Cuando cambia una reserva, un aviso o un mensaje de error, se publica un nuevo estado y Compose actualiza los componentes afectados. Las corrutinas evitan realizar las consultas en el hilo de interfaz. También se controlan respuestas tardías para impedir que una consulta anterior repueble una sesión que ya se cerró o cambió de identidad.

Las pantallas conservan los campos no secretos del formulario cuando corresponde mediante `rememberSaveable`. Las contraseñas no se guardan como parte de la sesión persistente ni de la caché. Los indicadores `cargando` y `guardando` permiten deshabilitar acciones mientras se procesa una operación.

### 7.3. Recorrido de una acción en el código

Ejemplo: **Enviar una solicitud de arriendo**.

1. [PantallaFormularioReserva.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/ui/pantallas/PantallaFormularioReserva.kt) recoge fecha, bloque y motivo y muestra la disponibilidad y los feriados.
2. `PrincipalViewModel.solicitarReserva()` comprueba el estado de la sesión y coordina el guardado.
3. `RepositorioJuntaVecinal.solicitarReserva()` prepara el JSON y solicita un `POST` a Reservas.
4. `RepositorioAcceso` proporciona el token y exige que la escritura pueda realizarse con conexión.
5. `ClienteHttp` construye la petición y transforma errores de transporte o HTTP en mensajes controlados.
6. El backend valida la identidad, aplica sus reglas y guarda la solicitud. Después Android recarga los datos y muestra el resultado.

El repositorio contiene la siguiente llamada:

```kotlin
acceso.solicitar(
    ServicioBackend.RESERVAS,
    "POST",
    "/api/v1/reservas",
    datosReserva(fecha, hora, motivo)
)
```

El cliente no decide el UUID del solicitante ni puede aprobar enviando un campo adicional. El servidor obtiene esa identidad del JWT y verifica el rol.

### 7.4. Formularios, navegación y permisos

El acceso y el registro se presentan antes de abrir la navegación autenticada. Dentro de la sesión aparecen Inicio, Reservas, Finanzas o Transparencia, Perfil y Avisos. Las rutas y los accesos permitidos dependen del perfil vigente.

Los formularios incluyen validación inicial, desplazamiento vertical, mensajes y estados de guardado. Las acciones relevantes de aprobación o rechazo se confirman. Los listados ofrecen carga de páginas adicionales cuando hay más registros; la interfaz no presupone haber descargado toda la base de datos.

### 7.5. Identidad visual

- Material 3 y temas claro y oscuro según el sistema.
- Azul marino `#1D3557` como color principal.
- Verde agua `#2A9D8F` para identidad y elementos destacados.
- Blanco humo `#F8F9FA` y gris carbón `#212529` para fondos y texto.
- Rojo coral `#E63946` para comunicar alertas y estados que lo requieran.
- Tipografía Lato, con su licencia incluida en los recursos del frontend.

El logo representa la sede y las personas de la comunidad. Se integró en el acceso, el inicio y los recursos del icono instalable, incluyendo variantes adaptables y redondas. El componente [LogoAplicacion.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/ui/componentes/LogoAplicacion.kt) centraliza su presentación.

<img src="identidad/capturas/acceso-claro.png" alt="Acceso de Junta Vecinal con tema claro" width="230"> <img src="identidad/capturas/acceso-oscuro.png" alt="Acceso de Junta Vecinal con tema oscuro" width="230">

Los recursos y las comprobaciones de integración se describen en [Identidad de la aplicación](identidad/LEEME.md) y [Resultados del logo](../documentacion/ResultadosLogoAplicacion.md).

## 8. Backend Spring Boot y reglas de negocio

### 8.1. Estructura de los servicios

Cada servicio tiene aplicación principal, `pom.xml`, Maven Wrapper, configuración y pruebas propias. Dentro de su paquete se separan:

- `controlador/`: rutas HTTP, lectura de parámetros, validación de solicitudes y códigos de respuesta.
- `servicio/`: casos de uso, permisos y reglas de negocio.
- `model/`: solicitudes, respuestas, enumeraciones y entidades o representaciones de datos.
- `repository/`: persistencia y clientes de otros servicios.
- `configuracion/` y, cuando corresponde, `seguridad/`: clientes, JWT, filtros y propiedades.

Los controladores no sustituyen las reglas del servicio. La base de datos añade restricciones para conservar la integridad aun ante solicitudes simultáneas.

Por ejemplo, la creación de una reserva comienza con estas comprobaciones en `ServicioReservas`:

```java
var usuario = usuarios.obtenerAutorizacion(idUsuario);
exigirRol(usuario, RolUsuario.VECINO);
validarDatos(solicitud.fecha(), solicitud.hora(), solicitud.motivo());
exigirBloqueDisponible(solicitud.fecha(), solicitud.hora());
```

La autorización remota confirma quién puede operar, el servicio comprueba las reglas del caso de uso y PostgreSQL protege las invariantes al guardar. Esa misma separación explica por qué modificar un botón o un cuerpo JSON de Android no concede un permiso nuevo.

### 8.2. Usuarios: sesión y registro de vecinos

[ServicioSesiones.java](../backend/servicio-usuarios/src/main/java/com/example/juntavecinal/usuarios/servicio/ServicioSesiones.java) resuelve el nombre de usuario, autentica contra Supabase Auth y devuelve la sesión solo cuando el perfil de negocio puede acceder. Usuarios también renueva y cierra sesiones y ofrece el perfil actual.

El registro se reparte entre [ServicioRegistros.java](../backend/servicio-usuarios/src/main/java/com/example/juntavecinal/usuarios/servicio/ServicioRegistros.java), [ServicioRegistroPerfiles.java](../backend/servicio-usuarios/src/main/java/com/example/juntavecinal/usuarios/servicio/ServicioRegistroPerfiles.java) y [ClienteAutenticacionSupabase.java](../backend/servicio-usuarios/src/main/java/com/example/juntavecinal/usuarios/repository/ClienteAutenticacionSupabase.java).

Reglas del alta:

- Nombre de hasta 120 caracteres y usuario de 3 a 50 caracteres, normalizado a minúsculas; se permiten letras sin tildes, números, punto, guion y guion bajo según la validación.
- Correo con formato válido, normalizado, y contraseña de 12 a 128 caracteres.
- El alta crea exclusivamente un perfil `VECINO`, `PENDIENTE` e inactivo.
- Directiva debe actualizar el listado y decidir; el rechazo exige un motivo.
- La revisión guarda responsable, fecha y versión. Una decisión anterior no se sobrescribe repitiendo el registro.
- Se verifica que la identidad obtenida de Auth corresponda al UUID y correo del alta. Los metadatos editables de Auth no asignan privilegios.
- Si Auth crea la identidad y falla el guardado del perfil, repetir el formulario con las mismas credenciales permite completar el proceso; ambas operaciones no comparten una transacción.
- Los tokens temporales empleados al registrar no se entregan como sesión de la aplicación.

```mermaid
stateDiagram-v2
    [*] --> PENDIENTE: Registro de Vecino
    PENDIENTE --> APROBADA: Directiva aprueba
    PENDIENTE --> RECHAZADA: Directiva rechaza con motivo
    APROBADA --> [*]: Puede iniciar sesión si está activo
    RECHAZADA --> [*]: Acceso bloqueado
```

**Modo de evaluación comprobado:** altas de Auth habilitadas y confirmación por correo desactivada, para poder usar correos ficticios. Esto no elimina la aprobación de Directiva ni demuestra que alguien sea dueño del correo declarado. Para una operación real se debe revisar la verificación de correo y su envío. La guía [Registro de vecinos](../documentacion/RegistroVecinos.md) detalla esta diferencia.

### 8.3. Reservas: solicitudes, disponibilidad y decisiones

[ServicioReservas.java](../backend/servicio-reservas/src/main/java/com/example/juntavecinal/reservas/servicio/ServicioReservas.java) verifica el perfil mediante Usuarios y aplica estas reglas:

- Solo Vecino crea solicitudes; el solicitante se obtiene de la identidad autenticada.
- Fecha vigente según `America/Santiago`, uno de los seis bloques permitidos y motivo de 1 a 300 caracteres.
- Bloques de inicio: **09:00, 11:00, 13:00, 15:00, 16:00 y 18:30**. La pantalla los presenta como bloques de una hora.
- Una solicitud nueva comienza `PENDIENTE` y con versión `0`.
- El vecino solo edita o cancela solicitudes propias que sigan pendientes.
- Solo Directiva aprueba o rechaza. Para aprobar, el bloque debe continuar disponible.
- Las actualizaciones envían la versión conocida; si cambió, se devuelve un conflicto para recargar.
- Una solicitud finalizada no se vuelve a editar ni cambia nuevamente de estado en esta entrega.

```mermaid
stateDiagram-v2
    [*] --> PENDIENTE
    PENDIENTE --> APROBADA: Directiva
    PENDIENTE --> RECHAZADA: Directiva
    PENDIENTE --> CANCELADA: Vecino propietario
```

La disponibilidad considera los bloques **aprobados**. Puede haber varias solicitudes pendientes para un mismo bloque; solo una podrá quedar aprobada. PostgreSQL lo protege con un índice único parcial por fecha y hora. La solicitud y su evento de aviso se guardan en una misma transacción local.

### 8.4. Finanzas: movimientos, pagos y transparencia

[ServicioFinanzas.java](../backend/servicio-finanzas/src/main/java/com/example/juntavecinal/finanzas/servicio/ServicioFinanzas.java) coordina las autorizaciones y validaciones. [ServicioRegistroContable.java](../backend/servicio-finanzas/src/main/java/com/example/juntavecinal/finanzas/servicio/ServicioRegistroContable.java) confirma el movimiento con su evento y [ServicioConsultasFinancieras.java](../backend/servicio-finanzas/src/main/java/com/example/juntavecinal/finanzas/servicio/ServicioConsultasFinancieras.java) calcula los resúmenes.

Reglas principales:

- Tesorería registra ingresos y gastos manuales y pagos de arriendo; Directiva supervisa el detalle y Vecino consulta el resumen.
- Los importes son pesos enteros positivos. El tipo `INGRESO` o `GASTO` determina cómo afectan el saldo.
- Los montos individuales utilizan enteros; las sumas se representan con `BigInteger` para evitar perder precisión en los totales.
- Un pago requiere que Reservas confirme que la solicitud existe y está aprobada. Si no se puede validar esa dependencia, no se confirma el movimiento.
- El pago queda vinculado al UUID de la reserva y al UUID de quien lo registra.
- La fecha del movimiento es la del registro contable en `America/Santiago`, que puede ser diferente de la fecha futura de la reserva.
- Cada reserva admite un solo pago. El detalle contable es inmutable para el servicio: esta interfaz no permite editarlo ni eliminarlo.
- El saldo mensual se calcula como ingresos menos gastos; las categorías se agrupan para la rendición.

Las escrituras financieras exigen `Idempotency-Key`: un UUID que identifica el intento. Al repetir la misma clave para el mismo usuario y contenido se recupera el movimiento original; si se reutiliza con otros datos, se rechaza. Además, un índice impide pagar dos veces una reserva aunque se envíen claves diferentes.

**Registrar un pago es registrar un asiento contable.** No hay pasarela bancaria, cobro a tarjetas ni transferencia de dinero integrada.

### 8.5. Avisos y entrega entre servicios

Los avisos son una bandeja persistente dentro de la aplicación. Reservas y Finanzas guardan un evento pendiente junto con su operación. Un proceso programado lo entrega después a Usuarios: este patrón se conoce como **outbox transaccional**.

| Evento | Destinatarios de negocio |
| --- | --- |
| Solicitud, edición o cancelación de reserva | Solicitante y perfiles activos de Directiva |
| Reserva aprobada | Solicitante, quien aprobó y perfiles activos de Tesorería |
| Reserva rechazada | Solicitante y quien rechazó |
| Pago registrado | Solicitante y quien registró |
| Movimiento manual registrado | Quien registró y perfiles activos de Directiva |

La configuración contempla hasta ocho intentos de entrega, con espera progresiva. Los eventos agotados quedan registrados para revisión y reprogramación operativa; no se borran silenciosamente. Usuarios identifica los eventos recibidos y evita duplicar avisos por reenvío.

Android consulta la bandeja y permite marcar un aviso o todos como leídos. La fecha de lectura se persiste en Usuarios. **No son notificaciones push del sistema Android.** Véase [Configurar avisos](../backend/documentacion/ConfigurarAvisos.md).

### 8.6. Contratos HTTP principales

Las rutas de negocio usan `/api/v1`. Excepto alta, inicio y renovación, las llamadas requieren el JWT de acceso mediante `Authorization: Bearer …`; el rol y la propiedad se verifican en el servidor. La renovación utiliza el token de renovación de la sesión.

| Servicio | Método | Ruta | Uso y permiso |
| --- | --- | --- | --- |
| Usuarios | POST | `/api/v1/sesiones` | Iniciar sesión con usuario y contraseña |
| Usuarios | POST | `/api/v1/sesiones/renovaciones` | Renovar sesión |
| Usuarios | DELETE | `/api/v1/sesiones/actual` | Cerrar la sesión autenticada |
| Usuarios | GET | `/api/v1/usuarios/actual` | Perfil actual habilitado |
| Usuarios | POST | `/api/v1/registros` | Solicitar alta como Vecino |
| Usuarios | GET | `/api/v1/registros?pagina=0` | Directiva: pendientes, hasta 20 por página |
| Usuarios | PATCH | `/api/v1/registros/{idUsuario}/decision` | Directiva: estado, versión y motivo al rechazar |
| Usuarios | GET | `/api/v1/avisos?pagina=0&tamano=20` | Bandeja propia; admite filtro `soloNoLeidos` |
| Usuarios | PATCH | `/api/v1/avisos/{id}/lectura` | Marcar aviso propio |
| Usuarios | PATCH | `/api/v1/avisos/lectura` | Marcar todos los propios |
| Reservas | GET | `/api/v1/reservas?pagina=0&tamano=20` | Listado filtrado por perfil |
| Reservas | GET | `/api/v1/disponibilidad?fecha=yyyy-MM-dd` | Bloques disponibles de una fecha |
| Reservas | POST | `/api/v1/reservas` | Vecino: crear solicitud |
| Reservas | PUT | `/api/v1/reservas/{id}` | Vecino propietario: editar pendiente con versión |
| Reservas | PATCH | `/api/v1/reservas/{id}/cancelacion` | Vecino propietario: cancelar pendiente con versión |
| Reservas | PATCH | `/api/v1/reservas/{id}/estado` | Directiva: aprobar o rechazar con versión |
| Finanzas | POST | `/api/v1/movimientos` | Tesorería: movimiento con `Idempotency-Key` |
| Finanzas | GET | `/api/v1/movimientos?mes=yyyy-MM&pagina=0&tamano=20` | Detalle para Directiva y Tesorería |
| Finanzas | GET | `/api/v1/finanzas/resumen?mes=yyyy-MM` | Resumen permitido para el perfil |
| Finanzas | POST | `/api/v1/reservas/{id}/pago` | Tesorería: pago de aprobada con `Idempotency-Key` |
| Finanzas | GET | `/api/v1/reservas/{id}/pago` | Estado de pago; Vecino solo de su propia reserva |
| Los tres | GET | `/actuator/health` | Salud del proceso, sin detalles privados |

Las rutas internas incluyen la autorización de perfiles en Usuarios, la consulta de reservas para Finanzas y `POST /interno/v1/avisos`. Se protegen con credenciales de servicio en `X-Clave-Servicio`; Android no recibe esas claves.

Los errores de API utilizan campos como `codigo` y `mensaje`. Entre las respuestas relevantes están `400` por datos inválidos, `401` por falta de autenticación válida, `403` por permisos, `404` por recurso ausente o no visible, `409` por conflicto, `429` por límite de intentos y `503` por dependencias no disponibles. Las respuestas de datos y sesión usan `Cache-Control: no-store`; la copia cifrada de Android se administra explícitamente dentro de la aplicación.

## 9. Supabase y modelo de datos

### 9.1. Autenticación y autorización son distintas

Supabase Auth administra contraseñas y tokens. En `usuarios.perfiles` se guardan el nombre de usuario, nombre visible, correo de autenticación, rol, actividad y revisión de la cuenta. `id_usuario` coincide con el UUID de Auth, comprobado por Usuarios.

Un JWT de Auth no sustituye la revisión del perfil: una cuenta pendiente o rechazada sigue bloqueada para el negocio. Los servicios validan firma, emisor, audiencia y vencimiento del JWT, y consultan el perfil autorizado en Usuarios según corresponda.

### 9.2. Tablas de negocio

| Esquema | Tabla | Contenido principal |
| --- | --- | --- |
| `usuarios` | `perfiles` | Identidad, usuario, correo, rol, actividad, estado del registro, responsable, fecha, motivo y versión de revisión |
| `usuarios` | `eventos_recibidos` | Origen e identificador del evento recibido, tipo y contenido, para recepción idempotente |
| `usuarios` | `avisos` | Destinatario, evento, título, mensaje, fecha de creación y fecha de lectura |
| `reservas` | `solicitudes` | Solicitante, fecha, hora, motivo, estado, creación y versión |
| `reservas` | `eventos_pendientes` | Eventos de reserva, intentos, próxima entrega y confirmación |
| `finanzas` | `movimientos` | Descripción, categoría, monto, fecha, tipo, reserva opcional, registrador, clave de idempotencia y huella del contenido |
| `finanzas` | `eventos_pendientes` | Eventos financieros y su seguimiento de entrega |

Las tablas internas de Auth son gestionadas por Supabase y se distinguen de estas siete tablas del dominio.

### 9.3. Integridad y separación

- Claves UUID para identificar perfiles, solicitudes, eventos, avisos y movimientos.
- Usuario y correo únicos y normalizados en perfiles.
- Restricciones que impiden activar una cuenta pendiente o asignarle un rol privilegiado durante el alta.
- Revisión sin autorrevisión; rechazo con motivo y responsable.
- Índice `bloque_aprobado_unico`: una aprobación por fecha y hora.
- Control de versión y trigger para impedir modificaciones de solicitudes finalizadas o de su identidad.
- Montos positivos y pagos asociados siempre de tipo `INGRESO`.
- Índices de unicidad para un pago por reserva y una clave de idempotencia por registrador.
- Un aviso por evento y destinatario; lectura con fecha consistente.
- RLS habilitada y permisos restringidos por rol de servicio. Los roles de base de datos no equivalen a los perfiles Vecino, Directiva y Tesorería de la aplicación.

Usuarios y Reservas validan el esquema existente al iniciar con Hibernate (`ddl-auto=validate`). Finanzas utiliza JDBC, no ejecuta inicialización SQL automática y verifica su acceso al esquema. Ninguno debe recrear tablas al levantar la demostración.

### 9.4. Migraciones existentes

| Archivo | Propósito |
| --- | --- |
| `20261203232514_crear_esquemas_iniciales.sql` | Esquemas, tablas, índices, restricciones, roles y políticas |
| `20261204000412_preparar_conexion_usuarios.sql` | Identidad de conexión y permisos de Usuarios |
| `20261204010416_preparar_conexion_reservas.sql` | Identidad de conexión y permisos de Reservas |
| `20261204013316_preparar_conexion_finanzas.sql` | Identidad de conexión y permisos de Finanzas |
| `20261214202335_agregar_aprobacion_vecinos.sql` | Estado y auditoría de revisión de vecinos, conservando las cuentas anteriores |

Son parte del historial de [backend/supabase/migrations/](../backend/supabase/migrations/). **Ya fueron aplicadas en el proyecto utilizado por la entrega: no se deben repetir, recrear Supabase ni ejecutar aprovisionamientos para probar el APK.** El procedimiento de instalación de esta guía utiliza ese proyecto y sus configuraciones privadas existentes.

## 10. API externa de feriados

La aplicación consulta directamente:

```text
GET https://date.nager.at/api/v3/PublicHolidays/{anio}/CL
```

El país es Chile (`CL`) y el año procede de la fecha que selecciona el usuario; la implementación no está fijada a 2026. La pantalla recibe fechas en `dd/MM/yyyy`, mientras el proveedor y la API de reservas utilizan fechas ISO `yyyy-MM-dd`.

La integración está separada en:

| Archivo | Función |
| --- | --- |
| [FeriadoDto.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/model/FeriadoDto.kt) | Representación de la respuesta externa |
| [FeriadosApi.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/repository/FeriadosApi.kt) | Contrato Retrofit con año y país |
| [ClienteFeriados.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/repository/ClienteFeriados.kt) | Cliente HTTPS independiente, sin tokens de la junta vecinal |
| [RepositorioFeriados.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/repository/RepositorioFeriados.kt) | Validación, filtro de tipo `Public` y reutilización por año |
| [AvisoFeriados.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/ui/componentes/AvisoFeriados.kt) | Carga, nombre del feriado, alcance y opción de reintentar |

Se distinguen feriados nacionales y regionales, mostrando el alcance recibido. No se deduce automáticamente la región del vecino. Las respuestas válidas se reutilizan en memoria durante 24 horas, con un máximo de tres años almacenados. Esa reutilización es distinta de la caché persistente cifrada de los datos del backend.

Si el proveedor falla, se muestra un error con posibilidad de reintentar. El feriado es **informativo**: por sí solo no prohíbe reservar y un error de Nager.Date no invalida la solicitud. La disponibilidad y la decisión final corresponden al servicio de Reservas y a Directiva.

La evidencia principal muestra Navidad el 25/12/2026; el video del teléfono muestra Año Nuevo el 01/01/2027. Ambas consultas forman parte de sus respectivas grabaciones. Más detalle en [API de feriados](../documentacion/ApiFeriados.md).

## 11. Sesión, almacenamiento local y caché

### 11.1. Qué se conserva en el dispositivo

[BaseDatosLocal.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/repository/BaseDatosLocal.kt) administra SQLite dentro del directorio privado sin copia de seguridad de la aplicación. [AlmacenamientoAndroid.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/repository/AlmacenamientoAndroid.kt) persiste la sesión, respuestas de consultas y referencias de reintento.

El contenido sensible se cifra por registro con **AES de 256 bits en modo GCM**, mediante [CifradoLocal.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/repository/CifradoLocal.kt). La clave se administra en Android Keystore. SQLite mantiene metadatos técnicos para localizar y separar las entradas; el cifrado protege los contenidos de sesión y respuestas. El contexto autenticado del cifrado ayuda a impedir que un contenido se reutilice como si correspondiera a otra entrada.

Las copias se separan por entorno de backend, usuario, rol y recurso. Esto evita mezclar información de otras cuentas o de servidores configurados con direcciones distintas.

El almacenamiento de caché limita cada respuesta a 512 KiB y conserva como máximo 100 entradas, retirando las más antiguas y las vencidas al guardar. Esos límites evitan que la copia de consultas crezca sin control en el dispositivo.

### 11.2. Reglas de la copia local

1. El primer inicio de sesión requiere conexión y credenciales válidas.
2. Se conservan consultas correctas de reservas, avisos, resúmenes, movimientos autorizados y estado de pago. Solo pueden recuperarse las páginas y meses previamente descargados.
3. Al reabrir se intenta validar el perfil con el servidor. Ante un fallo temporal se permite consultar la copia si tanto los datos como la última validación de sesión siguen vigentes.
4. [PoliticaCache.kt](../frontend/app/src/main/java/com/example/juntavecinal_grupox/repository/PoliticaCache.kt) establece una vigencia máxima de **24 horas** y rechaza fechas incompatibles, incluido el reloj atrasado respecto de la copia.
5. El aviso **Modo de consulta** muestra la antigüedad de los datos utilizados y bloquea escrituras.
6. Al reconectar, **Actualizar con conexión**, el icono de actualización o el regreso a primer plano permiten validar y cargar datos reales de nuevo.
7. Al cerrar sesión se eliminan los datos locales de esa sesión, las referencias de reintento y la clave local. También se intenta cerrar la sesión remota.

La disponibilidad de horarios y la revisión de nuevas cuentas exigen conexión. Un recurso nunca descargado o vencido se presenta como no disponible; no se convierte en un saldo oficial de cero ni en una lista vacía que oculte el error. Los rechazos de permisos y la desactivación del perfil no se sustituyen por una copia para evitar el rechazo.

### 11.3. Resultado desconocido y reintentos

Un corte de red durante una escritura puede ocurrir después de que el servidor haya guardado la operación y antes de que Android reciba la respuesta. Por eso el mensaje **«No se pudo confirmar la operación. Actualiza los datos antes de repetirla»** no significa necesariamente que el registro no exista.

`ClienteHttp` permite recuperar conexiones cerradas al hacer lecturas `GET`, pero mantiene desactivado el reenvío automático de escrituras. Para Finanzas se conserva la referencia de idempotencia necesaria para un reintento decidido por el usuario. No hay una cola que envíe operaciones nuevas automáticamente al volver la red.

La corrección de recuperación HTTP y sus pruebas TCP están registradas en [Resultados del notebook](../documentacion/ResultadosNotebook.md). La explicación completa del almacenamiento está en [Almacenamiento local](../documentacion/AlmacenamientoLocal.md).

## 12. Seguridad y protección de credenciales

### 12.1. Controles implementados

| Control | Dónde se aplica |
| --- | --- |
| Verificación de contraseñas | Supabase Auth; no hay una columna de contraseñas de negocio |
| Validación del JWT | Spring Security, con claves públicas, emisor, audiencia, identidad y vencimiento |
| Rol, actividad y propiedad de recursos | Servicios de negocio; el UUID del actor procede de la autenticación |
| Bloqueo de pendientes y rechazados | Usuarios y consultas internas de autorización |
| Limitación de acceso | Registro, inicio y renovación: 20 intentos por minuto y dirección en la implementación actual |
| Validación de cuerpos y parámetros | DTO, Jakarta Validation, comprobaciones de servicio y restricciones PostgreSQL |
| Comunicación interna | Claves de servicio separadas, fuera del cliente Android |
| Separación de datos | Identidades PostgreSQL limitadas por esquema, permisos y RLS |
| Protección local | Contenidos cifrados, Keystore, almacenamiento privado y copias de seguridad deshabilitadas |
| Diagnósticos | Mensajes controlados; sin exponer cuerpos privados, tokens o contraseñas en los diagnósticos HTTP añadidos |
| Transporte | Auth y Nager.Date por HTTPS; evaluación local con HTTP restringido por configuración del cliente |

El cliente de backend Android limita HTTP de evaluación a localhost y direcciones IPv4 privadas. La variante `release` exige direcciones HTTPS. La conexión JDBC de evaluación utiliza cifrado según sus configuraciones privadas; `sslmode=require` cifra el transporte, pero no equivale por sí solo a verificación de identidad del servidor. El visor SQL del video principal utilizó además verificación del certificado TLS, como documenta su evidencia.

El cierre remoto revoca la posibilidad de renovar la sesión según el mecanismo de Auth. Un token de acceso ya emitido puede conservar vigencia hasta vencer; los servicios siguen comprobando el perfil activo. No se presenta el cierre como invalidación instantánea de cualquier JWT ya emitido.

### 12.2. Archivos privados y archivos compartibles

| Ruta desde la raíz del repositorio | Tratamiento |
| --- | --- |
| `backend/servicio-usuarios/configuracion-local.properties` | Privado; conexión de Usuarios, Auth y claves internas necesarias |
| `backend/servicio-reservas/configuracion-local.properties` | Privado; conexión de Reservas y comunicación interna |
| `backend/servicio-finanzas/configuracion-local.properties` | Privado; conexión de Finanzas y comunicación interna |
| `backend/servicio-usuarios/credenciales-evaluacion.properties` | Privado; contraseñas de las cuentas de evaluación |
| `frontend/local.properties` | Local; ruta del SDK del equipo |
| `configuracion-firma.properties` y `firma/` | Privados; configuración y almacén de la firma original |
| `.ejecucion-local/` | Local; registros, auxiliares y preparación temporal |
| `entregables/video/Video Ejemplo.mp4` | Original privado, excluido por credenciales visibles |
| Archivos `*.ejemplo.properties` | Plantillas compartibles; describen campos sin entregar sus valores privados reales |
| APK, metadatos, huellas, videos publicables y resultados filtrados | Material de evaluación versionado |

Se puede demostrar la exclusión sin leer ni mostrar las contraseñas:

```powershell
git check-ignore backend/servicio-usuarios/configuracion-local.properties
git check-ignore backend/servicio-reservas/configuracion-local.properties
git check-ignore backend/servicio-finanzas/configuracion-local.properties
git check-ignore configuracion-firma.properties
git check-ignore "entregables/video/Video Ejemplo.mp4"
```

Los UUID de prueba, la referencia pública al proyecto y las huellas de certificados identifican recursos y evidencias; no son contraseñas ni claves administrativas. Los valores privados se facilitan al evaluador por un medio separado y no deben incorporarse al commit ni a una grabación.

## 13. Preparar y ejecutar el backend

### 13.1. Requisitos y ubicación de trabajo

Para ejecutar la demostración desde un computador Windows se necesita:

- Repositorio completo, incluyendo los tres microservicios.
- JDK **17** para Spring Boot.
- Acceso a internet desde el computador para Supabase y, en la primera compilación, para las dependencias de Maven.
- Los tres `configuracion-local.properties` existentes en sus rutas originales.
- Las credenciales de evaluación obtenidas por un canal privado, si se utilizarán las cuentas ya aprobadas.
- Android SDK Platform Tools para el teléfono; Android Studio si se utilizará un emulador o se compilará el frontend.

Si se descarga desde GitHub, un ZIP se debe extraer completamente. Para trabajar con Git:

```powershell
git clone https://github.com/femoralesc/evaluacion2_appsmoviles.git
Set-Location evaluacion2_appsmoviles
```

En una copia ya existente basta actualizarla de la forma habitual y recuperar los archivos privados que no se descargan de GitHub. **Todos los comandos siguientes parten de la raíz del repositorio**, salvo donde se utiliza explícitamente `Push-Location`.

Las plantillas son [Usuarios](../backend/servicio-usuarios/configuracion-local.ejemplo.properties), [Reservas](../backend/servicio-reservas/configuracion-local.ejemplo.properties) y [Finanzas](../backend/servicio-finanzas/configuracion-local.ejemplo.properties). Copiar únicamente las plantillas sin completar su configuración no conecta con la base real.

### 13.2. Compilar los tres JAR la primera vez

`target/` no se descarga como parte del código versionado. El script de inicio utiliza los JAR ya compilados y no los construye automáticamente. Si faltan, compílelos primero.

En este ejemplo, **reemplace la ruta del JDK por la de su equipo**:

```powershell
$env:JAVA_HOME = 'C:\Ruta\Al\jdk-17'
& "$env:JAVA_HOME\bin\java.exe" --version

Push-Location backend/servicio-usuarios
.\mvnw.cmd -B -ntp package
Pop-Location

Push-Location backend/servicio-reservas
.\mvnw.cmd -B -ntp package
Pop-Location

Push-Location backend/servicio-finanzas
.\mvnw.cmd -B -ntp package
Pop-Location
```

Se espera `BUILD SUCCESS` en cada compilación. Maven Wrapper permite hacerlo sin instalar Maven globalmente. Los JAR se generan dentro del `target/` de cada servicio.

### 13.3. Iniciar y comprobar

Con Java 17 seleccionado:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File herramientas/IniciarBackend.ps1 -RutaJava "$env:JAVA_HOME"
```

Espere el arranque y compruebe:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File herramientas/ComprobarBackend.ps1
```

Resultado esperado:

```text
Usuarios: disponible en 8081.
Reservas: disponible en 8080.
Finanzas: disponible en 8082.
```

[IniciarBackend.ps1](../herramientas/IniciarBackend.ps1) comprueba los archivos privados, Java 17 y los JAR. Inicia los procesos vinculados a `127.0.0.1`, sin abrir ventanas, y guarda sus registros en `.ejecucion-local/`. Si un puerto ya está ocupado, no inicia otra instancia ni termina el proceso existente. [ComprobarBackend.ps1](../herramientas/ComprobarBackend.ps1) exige que los tres servicios respondan con salud `UP`.

La salud es una comprobación inicial; el recorrido funcional y las consultas SQL acreditan las operaciones de negocio. Los procesos iniciados por el script continúan al cerrar esa terminal, pero **se deben iniciar otra vez después de reiniciar o apagar el computador**. No hace falta recompilar si el código y sus JAR no cambiaron.

### 13.4. Alternativa: tres terminales visibles

Para observar el arranque, abra tres terminales distintas, cada una desde la raíz y con `JAVA_HOME` apuntando a Java 17:

```powershell
# Terminal de Usuarios
Set-Location backend/servicio-usuarios
.\mvnw.cmd spring-boot:run
```

```powershell
# Terminal de Reservas
Set-Location backend/servicio-reservas
.\mvnw.cmd spring-boot:run
```

```powershell
# Terminal de Finanzas
Set-Location backend/servicio-finanzas
.\mvnw.cmd spring-boot:run
```

Mantenga las terminales abiertas. Utilice esta modalidad **o** el script con JAR, según su necesidad, evitando levantar dos instancias en el mismo puerto. Para finalizar un proceso iniciado en una terminal, utilice `Ctrl+C` en esa terminal. Los procesos en segundo plano se deben identificar antes de detenerlos.

## 14. Instalar y conectar Android

### 14.1. Opción de evaluación: APK existente y teléfono USB

Esta modalidad utiliza el APK ya firmado y **no necesita la clave de firma ni compilar Android**.

1. Inicie los tres servicios y confirme su salud.
2. En el teléfono, active las opciones de desarrollador y **Depuración USB**; la ubicación depende del fabricante.
3. Conecte un cable de datos, desbloquee el teléfono y acepte la autorización de depuración del computador. Un cable solo de carga no sirve para ADB.
4. Prepare la ruta a ADB y consulte los dispositivos:

```powershell
$rutaSdkEvaluacion = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$adbEvaluacion = Join-Path $rutaSdkEvaluacion 'platform-tools\adb.exe'
& $adbEvaluacion devices -l
```

5. Identifique la fila del teléfono que termina en estado `device`. En el ejemplo siguiente, sustituya el identificador por el mostrado realmente:

```powershell
$telefonoEvaluacion = 'IDENTIFICADOR_MOSTRADO_POR_ADB'

powershell.exe -NoProfile -ExecutionPolicy Bypass -File herramientas/ConectarTelefono.ps1 -RutaSdk "$rutaSdkEvaluacion" -Dispositivo "$telefonoEvaluacion"

& $adbEvaluacion -s $telefonoEvaluacion install -r .\entregables\apk\junta-vecinal-registro-vecinos.apk
& $adbEvaluacion -s $telefonoEvaluacion reverse --list
```

6. Compruebe `Success` al instalar y las conexiones de 8081, 8080 y 8082. Abra Junta Vecinal y permita el acceso a la red local si Android lo solicita.
7. Mantenga conectado el cable durante las operaciones con el backend.

[ConectarTelefono.ps1](../herramientas/ConectarTelefono.ps1) crea las conexiones equivalentes a:

```text
adb reverse tcp:8081 tcp:8081
adb reverse tcp:8080 tcp:8080
adb reverse tcp:8082 tcp:8082
```

El APK consulta `127.0.0.1` en el teléfono y ADB comunica esos puertos con los del computador. Por eso teléfono y computador no necesitan compartir Wi-Fi para contactar Spring Boot. El computador sigue necesitando internet para Supabase; el teléfono necesita internet propio para Nager.Date.

Después de reconectar el cable o reiniciar el dispositivo, vuelva a ejecutar el script de conexión. Si hay varios dispositivos, el identificador explícito evita instalar o redirigir puertos en el equivocado.

También se puede pasar el APK al teléfono e instalarlo manualmente autorizando esa fuente de instalación. La conexión con los tres servicios sigue siendo necesaria. Las instrucciones complementarias están en [Instalar APK](../documentacion/InstalarApk.md) y [Presentación con teléfono](../documentacion/PresentacionTelefono.md); recuerde elegir la versión 1.2 indicada al inicio de esta guía.

### 14.2. Alternativa: emulador de Android Studio

1. Abra **`frontend/`**, sincronice Gradle y seleccione el módulo `app`.
2. Utilice el JBR configurado para Gradle y la variante **`debug`**.
3. Inicie un emulador con API compatible, mantenga el backend activo y ejecute la aplicación.
4. La configuración `debug` predeterminada usa `10.0.2.2`, que comunica el emulador con el computador.

El APK firmado para USB usa `127.0.0.1`, por lo que requiere las tres conexiones ADB si se instala también en un emulador. Ambas direcciones cumplen propósitos distintos. Las direcciones se fijan durante la compilación; cambiar de red no modifica las URL de un APK ya construido.

### 14.3. Qué necesita otro integrante o el evaluador

| Objetivo | Material necesario |
| --- | --- |
| Ver las evidencias | Este README, los videos publicables y los resultados; no requiere contraseñas |
| Usar el APK con el backend del equipo | APK, teléfono autorizado, ADB, servicios activos y cuentas por canal privado |
| Ejecutar el backend en otro computador | Código, Java 17, tres configuraciones privadas, dependencias/JAR y acceso a Supabase |
| Compilar y ejecutar `debug` | `frontend/`, Android Studio/JBR, SDK y backend configurado |
| Generar una actualización firmada | Además, almacén original y `configuracion-firma.properties` recuperados por medio privado |

Clonar el repositorio proporciona código y entregables públicos, pero no descarga las contraseñas ni despliega automáticamente servicios en internet.

## 15. Compilar el frontend y conservar la firma

### 15.1. Android Studio y compilación de desarrollo

Abra **File → Open → `frontend/`**. Si se abre solamente la raíz superior, Android Studio puede no identificar el módulo Gradle correcto y mostrar «módulo no especificado». Después de sincronizar, seleccione `app` y la variante `debug` para desarrollo.

Desde la raíz del repositorio, con el JBR correspondiente a la configuración del proyecto:

```powershell
$env:JAVA_HOME = 'C:\Ruta\Android Studio\jbr'
.\frontend\gradlew.bat -p frontend :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Reemplace la ruta por la real del equipo. En el notebook de preparación se utilizó `D:\Android Studio\jbr` con JVM 25. Dentro de la carpeta `frontend/` se utiliza `./gradlew.bat` sin `-p frontend`.

El resultado de desarrollo es `frontend/app/build/outputs/apk/debug/app-debug.apk`. Es distinto del APK de evaluación entregado. Para orientar una compilación debug a localhost por ADB, se admite:

```powershell
.\frontend\gradlew.bat -p frontend :app:assembleDebug '-PDIRECCION_BACKEND=127.0.0.1'
```

### 15.2. Firma existente y variante de evaluación

La entrega vigente es no depurable y conserva el certificado original. Su identificador es `com.example.juntavecinal_grupox.evaluacion`; la variante debug usa el identificador base y puede instalarse por separado.

La optimización selectiva de `evaluacion` está desactivada porque causó un cierre al arrancar por incompatibilidad entre Kotlin y OkHttp. Se conserva esa corrección; cualquier cambio de optimización debe verificarse como una nueva compilación.

Para regenerar una actualización se deben recuperar primero `firma/junta-vecinal-evaluacion.p12` y `configuracion-firma.properties` en la raíz. **No se debe crear otra clave para sustituir la original.** El instalador del APK existente no necesita esos archivos.

Con la firma original y las herramientas Android disponibles, el generador permite compilar y verificar sin sustituir los APK entregados:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File herramientas/GenerarApkFirmado.ps1 -RutaJava 'C:\Ruta\Android Studio\jbr' -SoloVerificar
```

Si se decide actualizar expresamente el entregable:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File herramientas/GenerarApkFirmado.ps1 -Destino TelefonoUsb -RutaJava 'C:\Ruta\Android Studio\jbr' -NombreArchivoEntrega junta-vecinal-registro-vecinos.apk
```

El script verifica la firma y actualiza APK, JSON y SHA-256. También contempla destinos `TelefonoWifi`, `Emulador` y `ServidorHttps`. El APK entregado está preparado para **TelefonoUsb**; una modalidad Wi-Fi requiere adaptar direcciones y accesibilidad de red y no es necesaria para esta evaluación.

### 15.3. Integridad del APK entregado

```powershell
Get-FileHash .\entregables\apk\junta-vecinal-registro-vecinos.apk -Algorithm SHA256
```

SHA-256 de la entrega 1.2 revisada:

```text
380a2d4a4cec4cf6d514409d492be569c08bb09269fb7e2cd0fb6d600a141419
```

Huella pública SHA-256 del certificado original:

```text
aeb89896245407743d81b02f28c533acb38aeded5f4548770e06db99def23ceb
```

Compare con los archivos de metadatos de la misma entrega. Estas huellas públicas permiten verificar el archivo y la continuidad de firma sin revelar su clave privada.

## 16. Recorrido de evaluación para el profesor

### 16.1. Condiciones previas

- Tres servicios con salud correcta, dispositivo conectado al backend y acceso a internet.
- Cuentas de `directiva` y `tesoreria` disponibles por el canal privado de evaluación. También existe la cuenta previa `vecino` para consultas de prueba.
- Un nombre de usuario nuevo para el alta, correo ficticio admitido en el modo de evaluación y contraseña elegida y conservada privadamente.
- Una fecha futura y un bloque **realmente disponibles**. La reserva de la evidencia principal ya está aprobada y ocupa su bloque; no se debe reutilizar como si estuviera libre.
- Un motivo reconocible, por ejemplo `EVALUACION-PROFESOR-<fecha-hora>`, para localizar la nueva prueba.

### 16.2. Secuencia y resultado esperado

| Paso | Perfil y acción | Resultado esperado | Evidencia |
| --- | --- | --- | --- |
| 1 | Desde acceso: Crear cuenta de vecino | Solicitud pendiente; no se abre sesión de negocio | Perfil con rol VECINO, pendiente e inactivo |
| 2 | Intentar ingresar con la nueva cuenta y contraseña correcta | Acceso bloqueado hasta revisión | Mensaje de estado de la solicitud |
| 3 | Directiva → Perfil → Solicitudes de vecinos → Actualizar solicitudes | Aparece la cuenta nueva | Usuario y solicitud identificados |
| 4 | Directiva aprueba y confirma | Cuenta habilitada y revisión registrada | Estado, responsable, fecha y versión del perfil |
| 5 | Cerrar sesión e ingresar con el nuevo Vecino | Perfil correcto e inicio con datos del servidor | Nombre y rol Vecino |
| 6 | Solicitar arriendo, elegir fecha, bloque y motivo | Disponibilidad real; aviso de feriado cuando corresponde | Formulario y respuesta externa |
| 7 | Enviar solicitud | Reserva PENDIENTE visible en la lista propia | UUID, solicitante, fecha, hora y motivo en Reservas |
| 8 | Directiva localiza y aprueba esa solicitud | Reserva APROBADA y bloque ocupado | Misma fila con estado y versión actualizados |
| 9 | Tesorería abre la reserva aprobada y registra un importe de evaluación | Pago confirmado y movimiento de ingreso vinculado | `id_reserva`, monto, tipo e identidad de registrador |
| 10 | Vecino actualiza reservas | Aprobada y Pagada | Coincidencia con los datos del servidor |
| 11 | Vecino abre avisos y marca como leídos | Avisos de la operación y lectura guardada | `usuarios.avisos`, incluida `leido_en` |
| 12 | Consultar Transparencia y Finanzas según el perfil | Resumen permitido; detalle y registro solo para los roles autorizados | Totales de la base y restricciones de acceso |
| 13 | Después de descargar datos, cortar temporalmente la conexión con el backend y actualizar | Modo de consulta; datos guardados y escrituras bloqueadas | Advertencia visible y botones deshabilitados |
| 14 | Restablecer USB/puertos y actualizar con conexión | Perfil validado y datos recuperados del backend | Desaparece el modo de consulta |
| 15 | Ejecutar los SELECT de comprobación | Las mismas identidades, reserva y pago están persistidos | Comparación de UUID, motivo, estado e importe |

Para probar el rechazo de una cuenta, utilice **otra cuenta nueva** y registre un motivo de rechazo. Para edición y cancelación de reservas, utilice **otras solicitudes pendientes** antes de que sean aprobadas. Así se respetan los estados finales de cada flujo.

Las operaciones reales dejan registros en Supabase. Identifique los importes como datos de evaluación: el movimiento financiero no tiene eliminación desde esta aplicación y no representa una transferencia bancaria.

### 16.3. Cómo explicar la integración durante la demostración

Al enviar la solicitud, señale que Android ejecuta HTTP contra Reservas, que este verifica al usuario en Usuarios y persiste en PostgreSQL. Al aprobar, muestre que otro perfil ve el mismo UUID actualizado. Al pagar, explique que Finanzas valida la reserva antes de registrar el ingreso. Finalmente, compare los datos con SQL: eso permite distinguir una respuesta de pantalla de una operación realmente persistida.

## 17. Comprobar la persistencia con SQL

### 17.1. Evidencia ya registrada del video principal

| Elemento | Identificador o valor |
| --- | --- |
| Usuario ficticio | `examen.vecino.202612142309` |
| UUID del perfil | `08a31817-ff9d-460c-beb8-551fa6bb60ad` |
| Estado final del perfil | APROBADA, activo, rol VECINO, revisado por Directiva |
| UUID de la reserva | `1550ca9f-696a-4bea-8959-251d3487d6cf` |
| Motivo | `Examen final - Taller vecinal 202612142309` |
| Fecha y hora de la reserva | 25/12/2026, 13:00 |
| Estado final de la reserva | APROBADA |
| UUID del movimiento | `73d57a2a-ffb9-4112-84b4-3e95dd60f608` |
| Importe y tipo | $15.000, INGRESO, registrado por un perfil TESORERIA |
| Avisos comprobados del vecino | 3, los 3 con fecha de lectura en la evidencia registrada |

El estado inicial del mismo perfil se conserva en `PerfilAntesDeAprobacion.json`: PENDIENTE, inactivo y versión 0. Una consulta actual a la base muestra su estado posterior; la instantánea documenta el momento previo, no una segunda cuenta.

### 17.2. Consultas de solo lectura

En el **proyecto Supabase existente**, abra SQL Editor con el acceso autorizado y ejecute [ConsultasEvidencia.sql](video/ConsultasEvidencia.sql). No necesita ejecutar migraciones ni cambiar datos para consultar la evidencia.

Para mostrar la relación completa en una sola consulta:

```sql
select
    p.nombre_usuario,
    p.id_usuario,
    p.rol,
    p.estado_registro,
    p.activo,
    d.nombre_usuario as cuenta_que_aprobo,
    p.revisado_en,
    r.id as id_reserva,
    r.fecha,
    r.hora,
    r.motivo,
    r.estado as estado_reserva,
    m.id as id_movimiento,
    m.id_reserva as reserva_del_pago,
    m.monto_en_pesos,
    m.tipo,
    t.rol as rol_que_registro_el_pago
from usuarios.perfiles p
left join usuarios.perfiles d on d.id_usuario = p.revisado_por
join reservas.solicitudes r on r.id_solicitante = p.id_usuario
join finanzas.movimientos m on m.id_reserva = r.id
join usuarios.perfiles t on t.id_usuario = m.id_registrador
where p.nombre_usuario = 'examen.vecino.202612142309'
  and r.id = '1550ca9f-696a-4bea-8959-251d3487d6cf';
```

Para comprobar los avisos y su lectura:

```sql
select a.titulo, a.mensaje, a.creado_en, a.leido_en
from usuarios.avisos a
join usuarios.perfiles p on p.id_usuario = a.id_destinatario
where p.nombre_usuario = 'examen.vecino.202612142309'
order by a.creado_en;
```

Se espera que la reserva del pago coincida con la reserva mostrada en Android, que el importe sea 15000 y que el registrador sea Tesorería. Para una prueba nueva, cambie los filtros por el usuario, motivo o UUID de esa nueva prueba. La consulta completa con `JOIN` a movimientos devolverá filas una vez que exista el pago; para revisar una solicitud todavía impaga utilice el SELECT de reservas separado del archivo de evidencia.

Estas consultas cruzadas requieren el acceso administrativo autorizado del evaluador. Las cuentas de servicio conservan sus permisos limitados a su esquema; no se deben ampliar para ejecutar la demostración.

Las fechas `timestamptz` pueden aparecer en UTC en SQL y con hora de Chile en la interfaz. Compare el instante y la zona horaria antes de interpretar esa diferencia como un cambio de datos.

## 18. Pruebas y resultados registrados

### 18.1. Qué se prueba

| Área | Casos cubiertos por el código y las verificaciones documentadas |
| --- | --- |
| Android: permisos | Acceso por perfil, recursos propios, cambios de cuenta y de rol |
| Android: formularios | Reserva, registro de vecino, montos, errores y estados de presentación |
| Android: transporte | Errores HTTP, pérdida de conexión y recuperación de lecturas sin reenvío automático de escrituras |
| Android: caché | Vigencia, reloj, separación de cuentas y entornos, bloqueo de escrituras y recuperación |
| Android instrumentado | Almacenamiento, Keystore, reapertura de SQLite y recorridos de interfaz optativos |
| Feriados | Conversión de datos, validación, alcance regional, errores, cancelación y proveedor real optativo |
| Usuarios | JWT, acceso, límites, sesiones, registro, revisión, avisos y persistencia |
| Reservas | Roles, propiedad, disponibilidad, transiciones, versiones, restricciones y eventos |
| Finanzas | Montos, autorización, reserva aprobada, idempotencia, unicidad, resúmenes y eventos |
| Entre servicios | Validación de perfiles, consulta interna de reservas y entrega o recuperación de avisos |

### 18.2. Resultados con evidencia documental

| Verificación registrada | Resultado | Referencia |
| --- | --- | --- |
| Android JVM, registro y reorganización del 14/12 | 78 casos: 76 correctos, 2 remotos optativos omitidos, 0 fallos y 0 errores | [Resultados de registro](../documentacion/ResultadosRegistroVecinos.md) y [reorganización](../documentacion/ResultadosReorganizacion.md) |
| Android Lint en esa etapa | 0 errores, 42 advertencias | Mismas guías de resultados |
| Suite de Usuarios con pruebas reales habilitadas para el registro | 108 casos: 107 correctos, 1 optativo omitido, 0 fallos y 0 errores | [Resultados de registro](../documentacion/ResultadosRegistroVecinos.md) |
| Caso de alta completa, ejecutado por separado | 1 correcto; creó dos cuentas ficticias para aprobar y rechazar | [Resultados de registro](../documentacion/ResultadosRegistroVecinos.md) |
| Persistencia de revisión de vecinos | 5 casos correctos con rollback | [Resultados de registro](../documentacion/ResultadosRegistroVecinos.md) |
| Comprobación HTTP con las tres cuentas originales | 33 comprobaciones correctas; incluye respuestas de rechazo esperadas | [Resultados del notebook](../documentacion/ResultadosNotebook.md) y [registro](../documentacion/ResultadosRegistroVecinos.md) |
| Conexión Android a los tres servicios después del traslado | 1 caso optativo correcto, ejecutado por separado | [Resultados de reorganización](../documentacion/ResultadosReorganizacion.md) |
| Compilación tras separar carpetas | APK debug y evaluacion correctos, firma conservada | [Resultados de reorganización](../documentacion/ResultadosReorganizacion.md) |
| Recorrido principal grabado | 8 etapas de interfaz correctas; perfil, reserva, pago y avisos persistidos | [Evidencias del video](video/LEEME.md) y [comprobación cruzada](video/ComprobacionCruzadaSupabase.json) |
| Revisión de los videos publicables | MP4 decodificados; copia del equipo sin audio y sin escenas de credenciales; original privado ignorado | [Edición del video del equipo](video/EdicionVideoEquipo.json) |

Las cifras corresponden a ejecuciones de distintos alcances. El caso optativo de alta se ejecutó aparte para no crear cuentas en cada pasada y no se debe sumar como un caso único adicional de la misma suite. Las guías de Reservas, Finanzas y avisos conservan los resultados específicos de sus respectivas etapas.

Los **68 tests** citados en la entrega inicial pertenecen a un momento anterior. La referencia documentada del frontend posterior es la suite de 78 casos indicada arriba. Los informes locales pueden contener solamente el último subconjunto ejecutado; los archivos de resultados por etapa conservan el contexto de cada ejecución.

Al redactar este README se revisaron código, configuraciones públicas, metadatos y evidencias existentes. La edición documental no constituye una nueva ejecución de todas las suites ni una nueva aprobación o pago en Supabase.

### 18.3. Reproducir las comprobaciones automáticas

Frontend, desde la raíz con el JBR de Android Studio:

```powershell
.\frontend\gradlew.bat -p frontend :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Backend, con Java 17, para cada servicio:

```powershell
Push-Location backend/servicio-usuarios
.\mvnw.cmd -B -ntp verify
Pop-Location

Push-Location backend/servicio-reservas
.\mvnw.cmd -B -ntp verify
Pop-Location

Push-Location backend/servicio-finanzas
.\mvnw.cmd -B -ntp verify
Pop-Location
```

Las conexiones reales son optativas y requieren habilitación y configuración privada. Ejemplo de consulta desde el cliente Android contra los servicios ya iniciados:

```powershell
$env:ANDROID_PROBAR_MICROSERVICIOS = 'true'
.\frontend\gradlew.bat -p frontend :app:testDebugUnitTest --rerun-tasks --tests 'com.example.juntavecinal_grupox.PruebasConexionBackend'
Remove-Item Env:\ANDROID_PROBAR_MICROSERVICIOS
```

`--rerun-tasks` fuerza esa comprobación para que una ejecución anterior con la variable desactivada no se reutilice como resultado actualizado. La conexión real a Nager.Date se habilita con `ANDROID_PROBAR_API_FERIADOS=true` en su prueba específica. Usuarios dispone, entre otras, de opciones `USUARIOS_PROBAR_CONEXION_REAL`, `USUARIOS_PROBAR_SESIONES_REALES` y `USUARIOS_PROBAR_REGISTROS_REALES`; las guías de cada servicio describen su uso.

`USUARIOS_PROBAR_ALTA_EVALUACION=true` habilita un caso que **crea cuentas ficticias persistentes**. Debe ejecutarse de forma deliberada en el entorno de evaluación. Los recorridos instrumentados con servidor simulado, los tests unitarios y las pruebas con Supabase real tienen objetivos distintos; una respuesta simulada no acredita persistencia remota.

Los informes nuevos se generan en `frontend/app/build/reports/`, `frontend/app/build/test-results/` y `backend/servicio-*/target/surefire-reports/`. Esas carpetas son locales y no se versionan como parte del código.

## 19. Videos y alcance de las evidencias

### 19.1. Video principal: 05:53

[ExamenFinalJuntaVecinal.mp4](video/ExamenFinalJuntaVecinal.mp4) es un MP4 Full HD de 1920 × 1080 a 25 fps, sin pista de audio y con explicaciones en español dentro de la imagen. Se grabó el frontend en un **emulador, variante debug**, conectado a los tres servicios y a Supabase reales. El APK firmado de entrega no fue sustituido para grabarlo.

| Minuto aproximado | Escena |
| --- | --- |
| 00:00 | Presentación y contexto |
| 00:14 | Entorno utilizado |
| 00:28 | Creación del vecino ficticio |
| 01:01 | Directiva revisa y aprueba la cuenta |
| 01:38 | Acceso del vecino, reserva y feriado |
| 02:14 | Aprobación de la reserva |
| 02:34 | Tesorería registra el pago |
| 03:12 | Vecino: reserva pagada, avisos, lectura y transparencia |
| 03:48 | Caché en modo de consulta sin backend |
| 04:03 | Reconexión |
| 04:16 | Preparación de la comprobación de persistencia |
| 04:28 | Consultas SQL reales |
| 05:37 | Resultados finales |

Las operaciones se ejecutaron mediante una automatización de la interfaz real. Al cambiar de rol se autenticó contra la API mediante el repositorio normal y se abrió la sesión guardada; se omitió introducir las credenciales en pantalla. El registro del vecino, la revisión, la reserva, el pago y la lectura se realizaron con sus pantallas y servicios, sin insertar filas SQL para simular esos pasos.

El apartado SQL muestra un **visor local de evidencia**, identificado como tal, que ejecutó SELECT contra PostgreSQL real mediante TLS con verificación del certificado. Ese visor no se presenta como el panel administrativo de Supabase. La comprobación cruzada del conector Supabase aporta una lectura independiente. Los resultados guardados y sus fechas están incluidos en la entrega.

### 19.2. Video complementario del equipo: 02:14

[VideoEjemploPublicable.mp4](video/VideoEjemploPublicable.mp4) muestra la aplicación en un **teléfono físico**, con su tema oscuro y acciones de Directiva, Vecino y Tesorería. Se conserva como evidencia complementaria del uso en el dispositivo.

La copia publicada tiene resolución 576 × 1280 a 30 fps y no contiene audio, de acuerdo con la decisión del equipo. Las escenas de registro e ingreso de credenciales fueron sustituidas por rótulos y el correo de la revisión quedó cubierto con bandas opacas. El original permanece intacto y privado, fuera de Git.

Esta grabación y el video principal corresponden a pruebas diferentes. Los UUID y las consultas de `ConsultasEvidencia.sql` identifican la cuenta ficticia del **video principal**; no se atribuyen automáticamente a la persona o reserva del video complementario.

## 20. Problemas frecuentes

| Síntoma | Comprobación o solución |
| --- | --- |
| Android Studio indica «módulo no especificado» | Abrir `frontend/`, sincronizar Gradle y seleccionar `app` con una variante válida |
| Gradle falla por la versión de Java | Revisar el JBR y la JVM 25 configurada; distinguirla del JDK 17 del backend |
| El script indica que falta un JAR | Compilar el servicio con Maven Wrapper y Java 17 antes de usar `IniciarBackend.ps1` |
| Faltan configuraciones al clonar | Recuperar los tres archivos privados por el canal autorizado; una plantilla vacía no contiene las credenciales reales |
| Puerto ocupado | Identificar el proceso y comprobar su salud; el iniciador no duplica servicios ni termina procesos por su cuenta |
| `adb devices` no muestra el teléfono | Usar cable de datos, depuración USB, teléfono desbloqueado y revisar controladores del equipo |
| ADB muestra `unauthorized` | Aceptar la autorización de depuración en el teléfono y volver a consultar |
| Hay varios dispositivos | Especificar el identificador con `-Dispositivo` y `adb -s` |
| El APK instalado no permite crear vecinos o no muestra el logo | Confirmar que sea `junta-vecinal-registro-vecinos.apk`, versión 1.2, no el APK anterior |
| «No se pudo confirmar la operación…» | Revisar los tres servicios, las direcciones y ADB; actualizar antes de repetir, porque el servidor pudo haber guardado la escritura |
| La cuenta nueva sigue bloqueada | Entrar con Directiva, actualizar solicitudes y revisar el estado; tener identidad en Auth no implica estar aprobado |
| No aparece una nueva solicitud en Directiva | Pulsar Actualizar solicitudes; la pantalla de revisión exige conexión y no utiliza caché |
| Bloque ocupado o conflicto `409` | Actualizar y elegir un bloque libre; una aprobación previa o una versión distinta impiden sobrescribir los datos |
| No aparece Registrar pago | Debe ser Tesorería, una reserva aprobada, pago pendiente y conexión disponible |
| El aviso tarda en aparecer | Actualizar; la entrega entre servicios es diferida y tiene reintentos |
| Se muestra Modo de consulta | Se está utilizando una copia local; restablecer backend y actualizar con conexión para escribir |
| Hay datos ausentes sin conexión | Solo están disponibles los recursos y páginas previamente descargados y vigentes |
| Nager.Date falla | Comprobar internet del teléfono y reintentar; el fallo externo por sí solo no cambia la disponibilidad del backend |
| Se cambió la red Wi-Fi usando USB | Volver a comprobar internet; las redirecciones USB no dependen de compartir Wi-Fi. Tras reconectar el cable, ejecutar de nuevo la conexión ADB |
| El computador se apagó | Iniciar los servicios otra vez, comprobar salud y rehacer las conexiones del teléfono |
| Falla una actualización de APK por firma | Recuperar la firma original y verificar el paquete; no generar otra clave ni desinstalar como primer paso, porque se puede perder el almacenamiento local |

## 21. Evolución del proyecto y límites de esta entrega

### 21.1. Hitos del desarrollo

| Hito | Cambio y evidencia |
| --- | --- |
| Integración Android y almacenamiento local | Separación de responsabilidades, consumo real, sesión y caché cifradas; [guía](../documentacion/AlmacenamientoLocal.md) |
| API externa de feriados | Consulta por fecha y año, errores, estados y pruebas; commit `af0f55c` |
| Primera entrega firmada | APK de evaluación y guía de instalación; commit `835d029` |
| Recuperación HTTP | Corrección de lecturas con conexiones reutilizadas y pruebas de no reenvío de escrituras; commit `d04a7e2` |
| Registro y aprobación de vecinos | Perfil pendiente, revisión, restricciones, migración y pruebas reales; commit `7d572ef` |
| Identidad visual | Logo dentro de la app y como icono, actualización a 1.2 y continuidad de firma; commit `fc3820e` |
| Organización definitiva | Android en `frontend/`, servicios en `backend/`, herramientas y guías ajustadas; commit `fbab65b` |
| Evidencias finales | Video completo, video del equipo protegido, SQL y resultados; commit `149eb2e` |

Algunas guías conservan la fecha y el estado de una etapa anterior: pueden mencionar que el teléfono aún estaba pendiente o que Auth tenía deshabilitadas las altas antes del módulo de registro. Este README y las evidencias fechadas del registro y de los videos describen el corte final. Los documentos anteriores se mantienen como historial técnico.

### 21.2. Alcance de evaluación y mejoras futuras

| Aspecto | Estado y alcance |
| --- | --- |
| Backend público | La entrega se ejecuta localmente; publicar servicios HTTPS estables es una etapa de despliegue posterior |
| Alta de vecinos | Funcional con aprobación; la confirmación de correo está desactivada para evaluar con correos ficticios |
| Cuentas privilegiadas | Se utilizan las cuentas autorizadas de evaluación; el registro público no crea Directiva ni Tesorería |
| Recuperación de contraseña | No se entrega como un flujo completo de interfaz; requeriría revisar correo, envío y recuperación antes de operación real |
| Correo para uso real | Deben verificarse envío, redirecciones y confirmación; la marca automática de Auth no acredita propiedad del correo |
| Finanzas | Libro de registro y rendición; sin pagos bancarios y sin edición o eliminación de movimientos desde la app |
| Reservas finalizadas | Las aprobadas, rechazadas y canceladas no se reabren ni modifican en esta versión |
| Avisos | Bandeja consultable con entrega diferida; sin integración de notificaciones push |
| Operación sin conexión | Consulta temporal de copias de hasta 24 horas; las escrituras requieren volver al servidor |
| Infraestructura | Una instancia PostgreSQL compartida por esquemas limita el aislamiento de disponibilidad entre servicios |
| Calidad | Hay pruebas y evidencia funcional, con advertencias de Lint documentadas; no se declara cobertura del 100 % ni una auditoría integral |
| Configuración de seguridad futura | Revisar endurecimiento de despliegue, validación TLS de conexiones y protección de contraseñas según la configuración de Auth disponible para operación real |

## 22. Documentación y ruta sugerida de lectura

| Para entender o realizar… | Documento |
| --- | --- |
| Resumen general del repositorio | [LEEME de la raíz](../LEEME.md) |
| Proyecto Android y comandos desde `frontend/` | [Frontend](../frontend/LEEME.md) |
| Servicios y ejecución | [Backend](../backend/LEEME.md) |
| Separación de responsabilidades y contratos | [Arquitectura del backend](../backend/documentacion/ArquitecturaBackend.md) |
| Configuración y cuentas de evaluación | [Servicio de Usuarios](../backend/servicio-usuarios/LEEME.md) y [configuración](../backend/documentacion/ConfigurarServicioUsuarios.md) |
| Reglas y pruebas de reservas | [Servicio de Reservas](../backend/servicio-reservas/LEEME.md) |
| Reglas y pruebas financieras | [Servicio de Finanzas](../backend/servicio-finanzas/LEEME.md) |
| Esquemas y permisos | [Supabase](../backend/supabase/LEEME.md) |
| Registro y aprobación | [Registro de vecinos](../documentacion/RegistroVecinos.md) |
| Persistencia y consulta local | [Almacenamiento local](../documentacion/AlmacenamientoLocal.md) |
| Integración de APIs en Android | [Integrar Android](../documentacion/IntegrarAndroid.md) |
| Feriados | [API externa](../documentacion/ApiFeriados.md) |
| Entrega de eventos y operación de avisos | [Configurar avisos](../backend/documentacion/ConfigurarAvisos.md) |
| Instalación y USB | [Instalar APK](../documentacion/InstalarApk.md) y [presentación con teléfono](../documentacion/PresentacionTelefono.md) |
| Resultados por etapa | [Notebook](../documentacion/ResultadosNotebook.md), [registro](../documentacion/ResultadosRegistroVecinos.md), [logo](../documentacion/ResultadosLogoAplicacion.md), [reorganización](../documentacion/ResultadosReorganizacion.md) |
| Videos y registros del examen | [Evidencias finales](video/LEEME.md) |

Para una revisión de código guiada, comience en `ActividadPrincipal` y `NavegacionAplicacion`, continúe en `PrincipalViewModel` y siga una acción hacia su repositorio Android. Después abra el controlador y servicio Spring Boot correspondiente y contraste su persistencia con las migraciones y la consulta SQL. Ese recorrido permite observar en un caso concreto cómo la interfaz, el backend, Auth y la base de datos forman el mismo sistema.
