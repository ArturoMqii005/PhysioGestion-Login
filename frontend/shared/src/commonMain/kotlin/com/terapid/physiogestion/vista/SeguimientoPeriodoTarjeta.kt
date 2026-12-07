package com.terapid.physiogestion.vista

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.terapid.physiogestion.modelo.PeriodoSeguimiento
import com.terapid.physiogestion.modelo.SeguimientoPeriodo
import com.terapid.physiogestion.viewmodel.SeguimientoPeriodoViewModel
import com.terapid.physiogestion.vista.componentes.ChipOpcion
import com.terapid.physiogestion.vista.componentes.ErrorConReintento
import com.terapid.physiogestion.vista.componentes.Etiqueta
import com.terapid.physiogestion.vista.componentes.FilaDesplazable
import com.terapid.physiogestion.vista.componentes.FilaEtiquetas
import com.terapid.physiogestion.vista.componentes.TarjetaSuave
import com.terapid.physiogestion.vista.componentes.color
import com.terapid.physiogestion.vista.componentes.etiqueta
import com.terapid.physiogestion.vista.componentes.tocable
import com.terapid.physiogestion.vista.tema.ColoresPhysio

/**
 * SEGUIMIENTO POR PERIODO: Día, Semana, Mes o Año, con flechas para ir al anterior o al
 * siguiente, un resumen en palabras, los números clave y una gráfica de barras (cada barra
 * es una sesión, un día o un mes; al tocarla se abre ese día o ese mes).
 */
@Composable
fun TarjetaSeguimientoPeriodo(viewModel: SeguimientoPeriodoViewModel, titulo: String = "Seguimiento") {
    val e by viewModel.estado.collectAsStateWithLifecycle()
    TarjetaSuave {
        Text(titulo, color = ColoresPhysio.Texto, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        FilaDesplazable {
            PeriodoSeguimiento.entries.forEach { p -> ChipOpcion(p.nombre, e.periodo == p, { viewModel.elegirPeriodo(p) }) }
        }
        val d = e.datos
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = viewModel::anterior, enabled = d != null && !e.cargando, modifier = Modifier.heightIn(min = 48.dp)) { Text("‹") }
            Text(d?.titulo ?: "…", Modifier.weight(1f), color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            TextButton(onClick = viewModel::siguiente, enabled = d?.siguiente != null && !e.cargando, modifier = Modifier.heightIn(min = 48.dp)) { Text("›") }
        }
        when {
            e.error != null -> ErrorConReintento(e.error ?: "", viewModel::cargar)
            d == null -> Text("Cargando…", color = ColoresPhysio.TextoSecundario)
            else -> ContenidoPeriodo(d, viewModel::abrir)
        }
    }
}

@Composable
private fun ContenidoPeriodo(d: SeguimientoPeriodo, alAbrir: (String) -> Unit) {
    Text(d.resumen, color = ColoresPhysio.Texto, fontSize = 15.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Dato(if (d.periodo == PeriodoSeguimiento.DIA) "${d.sesiones}" else "${d.diasActivos}/${d.diasDelPeriodo}", if (d.periodo == PeriodoSeguimiento.DIA) "sesiones" else "días con rutina", Modifier.weight(1f))
        Dato(d.cumplimiento?.let { "$it %" } ?: "—", "de los ejercicios", Modifier.weight(1f))
        Dato(if (d.dolorAntes != null && d.dolorDespues != null) "${uno(d.dolorAntes)}→${uno(d.dolorDespues)}" else "—", "dolor promedio", Modifier.weight(1f))
    }
    if (d.sesionesEnRojo > 0 || d.reportesDolor > 0 || d.ejerciciosVerificados > 0) {
        FilaEtiquetas {
            if (d.sesionesEnRojo > 0) Etiqueta(if (d.sesionesEnRojo == 1) "1 sesión con dolor alto" else "${d.sesionesEnRojo} sesiones con dolor alto", ColoresPhysio.Alerta)
            if (d.reportesDolor > 0) Etiqueta(if (d.reportesDolor == 1) "1 dolor fuera de sesión" else "${d.reportesDolor} dolores fuera de sesión", ColoresPhysio.Pendiente)
            if (d.ejerciciosVerificados > 0) Etiqueta(if (d.ejerciciosVerificados == 1) "1 ejercicio verificado" else "${d.ejerciciosVerificados} ejercicios verificados", ColoresPhysio.Exito)
        }
    }
    if (d.barras.any { it.sesiones > 0 }) Barras(d, alAbrir)
    d.sesionesDelPeriodo.take(7).forEach { s ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "${s.fechaHoraInicio.take(10).split('-').reversed().take(2).joinToString("/")} ${s.fechaHoraInicio.substringAfter('T').take(5)}",
                color = ColoresPhysio.TextoSecundario, fontSize = 13.sp,
            )
            Text("${s.porcentajeCumplimiento} % · dolor ${s.dolorAntes}→${s.dolorDespues}", Modifier.weight(1f), color = ColoresPhysio.Texto, fontSize = 13.sp)
            Etiqueta(s.semaforo.etiqueta, s.semaforo.color)
        }
    }
}

@Composable
private fun Dato(valor: String, texto: String, modifier: Modifier) {
    Column(modifier.background(ColoresPhysio.Fondo, RoundedCornerShape(14.dp)).padding(10.dp)) {
        Text(valor, color = ColoresPhysio.Texto, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 1)
        Text(texto, color = ColoresPhysio.TextoSecundario, fontSize = 12.sp, maxLines = 2)
    }
}

/** Barras: la altura es el % de ejercicios; rojas si el dolor terminó en 7 o más. */
@Composable
private fun Barras(d: SeguimientoPeriodo, alAbrir: (String) -> Unit) {
    val muchas = d.barras.size > 14
    Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(if (muchas) 2.dp else 6.dp), verticalAlignment = Alignment.Bottom) {
        d.barras.forEach { b ->
            val alto = if (b.sesiones == 0) 0.04f else ((b.cumplimiento ?: 0) / 100f).coerceIn(0.12f, 1f)
            val color = when {
                b.sesiones == 0 -> ColoresPhysio.SuperficieAlta
                (b.dolorDespues ?: 0.0) >= 7.0 -> ColoresPhysio.Alerta
                else -> ColoresPhysio.Violeta
            }
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.fillMaxWidth().fillMaxHeight(alto).background(color, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .then(if (b.sesiones > 0 && d.periodo != PeriodoSeguimiento.DIA) Modifier.tocable("Ver ${b.etiqueta}", alPulsar = { alAbrir(b.clave) }) else Modifier),
                )
            }
        }
    }
    // Etiquetas: todas en día y semana; algunas en mes y año para que se lean.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (muchas) 2.dp else 6.dp)) {
        d.barras.forEachIndexed { i, b ->
            val mostrar = !muchas || i == 0 || (i + 1) % 5 == 0
            // El texto puede salirse de su columna angosta (así «10» no se ve como «1» en el mes).
            Text(
                if (mostrar) b.etiqueta else "", Modifier.weight(1f).wrapContentWidth(unbounded = true),
                color = ColoresPhysio.TextoTenue, fontSize = 10.sp, textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
            )
        }
    }
    if (d.periodo != PeriodoSeguimiento.DIA) Text("Toca una barra para ver ese ${if (d.periodo == PeriodoSeguimiento.ANIO) "mes" else "día"}.", color = ColoresPhysio.TextoTenue, fontSize = 12.sp)
}

private fun uno(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()
