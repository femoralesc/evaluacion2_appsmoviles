package com.example.juntavecinal_grupox.ui.componentes
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.juntavecinal_grupox.model.EstadoAplicacion
import java.time.*
import java.time.format.DateTimeFormatter

@Composable
fun AvisoCache(estado: EstadoAplicacion, alActualizar: ()->Unit) {
    if(estado.soloConsulta) {
        Card(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=6.dp),
            colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(12.dp)) {
                Text("Modo de consulta",style=MaterialTheme.typography.titleSmall)
                val fecha=estado.fechaCopiaLocal?.let { Instant.ofEpochMilli(it).atZone(ZoneId.of("America/Santiago"))
                    .format(DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm")) }
                Text(if(fecha!=null) "Datos guardados el $fecha. Pueden haber cambiado en el servidor."
                    else "Actualización pendiente. No se realizarán cambios con los datos guardados.")
                TextButton(onClick=alActualizar,enabled=!estado.cargando && !estado.guardando) { Text("Actualizar con conexión") }
            }
        }
    }
    estado.avisoAlmacenamiento?.let { Text(it,Modifier.padding(12.dp),color=MaterialTheme.colorScheme.error) }
}
