# Reorganización de frontend y backend

Comprobación del **14 de diciembre de 2026**, partiendo del commit `fc3820e` y de un árbol de trabajo limpio.

## Estructura final

```text
frontend/
  app/
  gradle/
  .idea/
  build.gradle.kts
  settings.gradle.kts
  gradle.properties
  gradlew
  gradlew.bat
backend/
  servicio-usuarios/
  servicio-reservas/
  servicio-finanzas/
  supabase/
herramientas/
documentacion/
entregables/
```

También se trasladaron el archivo local del SDK y las carpetas de trabajo de Android. Siguen excluidos de Git junto con las compilaciones. La configuración de Git de Android Studio apunta al repositorio de la carpeta superior.

La firma privada original permanece en `firma/` y `configuracion-firma.properties`, en la raíz. Los tres archivos privados de los servicios permanecen en sus carpetas de `backend/`. El ajuste de Gradle lee la firma desde la raíz del repositorio.

## Comprobaciones realizadas

| Comprobación | Resultado real |
| --- | --- |
| Inventario antes y después del traslado | 140 archivos versionados preservados íntegros al moverlos |
| Ajustes posteriores dentro de los archivos trasladados | Solo `app/build.gradle.kts`, para la ruta de firma, y `.idea/vcs.xml`, para el repositorio padre |
| Compilación limpia desde la raíz con `-p frontend` | APK debug y evaluacion generados correctamente |
| Suite automática Android | 78 casos: 76 correctos, 2 optativos omitidos, 0 fallos y 0 errores |
| Android Lint | 0 errores, 42 advertencias |
| Prueba optativa de Android contra los tres microservicios | 1 caso correcto, ejecutado por separado desde la nueva ubicación con las cuentas reales |
| Generador de APK con `-SoloVerificar` | Compilación y verificación de firma correctas desde `frontend/` |
| Generador de recursos del logo | Regenera los recursos en `frontend/app/src/main/res/` |
| Salud de Usuarios, Reservas y Finanzas | Disponibles en 8081, 8080 y 8082 |
| Comparación de los tres archivos privados, configuración de firma, almacén y dos APK entregados | Los siete conservan sus huellas anteriores |
| Enlaces locales de las guías | 87 comprobados, ninguno roto |
| Revisión de secretos conocidos en archivos publicables | Cero coincidencias; configuraciones y archivos generados excluidos de Git |

La prueba real de conexión usa las cuentas existentes y consulta datos o comprueba rechazos de escrituras inválidas; no crea reservas ni movimientos. Verifica además que el cliente Android encuentra las credenciales privadas en el repositorio padre desde su nuevo directorio de trabajo.

No se aplicaron migraciones ni se modificaron recursos de Supabase como parte de la reorganización. Los cambios de backend corresponden únicamente a la documentación. Se conservan la versión Android **1.2-evaluacion**, código 3, el identificador, la firma y los puertos de conexión. Los APK publicados en `entregables/apk/` no se sustituyeron.

## Abrir y trabajar

En Android Studio utiliza **File → Open** y selecciona **`frontend/`**, después sincroniza Gradle. Las instrucciones completas están en [Frontend Android](../frontend/LEEME.md).

Desde la raíz:

```powershell
.\frontend\gradlew.bat -p frontend :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

Dentro de `frontend/` utiliza `./gradlew.bat` sin `-p frontend`. Las herramientas de `herramientas/` se siguen invocando desde la raíz del repositorio. Las guías de integración, almacenamiento, feriados y registro incluyen las rutas actualizadas.

## Revisión de Git

El traslado se hizo sin preparar el índice ni crear un commit. Por eso, antes de añadir los cambios, Git puede mostrar las rutas anteriores como eliminadas y `frontend/` como nueva. Incluye ambas partes al preparar el commit para que se registre el traslado completo. El historial permanece en el único repositorio de la raíz.

Las guías PDF y las evidencias de entregas anteriores conservan su contexto histórico; las instrucciones de esta estructura están en los archivos Markdown actuales.
