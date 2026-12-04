package com.example.juntavecinal_grupox.ui.pantallas

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.example.juntavecinal_grupox.model.EstadoAplicacion
import com.example.juntavecinal_grupox.model.FeriadoDto
import com.example.juntavecinal_grupox.model.Reserva
import com.example.juntavecinal_grupox.model.bloquesHorarios
import com.example.juntavecinal_grupox.repository.ClienteFeriados
import com.example.juntavecinal_grupox.ui.componentes.TituloSeccion
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PantallaFormularioReserva(
    estadoRemoto: EstadoAplicacion,
    reservaInicial: Reserva? = null,
    alConsultarFecha: (String) -> Unit,
    alVolver: () -> Unit,
    alEnviar: suspend (fecha: String, hora: String, motivo: String) -> Boolean
) {
    var fecha by rememberSaveable { mutableStateOf(reservaInicial?.fecha.orEmpty()) }
    var hora by rememberSaveable { mutableStateOf(reservaInicial?.hora.orEmpty()) }
    var motivo by rememberSaveable { mutableStateOf(reservaInicial?.motivo.orEmpty()) }
    var mensajeError by rememberSaveable { mutableStateOf<String?>(null) }

    // --- NUEVO: Estado y consumo de API externa de feriados ---
    var feriados by remember { mutableStateOf<List<FeriadoDto>>(emptyList()) }
    LaunchedEffect(Unit) {
        try {
            feriados = ClienteFeriados.api.obtenerFeriados(2026, "CL")
        } catch (e: Exception) {
            feriados = emptyList()
        }
    }

    // Convierte "dd/MM/yyyy" (formato de tu app) a "yyyy-MM-dd" (formato de la API)
    val feriadoSeleccionado = remember(fecha, feriados) {
        if (fecha.isEmpty() || feriados.isEmpty()) null
        else {
            runCatching {
                val parserApp = SimpleDateFormat("dd/MM/yyyy", Locale.ROOT)
                val formatoApi = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
                val dateObj = parserApp.parse(fecha)
                val fechaIso = dateObj?.let { formatoApi.format(it) }
                feriados.find { it.fecha == fechaIso }
            }.getOrNull()
        }
    }
    // ----------------------------------------------------------

    var guardado by rememberSaveable { mutableStateOf(false) }
    var enviando by remember { mutableStateOf(false) }
    val alcance = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(fecha) { alConsultarFecha(fecha) }
    var intentoEnviar by rememberSaveable { mutableStateOf(false) }
    val foco = LocalFocusManager.current
    val contexto = LocalContext.current

    fun enviar() {
        if (guardado || enviando || estadoRemoto.cargando || estadoRemoto.soloConsulta) return
        intentoEnviar = true
        mensajeError = null
        if (fecha.isEmpty() || hora.isEmpty() || motivo.isBlank() || motivo.length > 300) return
        if (estadoRemoto.fechaDisponibilidad != fecha || estadoRemoto.consultandoDisponibilidad || estadoRemoto.errorDisponibilidad != null || hora !in estadoRemoto.horariosDisponibles) return
        foco.clearFocus()
        alcance.launch {
            enviando = true
            try {
                guardado = alEnviar(fecha, hora, motivo.trim())
                if (!guardado) mensajeError = "No se pudo guardar. Revisa el mensaje del servidor y vuelve a intentarlo."
            } finally { enviando = false }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        TextButton(onClick = alVolver) { Text("← Volver") }
        TituloSeccion(if (reservaInicial == null) "Solicitar arriendo" else "Editar solicitud")
        Text(
            if (reservaInicial == null) "Completa los datos para enviar la solicitud de uso de la sede comunitaria."
            else "Actualiza la fecha, el bloque o el motivo de tu solicitud pendiente."
        )

        Button(onClick = {
            val hoy = Calendar.getInstance()
            val fechaElegida = runCatching {
                SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).parse(fecha)
            }.getOrNull()
            if (fechaElegida != null) hoy.time = fechaElegida
            DatePickerDialog(
                contexto,
                { _, anio, mes, dia ->
                    fecha = String.format(Locale.ROOT, "%02d/%02d/%04d", dia, mes + 1, anio)
                    hora = ""
                    mensajeError = null
                },
                hoy.get(Calendar.YEAR),
                hoy.get(Calendar.MONTH),
                hoy.get(Calendar.DAY_OF_MONTH)
            ).apply {
                datePicker.minDate = System.currentTimeMillis()
                show()
            }
        }) {
            Text(fecha.ifEmpty { "Seleccionar fecha" })
        }

        // --- NUEVO: Tarjeta de aviso si la fecha elegida es feriado en Chile ---
        feriadoSeleccionado?.let { feriado ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Text(
                    text = "Día feriado en Chile (${feriado.nombreLocal}). La aprobación queda sujeta a disponibilidad de la directiva.",
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        // ----------------------------------------------------------------------

        if (intentoEnviar && fecha.isEmpty()) {
            Text("Selecciona una fecha.", color = MaterialTheme.colorScheme.error)
        }

        if (fecha.isNotEmpty()) {
            Text("Bloques de una hora", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                bloquesHorarios.forEach { bloque ->
                    val comprobando = estadoRemoto.soloConsulta || estadoRemoto.fechaDisponibilidad != fecha || estadoRemoto.consultandoDisponibilidad
                    val ocupado = bloque !in estadoRemoto.horariosDisponibles
                    FilterChip(
                        selected = hora == bloque,
                        enabled = !ocupado && !comprobando && !enviando && estadoRemoto.errorDisponibilidad == null,
                        onClick = { hora = bloque; mensajeError = null },
                        label = { Text(if (comprobando || estadoRemoto.errorDisponibilidad != null) "$bloque · Por consultar" else if (ocupado) "$bloque · Ocupado" else "$bloque · Disponible") }
                    )
                }
            }
        }

        estadoRemoto.errorDisponibilidad?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { alConsultarFecha(fecha) }) { Text("Reintentar disponibilidad") }
        }

        if (intentoEnviar && fecha.isNotEmpty() && hora.isEmpty()) {
            Text("Selecciona un bloque disponible.", color = MaterialTheme.colorScheme.error)
        }

        OutlinedTextField(
            value = motivo,
            onValueChange = { motivo = it; mensajeError = null },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Motivo de la solicitud") },
            enabled = !enviando,
            isError = intentoEnviar && (motivo.isBlank() || motivo.length > 300),
            supportingText = {
                if (intentoEnviar && motivo.isBlank()) Text("Cuéntanos brevemente el motivo de la solicitud.")
                else Text("${motivo.length}/300 caracteres")
            },
            minLines = 3,
            maxLines = 5
        )

        mensajeError?.let { mensaje ->
            Text(mensaje, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        Button(
            onClick = { enviar() },
            enabled = !estadoRemoto.soloConsulta && !guardado && !enviando && !estadoRemoto.cargando && !estadoRemoto.consultandoDisponibilidad && estadoRemoto.errorDisponibilidad == null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (reservaInicial == null) "Enviar solicitud" else "Guardar cambios")
        }
    }
}