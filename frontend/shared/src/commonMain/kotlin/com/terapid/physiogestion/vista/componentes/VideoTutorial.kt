package com.terapid.physiogestion.vista.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.terapid.physiogestion.modelo.Ejercicio
import com.terapid.physiogestion.plataforma.ReproductorVideo
import com.terapid.physiogestion.plataforma.urlRecurso
import com.terapid.physiogestion.vista.tema.ColoresPhysio

/**
 * «Ver cómo se hace»: el video tutorial del ejercicio, si el catálogo le asignó uno.
 * Al tocarlo se abre el reproductor de la plataforma; no aparece si no hay video.
 */
@Composable
fun VideoTutorial(ejercicio: Ejercicio, modifier: Modifier = Modifier) {
    val video = ejercicio.video ?: return
    var abierto by remember(ejercicio.id) { mutableStateOf(false) }
    TarjetaSuave(modifier, fondo = ColoresPhysio.TinteVioleta, borde = ColoresPhysio.Violeta.copy(alpha = 0.5f), alPulsar = { abierto = true }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(ColoresPhysio.Violeta), contentAlignment = Alignment.Center) {
                Icono(Iconos.Reproducir, "Reproducir video", color = Color.White)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Ver cómo se hace", color = ColoresPhysio.Texto, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                val duracion = ejercicio.duracionVideoSegundos?.let { "${it / 60}:${(it % 60).toString().padStart(2, '0')} · " }.orEmpty()
                Text(duracion + (ejercicio.creditoVideo ?: "Video tutorial"), color = ColoresPhysio.Lavanda, fontSize = 13.sp)
            }
        }
    }
    if (abierto) {
        ReproductorVideo(
            url = urlRecurso(video),
            portada = ejercicio.portadaVideo?.let(::urlRecurso),
            titulo = ejercicio.nombre,
            credito = ejercicio.creditoVideo,
            alCerrar = { abierto = false },
        )
    }
}
