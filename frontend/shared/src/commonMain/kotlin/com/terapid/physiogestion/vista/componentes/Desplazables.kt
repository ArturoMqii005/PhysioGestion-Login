package com.terapid.physiogestion.vista.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.terapid.physiogestion.vista.tema.ColoresPhysio
import kotlinx.coroutines.launch
import kotlin.math.abs

/*
 * DESPLAZAMIENTO A LOS LADOS que funciona igual con el dedo y con el mouse.
 *
 * En el teléfono las filas se mueven con el dedo. En la computadora (la web) un mouse
 * no puede «deslizar», así que además:
 *  - aparecen flechas a los lados cuando hay más contenido escondido;
 *  - se puede arrastrar con el mouse (clic sostenido y mover), como con el dedo.
 * Un arrastre no cuenta como clic: al soltar no se abre la tarjeta que estaba debajo.
 */

/**
 * Arrastrar con el mouse mueve [estado] a los lados. Solo atiende al mouse (el dedo ya
 * funciona solo) y se activa después de moverse un poco, así un clic sigue siendo clic.
 */
fun Modifier.arrastrableConMouse(estado: ScrollableState): Modifier = pointerInput(estado) {
    awaitEachGesture {
        val abajo = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (abajo.type != PointerType.Mouse) return@awaitEachGesture
        var recorrido = 0f
        var arrastrando = false
        while (true) {
            val evento = awaitPointerEvent(PointerEventPass.Initial)
            val cambio = evento.changes.firstOrNull { it.id == abajo.id } ?: break
            if (!cambio.pressed) {
                // Si fue arrastre, se «consume» el soltar para que no cuente como clic.
                if (arrastrando) evento.changes.forEach { it.consume() }
                break
            }
            val dx = cambio.positionChange().x
            recorrido += dx
            if (!arrastrando && abs(recorrido) > viewConfiguration.touchSlop) arrastrando = true
            if (arrastrando) {
                estado.dispatchRawDelta(-dx)
                cambio.consume()
            }
        }
    }
}

/** Flechas a los lados de algo desplazable (solo en pantalla amplia y si hay más contenido). */
@Composable
fun BoxScope.FlechasLaterales(
    hayAntes: Boolean,
    hayDespues: Boolean,
    alAnterior: () -> Unit,
    alSiguiente: () -> Unit,
    margen: Dp = 0.dp,
) {
    if (!LocalPantallaAmplia.current) return
    if (hayAntes) FlechaLateral(Iconos.Atras, "Ver anteriores", alAnterior, Modifier.align(Alignment.CenterStart).padding(start = margen))
    if (hayDespues) FlechaLateral(Iconos.Adelante, "Ver más", alSiguiente, Modifier.align(Alignment.CenterEnd).padding(end = margen))
}

@Composable
private fun FlechaLateral(icono: androidx.compose.ui.graphics.vector.ImageVector, descripcion: String, alPulsar: () -> Unit, modifier: Modifier) {
    Box(
        modifier
            .size(44.dp)
            .shadow(8.dp, CircleShape)
            .background(ColoresPhysio.Elevada, CircleShape)
            .border(1.dp, ColoresPhysio.BordeFuerte, CircleShape)
            .tocable(descripcion, alPulsar = alPulsar),
        contentAlignment = Alignment.Center,
    ) {
        Icono(icono, descripcion, tamano = 20.dp, color = ColoresPhysio.Texto)
    }
}

/**
 * Fila de chips o tarjetas que no caben: se desliza con el dedo y, en la computadora,
 * con flechas y arrastrando con el mouse.
 */
@Composable
fun FilaDesplazable(
    modifier: Modifier = Modifier,
    espacio: Dp = 8.dp,
    contenido: @Composable RowScope.() -> Unit,
) {
    val estado = rememberScrollState()
    val alcance = rememberCoroutineScope()
    val paso = { (estado.viewportSize * 0.8f).coerceAtLeast(200f) }
    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(estado).arrastrableConMouse(estado),
            horizontalArrangement = Arrangement.spacedBy(espacio),
            verticalAlignment = Alignment.CenterVertically,
            content = contenido,
        )
        FlechasLaterales(
            hayAntes = estado.canScrollBackward,
            hayDespues = estado.canScrollForward,
            alAnterior = { alcance.launch { estado.animateScrollBy(-paso()) } },
            alSiguiente = { alcance.launch { estado.animateScrollBy(paso()) } },
        )
    }
}

/**
 * Carrusel de tarjetas (LazyRow) con el mismo comportamiento: dedo, flechas y arrastre
 * con el mouse.
 */
@Composable
fun CarruselHorizontal(
    modifier: Modifier = Modifier,
    estado: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    espacio: Dp = 12.dp,
    contenido: LazyListScope.() -> Unit,
) {
    val alcance = rememberCoroutineScope()
    val paso = { (estado.layoutInfo.viewportSize.width * 0.8f).coerceAtLeast(240f) }
    Box(modifier.fillMaxWidth()) {
        LazyRow(
            Modifier.fillMaxWidth().arrastrableConMouse(estado),
            state = estado,
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(espacio),
            content = contenido,
        )
        FlechasLaterales(
            hayAntes = estado.canScrollBackward,
            hayDespues = estado.canScrollForward,
            alAnterior = { alcance.launch { estado.animateScrollBy(-paso()) } },
            alSiguiente = { alcance.launch { estado.animateScrollBy(paso()) } },
            margen = 4.dp,
        )
    }
}

/** Flechas para un carrusel de páginas (la portada del inicio): una página a la vez. */
@Composable
fun BoxScope.FlechasPaginas(estado: PagerState, margen: Dp = 8.dp) {
    val alcance = rememberCoroutineScope()
    FlechasLaterales(
        hayAntes = estado.currentPage > 0,
        hayDespues = estado.currentPage < estado.pageCount - 1,
        alAnterior = { alcance.launch { estado.animateScrollToPage(estado.currentPage - 1) } },
        alSiguiente = { alcance.launch { estado.animateScrollToPage(estado.currentPage + 1) } },
        margen = margen,
    )
}

/**
 * Puntos del carrusel de páginas con flechas a los lados en la computadora
 * (cada punto también se puede tocar para ir a esa página).
 */
@Composable
fun NavegacionPaginas(estado: PagerState, modifier: Modifier = Modifier) {
    val alcance = rememberCoroutineScope()
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val amplia = LocalPantallaAmplia.current
        if (amplia) {
            FlechaChica(Iconos.Atras, "Página anterior", estado.currentPage > 0) {
                alcance.launch { estado.animateScrollToPage(estado.currentPage - 1) }
            }
        }
        PuntosCarrusel(estado)
        if (amplia) {
            FlechaChica(Iconos.Adelante, "Página siguiente", estado.currentPage < estado.pageCount - 1) {
                alcance.launch { estado.animateScrollToPage(estado.currentPage + 1) }
            }
        }
    }
}

@Composable
private fun FlechaChica(icono: androidx.compose.ui.graphics.vector.ImageVector, descripcion: String, habilitada: Boolean, alPulsar: () -> Unit) {
    Box(
        Modifier.size(40.dp)
            .background(if (habilitada) ColoresPhysio.SuperficieAlta else ColoresPhysio.Superficie, CircleShape)
            .then(if (habilitada) Modifier.tocable(descripcion, alPulsar = alPulsar) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icono(icono, descripcion, tamano = 18.dp, color = if (habilitada) ColoresPhysio.Texto else ColoresPhysio.TextoTenue)
    }
}
