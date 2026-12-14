package com.example.juntavecinal_grupox.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.juntavecinal_grupox.model.*
import com.example.juntavecinal_grupox.repository.*
import com.example.juntavecinal_grupox.ui.navegacion.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.math.BigInteger
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale

class PrincipalViewModel(
    private val acceso: RepositorioAcceso = RepositorioAcceso(),
    private val repositorio: RepositorioJuntaVecinal = RepositorioJuntaVecinal(acceso),
    private val avisos: RepositorioAvisos = RepositorioAvisos(acceso),
    private val feriados: RepositorioFeriados = RepositorioFeriados(),
    private val registros: RepositorioRegistros = RepositorioRegistros(acceso)
) : ViewModel() {
    private val _estadoAplicacion = MutableStateFlow(EstadoAplicacion())
    val estadoAplicacion = _estadoAplicacion.asStateFlow()
    private val _eventoNavegacion = Channel<EventoNavegacion>(Channel.BUFFERED)
    val eventoNavegacion = _eventoNavegacion.receiveAsFlow()
    private val candadoCarga = Mutex()
    private var generacion = 0L
    private var consultaDisponibilidad: Job? = null
    private var versionDisponibilidad = 0L
    private var consultaFeriados: Job? = null
    private var versionFeriados = 0L
    private var trabajoCarga: Job? = null
    private fun mesActual() = YearMonth.now(ZoneId.of("America/Santiago")).plusMonths(_estadoAplicacion.value.desplazamientoMes.toLong())

    init {
        viewModelScope.launch {
            acceso.estadoCache.collect { local ->
                _estadoAplicacion.update { it.copy(soloConsulta=local.soloConsulta,fechaCopiaLocal=local.fechaGuardada,avisoAlmacenamiento=local.avisoAlmacenamiento) }
            }
        }
        if(acceso.tienePersistencia) {
            _estadoAplicacion.update { it.copy(cargando=true) }
            viewModelScope.launch {
                try {
                    val usuario=acceso.restaurarSesion()
                    _estadoAplicacion.value=EstadoAplicacion(usuarioActual=usuario,soloConsulta=acceso.estadoCache.value.soloConsulta)
                    if(usuario!=null) cargarDatos(false)
                } catch(error: CancellationException) { throw error }
                catch(error: Exception) { _estadoAplicacion.value=EstadoAplicacion(errorAcceso=mensaje(error)) }
            }
        }
    }

    suspend fun iniciarSesion(nombreUsuario: String, contrasena: String): Boolean {
        if(_estadoAplicacion.value.cargando) return false
        if(nombreUsuario.isBlank() || contrasena.isBlank()) {
            _estadoAplicacion.update { it.copy(errorAcceso="Ingresa tu usuario y contraseña.") }; return false
        }
        _estadoAplicacion.update { it.copy(cargando=true,errorAcceso=null) }
        return try {
            val usuario = acceso.autenticar(nombreUsuario,contrasena)
            generacion++
            _estadoAplicacion.value = EstadoAplicacion(usuarioActual=usuario)
            actualizarDatos()
            true
        } catch(error: CancellationException) { throw error }
        catch(error: Exception) { _estadoAplicacion.update { it.copy(cargando=false,errorAcceso=mensaje(error)) }; false }
    }
    fun limpiarErrorAcceso() { _estadoAplicacion.update { it.copy(errorAcceso=null) } }
    fun limpiarRegistro() { _estadoAplicacion.update { it.copy(errorRegistro=null,resultadoRegistro=null) } }
    suspend fun registrarVecino(nombre: String, usuario: String, correo: String, contrasena: String): Boolean {
        if(_estadoAplicacion.value.usuarioActual != null || _estadoAplicacion.value.cargando) return false
        if(nombre.trim().length !in 1..120 || !usuario.trim().matches(Regex("[a-zA-Z0-9][a-zA-Z0-9._-]{2,49}")) ||
            correo.trim().length > 254 || !correo.trim().matches(Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) || contrasena.length !in 12..128) {
            _estadoAplicacion.update { it.copy(errorRegistro="Revisa los datos. Usa un usuario de 3 a 50 caracteres, un correo válido y una contraseña de 12 a 128 caracteres.") }
            return false
        }
        _estadoAplicacion.update { it.copy(cargando=true,errorRegistro=null) }
        return try {
            val resultado = registros.registrar(nombre, usuario, correo, contrasena)
            _estadoAplicacion.update { it.copy(resultadoRegistro=resultado) }
            true
        } catch(error: CancellationException) { throw error }
        catch(error: Exception) { _estadoAplicacion.update { it.copy(errorRegistro=mensaje(error)) }; false }
        finally { _estadoAplicacion.update { it.copy(cargando=false) } }
    }
    fun limpiarMensajes() { _estadoAplicacion.update { it.copy(errorGeneral=null,mensajeExito=null) } }
    fun cerrarSesion() {
        generacion++
        consultaDisponibilidad?.cancel()
        consultaFeriados?.cancel()
        trabajoCarga?.cancel()
        while(_eventoNavegacion.tryReceive().isSuccess) { }
        _estadoAplicacion.value = EstadoAplicacion(cargando=true)
        viewModelScope.launch {
            try {
                val remoto = acceso.cerrarSesion()
                _estadoAplicacion.value = EstadoAplicacion(errorAcceso=if(remoto) null else "Se cerró la sesión en este dispositivo. No se pudo completar el cierre en el servidor.")
            } catch(error: CancellationException) { throw error }
            catch(error: Exception) { _estadoAplicacion.value = EstadoAplicacion(errorAcceso="Se cerró la sesión en este dispositivo.") }
        }
    }
    fun actualizarDatos() = cargarDatos(true)
    private fun cargarDatos(revalidar: Boolean) {
        if(_estadoAplicacion.value.usuarioActual==null || _estadoAplicacion.value.guardando) return
        if(_estadoAplicacion.value.cargando) return
        trabajoCarga = viewModelScope.launch {
            candadoCarga.lock()
            val inicio = generacion
            try {
                _estadoAplicacion.update { it.copy(cargando=true,errorGeneral=null) }
                if(revalidar) acceso.comenzarActualizacion()
                if(revalidar) recuperar(inicio) {
                    val perfil=acceso.actualizarPerfil()
                    if(inicio==generacion) _estadoAplicacion.update {
                        if(perfil.rol!=it.perfilActivo) EstadoAplicacion(usuarioActual=perfil,cargando=true,
                            soloConsulta=it.soloConsulta,avisoAlmacenamiento=it.avisoAlmacenamiento)
                        else it.copy(usuarioActual=perfil)
                    }
                }
                recuperar(inicio) { cargarReservas(false,inicio) }
                recuperar(inicio) { cargarFinanzas(false,inicio) }
                recuperar(inicio) { cargarAvisos(false,inicio) }
                if(_estadoAplicacion.value.registrosConsultados && _estadoAplicacion.value.perfilActivo == RolUsuario.DIRECTIVA)
                    recuperar(inicio) { cargarRegistros(false,inicio) }
            } finally {
                if(inicio==generacion) _estadoAplicacion.update { it.copy(cargando=false) }
                candadoCarga.unlock()
            }
        }
    }
    private suspend fun recuperar(inicio: Long, accion: suspend ()->Unit) {
        if(inicio!=generacion || _estadoAplicacion.value.usuarioActual==null) return
        try { accion() }
        catch(error: CancellationException) { throw error }
        catch(error: Exception) { if(inicio==generacion) mostrarError(error) }
    }
    private suspend fun mostrarError(error: Exception) {
        if(error is FalloApi && error.estado==401) {
            generacion++
            _estadoAplicacion.value = EstadoAplicacion(errorAcceso="Tu sesión venció. Vuelve a ingresar.")
        } else if(error is FalloApi && error.codigo=="PERFIL_INACTIVO") {
            generacion++
            _estadoAplicacion.value = EstadoAplicacion(errorAcceso="Tu perfil no está habilitado. Contacta con la directiva.")
            acceso.cerrarSesion()
        } else _estadoAplicacion.update { it.copy(errorGeneral=mensaje(error)) }
    }
    private fun mensaje(error: Exception) = when(error) {
        is FalloApi -> error.message ?: "No se pudo completar la operación."
        is DateTimeException, is IllegalArgumentException -> "Revisa la fecha y los datos ingresados."
        else -> "No se pudieron cargar los datos del servidor. Inténtalo nuevamente."
    }
    private suspend fun cargarReservas(ampliar: Boolean,inicio: Long) {
        val pagina = repositorio.reservas(if(ampliar) _estadoAplicacion.value.paginaReservas+1 else 0)
        val limite = Semaphore(4)
        val pagos = coroutineScope {
            pagina.elementos.filter { it.estado==EstadoReserva.APROBADA }.map { reserva ->
                async {
                    reserva.id to limite.withPermit {
                        try { repositorio.estadoPago(reserva.id) }
                        catch(error: FalloApi) { if(error.estado==401) throw error; null }
                    }
                }
            }.awaitAll().toMap()
        }
        if(inicio!=generacion) return
        _estadoAplicacion.update { it.copy(reservas=if(ampliar) (it.reservas+pagina.elementos).distinctBy { r->r.id } else pagina.elementos,
            pagos=if(ampliar) it.pagos+pagos else pagos,paginaReservas=pagina.pagina,totalReservas=pagina.totalElementos,reservasConsultadas=true,
            errorGeneral=if(pagos.values.any { pago->pago==null }) "No se pudo consultar algún pago. Usa Actualizar para reintentar." else it.errorGeneral) }
    }
    private suspend fun cargarFinanzas(ampliar: Boolean,inicio: Long) {
        val usuario = _estadoAplicacion.value.usuarioActual ?: return
        val mes = mesActual()
        val resumen = if(ampliar) _estadoAplicacion.value.resumen else repositorio.resumen(mes,usuario.rol)
        val movimientos = if(usuario.rol.puedeVerDetalleFinanciero) repositorio.movimientos(mes,if(ampliar) _estadoAplicacion.value.paginaMovimientos+1 else 0)
            else PaginaRemota<MovimientoFinanciero>(emptyList(),0,0)
        if(inicio!=generacion || mes!=mesActual()) return
        _estadoAplicacion.update { it.copy(resumen=resumen,movimientos=if(ampliar) (it.movimientos+movimientos.elementos).distinctBy { m->m.id } else movimientos.elementos,
            paginaMovimientos=movimientos.pagina,totalMovimientos=movimientos.totalElementos) }
    }
    private suspend fun cargarAvisos(ampliar: Boolean,inicio: Long) {
        val pagina = avisos.obtenerAvisos(if(ampliar) _estadoAplicacion.value.paginaAvisos+1 else 0)
        if(inicio==generacion) _estadoAplicacion.update { it.copy(avisos=if(ampliar) (it.avisos+pagina.elementos).distinctBy { a->a.id } else pagina.elementos,
            paginaAvisos=pagina.pagina,totalAvisos=pagina.totalElementos,avisosSinLeer=pagina.noLeidos,avisosConsultados=true) }
    }
    private fun ampliar(accion: suspend (Long)->Unit) {
        if(_estadoAplicacion.value.cargando || _estadoAplicacion.value.guardando || _estadoAplicacion.value.usuarioActual==null) return
        trabajoCarga = viewModelScope.launch {
            if(!candadoCarga.tryLock()) return@launch
            val inicio = generacion
            try { _estadoAplicacion.update { it.copy(cargando=true) }; recuperar(inicio) { accion(inicio) } }
            finally { if(inicio==generacion) _estadoAplicacion.update { it.copy(cargando=false) }; candadoCarga.unlock() }
        }
    }
    fun cargarMasReservas() = ampliar { cargarReservas(true,it) }
    fun cargarMasMovimientos() = ampliar { cargarFinanzas(true,it) }
    fun cargarMasAvisos() = ampliar { cargarAvisos(true,it) }
    fun actualizarAvisos() = ampliar { cargarAvisos(false,it) }
    private suspend fun cargarRegistros(ampliar: Boolean, inicio: Long) {
        if(_estadoAplicacion.value.perfilActivo != RolUsuario.DIRECTIVA) return
        val pagina = registros.pendientes(if(ampliar) _estadoAplicacion.value.paginaRegistros + 1 else 0)
        if(inicio == generacion) _estadoAplicacion.update { it.copy(
            registrosVecinos=if(ampliar) (it.registrosVecinos + pagina.elementos).distinctBy { r -> r.idUsuario } else pagina.elementos,
            paginaRegistros=pagina.pagina, hayMasRegistros=pagina.hayMas, registrosConsultados=true) }
    }
    fun actualizarRegistros() = ampliar { cargarRegistros(false,it) }
    fun cargarMasRegistros() = ampliar { cargarRegistros(true,it) }
    suspend fun decidirRegistro(idUsuario: String, estado: EstadoRegistro, motivo: String): Boolean {
        val registro = _estadoAplicacion.value.registrosVecinos.find { it.idUsuario == idUsuario } ?: return false
        return escribir(_estadoAplicacion.value.perfilActivo == RolUsuario.DIRECTIVA, "Solicitud revisada") {
            registros.decidir(registro, estado, motivo)
        }
    }
    fun cambiarMesFinanciero(desplazamiento: Int) {
        val estado = _estadoAplicacion.value
        if(estado.usuarioActual==null || estado.cargando || estado.guardando) return
        _estadoAplicacion.update { it.copy(desplazamientoMes=it.desplazamientoMes+desplazamiento,resumen=null,movimientos=emptyList()) }
        actualizarDatos()
    }
    fun obtenerResumenFinanciero(estado: EstadoAplicacion): ResumenFinanciero =
        (estado.resumen ?: ResumenFinanciero(estado.perfilActivo.tituloFinanciero,
            mesActual().format(DateTimeFormatter.ofPattern("MMMM uuuu",Locale.forLanguageTag("es-CL"))),
            BigInteger.ZERO,BigInteger.ZERO,emptyMap(),emptyMap(),emptyList(),estado.perfilActivo.puedeVerDetalleFinanciero,estado.perfilActivo.puedeRegistrarMovimientos))
            .copy(movimientos=estado.movimientos)

    fun consultarDisponibilidad(fecha: String) {
        if(_estadoAplicacion.value.usuarioActual==null) return
        val consulta = ++versionDisponibilidad
        consultaDisponibilidad?.cancel()
        _estadoAplicacion.update { it.copy(fechaDisponibilidad=fecha,horariosDisponibles=emptySet(),consultandoDisponibilidad=fecha.isNotEmpty(),errorDisponibilidad=null) }
        if(fecha.isEmpty()) return
        val inicio = generacion
        consultaDisponibilidad = viewModelScope.launch {
            try {
                val horarios = repositorio.disponibilidad(fecha)
                if(inicio==generacion && consulta==versionDisponibilidad) _estadoAplicacion.update { it.copy(horariosDisponibles=horarios) }
            } catch(error: CancellationException) { throw error }
            catch(error: Exception) { if(inicio==generacion && consulta==versionDisponibilidad) _estadoAplicacion.update { it.copy(errorDisponibilidad=mensaje(error)) } }
            finally { if(inicio==generacion && consulta==versionDisponibilidad) _estadoAplicacion.update { it.copy(consultandoDisponibilidad=false) } }
        }
    }
    fun consultarFeriados(fecha: String, actualizar: Boolean = false) {
        val consulta = ++versionFeriados
        consultaFeriados?.cancel()
        _estadoAplicacion.update { it.copy(estadoFeriados=EstadoFeriados(fecha=fecha)) }
        if(fecha.isBlank() || _estadoAplicacion.value.usuarioActual==null) return
        val elegida = runCatching { LocalDate.parse(fecha,DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(java.time.format.ResolverStyle.STRICT)) }.getOrNull()
        if(elegida==null) {
            _estadoAplicacion.update { it.copy(estadoFeriados=EstadoFeriados(fecha=fecha,error="Selecciona una fecha válida para consultar los feriados.")) }
            return
        }
        val inicio = generacion
        _estadoAplicacion.update { it.copy(estadoFeriados=EstadoFeriados(fecha=fecha,consultando=true)) }
        consultaFeriados = viewModelScope.launch {
            try {
                val delDia = feriados.obtener(elegida.year,actualizar).filter { it.fecha==elegida }
                if(inicio==generacion && consulta==versionFeriados) _estadoAplicacion.update {
                    it.copy(estadoFeriados=EstadoFeriados(fecha=fecha,consultados=true,feriados=delDia))
                }
            } catch(error: CancellationException) { throw error }
            catch(error: Exception) {
                if(inicio==generacion && consulta==versionFeriados) _estadoAplicacion.update {
                    it.copy(estadoFeriados=EstadoFeriados(fecha=fecha,error="No se pudieron consultar los feriados. Puedes reintentar o continuar con tu solicitud."))
                }
            }
        }
    }
    private suspend fun escribir(permitido: Boolean,exito: String,destino: RutasAplicacion? = null,accion: suspend ()->Unit): Boolean {
        if(_estadoAplicacion.value.soloConsulta) {
            _estadoAplicacion.update { it.copy(errorGeneral="Estás consultando datos guardados. Actualiza con conexión antes de realizar cambios.") }
            return false
        }
        if(!permitido || _estadoAplicacion.value.guardando || _estadoAplicacion.value.cargando || _estadoAplicacion.value.usuarioActual==null) return false
        val inicio = generacion
        _estadoAplicacion.update { it.copy(guardando=true,errorGeneral=null,mensajeExito=null) }
        try {
            accion()
            if(inicio!=generacion) return false
            _estadoAplicacion.update { it.copy(mensajeExito=exito,guardando=false,idReservaEnEdicion=null) }
            actualizarDatos()
            if(destino!=null) navegarA(destino,volverHasta=RutasAplicacion.Inicio)
            return true
        } catch(error: CancellationException) { throw error }
        catch(error: Exception) {
            if(inicio==generacion) {
                mostrarError(error)
                if(error is FalloApi && error.estado==409) {
                    _estadoAplicacion.update { it.copy(guardando=false) }
                    actualizarDatos()
                }
            }
            return false
        }
        finally { if(inicio==generacion) _estadoAplicacion.update { it.copy(guardando=false) } }
    }
    suspend fun solicitarReserva(fecha: String,hora: String,motivo: String) =
        escribir(_estadoAplicacion.value.perfilActivo==RolUsuario.VECINO,"Solicitud enviada",RutasAplicacion.Reservas) { repositorio.solicitarReserva(fecha,hora,motivo) }
    fun puedeModificarReserva(reserva: Reserva): Boolean {
        val usuario = _estadoAplicacion.value.usuarioActual ?: return false
        return usuario.rol==RolUsuario.VECINO && reserva.idSolicitante==usuario.id && reserva.estado==EstadoReserva.PENDIENTE
    }
    fun abrirEdicionReserva(id: String) {
        val reserva = _estadoAplicacion.value.reservas.find { it.id==id } ?: return
        if(!puedeModificarReserva(reserva)) return
        _estadoAplicacion.update { it.copy(idReservaEnEdicion=id) }; navegarA(RutasAplicacion.EditarReserva)
    }
    fun obtenerReservaEnEdicion() = _estadoAplicacion.value.let { estado->estado.reservas.find { it.id==estado.idReservaEnEdicion && puedeModificarReserva(it) } }
    suspend fun guardarEdicionReserva(fecha: String,hora: String,motivo: String): Boolean {
        val reserva = obtenerReservaEnEdicion() ?: return false
        return escribir(true,"Solicitud actualizada",RutasAplicacion.Reservas) { repositorio.editarReserva(reserva,fecha,hora,motivo) }
    }
    suspend fun cancelarReserva(id: String): Boolean {
        val reserva = _estadoAplicacion.value.reservas.find { it.id==id } ?: return false
        return escribir(puedeModificarReserva(reserva),"Solicitud cancelada") { repositorio.cancelarReserva(reserva) }
    }
    suspend fun actualizarEstadoReserva(id: String,estado: EstadoReserva): Boolean {
        val reserva = _estadoAplicacion.value.reservas.find { it.id==id } ?: return false
        return escribir(_estadoAplicacion.value.perfilActivo==RolUsuario.DIRECTIVA,"Estado actualizado") { repositorio.actualizarEstado(reserva,estado) }
    }
    suspend fun registrarPago(id: String,monto: Long) =
        escribir(_estadoAplicacion.value.perfilActivo==RolUsuario.TESORERIA && monto>0,"Pago registrado") { repositorio.registrarPago(id,monto) }
    suspend fun registrarMovimiento(titulo: String,categoria: String,monto: Long,tipo: TipoMovimiento) =
        escribir(_estadoAplicacion.value.perfilActivo.puedeRegistrarMovimientos && monto>0 && titulo.isNotBlank() && categoria.isNotBlank(),
            "Movimiento registrado",RutasAplicacion.Finanzas) { repositorio.registrarMovimiento(titulo,categoria,monto,tipo) }
    fun marcarAvisoLeido(id: String) { viewModelScope.launch { escribir(true,"Aviso leído") { avisos.marcarLeido(id) } } }
    fun marcarTodosLosAvisosLeidos() { viewModelScope.launch { escribir(true,"Avisos marcados como leídos") { avisos.marcarTodosLeidos() } } }
    fun puedeAcceder(ruta: RutasAplicacion): Boolean {
        val usuario = _estadoAplicacion.value.usuarioActual ?: return false
        return when(ruta) {
            RutasAplicacion.FormularioReserva -> usuario.rol==RolUsuario.VECINO
            RutasAplicacion.EditarReserva -> obtenerReservaEnEdicion()!=null
            RutasAplicacion.FormularioMovimiento -> usuario.rol.puedeRegistrarMovimientos
            RutasAplicacion.RegistrosVecinos -> usuario.rol == RolUsuario.DIRECTIVA
            else -> true
        }
    }
    fun navegarA(ruta: RutasAplicacion,volverHasta: RutasAplicacion? = null,incluirDestino: Boolean = false) {
        if(_estadoAplicacion.value.soloConsulta && ruta in listOf(RutasAplicacion.FormularioReserva,RutasAplicacion.EditarReserva,RutasAplicacion.FormularioMovimiento)) {
            _estadoAplicacion.update { it.copy(errorGeneral="Actualiza con conexión antes de realizar cambios.") }
            return
        }
        if(puedeAcceder(ruta)) _eventoNavegacion.trySend(EventoNavegacion.IrA(ruta,volverHasta,incluirDestino))
    }
    fun volver() { if(_estadoAplicacion.value.usuarioActual!=null) _eventoNavegacion.trySend(EventoNavegacion.Volver) }
}
