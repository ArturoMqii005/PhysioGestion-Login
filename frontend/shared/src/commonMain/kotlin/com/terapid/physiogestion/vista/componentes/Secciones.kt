package com.terapid.physiogestion.vista.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.terapid.physiogestion.vista.tema.ColoresPhysio

/**
 * Encabezado de una sección del personal que se abre desde las pestañas
 * (Solicitudes, Anuncios): nombre de la app, título y para qué sirve.
 */
@Composable
fun EncabezadoSeccion(titulo: String, descripcion: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("PhysioGestion", color = ColoresPhysio.Lila, style = MaterialTheme.typography.labelLarge)
        Text(titulo, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (descripcion != null) {
            Text(descripcion, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Opción que se elige tocándola (filtro, día, hora, duración, forma de pago). La elegida va en
 * violeta. El texto va siempre en una sola línea (nunca «60 mi / n») y mide al menos 48 dp.
 */
@Composable
fun ChipOpcion(
    texto: String,
    elegida: Boolean,
    alElegir: () -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    /** Menos relleno a los lados, para repartir varias en una fila del mismo ancho. */
    compacta: Boolean = false,
) {
    val forma = RoundedCornerShape(50)
    Box(
        modifier
            .heightIn(min = MINIMO_TOQUE)
            .clip(forma)
            .background(if (elegida) ColoresPhysio.Violeta else Color.Transparent)
            .border(1.dp, if (elegida) ColoresPhysio.Violeta else ColoresPhysio.BordeFuerte, forma)
            .then(if (habilitado) Modifier.tocable(texto, alPulsar = alElegir, rol = Role.RadioButton) else Modifier)
            .semantics { selected = elegida }
            .padding(horizontal = if (compacta) 6.dp else 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            texto,
            color = when {
                elegida -> Color.White
                habilitado -> ColoresPhysio.Texto
                else -> ColoresPhysio.TextoTenue
            },
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Opciones que bajan a la siguiente línea si no caben: en el teléfono no queda ninguna cortada ni escondida. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilaOpciones(modifier: Modifier = Modifier, contenido: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = contenido,
    )
}

/** Etiquetas de estado juntas; si no caben en una línea, siguen abajo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilaEtiquetas(modifier: Modifier = Modifier, contenido: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = contenido,
    )
}

/**
 * Cuadrícula de opciones del mismo ancho (horas, duraciones): [columnas] por fila, todas
 * alineadas, en el teléfono y en la computadora.
 */
@Composable
fun <T> CuadriculaOpciones(
    opciones: List<T>,
    columnas: Int,
    texto: (T) -> String,
    elegida: (T) -> Boolean,
    alElegir: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        opciones.chunked(columnas).forEach { fila ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                fila.forEach { o -> ChipOpcion(texto(o), elegida(o), { alElegir(o) }, Modifier.weight(1f), compacta = true) }
                repeat(columnas - fila.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * Botón secundario con borde: el mismo en toda la app. Texto lila y borde visible (el de
 * Material se veía gris, como si estuviera apagado) y mide al menos 48 dp.
 */
@Composable
fun BotonContorno(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = MINIMO_TOQUE),
        enabled = enabled,
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = ColoresPhysio.Lila,
            disabledContentColor = ColoresPhysio.TextoTenue,
        ),
        border = BorderStroke(1.dp, if (enabled) ColoresPhysio.Lila.copy(alpha = 0.55f) else ColoresPhysio.BordeFuerte),
        contentPadding = contentPadding,
    ) {
        ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
    }
}

/** [BotonContorno] con un texto de una sola línea (si no cabe, termina en «…»). */
@Composable
fun BotonContorno(texto: String, alPulsar: () -> Unit, modifier: Modifier = Modifier, habilitado: Boolean = true) {
    BotonContorno(alPulsar, modifier, habilitado) {
        Text(texto, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** Interruptor de sí/no con el mismo aspecto en toda la app; apagado también se distingue bien. */
@Composable
fun Interruptor(activo: Boolean, alCambiar: (Boolean) -> Unit, habilitado: Boolean = true) {
    Switch(
        checked = activo,
        onCheckedChange = alCambiar,
        enabled = habilitado,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = ColoresPhysio.Violeta,
            checkedBorderColor = ColoresPhysio.Violeta,
            uncheckedThumbColor = ColoresPhysio.TextoSecundario,
            uncheckedTrackColor = ColoresPhysio.SuperficieAlta,
            uncheckedBorderColor = ColoresPhysio.TextoTenue,
        ),
    )
}
