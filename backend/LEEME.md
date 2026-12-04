# Backend de Junta Vecinal

Base descargada de Spring Initializr para comenzar el desarrollo por etapas. El primer servicio es `servicio-reservas`; por ahora arranca y expone su salud, sin operaciones de negocio ni conexion a Supabase. Tener este primer servicio no significa que la arquitectura de microservicios este terminada.

También está implementado el [servicio de Usuarios](servicio-usuarios/LEEME.md), con sesiones, consulta de perfiles y pruebas. La conexión a PostgreSQL y las sesiones reales de Vecino, Directiva y Tesorería están verificadas. Queda pendiente desactivar el registro público remoto; los pasos están en [Configurar Usuarios](documentacion/ConfigurarServicioUsuarios.md).

## Herramientas

- Spring Boot 4.2.0 estable.
- Java 17 como version de compilacion. Hay un JDK 17 instalado en este equipo.
- Maven Wrapper incluido: no requiere instalar Maven globalmente. La primera ejecucion descarga Maven y las dependencias.
- Spring Web MVC para las futuras rutas REST, Validation para validar formularios en el servidor y Actuator para comprobar la salud.
- Dependencias de pruebas generadas por Spring Initializr.

El frontend Android sigue en su ubicacion actual. La reorganizacion en `frontend/` queda pendiente.

## Ejecutar y verificar en Windows

Desde la raiz del repositorio, en PowerShell:

```powershell
# Selecciona tu JDK 17. Esta ruta corresponde al equipo de desarrollo actual.
$env:JAVA_HOME = 'C:\Users\Kain913\.jdks\ms-17.0.15'
Set-Location backend/servicio-reservas
.\mvnw.cmd clean verify
.\mvnw.cmd spring-boot:run
```

Con el servicio iniciado, consultar `http://localhost:8080/actuator/health` debe devolver HTTP 200 y `{"status":"UP"}`. Se puede cambiar el puerto mediante la variable de entorno `PUERTO_SERVICIO`.

`clean verify` ejecuta una prueba de integracion que inicia el servidor en un puerto disponible y consulta el estado de salud por HTTP. Las pruebas unitarias de las reglas de negocio se incorporaran junto con esas reglas.

Maven esta configurado para descubrir clases `Pruebas*.java` y fallar si no encuentra pruebas. El script oficial `mvnw.cmd` incluye un ajuste para aceptar una carpeta de cache Maven sin enlaces simbolicos en Windows PowerShell.

Para ejecutar el paquete generado:

```powershell
& "$env:JAVA_HOME/bin/java.exe" -jar target/servicio-reservas-0.0.1-SNAPSHOT.jar
```

## Organizacion prevista

El diseño inicial de los tres microservicios, sus datos, permisos y contratos está en [Arquitectura del backend](documentacion/ArquitecturaBackend.md). Describe el comportamiento previsto; solo la base de Reservas está implementada actualmente.

La primera migración de PostgreSQL ya está aplicada en Supabase. Su estructura, permisos y verificación están en [Base de datos](supabase/LEEME.md). La integración de GitHub debe usar `backend` como directorio de trabajo para encontrar `supabase/`.

Las clases propias tendran nombres en espanol. Al implementar las operaciones se separaran los controladores en `controlador/`, las reglas en `servicio/`, los modelos y DTO en `model/` y el acceso a datos en `repository/`. Las carpetas se crearan al agregar su contenido.

## Proximas etapas

1. Diseño inicial documentado: Usuarios administra perfiles, sesiones y avisos; Reservas administra solicitudes y disponibilidad; Finanzas administra movimientos y pagos. Consultar el documento de arquitectura antes de implementar.
2. Crear el proyecto de Supabase y elegir la region. Obtener desde Connect la configuracion PostgreSQL; para una red IPv4 se puede usar Session pooler. Configurar las credenciales mediante variables de entorno locales, sin subirlas al repositorio.
3. Disenar las tablas, relaciones y migraciones. Agregar Spring Data JPA, el controlador PostgreSQL y migraciones versionadas al implementar la persistencia. Separar los datos de cada servicio y definir los permisos de acceso.
4. Implementar y probar las operaciones de reservas, autorizacion por rol y validaciones; luego conectar Android.
5. Evaluar una API de feriados para informar al vecino al elegir una fecha. Comprobar cobertura de Chile, condiciones de uso y comportamiento ante errores antes de integrarla.

Reservas sigue siendo una base sin operaciones de negocio. Usuarios tiene autenticación y lectura de perfiles implementadas y comprobadas con PostgreSQL y las cuentas reales de evaluación. Android no está conectado al backend.

## Fuentes

- [Spring Initializr](https://start.spring.io/)
- [Requisitos de Spring Boot](https://docs.spring.io/spring-boot/system-requirements.html)
- [Supabase con Spring Boot](https://supabase.com/docs/guides/getting-started/quickstarts/spring-boot)
- [Conexiones PostgreSQL de Supabase](https://supabase.com/docs/guides/database/connecting-to-postgres)
- [API candidata de feriados: Nager.Holidays](https://nagerholidays.com/api)
