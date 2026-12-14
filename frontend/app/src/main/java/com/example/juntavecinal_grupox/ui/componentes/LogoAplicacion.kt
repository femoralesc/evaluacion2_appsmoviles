package com.example.juntavecinal_grupox.ui.componentes

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.juntavecinal_grupox.R
import com.example.juntavecinal_grupox.ui.tema.BlancoHumo

@Composable
fun LogoAplicacion(modifier: Modifier = Modifier, tamano: Dp = 112.dp) {
    // El fondo claro mantiene legible el azul del logo también en el tema oscuro.
    Surface(modifier=modifier.size(tamano), shape=RoundedCornerShape(20.dp), color=BlancoHumo) {
        Image(painter=painterResource(R.drawable.logo_junta_vecinal),
            contentDescription=stringResource(R.string.descripcion_logo_aplicacion),
            contentScale=ContentScale.Fit, modifier=Modifier.padding(8.dp))
    }
}
