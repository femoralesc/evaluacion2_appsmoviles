# API externa de feriados

Android consume directamente la API pública de Nager.Date para informar sobre feriados de Chile al solicitar o editar una reserva. Esta integración es independiente de Supabase Auth y de las APIs de los tres microservicios. No requiere una clave ni envía credenciales de la aplicación al proveedor.

## Consulta y comportamiento

Se utiliza `GET https://date.nager.at/api/v3/PublicHolidays/{anio}/CL`. El año procede de la fecha seleccionada, interpretada estrictamente como `dd/MM/uuuu`; no está fijado en 2026. La respuesta contiene fechas ISO `yyyy-MM-dd`, nombres, país, alcance nacional o regional y tipos de feriado.

La app muestra carga, un aviso con el nombre del feriado, un resultado sin feriados o un error con **Reintentar feriados**. Se consideran los registros de tipo `Public`; un registro regional se identifica como tal y muestra los códigos de sus regiones. La app no infiere la región del usuario ni presenta un feriado regional como nacional.

El aviso es informativo: ni un feriado ni un fallo del proveedor bloquean por sí mismos el envío de una solicitud. La disponibilidad y los permisos siguen siendo responsabilidad del backend de Reservas. Un fallo de los microservicios puede impedir reservar por las reglas existentes, aunque la consulta de feriados funcione.

## Organización

| Archivo | Responsabilidad |
| --- | --- |
| `model/FeriadoDto.kt` | Campos de la respuesta externa con `SerializedName` |
| `model/Feriado.kt` | Fecha validada, nombre y alcance para la aplicación |
| `model/EstadoFeriados.kt` | Fecha consultada, carga, resultado y error |
| `repository/FeriadosApi.kt` | Contrato Retrofit, con el año como parámetro obligatorio |
| `repository/ClienteFeriados.kt` | Cliente externo separado del cliente autenticado de Spring Boot |
| `repository/RepositorioFeriados.kt` | Consulta, validación y reutilización de respuestas por año |
| `viewmodel/PrincipalViewModel.kt` | Consulta por fecha, cancelación, reintentos y publicación del estado |
| `ui/componentes/AvisoFeriados.kt` | Presentación del resultado y su alcance |
| `ui/pantallas/PantallaFormularioReserva.kt` | Selección de fecha y visualización del estado recibido |

La pantalla ya no llama a Retrofit. La navegación comunica la fecha al ViewModel, que consulta disponibilidad y feriados por separado. Una respuesta anterior no reemplaza la fecha más reciente ni repuebla una sesión cerrada. Las cancelaciones se propagan, sin convertirse en errores de conexión.

## Límites y recuperación

El cliente utiliza HTTPS, con límites de 5 segundos para conectar, 10 para leer y 15 para la llamada completa. No sigue redirecciones ni reintenta automáticamente. El repositorio valida país, año, fechas y metadatos, y no muestra los detalles internos de las excepciones.

Se conservan hasta tres años de respuestas en memoria durante un máximo de 24 horas. Cambiar de día dentro de un año ya consultado evita otra descarga; el botón de reintento fuerza una consulta nueva. Un reloj atrasado obliga a consultar de nuevo. Una consulta fallida no se convierte en una lista vacía válida.

Esta copia es pública y temporal: no se persiste en SQLite ni sobrevive al cierre del proceso. La caché privada cifrada de reservas, finanzas y avisos mantiene su comportamiento anterior. Sin copia vigente y sin internet, se informa que no se pudieron consultar los feriados.

El proveedor es un servicio externo de calendario; su resultado no modifica reglas de aprobación ni constituye un calendario oficial administrado por la junta vecinal.

## Pruebas

Suite automática, lint y APK de desarrollo:

```powershell
.\frontend\gradlew.bat -p frontend :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Esta etapa añade diez pruebas de repositorio y transporte y seis de ViewModel a las 52 anteriores. Comprueban contrato HTTP y ausencia de credenciales, años, datos nacionales y regionales, respuestas incoherentes, vigencia, reintentos, cancelación, cambios rápidos de fecha y cierre de sesión. Las pruebas por defecto usan un servidor local o respuestas simuladas, sin depender de Nager.Date ni de Supabase.

Comprobación opcional con el cliente de producción y la API real:

```powershell
$env:ANDROID_PROBAR_API_FERIADOS='true'
try {
    .\frontend\gradlew.bat -p frontend :app:testDebugUnitTest --tests '*PruebasConexionFeriados' --rerun-tasks
} finally {
    Remove-Item Env:ANDROID_PROBAR_API_FERIADOS
}
```

Consulta el año actual en Chile y el siguiente, sin crear ni modificar datos. Se omite por defecto, al igual que la prueba optativa contra los microservicios reales.

Cuatro pruebas de interfaz con un emulador iniciado, sin necesitar un proveedor externo ni los microservicios:

```powershell
.\frontend\gradlew.bat -p frontend :app:connectedDebugAndroidTest `
  '-Pandroid.testInstrumentationRunnerArguments.class=com.example.juntavecinal_grupox.PruebasInterfazFeriados'
```

Comprueban el aviso nacional con envío habilitado, el alcance regional, el reintento ante error y el indicador de carga. El recorrido completo de reserva y lectura de avisos se conserva en [Integrar Android](IntegrarAndroid.md).

## Verificación realizada

El 4 de diciembre de 2026 pasaron las 68 pruebas unitarias automáticas; las dos comprobaciones remotas quedaron omitidas en esa ejecución por ser optativas. Se ejecutó además, por separado y correctamente, la consulta real de feriados para Chile en 2026 y 2027. En Android 17 pasaron las cuatro pruebas nuevas de interfaz y el recorrido completo de reserva y lectura de avisos. Este último espera a que termine la carga inicial antes de abrir el formulario.

`lintDebug` y `assembleDebug` finalizaron correctamente. Lint informó 42 advertencias y ningún error. El APK de desarrollo final conserva los puertos habituales 8081, 8080 y 8082 del emulador; los puertos 18181, 18180 y 18182 se utilizaron exclusivamente para los servidores simulados de la prueba. El APK firmado y su comprobación posterior de feriados se documentan en [Instalar el APK](InstalarApk.md).

## Referencias

- [Proveedor y documentación de Nager.Date](https://nagerholidays.com/api).
- [Proyecto del proveedor](https://github.com/nager/Nager.Date).
- [Respuesta del contrato v3 utilizado para Chile en 2026](https://date.nager.at/api/v3/PublicHolidays/2026/CL).
