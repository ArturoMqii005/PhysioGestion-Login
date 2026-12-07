package com.terapid.physiogestion.plataforma

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect

/** Web: el video se ve dentro de la página, encima de la app. */
@Composable
actual fun ReproductorVideo(url: String, portada: String?, titulo: String, credito: String?, alCerrar: () -> Unit) {
    DisposableEffect(url) {
        mostrarVideo(url, portada ?: "", titulo, credito ?: "", alCerrar)
        onDispose { quitarVideo() }
    }
}
