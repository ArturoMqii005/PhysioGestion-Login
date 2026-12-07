package com.terapid.physiogestion.plataforma

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Android: el video se ve dentro de la app, a pantalla completa, con los controles del sistema. */
@Composable
actual fun ReproductorVideo(url: String, portada: String?, titulo: String, credito: String?, alCerrar: () -> Unit) {
    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(Color(0xF00B0814)).safeDrawingPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(titulo, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = alCerrar) { Text("Cerrar", color = Color(0xFFB9A8FF)) }
            }
            AndroidView(
                factory = { contexto ->
                    VideoView(contexto).apply {
                        val controles = MediaController(contexto)
                        controles.setAnchorView(this)
                        setMediaController(controles)
                        setVideoURI(Uri.parse(url))
                        setOnPreparedListener { start() }
                    }
                },
                modifier = Modifier.fillMaxWidth().weight(1f),
                onRelease = { it.stopPlayback() },
            )
            credito?.let { Text(it, color = Color(0xFFB9B3D6), fontSize = 13.sp) }
        }
    }
}
