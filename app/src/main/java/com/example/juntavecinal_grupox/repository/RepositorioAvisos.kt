package com.example.juntavecinal_grupox.repository
import com.example.juntavecinal_grupox.model.*
import java.util.UUID

class RepositorioAvisos(private val acceso: RepositorioAcceso) {
    private val conversor = ConversorRespuestas()
    suspend fun obtenerAvisos(pagina: Int = 0): PaginaRemota<Aviso> {
        val usuario = acceso.usuarioActual() ?: throw FalloApi(401,"SESION_VENCIDA","Inicia sesión para continuar.")
        return conversor.pagina(acceso.solicitar(ServicioBackend.USUARIOS,"GET","/api/v1/avisos?pagina=$pagina&tamano=20")) { conversor.aviso(it,usuario.id) }
    }
    suspend fun marcarLeido(id: String) { acceso.solicitar(ServicioBackend.USUARIOS,"PATCH","/api/v1/avisos/${UUID.fromString(id)}/lectura") }
    suspend fun marcarTodosLeidos() { acceso.solicitar(ServicioBackend.USUARIOS,"PATCH","/api/v1/avisos/lectura") }
}
