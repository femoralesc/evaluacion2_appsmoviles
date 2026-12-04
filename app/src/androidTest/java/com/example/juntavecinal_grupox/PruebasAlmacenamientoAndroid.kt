package com.example.juntavecinal_grupox

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.juntavecinal_grupox.model.*
import com.example.juntavecinal_grupox.repository.*
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class PruebasAlmacenamientoAndroid {
    private val contexto=InstrumentationRegistry.getInstrumentation().targetContext
    private val identificador=UUID.randomUUID().toString()
    private val nombre="prueba_cache_$identificador.db"
    private val cifrado=CifradoLocal("prueba_cache_$identificador")
    private lateinit var base: BaseDatosLocal
    private lateinit var almacen: AlmacenamientoAndroid
    private val usuario=Usuario(UUID.randomUUID().toString(),"usuario-prueba","Nombre privado de prueba",RolUsuario.TESORERIA)
    private val sesion=SesionGuardada("sesion-prueba",SesionRemota("token-privado-de-prueba","renovacion-privada-de-prueba",usuario),1800000000000L)
    private val clave=ClaveCache("entorno-prueba",usuario.id,usuario.rol,"FINANZAS|/api/v1/movimientos?mes=2026-12&pagina=0&tamano=20")
    @Before fun preparar() { base=BaseDatosLocal(contexto,nombre);almacen=AlmacenamientoAndroid(base,cifrado) }
    @After fun limpiar() {
        base.close();cifrado.borrarClave()
        val archivo=File(contexto.noBackupFilesDir,nombre)
        check(archivo.canonicalPath.startsWith(contexto.noBackupFilesDir.canonicalPath+File.separator))
        contexto.deleteDatabase(archivo.absolutePath)
    }
    @Test fun persisteTrasCerrarYReabrirLaBaseSinExponerTextoPrivado() = runBlocking {
        almacen.guardarSesion(clave.entorno,sesion)
        almacen.guardarEntrada(sesion.identidad,clave,EntradaCache("{\"titulo\":\"Movimiento privado\",\"monto\":15000}",1800000000000L))
        base.close();base=BaseDatosLocal(contexto,nombre);almacen=AlmacenamientoAndroid(base,cifrado)
        assertEquals(usuario,almacen.leerSesion(clave.entorno)!!.sesion.usuario)
        assertTrue(almacen.leerEntrada(sesion.identidad,clave)!!.contenido.contains("Movimiento privado"))
        val contenido=String(File(contexto.noBackupFilesDir,nombre).readBytes(),Charsets.ISO_8859_1)
        for(texto in listOf(usuario.nombre,"token-privado-de-prueba","renovacion-privada-de-prueba","Movimiento privado")) assertFalse(contenido.contains(texto))
    }
    @Test fun separaLaCachePorUsuarioRolYServidor() = runBlocking {
        almacen.guardarSesion(clave.entorno,sesion);almacen.guardarEntrada(sesion.identidad,clave,EntradaCache("{}",1800000000000L))
        assertNull(almacen.leerEntrada(sesion.identidad,clave.copy(usuario=UUID.randomUUID().toString())))
        assertNull(almacen.leerEntrada(sesion.identidad,clave.copy(rol=RolUsuario.VECINO)))
        assertNull(almacen.leerEntrada(sesion.identidad,clave.copy(entorno="otro")))
        assertNull(almacen.leerEntrada("sesion-anterior",clave))
    }
    @Test fun noAceptaUnaRespuestaTardiaDeLaSesionAnterior() = runBlocking {
        almacen.guardarSesion(clave.entorno,sesion)
        val nueva=SesionGuardada("sesion-nueva",SesionRemota("nuevo-token","nueva-renovacion",usuario.copy(id=UUID.randomUUID().toString())),1800000000000L)
        almacen.guardarSesion(clave.entorno,nueva)
        almacen.guardarEntrada(sesion.identidad,clave,EntradaCache("{\"datos\":\"anteriores\"}",1800000000000L))
        assertEquals(0,base.readableDatabase.rawQuery("SELECT count(*) FROM cache",null).use { it.moveToFirst();it.getInt(0) })
    }
    @Test fun elContenidoCifradoNoSePuedeMoverAOtroRegistro() {
        val contenido=cifrado.cifrar("secreto","cuenta-a")
        assertEquals("secreto",cifrado.descifrar(contenido,"cuenta-a"))
        try { cifrado.descifrar(contenido,"cuenta-b");fail() } catch(_: java.security.GeneralSecurityException) { }
    }
    @Test fun unaSesionCorruptaSeDescartaSinRestaurarDatos() = runBlocking {
        almacen.guardarSesion(clave.entorno,sesion)
        base.writableDatabase.execSQL("UPDATE sesion SET contenido=?",arrayOf(byteArrayOf(1,2,3)))
        assertNull(almacen.leerSesion(clave.entorno))
        assertEquals(0,base.readableDatabase.rawQuery("SELECT count(*) FROM sesion",null).use { it.moveToFirst();it.getInt(0) })
    }
    @Test fun conservaLasClavesDeReintentoHastaLaConfirmacion() = runBlocking {
        almacen.guardarSesion(clave.entorno,sesion)
        val original=almacen.obtenerClaveReintento(clave.entorno,sesion.identidad,"pago","huella-prueba")
        base.close();base=BaseDatosLocal(contexto,nombre);almacen=AlmacenamientoAndroid(base,cifrado)
        assertEquals(original,almacen.obtenerClaveReintento(clave.entorno,sesion.identidad,"pago","huella-prueba"))
        almacen.confirmarReintento(clave.entorno,sesion.identidad,original)
        assertNotEquals(original,almacen.obtenerClaveReintento(clave.entorno,sesion.identidad,"pago","huella-prueba"))
    }
    @Test fun borrarSesionEliminaLaCacheYLaClaveCriptografica() = runBlocking {
        almacen.guardarSesion(clave.entorno,sesion);almacen.guardarEntrada(sesion.identidad,clave,EntradaCache("{}",1800000000000L))
        val antiguo=cifrado.cifrar("secreto","contexto")
        almacen.borrarTodo();assertNull(almacen.leerSesion(clave.entorno));assertNull(almacen.leerEntrada(sesion.identidad,clave))
        try { cifrado.descifrar(antiguo,"contexto");fail() } catch(_: IllegalStateException) { }
    }
    @Test fun limitaElNumeroDeEntradasSinAfectarLaSesion() = runBlocking {
        almacen.guardarSesion(clave.entorno,sesion)
        repeat(105) { almacen.guardarEntrada(sesion.identidad,clave.copy(recurso="pagina-$it"),EntradaCache("{}",1800000000000L+it)) }
        assertEquals(100,base.readableDatabase.rawQuery("SELECT count(*) FROM cache",null).use { it.moveToFirst();it.getInt(0) })
        assertNotNull(almacen.leerSesion(clave.entorno))
    }
}
