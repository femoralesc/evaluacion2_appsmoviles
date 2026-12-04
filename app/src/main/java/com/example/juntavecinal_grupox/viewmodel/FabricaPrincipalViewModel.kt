package com.example.juntavecinal_grupox.viewmodel
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.juntavecinal_grupox.repository.*

class FabricaPrincipalViewModel(private val contexto: Context) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T: ViewModel> create(modelClass: Class<T>): T {
        require(modelClass==PrincipalViewModel::class.java)
        val configuracion=ConfiguracionBackend()
        val almacen=AlmacenamientoAndroid(BaseDatosLocal(contexto.applicationContext))
        return PrincipalViewModel(RepositorioAcceso(ClienteHttp(configuracion),almacen,configuracion.identificadorEntorno())) as T
    }
}
