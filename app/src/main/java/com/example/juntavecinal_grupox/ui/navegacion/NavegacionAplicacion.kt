package com.example.juntavecinal_grupox.ui.navegacion

import android.os.Build
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.*
import com.example.juntavecinal_grupox.model.*
import com.example.juntavecinal_grupox.repository.ConfiguracionBackend
import com.example.juntavecinal_grupox.ui.pantallas.*
import com.example.juntavecinal_grupox.ui.tema.*
import com.example.juntavecinal_grupox.viewmodel.PrincipalViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class OpcionNavegacion(val etiqueta: String,val ruta: RutasAplicacion,val icono: ImageVector)

@Composable
fun NavegacionAplicacion(modeloPrincipal: PrincipalViewModel) {
    val estado by modeloPrincipal.estadoAplicacion.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    var accionPendiente by remember { mutableStateOf<(suspend () -> Boolean)?>(null) }
    var mostrandoRegistro by rememberSaveable { mutableStateOf(false) }
    var errorPermiso by remember { mutableStateOf<String?>(null) }
    val permiso = "android.permission.ACCESS_LOCAL_NETWORK"
    val solicitudPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permitido ->
        val pendiente = accionPendiente
        accionPendiente = null
        if(permitido && pendiente!=null) alcance.launch { pendiente() }
        else errorPermiso = "Permite el acceso a la red local para conectar con el servidor de desarrollo."
    }
    suspend fun conPermiso(accion: suspend () -> Boolean): Boolean {
        errorPermiso=null
        if(Build.VERSION.SDK_INT>=37 && ConfiguracionBackend().requiereRedLocal() &&
            ContextCompat.checkSelfPermission(contexto,permiso)!=PackageManager.PERMISSION_GRANTED) {
            accionPendiente=accion; solicitudPermiso.launch(permiso); return false
        }
        return accion()
    }
    val usuario = estado.usuarioActual
    if(usuario==null) {
        if(mostrandoRegistro) PantallaRegistroVecino(cargando=estado.cargando || accionPendiente!=null,
            error=errorPermiso ?: estado.errorRegistro, resultado=estado.resultadoRegistro,
            alCambiarDatos={errorPermiso=null; modeloPrincipal.limpiarRegistro()},
            alVolver={mostrandoRegistro=false; errorPermiso=null; modeloPrincipal.limpiarRegistro()},
            alRegistrar={nombre,usuarioRegistro,correo,contrasena -> conPermiso { modeloPrincipal.registrarVecino(nombre,usuarioRegistro,correo,contrasena) }})
        else PantallaAcceso(mensajeError=errorPermiso ?: estado.errorAcceso,cargando=estado.cargando || accionPendiente!=null,
            alCambiarDatos={errorPermiso=null;modeloPrincipal.limpiarErrorAcceso()},
            alIngresar={nombre,contrasena -> conPermiso { modeloPrincipal.iniciarSesion(nombre,contrasena) }},
            alCrearCuenta={mostrandoRegistro=true; errorPermiso=null; modeloPrincipal.limpiarRegistro()})
    } else key(usuario.id) { NavegacionSesion(modeloPrincipal) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NavegacionSesion(modelo: PrincipalViewModel,controlador: NavHostController=rememberNavController()) {
    val estado by modelo.estadoAplicacion.collectAsStateWithLifecycle()
    val avisos = remember { SnackbarHostState() }
    val alcance = rememberCoroutineScope()
    val entrada by controlador.currentBackStackEntryAsState()
    val ruta = entrada?.destination?.route
    val ocupado = estado.cargando || estado.guardando
    val opciones = listOf(
        OpcionNavegacion("Inicio",RutasAplicacion.Inicio,Icons.Default.Home),
        OpcionNavegacion("Reservas",RutasAplicacion.Reservas,Icons.Default.CalendarMonth),
        OpcionNavegacion(estado.perfilActivo.tituloFinanciero,RutasAplicacion.Finanzas,Icons.Default.AccountBalanceWallet),
        OpcionNavegacion("Perfil",RutasAplicacion.Perfil,Icons.Default.Person))
    val mostrarBarras = opciones.any { it.ruta.ruta==ruta } || ruta==RutasAplicacion.Avisos.ruta
    LaunchedEffect(modelo) {
        modelo.eventoNavegacion.collect { evento ->
            withContext(Dispatchers.Main.immediate) { when(evento) {
                is EventoNavegacion.IrA -> if(modelo.puedeAcceder(evento.ruta)) controlador.navigate(evento.ruta.ruta) {
                    evento.rutaHasta?.let { destino -> popUpTo(destino.ruta) { inclusive=evento.incluirDestino } }
                    launchSingleTop=evento.destinoUnico
                }
                is EventoNavegacion.Volver -> controlador.popBackStack()
                is EventoNavegacion.Subir -> controlador.navigateUp()
            } }
        }
    }
    LaunchedEffect(estado.errorGeneral,estado.mensajeExito) {
        val mensaje = estado.errorGeneral ?: estado.mensajeExito
        if(mensaje!=null) {
            val resultado=avisos.showSnackbar(mensaje,actionLabel=if(estado.errorGeneral!=null) "Actualizar" else null)
            modelo.limpiarMensajes()
            if(resultado==SnackbarResult.ActionPerformed) modelo.actualizarDatos()
        }
    }
    LaunchedEffect(ruta) { if(ruta==RutasAplicacion.Avisos.ruta) modelo.actualizarAvisos() }
    Scaffold(
        snackbarHost={SnackbarHost(avisos)},
        topBar={if(mostrarBarras) TopAppBar(
            title={Text("Junta Vecinal")},
            colors=TopAppBarDefaults.topAppBarColors(containerColor=AzulMarino,titleContentColor=Color.White,
                actionIconContentColor=Color.White,navigationIconContentColor=Color.White),
            navigationIcon={if(ruta==RutasAplicacion.Avisos.ruta) IconButton(onClick=modelo::volver) { Icon(Icons.AutoMirrored.Filled.ArrowBack,"Volver") }},
            actions={
                IconButton(onClick=modelo::actualizarDatos,enabled=!ocupado) { Icon(Icons.Default.Refresh,"Actualizar datos") }
                IconButton(onClick={modelo.navegarA(RutasAplicacion.Avisos)}) {
                    BadgedBox(badge={if(estado.avisosSinLeer>0) Badge(containerColor=VerdeAgua,contentColor=GrisCarbon) { Text(estado.avisosSinLeer.toString()) }}) {
                        Icon(Icons.Default.Notifications,"Avisos")
                    }
                }
            })},
        bottomBar={if(mostrarBarras) NavigationBar(containerColor=AzulMarino,contentColor=Color.White) {
            opciones.forEach { opcion -> NavigationBarItem(selected=ruta==opcion.ruta.ruta,
                onClick={if(ruta!=opcion.ruta.ruta) modelo.navegarA(opcion.ruta,volverHasta=RutasAplicacion.Inicio)},
                icon={Icon(opcion.icono,opcion.etiqueta)},label={Text(opcion.etiqueta)},
                colors=NavigationBarItemDefaults.colors(selectedIconColor=GrisCarbon,selectedTextColor=Color.White,
                    indicatorColor=VerdeAgua,unselectedIconColor=Color.White,unselectedTextColor=Color.White)) }
        }}
    ) { margen ->
        Column(Modifier.padding(margen).fillMaxSize()) {
            if(ocupado) LinearProgressIndicator(Modifier.fillMaxWidth())
            com.example.juntavecinal_grupox.ui.componentes.AvisoCache(estado,modelo::actualizarDatos)
            NavHost(navController=controlador,startDestination=RutasAplicacion.Inicio.ruta,modifier=Modifier.weight(1f)) {
                composable(RutasAplicacion.Inicio.ruta) { PantallaInicio(estado,
                    {modelo.navegarA(RutasAplicacion.Reservas)},{modelo.navegarA(RutasAplicacion.Finanzas)},
                    {modelo.navegarA(RutasAplicacion.FormularioReserva)},{modelo.navegarA(RutasAplicacion.FormularioMovimiento)}) }
                composable(RutasAplicacion.Reservas.ruta) {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f)) { PantallaReservas(estado,modelo::registrarPago,
                            {modelo.navegarA(RutasAplicacion.FormularioReserva)},modelo::abrirEdicionReserva,modelo::cancelarReserva,modelo::puedeModificarReserva,
                            {id,nuevo->alcance.launch { modelo.actualizarEstadoReserva(id,nuevo) }}) }
                        if(estado.reservas.size<estado.totalReservas) TextButton(onClick=modelo::cargarMasReservas,enabled=!ocupado,modifier=Modifier.fillMaxWidth()) { Text("Cargar más reservas") }
                    }
                }
                composable(RutasAplicacion.Avisos.ruta) {
                    Column(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f)) { PantallaAvisos(estado.avisos,modelo::marcarAvisoLeido,modelo::marcarTodosLosAvisosLeidos,habilitado=!ocupado && !estado.soloConsulta,consultados=estado.avisosConsultados) }
                        if(estado.avisos.size<estado.totalAvisos) TextButton(onClick=modelo::cargarMasAvisos,enabled=!ocupado,modifier=Modifier.fillMaxWidth()) { Text("Cargar más avisos") }
                    }
                }
                composable(RutasAplicacion.Finanzas.ruta) {
                    Column(Modifier.fillMaxSize()) {
                        if(estado.resumen==null) {
                            Text(if(estado.cargando) "Consultando finanzas…" else "Los datos financieros no están disponibles.",Modifier.padding(20.dp))
                            TextButton(onClick=modelo::actualizarDatos,enabled=!ocupado) { Text("Reintentar") }
                            Row {
                                TextButton(onClick={modelo.cambiarMesFinanciero(-1)},enabled=!ocupado) { Text("Anterior") }
                                Text(modelo.obtenerResumenFinanciero(estado).nombreMes,Modifier.padding(12.dp))
                                TextButton(onClick={modelo.cambiarMesFinanciero(1)},enabled=!ocupado) { Text("Siguiente") }
                            }
                        } else {
                            Box(Modifier.weight(1f)) { PantallaFinanzas(modelo.obtenerResumenFinanciero(estado),
                                {desplazamiento->if(!ocupado) modelo.cambiarMesFinanciero(desplazamiento)},
                                {modelo.navegarA(RutasAplicacion.FormularioMovimiento)},habilitado=!estado.soloConsulta) }
                            if(estado.movimientos.size<estado.totalMovimientos) TextButton(onClick=modelo::cargarMasMovimientos,enabled=!ocupado,modifier=Modifier.fillMaxWidth()) { Text("Cargar más movimientos") }
                        }
                    }
                }
                composable(RutasAplicacion.Perfil.ruta) { estado.usuarioActual?.let { PantallaPerfil(it,modelo::cerrarSesion,
                    {modelo.navegarA(RutasAplicacion.RegistrosVecinos)}) } }
                composable(RutasAplicacion.RegistrosVecinos.ruta) {
                    if(modelo.puedeAcceder(RutasAplicacion.RegistrosVecinos)) {
                        LaunchedEffect(Unit) { modelo.actualizarRegistros() }
                        PantallaRegistrosVecinos(estado,modelo::actualizarRegistros,modelo::cargarMasRegistros,modelo::volver,modelo::decidirRegistro)
                    } else AccionNoDisponible(modelo::volver)
                }
                composable(RutasAplicacion.FormularioReserva.ruta) {
                    if(modelo.puedeAcceder(RutasAplicacion.FormularioReserva)) PantallaFormularioReserva(
                        estadoRemoto=estado,alConsultarFecha={ fecha -> modelo.consultarDisponibilidad(fecha);modelo.consultarFeriados(fecha) },
                        alReintentarFeriados={modelo.consultarFeriados(estado.fechaDisponibilidad,true)},alVolver=modelo::volver,alEnviar=modelo::solicitarReserva)
                    else AccionNoDisponible(modelo::volver)
                }
                composable(RutasAplicacion.EditarReserva.ruta) {
                    val reserva=modelo.obtenerReservaEnEdicion()
                    if(reserva!=null) key(reserva.id) { PantallaFormularioReserva(estadoRemoto=estado,reservaInicial=reserva,
                        alConsultarFecha={ fecha -> modelo.consultarDisponibilidad(fecha);modelo.consultarFeriados(fecha) },
                        alReintentarFeriados={modelo.consultarFeriados(estado.fechaDisponibilidad,true)},alVolver=modelo::volver,alEnviar=modelo::guardarEdicionReserva) }
                    else Column(Modifier.padding(20.dp)) { Text("La solicitud ya no está disponible para editar.");TextButton(onClick=modelo::volver) { Text("Volver") } }
                }
                composable(RutasAplicacion.FormularioMovimiento.ruta) {
                    if(modelo.puedeAcceder(RutasAplicacion.FormularioMovimiento)) PantallaFormularioMovimiento(modelo::volver,modelo::registrarMovimiento,habilitado=!estado.soloConsulta)
                    else AccionNoDisponible(modelo::volver)
                }
            }
        }
    }
}

@Composable
private fun AccionNoDisponible(alVolver: ()->Unit) {
    Column(Modifier.padding(20.dp)) {
        Text("Esta acción no está disponible para tu perfil.")
        TextButton(onClick=alVolver) { Text("Volver") }
    }
}
