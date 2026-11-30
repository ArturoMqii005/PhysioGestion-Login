package com.terapid.physiogestion.plataforma

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

/** iOS: lo abre Safari, que reproduce el video con los controles de iPhone. */
@Composable
actual fun ReproductorVideo(url: String, portada: String?, titulo: String, credito: String?, alCerrar: () -> Unit) {
    LaunchedEffect(url) {
        NSURL.URLWithString(url)?.let { UIApplication.sharedApplication.openURL(it, emptyMap<Any?, Any?>(), null) }
        alCerrar()
    }
}
