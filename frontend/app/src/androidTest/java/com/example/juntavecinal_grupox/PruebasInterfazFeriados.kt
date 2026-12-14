package com.example.juntavecinal_grupox

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.juntavecinal_grupox.model.*
import com.example.juntavecinal_grupox.ui.pantallas.PantallaFormularioReserva
import com.example.juntavecinal_grupox.ui.tema.TemaJuntaVecinal
import org.junit.*
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class PruebasInterfazFeriados {
    @get:Rule val interfaz=createComposeRule()
    private val fecha="01/01/2027"
    private val reserva=Reserva(id="reserva-prueba",nombreSolicitante="Vecina",fecha=fecha,hora="09:00",motivo="Taller",estado=EstadoReserva.PENDIENTE)
    private var enviado=false
    private var reintentado=false
    private fun mostrar(feriados: EstadoFeriados) {
        val estado=EstadoAplicacion(fechaDisponibilidad=fecha,horariosDisponibles=setOf("09:00"),estadoFeriados=feriados)
        interfaz.setContent {
            TemaJuntaVecinal {
                PantallaFormularioReserva(estadoRemoto=estado,reservaInicial=reserva,alConsultarFecha={},
                    alReintentarFeriados={reintentado=true},alVolver={},alEnviar={_,_,_->enviado=true;true})
            }
        }
    }
    @Test fun unFeriadoNacionalInformaYPermiteEnviarLaSolicitud() {
        mostrar(EstadoFeriados(fecha=fecha,consultados=true,feriados=listOf(Feriado(LocalDate.of(2027,1,1),"Año Nuevo",true,emptyList()))))
        interfaz.onNodeWithText("Feriado en Chile").assertIsDisplayed()
        interfaz.onNodeWithText("Año Nuevo").assertIsDisplayed()
        interfaz.onNodeWithText("Guardar cambios").performScrollTo().assertIsEnabled().performClick()
        interfaz.waitUntil { enviado }
    }
    @Test fun unFalloDeConsultaMuestraReintentoYNoBloqueaElFormulario() {
        mostrar(EstadoFeriados(fecha=fecha,error="No se pudieron consultar los feriados."))
        interfaz.onNodeWithText("Reintentar feriados").performClick()
        Assert.assertTrue(reintentado)
        interfaz.onNodeWithText("Guardar cambios").performScrollTo().assertIsEnabled()
        interfaz.onNodeWithText("Esta fecha no figura como feriado en el calendario consultado.").assertDoesNotExist()
    }
    @Test fun unFeriadoRegionalIdentificaSuAlcance() {
        mostrar(EstadoFeriados(fecha=fecha,consultados=true,feriados=listOf(Feriado(LocalDate.of(2027,1,1),"Feriado de prueba",false,listOf("CL-AP")))))
        interfaz.onNodeWithText("Feriado regional en Chile").assertIsDisplayed()
        interfaz.onNodeWithText("Regiones: CL-AP").assertIsDisplayed()
        interfaz.onNodeWithText("Feriado en Chile").assertDoesNotExist()
    }
    @Test fun distingueCargaDeUnaFechaSinFeriados() {
        mostrar(EstadoFeriados(fecha=fecha,consultando=true))
        interfaz.onNodeWithText("Consultando feriados…").assertIsDisplayed()
        interfaz.onNodeWithText("Esta fecha no figura como feriado en el calendario consultado.").assertDoesNotExist()
    }
}
