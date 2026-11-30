package com.terapid.physiogestion.plataforma

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import java.awt.Desktop
import java.net.URI

/** Escritorio: lo abre el navegador predeterminado, que reproduce el video. */
@Composable
actual fun ReproductorVideo(url: String, portada: String?, titulo: String, credito: String?, alCerrar: () -> Unit) {
    LaunchedEffect(url) {
        runCatching { if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI(url)) }
        alCerrar()
    }
}
