package com.example.juntavecinal_grupox

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.juntavecinal_grupox.ui.ActividadPrincipal
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.*
import org.junit.runner.RunWith
import java.io.File

/** Requiere el servidor simulado con --permitir-control; nunca utiliza cuentas reales. */
@RunWith(AndroidJUnit4::class)
class PruebasCacheInterfaz {
    @get:Rule val interfaz=createAndroidComposeRule<ActividadPrincipal>()
    private val cliente=OkHttpClient()
    private var controlHabilitado=false
    @Before fun preparar() {
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("cacheSinConexion")=="true")
        if(Build.VERSION.SDK_INT>=37) InstrumentationRegistry.getInstrumentation().uiAutomation
            .grantRuntimePermission("com.example.juntavecinal_grupox","android.permission.ACCESS_LOCAL_NETWORK")
        control("reiniciar","{\"sembrar\":true}")
        controlHabilitado=true
    }
    @After fun limpiar() { if(controlHabilitado) control("reiniciar","{}") }
    private fun control(ruta: String,contenido: String) {
        cliente.newCall(Request.Builder().url("http://10.0.2.2:8081/__pruebas/$ruta")
            .post(contenido.toRequestBody("application/json".toMediaType())).build()).execute().use {
            Assert.assertEquals(200,it.code)
        }
    }
    private fun esperarTexto(texto: String) {
        try { interfaz.waitUntil(25000) { interfaz.onAllNodesWithText(texto).fetchSemanticsNodes().isNotEmpty() } }
        catch(error: Throwable) { throw AssertionError("No se encontró: $texto\n"+interfaz.onRoot().printToString(),error) }
    }
    private fun esperarDisponible() {
        interfaz.waitUntil(25000) { interfaz.onAllNodes(hasContentDescription("Actualizar datos") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
    }
    private fun reconstruirPresentacion() {
        interfaz.activityRule.scenario.onActivity { it.viewModelStore.clear() }
        interfaz.activityRule.scenario.recreate()
    }
    @Test fun restauraLaCopiaSinConexionActualizaAlReconectarYLaEliminaAlSalir() {
        interfaz.waitUntil(10000) { interfaz.onAllNodes(hasText("Ingresar") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        interfaz.onNodeWithText("Usuario").performTextInput("vecino")
        interfaz.onNodeWithText("Contraseña").performTextInput("clave-prueba")
        interfaz.onNodeWithText("Ingresar").performClick()
        esperarTexto("Hola, Vecina de prueba")
        esperarDisponible()
        interfaz.onNodeWithText("Reservas",substring=false).performClick()
        esperarTexto("Reserva guardada")
        control("conexion","{\"disponible\":false}")
        reconstruirPresentacion()
        esperarTexto("Modo de consulta")
        esperarDisponible()
        interfaz.onNodeWithText("Reservas",substring=false).performClick()
        esperarTexto("Reserva guardada")
        interfaz.onNodeWithText("Nueva solicitud de arriendo").assertIsNotEnabled()
        val contexto=InstrumentationRegistry.getInstrumentation().targetContext
        val captura=File(contexto.getExternalFilesDir(null),"CacheSinConexion.png")
        captura.outputStream().use { interfaz.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it) }
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("cp "+captura.absolutePath+" /data/local/tmp/CacheSinConexion.png").use {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use { salida->salida.readBytes() }
        }
        interfaz.onNodeWithContentDescription("Avisos").performClick()
        esperarTexto("Aviso guardado")
        interfaz.onNodeWithText("Marcar como leído").assertIsNotEnabled()
        control("actualizar","{}")
        control("conexion","{\"disponible\":true}")
        interfaz.onNodeWithText("Actualizar con conexión").performClick()
        esperarDisponible()
        interfaz.onNodeWithText("Modo de consulta").assertDoesNotExist()
        interfaz.onNodeWithText("Reservas",substring=false).performClick()
        esperarTexto("Reserva actualizada")
        interfaz.onNodeWithText("Nueva solicitud de arriendo").assertIsEnabled()
        control("conexion","{\"disponible\":false}")
        interfaz.onNodeWithContentDescription("Actualizar datos").performClick()
        esperarTexto("Modo de consulta")
        esperarDisponible()
        interfaz.onNodeWithText("Perfil").performClick()
        interfaz.onNodeWithText("Cerrar sesión").performClick()
        esperarTexto("Iniciar sesión")
        reconstruirPresentacion()
        esperarTexto("Iniciar sesión")
        interfaz.onNodeWithText("Modo de consulta").assertDoesNotExist()
    }
}
