package com.terapid.physiogestion.vista.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.terapid.physiogestion.vista.tema.ColoresPhysio

/*
 * «¿CÓMO SE USA?»: cada pantalla principal explica en tres o cuatro pasos, con palabras
 * de todos los días, qué se hace ahí. Se abre con el botón de ayuda y no estorba.
 */

/** Pasos de ayuda de cada pantalla. */
object Ayudas {
    val INICIO_PACIENTE = listOf(
        "Toca «Empezar» para hacer tu rutina del día. La app te dice qué ejercicio sigue.",
        "Si tu teléfono puede medir el ejercicio, ponlo como te indica y la app cuenta tus repeticiones.",
        "Al terminar, di cuánto te dolió antes y después y guarda. Tu fisioterapeuta lo ve al momento.",
        "Si algo te duele mucho fuera de la rutina, usa «¿Te duele?» para avisarle.",
    )
    val RUTINA = listOf(
        "Haz los ejercicios en orden. Los que ya hiciste hoy quedan bloqueados con «Hecho hoy».",
        "Si sales de un ejercicio a medias, la app te lo recuerda para que lo termines.",
        "Al final marca tu dolor antes y después y toca «Guardar sesión».",
    )
    val AGENDA_FISIO = listOf(
        "Arriba ves los avisos: si un paciente tiene dolor alto aparece en rojo; si es de 9 o 10 dice «MUY URGENTE».",
        "«Tu día» son tus citas de hoy. Usa «Anterior» y «Siguiente» para ver otros días.",
        "«Desde casa» son las rutinas que tus pacientes hicieron en su casa. Toca una para ver el detalle.",
        "En «Pacientes» buscas a cualquiera (con o sin acentos) y ves su avance por día, semana, mes o año.",
    )
    val RECEPCION = listOf(
        "Usa los botones grandes: «Cobrar», «Agendar cita», «Pacientes»…",
        "En la agenda de cada fisioterapeuta puedes confirmar, mover, cancelar o cobrar una cita.",
        "En «Caja» ves lo que falta por cobrar hoy, los cobros del día y el corte al cerrar.",
    )
    val CAJA = listOf(
        "«Por cobrar» son las citas de hoy que todavía no se pagan: toca una y se llena sola.",
        "En el cobro: elige al paciente, toca los servicios y escoge cómo pagó (efectivo, tarjeta, transferencia…).",
        "Con tarjeta, cobra en la terminal y copia los últimos 4 dígitos y la autorización del voucher.",
        "Al cerrar el día, abre «Corte del día» y compara el efectivo del cajón y los vouchers.",
    )
}

/** Enlace «¿Cómo se usa?» que abre los [pasos] en una ventana. */
@Composable
fun BotonAyuda(pasos: List<String>, modifier: Modifier = Modifier, titulo: String = "¿Cómo se usa?") {
    var abierta by remember { mutableStateOf(false) }
    Row(
        modifier.heightIn(min = 48.dp).tocable(titulo, alPulsar = { abierta = true }).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icono(Iconos.Ayuda, null, tamano = 20.dp, color = ColoresPhysio.Lila)
        Text(titulo, color = ColoresPhysio.Lila, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
    if (abierta) {
        Dialog(onDismissRequest = { abierta = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.padding(16.dp).widthIn(max = 520.dp).fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = ColoresPhysio.Superficie) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    XochiDice(titulo, tamano = 64.dp)
                    pasos.forEachIndexed { i, paso ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                            Box(Modifier.size(28.dp).background(ColoresPhysio.Violeta, CircleShape), contentAlignment = Alignment.Center) {
                                Text("${i + 1}", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                            Text(paso, color = ColoresPhysio.Texto, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        }
                    }
                    BotonPildora("Entendido", { abierta = false }, Modifier.fillMaxWidth(), icono = Iconos.Check, violeta = true)
                }
            }
        }
    }
}
