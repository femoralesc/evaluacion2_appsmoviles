package com.example.juntavecinal_grupox.ui.componentes

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.juntavecinal_grupox.model.EstadoFeriados

@Composable
fun AvisoFeriados(estado: EstadoFeriados, alReintentar: () -> Unit) {
    if(estado.fecha.isBlank()) return
    when {
        estado.consultando -> Text("Consultando feriados…",style=MaterialTheme.typography.bodySmall)
        estado.error!=null -> Column {
            Text(estado.error,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.error)
            TextButton(onClick=alReintentar) { Text("Reintentar feriados") }
        }
        estado.consultados -> {
            if(estado.feriados.isEmpty()) Text("Esta fecha no figura como feriado en el calendario consultado.",style=MaterialTheme.typography.bodySmall)
            estado.feriados.forEach { feriado ->
                Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text(if(feriado.nacional) "Feriado en Chile" else "Feriado regional en Chile",style=MaterialTheme.typography.titleSmall)
                        Text(feriado.nombre)
                        if(!feriado.nacional) Text("Regiones: ${feriado.regiones.joinToString()}",style=MaterialTheme.typography.bodySmall)
                        Text("Puedes enviar tu solicitud. La directiva revisará la disponibilidad de la sede.",style=MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
