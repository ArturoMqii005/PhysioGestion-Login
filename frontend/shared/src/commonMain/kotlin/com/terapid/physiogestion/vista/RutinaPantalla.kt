package com.terapid.physiogestion.vista

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import com.terapid.physiogestion.vista.componentes.CarruselHorizontal
import com.terapid.physiogestion.vista.componentes.AvanceLeccion
import com.terapid.physiogestion.vista.componentes.ExpresionXochi
import com.terapid.physiogestion.vista.componentes.XochiDice
import com.terapid.physiogestion.vista.componentes.mensajeRutina
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.terapid.physiogestion.modelo.OrigenDatos
import com.terapid.physiogestion.modelo.Usuario
import com.terapid.physiogestion.plataforma.Entorno
import com.terapid.physiogestion.plataforma.Plataforma
import com.terapid.physiogestion.plataforma.formatearFechaHora
import com.terapid.physiogestion.viewmodel.EstadoEnvio
import com.terapid.physiogestion.viewmodel.RutinaUiState
import com.terapid.physiogestion.viewmodel.RutinaViewModel
import com.terapid.physiogestion.vista.componentes.BotonPildora
import com.terapid.physiogestion.vista.componentes.BotonRedondo
import com.terapid.physiogestion.vista.componentes.Cargando
import com.terapid.physiogestion.vista.componentes.Chip
import com.terapid.physiogestion.vista.componentes.DetalleTecnico
import com.terapid.physiogestion.vista.componentes.Iconos
import com.terapid.physiogestion.vista.componentes.PortadaEscaleras
import com.terapid.physiogestion.vista.componentes.SelectorDificultad
import com.terapid.physiogestion.vista.componentes.SelectorDolor
import com.terapid.physiogestion.vista.componentes.TarjetaEjercicio
import com.terapid.physiogestion.vista.componentes.TarjetaEpisodio
import com.terapid.physiogestion.vista.componentes.TarjetaResultado
import com.terapid.physiogestion.vista.componentes.TarjetaSuave
import com.terapid.physiogestion.vista.componentes.TituloSeccion
import com.terapid.physiogestion.vista.tema.ColoresPhysio
import com.terapid.physiogestion.vista.tema.Movimiento
import kotlinx.coroutines.launch
import com.terapid.physiogestion.vista.componentes.ListaAdaptable
import com.terapid.physiogestion.vista.componentes.completo
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import com.terapid.physiogestion.vista.componentes.LocalPantallaAmplia
import com.terapid.physiogestion.vista.componentes.anchoCentrado
import com.terapid.physiogestion.modelo.Ejercicio
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.unit.Dp

/**
 * VISTA «Mi rutina» del PACIENTE (v1.5), presentada como la página de una serie:
 * portada con su meta, botón para continuar, los ejercicios como episodios y, al
 * final, cómo se sintió para guardar la sesión. Solo dibuja el estado del ViewModel.
 */
@Composable
fun RutinaPantalla(
    usuario: Usuario,
    viewModel: RutinaViewModel,
    alRegresar: () -> Unit,
    alMedirEjercicio: (Int) -> Unit,
    alVerHistorial: () -> Unit,
    /** Puntos y racha del servidor (los mismos que en Inicio y Premios). */
    saldo: com.terapid.physiogestion.modelo.SaldoPuntos? = null,
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    // La medición se abre solo cuando el ViewModel validó (no está bloqueado ni hay otro a medias).
    LaunchedEffect(estado.abrirMedicion) {
        estado.abrirMedicion?.let { id ->
            viewModel.medicionAbierta()
            alMedirEjercicio(id)
        }
    }
    Surface(Modifier.fillMaxSize(), color = ColoresPhysio.Fondo) {
        when {
            estado.cargando && estado.rutina == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Cargando("Descargando tu rutina…") }
            estado.rutina == null -> PantallaError(estado.mensajeError, viewModel::cargarRutina, alRegresar)
            else -> ContenidoRutina(usuario, estado, viewModel, alRegresar, viewModel::pedirMedir, alVerHistorial, saldo)
        }
    }

    estado.confirmarRepetir?.let { id ->
        DialogoSeccion(alCerrar = viewModel::cancelarRepetir) {
            Text("Ya hiciste «${estado.nombre(id)}» hoy", style = MaterialTheme.typography.headlineSmall, color = ColoresPhysio.Texto)
            Text(
                "Lo bloqueamos para que no lo repitas sin querer. Si tu fisioterapeuta te pidió hacerlo otra vez o quieres practicarlo, puedes repetirlo; no suma puntos de más.",
                color = ColoresPhysio.TextoSecundario,
            )
            BotonPildora("Sí, quiero repetirlo", viewModel::confirmarRepetir, Modifier.fillMaxWidth(), icono = null, violeta = true)
            TextButton(onClick = viewModel::cancelarRepetir, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("No, gracias") }
        }
    }
    estado.confirmarCambio?.let { (dejado, nuevo) ->
        val (hechas, objetivo) = estado.aMedias[dejado] ?: (0 to 0)
        DialogoSeccion(alCerrar = viewModel::cerrarCambio) {
            Text("Tienes «${estado.nombre(dejado)}» a medias", style = MaterialTheme.typography.headlineSmall, color = ColoresPhysio.Texto)
            Text(
                (if (hechas == 1) "Llevas 1 de $objetivo repeticiones." else "Llevas $hechas de $objetivo repeticiones.") + " Si empiezas «${estado.nombre(nuevo)}», lo que llevas no cuenta. Te recomendamos terminarlo primero.",
                color = ColoresPhysio.TextoSecundario,
            )
            BotonPildora("Terminarlo primero", { viewModel.resolverCambio(terminarPrimero = true) }, Modifier.fillMaxWidth(), icono = Iconos.Reproducir, violeta = true)
            BotonPildora("Dejarlo y empezar el otro", { viewModel.resolverCambio(terminarPrimero = false) }, Modifier.fillMaxWidth(), icono = null)
            TextButton(onClick = viewModel::cerrarCambio, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Cancelar") }
        }
    }
}

/**
 * Aviso del día, en vivo: qué ejercicio dejó a medias, cuáles faltan o que ya terminó
 * (y por eso quedaron bloqueados).
 */
@Composable
private fun AvisoDelDia(estado: RutinaUiState, alMedir: (Int) -> Unit, alSiguiente: () -> Unit) {
    val rutina = estado.rutina ?: return
    val medias = estado.aMedias.entries.firstOrNull()
    val faltan = estado.pendientesHoy
    val (titulo, texto, color) = when {
        medias != null -> Triple(
            "Dejaste un ejercicio a medias",
            "«${estado.nombre(medias.key)}»: llevas ${medias.value.first} de ${medias.value.second} repeticiones. Termínalo para que cuente.",
            ColoresPhysio.Pendiente,
        )
        estado.rutinaCompletaHoy -> Triple(
            "¡Ya hiciste toda tu rutina de hoy!",
            "Tus ejercicios quedaron bloqueados para que no los repitas sin querer. Si quieres repetir alguno, tócalo.",
            ColoresPhysio.Exito,
        )
        faltan.isEmpty() -> Triple("¡Terminaste los ejercicios!", "Ahora dinos cómo te sentiste y guarda tu sesión.", ColoresPhysio.Exito)
        faltan.size == rutina.ejercicios.size -> Triple(
            "Hoy te faltan tus ${faltan.size} ejercicios",
            "Empieza con «${faltan.first().nombre}». Te toma unos minutos.",
            ColoresPhysio.Lila,
        )
        else -> Triple(
            "Te ${if (faltan.size == 1) "falta 1 ejercicio" else "faltan ${faltan.size} ejercicios"}",
            faltan.joinToString(", ") { "«${it.nombre}»" } + ". ¡Ya casi!",
            ColoresPhysio.Pendiente,
        )
    }
    TarjetaSuave(fondo = color.copy(alpha = 0.10f), borde = color.copy(alpha = 0.5f)) {
        Text(titulo, color = color, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text(texto, color = ColoresPhysio.Texto, fontSize = 15.sp)
        when {
            medias != null -> BotonPildora("Terminarlo", { alMedir(medias.key) }, Modifier.fillMaxWidth(), icono = Iconos.Reproducir, violeta = true, compacta = true)
            !estado.rutinaCompletaHoy && faltan.isNotEmpty() -> BotonPildora("Empezar ahora", alSiguiente, Modifier.fillMaxWidth(), icono = Iconos.Reproducir, violeta = true, compacta = true)
        }
    }
}

@Composable
private fun PantallaError(mensaje: String?, alReintentar: () -> Unit, alRegresar: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Sin rutina disponible", style = MaterialTheme.typography.headlineSmall, color = ColoresPhysio.Texto)
        Text(mensaje ?: "Ocurrió un problema al cargar tu rutina.", color = ColoresPhysio.TextoSecundario, textAlign = TextAlign.Center)
        BotonPildora("Reintentar", alReintentar, icono = null)
        BotonPildora("Regresar", alRegresar, icono = Iconos.Atras, violeta = true)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContenidoRutina(
    usuario: Usuario,
    estado: RutinaUiState,
    viewModel: RutinaViewModel,
    alRegresar: () -> Unit,
    alMedirEjercicio: (Int) -> Unit,
    alVerHistorial: () -> Unit,
    saldo: com.terapid.physiogestion.modelo.SaldoPuntos?,
) {
    val rutina = estado.rutina ?: return
    val lista = rememberLazyStaggeredGridState()
    val amplia = LocalPantallaAmplia.current
    val alcance = rememberCoroutineScope()
    val siguiente = rutina.ejercicios.withIndex().firstOrNull { it.value.id !in estado.completados && it.value.id !in estado.hechosHoy }
    val indiceFormulario = 5 + rutina.ejercicios.size

    ListaAdaptable(estado = lista, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), espacio = 0.dp) {
        // ---------------- Portada ----------------
        completo(key = "portada") {
            Box(Modifier.fillMaxWidth()) {
                PortadaEscaleras(
                    ColoresPhysio.Violeta,
                    Modifier.fillMaxWidth().height(300.dp),
                    avance = 0.15f + 0.85f * estado.avance,
                )
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    BotonRedondo(Iconos.Atras, "Volver al inicio", alRegresar, tamano = 48.dp, fondo = ColoresPhysio.Fondo.copy(alpha = 0.55f))
                    Box(Modifier.weight(1f))
                    BotonRedondo(Iconos.Reloj, "Ver mi historial", alVerHistorial, tamano = 48.dp, fondo = ColoresPhysio.Fondo.copy(alpha = 0.55f))
                }
                Column(
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 218.dp).anchoCentrado(720.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("TU RUTINA", color = ColoresPhysio.Lila, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Text(
                        rutina.metaFuncional,
                        style = if (rutina.metaFuncional.length <= 24) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineLarge,
                        color = ColoresPhysio.Texto,
                        textAlign = TextAlign.Center,
                    )
                    Text("Asignada por ${rutina.fisioterapeuta} · desde ${rutina.vigenteDesde}", color = ColoresPhysio.TextoSecundario, fontSize = 15.sp, textAlign = TextAlign.Center)
                    XochiDice(
                        mensajeRutina(
                            usuario.nombre.substringBefore(' '), estado.completados.size, estado.totalEjercicios,
                            estado.racha, sesionGuardada = estado.resultado != null,
                        ),
                        Modifier.fillMaxWidth().padding(top = 4.dp),
                        expresion = when {
                            estado.resultado != null -> ExpresionXochi.CELEBRANDO
                            estado.completados.isNotEmpty() -> ExpresionXochi.ANIMANDO
                            else -> ExpresionXochi.FELIZ
                        },
                        tamano = 84.dp,
                    )
                    AvanceLeccion(estado.completados.size, estado.totalEjercicios, series = 1, porSerie = 0, etiqueta = "Ejercicios de hoy")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Chip("Límite de dolor ${rutina.umbralDolor}/10")
                        val racha = maxOf(saldo?.racha ?: 0, estado.racha)
                        Chip("Racha $racha " + (if (racha == 1) "día" else "días") + " · ${saldo?.disponibles ?: estado.puntosTotales} pts")
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        val e = siguiente?.value
                        BotonPildora(
                            when {
                                e == null && estado.rutinaCompletaHoy && estado.completados.isEmpty() -> "Rutina de hoy completa ✓"
                                e == null -> "Registrar cómo me sentí"
                                estado.completados.isEmpty() -> "Empezar · ejercicio ${siguiente.index + 1}"
                                else -> "Continuar · ejercicio ${siguiente.index + 1}"
                            },
                            {
                                if (e != null && e.medibleConSensores) alMedirEjercicio(e.id)
                                else alcance.launch { lista.animateScrollToItem(if (e == null) indiceFormulario else 5 + (siguiente?.index ?: 0)) }
                            },
                            Modifier.weight(1f),
                            icono = if (e == null) Iconos.Check else Iconos.Reproducir,
                        )
                    }
                    Origen(estado)
                }
            }
        }

        // ---------------- Lo que falta hoy (en vivo) ----------------
        completo(key = "aviso-dia") {
            Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp).anchoCentrado(760.dp)) {
                AvisoDelDia(estado, alMedirEjercicio) {
                    val e = siguiente?.value ?: return@AvisoDelDia
                    if (e.medibleConSensores) alMedirEjercicio(e.id)
                    else alcance.launch { lista.animateScrollToItem(5 + (siguiente.index)) }
                }
            }
        }

        // ---------------- Ejercicios como episodios ----------------
        completo(key = "episodios") {
            Column(Modifier.padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    TituloSeccion("Ejercicios de hoy", Modifier.weight(1f))
                    com.terapid.physiogestion.vista.componentes.BotonAyuda(com.terapid.physiogestion.vista.componentes.Ayudas.RUTINA)
                }
                val episodio: @Composable (Int, Ejercicio, Dp) -> Unit = { i, e, ancho ->
                        TarjetaEpisodio(
                            ancho = ancho,
                            numero = i + 1,
                            zona = e.zonaCorporal,
                            titulo = "${i + 1}. ${e.nombre}",
                            detalle = dosis(e),
                            metodo = metodo(e),
                            alPulsar = {
                                if (e.medibleConSensores) alMedirEjercicio(e.id)
                                else alcance.launch { lista.animateScrollToItem(5 + i) }
                            },
                            completado = e.id in estado.completados || estado.bloqueado(e.id),
                            avance = if (siguiente?.value?.id == e.id && estado.mediciones[e.id] != null) 0.5f else null,
                        )
                }
                if (amplia) {
                    // Columnas iguales que llenan el ancho (236 dp como mínimo).
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                        val columnas = ((maxWidth + 12.dp) / (236.dp + 12.dp)).toInt().coerceIn(1, maxOf(1, rutina.ejercicios.size))
                        val ancho = ((maxWidth - 12.dp * (columnas - 1)) / columnas).value.toInt().dp
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            rutina.ejercicios.forEachIndexed { i, e -> episodio(i, e, ancho) }
                        }
                    }
                } else {
                    CarruselHorizontal(contentPadding = PaddingValues(horizontal = 20.dp)) {
                        itemsIndexed(rutina.ejercicios, key = { _, e -> e.id }) { i, e -> episodio(i, e, 236.dp) }
                    }
                }
            }
        }

        // ---------------- Avance ----------------
        completo(key = "avance") {
            val avance by animateFloatAsState(estado.avance, Movimiento.resorteProgreso(), label = "avanceRutina")
            Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Detalle e indicaciones", style = MaterialTheme.typography.titleLarge, color = ColoresPhysio.Texto, modifier = Modifier.weight(1f))
                    Text("${estado.completados.size} de ${estado.totalEjercicios}", color = ColoresPhysio.Lila, fontWeight = FontWeight.Bold)
                }
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(ColoresPhysio.SuperficieAlta)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(avance).clip(RoundedCornerShape(50)).background(ColoresPhysio.Violeta))
                }
            }
        }

        completo(key = "separador") { Box(Modifier.height(0.dp)) }

        itemsIndexed(rutina.ejercicios, key = { _, e -> "detalle-${e.id}" }) { i, ejercicio ->
            Box(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).animateItem()) {
                TarjetaEjercicio(
                    numero = i + 1,
                    ejercicio = ejercicio,
                    realizado = ejercicio.id in estado.completados || estado.bloqueado(ejercicio.id),
                    alCambiar = { viewModel.alternarEjercicio(ejercicio.id) },
                    medicion = estado.mediciones[ejercicio.id],
                    alMedir = { alMedirEjercicio(ejercicio.id) },
                    hechoHoy = estado.bloqueado(ejercicio.id),
                )
            }
        }

        // ---------------- Cómo se sintió y guardar ----------------
        completo(key = "formulario") {
            Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp).anchoCentrado(760.dp)) {
                TarjetaSuave {
                    Text("¿Cómo te sientes?", style = MaterialTheme.typography.titleLarge, color = ColoresPhysio.Texto)
                    SelectorDolor("Dolor antes de la sesión", estado.dolorAntes, viewModel::cambiarDolorAntes)
                    SelectorDolor("Dolor después de la sesión", estado.dolorDespues, viewModel::cambiarDolorDespues)
                    SelectorDificultad(estado.dificultad, viewModel::cambiarDificultad)
                    OutlinedTextField(
                        value = estado.observacion,
                        onValueChange = viewModel::cambiarObservacion,
                        label = { Text("Observación para tu fisioterapeuta (opcional)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                    )
                }
            }
        }

        completo(key = "guardar") {
            Column(Modifier.padding(horizontal = 20.dp).anchoCentrado(760.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AnimatedVisibility(estado.aviso != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                    Text(estado.aviso.orEmpty(), color = ColoresPhysio.Pendiente, style = MaterialTheme.typography.bodyMedium)
                }
                if (estado.guardando) {
                    Box(Modifier.fillMaxWidth().height(54.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(26.dp), color = ColoresPhysio.Lila, strokeWidth = 3.dp)
                    }
                } else {
                    BotonPildora("Guardar sesión", viewModel::guardarSesion, Modifier.fillMaxWidth(), icono = Iconos.Check, violeta = true)
                }
                AnimatedVisibility(estado.resultado != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                    estado.resultado?.let { resultado ->
                        val enviada = when (estado.envio) {
                            EstadoEnvio.ENVIADA -> true
                            EstadoEnvio.PENDIENTE -> false
                            else -> null
                        }
                        TarjetaResultado(resultado, enviada, viewModel::cerrarResultado)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 8.dp)) {
                    DetalleTecnico(estado.detalleTecnico)
                    Text(
                        "PhysioGestion v${Plataforma.versionApp} · ${Plataforma.nombre} · ${usuario.nombre}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ColoresPhysio.TextoTenue,
                    )
                }
            }
        }
    }
}

/** De dónde salió la rutina: del servidor o de la copia del teléfono (sin conexión). */
@Composable
private fun Origen(estado: RutinaUiState) {
    val fecha = estado.actualizadaEn?.let(::formatearFechaHora) ?: ""
    if (estado.origen == OrigenDatos.SERVIDOR) {
        Text("Actualizada desde el servidor · $fecha", color = ColoresPhysio.TextoTenue, fontSize = 12.sp, textAlign = TextAlign.Center)
    } else {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Chip("Sin conexión · rutina guardada el $fecha", color = ColoresPhysio.Pendiente, relleno = ColoresPhysio.FondoPendiente)
            Text(
                "Puedes hacer tus ejercicios; tus sesiones se guardan en el teléfono y se enviarán después.",
                color = ColoresPhysio.TextoSecundario,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            if (estado.copiaVencida) {
                Chip("Esta copia tiene más de ${Entorno.VIGENCIA_RUTINA_DIAS} días: conéctate para actualizarla", color = ColoresPhysio.Alerta, relleno = ColoresPhysio.FondoAlerta)
            }
        }
    }
}
