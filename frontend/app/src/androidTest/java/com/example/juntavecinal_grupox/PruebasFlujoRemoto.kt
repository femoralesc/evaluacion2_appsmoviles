package com.example.juntavecinal_grupox

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.juntavecinal_grupox.ui.ActividadPrincipal
import org.junit.*
import org.junit.runner.RunWith
import java.io.File

/** Requiere los servidores HTTP simulados descritos en la guía de integración. */
@RunWith(AndroidJUnit4::class)
class PruebasFlujoRemoto {
    @get:Rule val interfaz=createAndroidComposeRule<ActividadPrincipal>()
    @Before fun permitirConexionLocalEnElEmulador() {
        Assume.assumeTrue("Activa apiSimulada para ejecutar este escenario con los servidores de prueba.",
            InstrumentationRegistry.getArguments().getString("apiSimulada")=="true")
        if(Build.VERSION.SDK_INT>=37) InstrumentationRegistry.getInstrumentation().uiAutomation
            .grantRuntimePermission("com.example.juntavecinal_grupox","android.permission.ACCESS_LOCAL_NETWORK")
    }
    private fun esperarTexto(texto: String) {
        try { interfaz.waitUntil(20000) { interfaz.onAllNodesWithText(texto).fetchSemanticsNodes().isNotEmpty() } }
        catch(error: Throwable) {
            val contexto=InstrumentationRegistry.getInstrumentation().targetContext
            File(contexto.getExternalFilesDir(null),"FalloIntegracion.png").outputStream().use {
                InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG,100,it)
            }
            throw AssertionError("No se encontró: $texto\n"+interfaz.onRoot().printToString(),error)
        }
    }
    @Test fun iniciaSesionSolicitaReservaConsultaAvisosYCierraSesion() {
        interfaz.waitUntil(10000) { interfaz.onAllNodes(hasText("Ingresar") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        interfaz.onNodeWithText("Usuario").performTextInput("vecino")
        interfaz.onNodeWithText("Contraseña").performTextInput("clave-prueba")
        interfaz.onNodeWithText("Ingresar").performClick()
        esperarTexto("Hola, Vecina de prueba")
        interfaz.waitUntil(20000) { interfaz.onAllNodes(hasText("Solicitar arriendo") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        interfaz.onNodeWithText("Solicitar arriendo").performClick()
        esperarTexto("Seleccionar fecha")
        interfaz.onNodeWithText("Seleccionar fecha").performClick()
        onView(withId(android.R.id.button1)).perform(click())
        esperarTexto("09:00 · Disponible")
        interfaz.onNodeWithText("09:00 · Disponible").performClick()
        interfaz.onNodeWithText("Motivo de la solicitud").performTextInput("Taller de integración")
        interfaz.onNodeWithText("Enviar solicitud").performScrollTo().performClick()
        esperarTexto("Reservas de la sede")
        esperarTexto("Taller de integración")
        interfaz.onNodeWithText("Taller de integración").assertIsDisplayed()
        val contexto=InstrumentationRegistry.getInstrumentation().targetContext
        val captura=File(contexto.getExternalFilesDir(null),"IntegracionReservas.png")
        captura.outputStream().use {
            interfaz.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG,100,it)
        }
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("cp "+captura.absolutePath+" /data/local/tmp/IntegracionReservas.png").use {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(it).use { salida->salida.readBytes() }
        }
        interfaz.onNodeWithContentDescription("Avisos").performClick()
        esperarTexto("Solicitud recibida")
        interfaz.waitUntil(20000) { interfaz.onAllNodes(hasText("Marcar como leído") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        interfaz.onNodeWithText("Marcar como leído").performClick()
        esperarTexto("Leído")
        interfaz.onNodeWithText("Perfil").performClick()
        interfaz.onNodeWithText("Cerrar sesión").performClick()
        esperarTexto("Iniciar sesión")
    }
}
