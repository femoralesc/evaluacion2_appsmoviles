package com.example.juntavecinal_grupox

import com.example.juntavecinal_grupox.model.FeriadoDto
import com.example.juntavecinal_grupox.repository.*
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.net.InetSocketAddress
import java.time.LocalDate

class ApiFeriadosPrueba : FeriadosApi {
    val consultas=mutableListOf<Int>()
    var responder: suspend (Int)->List<FeriadoDto> = { listOf(feriado("$it-01-01")) }
    override suspend fun obtenerFeriados(anio: Int,codigoPais: String): List<FeriadoDto> {
        assertEquals("CL",codigoPais);consultas.add(anio);return responder(anio)
    }
    companion object {
        fun feriado(fecha: String)=FeriadoDto(fecha,"Año Nuevo","New Year's Day","CL",true,null,listOf("Public"))
    }
}

class PruebasRepositorioFeriados {
    private val api=ApiFeriadosPrueba()
    private var ahora=1800000000000L
    private val repositorio=RepositorioFeriados(api) { ahora }
    @Test fun elClienteConsultaElContratoRealSinEnviarCredenciales() = runTest {
        val servidor=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
        servidor.createContext("/api/v3/PublicHolidays/2027/CL") {
            assertEquals("GET",it.requestMethod);assertNull(it.requestHeaders.getFirst("Authorization"));assertNull(it.requestHeaders.getFirst("apikey"))
            val json="""[{"date":"2027-01-01","localName":"Año Nuevo","name":"New Year's Day","countryCode":"CL","global":true,"counties":null,"types":["Public"]},{"date":"2027-06-07","localName":"Feriado regional","countryCode":"CL","global":false,"counties":["CL-AP"],"types":["Public"]}]""".toByteArray(Charsets.UTF_8)
            it.responseHeaders.add("Content-Type","application/json; charset=utf-8");it.sendResponseHeaders(200,json.size.toLong());it.responseBody.use { salida->salida.write(json) }
        }
        servidor.start()
        try {
            val real=RepositorioFeriados(ClienteFeriados.crearApi("http://127.0.0.1:${servidor.address.port}/"))
            val respuesta=real.obtener(2027)
            assertEquals(2,respuesta.size);assertEquals(LocalDate.of(2027,1,1),respuesta.first().fecha)
            assertEquals("Año Nuevo",respuesta.first().nombre);assertTrue(respuesta.first().nacional)
            assertFalse(respuesta.last().nacional);assertEquals(listOf("CL-AP"),respuesta.last().regiones)
        } finally { servidor.stop(0) }
    }
    @Test fun consultaElAnioSolicitadoYReutilizaSuRespuesta() = runTest {
        repositorio.obtener(2027);repositorio.obtener(2027);repositorio.obtener(2028)
        assertEquals(listOf(2027,2028),api.consultas)
    }
    @Test fun reintentarFuerzaUnaNuevaConsultaAunqueExistaCopia() = runTest {
        repositorio.obtener(2027);api.responder={emptyList()}
        assertTrue(repositorio.obtener(2027,true).isEmpty());assertTrue(repositorio.obtener(2027).isEmpty())
        assertEquals(2,api.consultas.size)
    }
    @Test fun unaCopiaVencidaNoOcultaUnFalloDeRed() = runTest {
        repositorio.obtener(2027);ahora+=24L*60*60*1000+1
        api.responder={throw IOException("detalle privado")}
        try { repositorio.obtener(2027);fail() } catch(error: IllegalStateException) {
            assertTrue(error.message!!.contains("Puedes reintentar"));assertFalse(error.message!!.contains("privado"))
        }
    }
    @Test fun unRelojAtrasadoVuelveAConsultar() = runTest {
        repositorio.obtener(2027);ahora--;repositorio.obtener(2027);assertEquals(2,api.consultas.size)
    }
    @Test fun conservaComoMaximoTresAniosEnMemoria() = runTest {
        for(anio in 2027..2030) repositorio.obtener(anio)
        repositorio.obtener(2027);assertEquals(5,api.consultas.size)
    }
    @Test fun rechazaFechasPaisYMetadatosIncoherentes() = runTest {
        val valido=ApiFeriadosPrueba.feriado("2027-01-01")
        for(invalido in listOf(valido.copy(fecha="2026-01-01"),valido.copy(fecha="2027-02-30"),valido.copy(pais="AR"),
            valido.copy(nombreLocal=null,nombreIngles=null),valido.copy(nacional=null),valido.copy(nacional=false,regiones=null),valido.copy(tipos=null))) {
            api.responder={listOf(invalido)}
            try { repositorio.obtener(2027,true);fail("Aceptó un feriado inválido") } catch(_: IllegalStateException) { }
        }
    }
    @Test fun excluyeDiasQueNoSonFeriadosPublicos() = runTest {
        api.responder={listOf(ApiFeriadosPrueba.feriado("2027-01-01").copy(tipos=listOf("School")))}
        assertTrue(repositorio.obtener(2027).isEmpty())
    }
    @Test fun laCancelacionSePropagaSinConvertirseEnUnErrorDeRed() = runTest {
        api.responder={throw CancellationException("cancelada")}
        try { repositorio.obtener(2027);fail() } catch(_: CancellationException) { }
    }
    @Test fun elClienteNoSigueRedireccionesDelProveedor() = runTest {
        val servidor=HttpServer.create(InetSocketAddress("127.0.0.1",0),0)
        var redirigido=false
        servidor.createContext("/api/v3/PublicHolidays/2027/CL") { it.responseHeaders.add("Location","/destino");it.sendResponseHeaders(302,-1);it.close() }
        servidor.createContext("/destino") { redirigido=true;it.sendResponseHeaders(204,-1);it.close() }
        servidor.start()
        try {
            val real=RepositorioFeriados(ClienteFeriados.crearApi("http://127.0.0.1:${servidor.address.port}/"))
            try { real.obtener(2027);fail() } catch(_: IllegalStateException) { }
            assertFalse(redirigido)
        } finally { servidor.stop(0) }
    }
}
