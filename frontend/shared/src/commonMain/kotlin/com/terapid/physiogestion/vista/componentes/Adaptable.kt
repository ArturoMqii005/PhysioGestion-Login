package com.terapid.physiogestion.vista.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridItemScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * DISEÑO ADAPTABLE: la misma pantalla en el teléfono y en una pantalla ancha (la web
 * en una computadora, una tableta). En el teléfono todo va en una columna, como
 * siempre; en una pantalla ancha las tarjetas se acomodan en varias columnas y
 * ocupan todo el ancho, sin estirarse: cada tarjeta conserva un ancho cómodo.
 */

/** true cuando las pestañas van en el menú lateral (pantalla ancha). Lo da NavegacionPrincipal. */
val LocalPantallaAmplia = compositionLocalOf { false }

/** Ancho mínimo de cada columna de tarjetas: en un teléfono cabe una sola. */
val ANCHO_COLUMNA = 360.dp

/** Ancho máximo de todo el contenido: en monitores muy grandes no se va de orilla a orilla. */
val ANCHO_MAXIMO_PANTALLA = 1680.dp

/**
 * Lista de tarjetas que en el teléfono es una columna y en pantallas anchas se reparte
 * en las columnas que quepan (tipo mosaico: cada tarjeta mide lo que necesita).
 * Los encabezados, filtros y formularios van con [completo] para ocupar toda la fila.
 */
@Composable
fun ListaAdaptable(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    espacio: Dp = 12.dp,
    anchoColumna: Dp = ANCHO_COLUMNA,
    estado: LazyStaggeredGridState = rememberLazyStaggeredGridState(),
    contenido: LazyStaggeredGridScope.() -> Unit,
) {
    Box(modifier, contentAlignment = Alignment.TopCenter) {
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Adaptive(anchoColumna),
            modifier = Modifier.fillMaxSize().widthIn(max = ANCHO_MAXIMO_PANTALLA),
            state = estado,
            contentPadding = contentPadding,
            verticalItemSpacing = espacio,
            horizontalArrangement = Arrangement.spacedBy(espacio),
            content = contenido,
        )
    }
}

/**
 * Elemento que ocupa toda la fila de una [ListaAdaptable] (encabezado, filtros, formulario).
 * La cuadrícula mide cada elemento con un ancho fijo; la caja deja que lo de adentro
 * use menos (por ejemplo, un botón con ancho máximo) en lugar de estirarse.
 */
fun LazyStaggeredGridScope.completo(
    key: Any? = null,
    contenido: @Composable LazyStaggeredGridItemScope.() -> Unit,
) = item(key = key, span = StaggeredGridItemSpan.FullLine) {
    val alcance = this
    Box(Modifier.fillMaxWidth()) { alcance.contenido() }
}

/**
 * Pantallas de enfoque (formularios, chat, la cámara del ejercicio): en una pantalla
 * ancha se centran con un ancho cómodo de leer y el fondo cubre todo lo demás.
 */
@Composable
fun Centrado(anchoMaximo: Dp, contenido: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.fillMaxWidth().widthIn(max = anchoMaximo).fillMaxSize()) { contenido() }
    }
}

/** Ancho disponible para decidir el acomodo dentro de una pantalla (una o dos columnas). */
@Composable
fun SegunAncho(contenido: @Composable (ancho: Dp) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) { contenido(maxWidth) }
}

/**
 * Dos columnas cuando hay espacio (pantalla ancha) y una sola en el teléfono.
 * Se usa en pantallas de detalle (la ficha del paciente, el perfil).
 */
@Composable
fun DosColumnas(
    modifier: Modifier = Modifier,
    anchoMinimo: Dp = 860.dp,
    espacio: Dp = 20.dp,
    pesoIzquierda: Float = 1f,
    izquierda: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
    derecha: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        if (maxWidth >= anchoMinimo) {
            androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(espacio)) {
                androidx.compose.foundation.layout.Column(Modifier.weight(pesoIzquierda), verticalArrangement = Arrangement.spacedBy(12.dp)) { izquierda() }
                androidx.compose.foundation.layout.Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) { derecha() }
            }
        } else {
            androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                izquierda()
                derecha()
            }
        }
    }
}

/** Centra el elemento y le pone un ancho máximo (botones y textos que no deben estirarse). */
fun Modifier.anchoCentrado(maximo: Dp): Modifier =
    fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = maximo).fillMaxWidth()
