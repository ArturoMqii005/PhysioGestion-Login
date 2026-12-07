package com.terapid.physiogestion.plataforma

import androidx.compose.runtime.Composable
import com.terapid.physiogestion.datos.remoto.ConfiguracionApi

/**
 * REPRODUCTOR del video tutorial de un ejercicio. Se muestra encima de la pantalla
 * y llama a [alCerrar] cuando el paciente lo cierra.
 *  - Android: dentro de la app (VideoView con controles).
 *  - Web: dentro de la página (etiqueta <video>), se cierra con «Cerrar», Esc o tocando afuera.
 *  - Escritorio e iOS: lo abre el reproductor del sistema (navegador o Safari).
 */
@Composable
expect fun ReproductorVideo(url: String, portada: String?, titulo: String, credito: String?, alCerrar: () -> Unit)

/** «/videos/x.mp4» → dirección completa en el servidor que usa la app. */
fun urlRecurso(ruta: String): String =
    if (ruta.startsWith("http://") || ruta.startsWith("https://")) ruta
    else ConfiguracionApi.urlServidor.trim().trimEnd('/') + "/" + ruta.trimStart('/')
