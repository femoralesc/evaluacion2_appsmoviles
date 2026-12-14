package com.example.juntavecinal_grupox.ui.pantallas

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.juntavecinal_grupox.model.*
import kotlinx.coroutines.launch

@Composable
fun PantallaRegistrosVecinos(
    estado: EstadoAplicacion,
    alActualizar: () -> Unit,
    alCargarMas: () -> Unit,
    alVolver: () -> Unit,
    alDecidir: suspend (String, EstadoRegistro, String) -> Boolean
) {
    var seleccionado by remember { mutableStateOf<RegistroVecino?>(null) }
    var decision by remember { mutableStateOf(EstadoRegistro.APROBADA) }
    var motivo by remember { mutableStateOf("") }
    val alcance = rememberCoroutineScope()
    val ocupado = estado.cargando || estado.guardando
    val habilitado = !ocupado && !estado.soloConsulta
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Solicitudes de vecinos", style=MaterialTheme.typography.headlineSmall)
        Text("Verifica que la persona pertenezca a la comunidad antes de aprobarla.")
        Row {
            TextButton(onClick=alVolver, enabled=!estado.guardando) { Text("Volver") }
            TextButton(onClick=alActualizar, enabled=!ocupado) { Text("Actualizar solicitudes") }
        }
        if(!estado.registrosConsultados) Text(if(ocupado) "Consultando solicitudes…" else "Actualiza para consultar las solicitudes.")
        else if(estado.registrosVecinos.isEmpty()) Text("No hay solicitudes pendientes.")
        LazyColumn(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(12.dp)) {
            items(estado.registrosVecinos, key={it.idUsuario}) { registro ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text(registro.nombre, style=MaterialTheme.typography.titleMedium)
                        Text("Usuario: ${registro.nombreUsuario}")
                        Text(registro.correo)
                        Text("Pendiente de revisión de Directiva", style=MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Button(onClick={ seleccionado=registro; decision=EstadoRegistro.APROBADA; motivo="" }, enabled=habilitado) { Text("Aprobar") }
                            OutlinedButton(onClick={ seleccionado=registro; decision=EstadoRegistro.RECHAZADA; motivo="" }, enabled=habilitado) { Text("Rechazar") }
                        }
                    }
                }
            }
            if(estado.hayMasRegistros) item { TextButton(onClick=alCargarMas, enabled=!ocupado) { Text("Cargar más solicitudes") } }
        }
    }
    seleccionado?.let { registro ->
        AlertDialog(onDismissRequest={if(!estado.guardando) seleccionado=null},
            title={Text(if(decision==EstadoRegistro.APROBADA) "Aprobar cuenta" else "Rechazar solicitud")},
            text={Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                Text("${registro.nombre} (${registro.nombreUsuario})")
                if(decision==EstadoRegistro.APROBADA) Text("Podrá ingresar con el rol Vecino y utilizar las funciones de la comunidad.")
                else OutlinedTextField(motivo, { if(it.length<=300) motivo=it }, label={Text("Motivo del rechazo")},
                    enabled=!estado.guardando, supportingText={Text("Obligatorio, hasta 300 caracteres.")})
            }},
            confirmButton={TextButton(enabled=habilitado && (decision==EstadoRegistro.APROBADA || motivo.isNotBlank()), onClick={
                alcance.launch { if(alDecidir(registro.idUsuario, decision, motivo)) seleccionado=null }
            }) { Text(if(estado.guardando) "Guardando…" else "Confirmar") }},
            dismissButton={TextButton(onClick={seleccionado=null}, enabled=!estado.guardando) { Text("Cancelar") }})
    }
}
