package com.example.juntavecinal_grupox.ui.pantallas

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.juntavecinal_grupox.model.*
import kotlinx.coroutines.launch

@Composable
fun PantallaRegistroVecino(
    cargando: Boolean,
    error: String?,
    resultado: ResultadoRegistro?,
    alCambiarDatos: () -> Unit,
    alVolver: () -> Unit,
    alRegistrar: suspend (String, String, String, String) -> Boolean
) {
    var nombre by rememberSaveable { mutableStateOf("") }
    var usuario by rememberSaveable { mutableStateOf("") }
    var correo by rememberSaveable { mutableStateOf("") }
    // Las contraseñas no se incluyen en el estado guardado de Android.
    var contrasena by remember { mutableStateOf("") }
    var confirmacion by remember { mutableStateOf("") }
    var errorConfirmacion by remember { mutableStateOf<String?>(null) }
    val alcance = rememberCoroutineScope()
    val foco = LocalFocusManager.current
    val completado = resultado != null && resultado.estado != EstadoRegistro.CONFIRMAR_CORREO
    LaunchedEffect(completado) { if(completado) { contrasena=""; confirmacion="" } }
    BackHandler { if(!cargando) alVolver() }

    fun enviar() {
        if(cargando) return
        if(contrasena != confirmacion) { errorConfirmacion="Las contraseñas no coinciden."; return }
        errorConfirmacion=null
        foco.clearFocus()
        alcance.launch { alRegistrar(nombre, usuario, correo, contrasena) }
    }

    Scaffold { margen ->
        Column(Modifier.padding(margen).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment=Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max=460.dp).fillMaxWidth(), verticalArrangement=Arrangement.spacedBy(16.dp)) {
                Text("Crear cuenta de vecino", style=MaterialTheme.typography.headlineMedium)
                Text("Completa la solicitud. Directiva revisará tu cuenta antes de habilitar el acceso.")
                resultado?.let {
                    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text(it.mensaje)
                        it.nombreUsuario?.let { nombreCuenta -> Text("Usuario: $nombreCuenta") }
                    } }
                }
                if(!completado) {
                    OutlinedTextField(nombre, { nombre=it; alCambiarDatos() }, enabled=!cargando, label={Text("Nombre completo")}, singleLine=true, modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(usuario, { usuario=it; alCambiarDatos() }, enabled=!cargando, label={Text("Nombre de usuario")}, singleLine=true,
                        supportingText={Text("De 3 a 50 caracteres: letras sin tildes, números, punto, guion o guion bajo.")}, modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(correo, { correo=it; alCambiarDatos() }, enabled=!cargando, label={Text("Correo electrónico")}, singleLine=true,
                        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Email), modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(contrasena, { contrasena=it; errorConfirmacion=null; alCambiarDatos() }, enabled=!cargando,
                        label={Text("Contraseña")}, supportingText={Text("Entre 12 y 128 caracteres.")}, singleLine=true,
                        visualTransformation=PasswordVisualTransformation(), keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password), modifier=Modifier.fillMaxWidth())
                    OutlinedTextField(confirmacion, { confirmacion=it; errorConfirmacion=null }, enabled=!cargando, label={Text("Confirmar contraseña")}, singleLine=true,
                        visualTransformation=PasswordVisualTransformation(), keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password), modifier=Modifier.fillMaxWidth())
                    (errorConfirmacion ?: error)?.let { Text(it, color=MaterialTheme.colorScheme.error) }
                    Button(onClick=::enviar, enabled=!cargando, modifier=Modifier.fillMaxWidth()) {
                        Text(if(cargando) "Procesando…" else if(resultado?.estado==EstadoRegistro.CONFIRMAR_CORREO) "Completar solicitud" else "Enviar solicitud")
                    }
                    if(resultado == null) Text("Si se interrumpió el registro, vuelve a ingresar los mismos datos y pulsa Enviar solicitud para retomarlo.",
                        style=MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick=alVolver, enabled=!cargando, modifier=Modifier.fillMaxWidth()) { Text("Volver a iniciar sesión") }
            }
        }
    }
}
