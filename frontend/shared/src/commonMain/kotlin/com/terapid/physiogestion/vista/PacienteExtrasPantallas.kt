package com.terapid.physiogestion.vista

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.terapid.physiogestion.modelo.Canje
import com.terapid.physiogestion.modelo.Cita
import com.terapid.physiogestion.modelo.EstadoCanje
import com.terapid.physiogestion.modelo.Mensaje
import com.terapid.physiogestion.modelo.PermisoAcompanante
import com.terapid.physiogestion.modelo.Recompensa
import com.terapid.physiogestion.modelo.RegistroDolor
import com.terapid.physiogestion.modelo.ResumenAcompanado
import com.terapid.physiogestion.modelo.SaldoPuntos
import com.terapid.physiogestion.modelo.Usuario
import com.terapid.physiogestion.modelo.Vinculo
import com.terapid.physiogestion.plataforma.formatearFechaHora
import com.terapid.physiogestion.viewmodel.AcompanantesViewModel
import com.terapid.physiogestion.viewmodel.DolorViewModel
import com.terapid.physiogestion.viewmodel.InicioAcompananteViewModel
import com.terapid.physiogestion.viewmodel.MAXIMO_MENSAJE
import com.terapid.physiogestion.viewmodel.MensajesViewModel
import com.terapid.physiogestion.viewmodel.RecompensasViewModel
import com.terapid.physiogestion.viewmodel.ZONAS_DOLOR
import com.terapid.physiogestion.vista.componentes.BotonPildora
import com.terapid.physiogestion.vista.componentes.BotonRedondo
import com.terapid.physiogestion.vista.componentes.Cargando
import com.terapid.physiogestion.vista.componentes.ChipOpcion
import com.terapid.physiogestion.vista.componentes.EncabezadoRol
import com.terapid.physiogestion.vista.componentes.EncabezadoSecundario
import com.terapid.physiogestion.vista.componentes.EncabezadoSeccion
import com.terapid.physiogestion.vista.componentes.ErrorConReintento
import com.terapid.physiogestion.vista.componentes.Etiqueta
import com.terapid.physiogestion.vista.componentes.ExpresionXochi
import com.terapid.physiogestion.vista.componentes.Iconos
import com.terapid.physiogestion.vista.componentes.MensajeInfo
import com.terapid.physiogestion.vista.componentes.SelectorDolor
import com.terapid.physiogestion.vista.componentes.TarjetaSuave
import com.terapid.physiogestion.vista.componentes.XochiDice
import com.terapid.physiogestion.vista.componentes.color
import com.terapid.physiogestion.vista.componentes.etiqueta
import com.terapid.physiogestion.vista.tema.ColoresPhysio
import com.terapid.physiogestion.vista.componentes.ListaAdaptable
import com.terapid.physiogestion.vista.componentes.completo
import androidx.compose.foundation.lazy.staggeredgrid.items
import com.terapid.physiogestion.vista.componentes.LocalPantallaAmplia

/*
 * VISTAS del paciente agregadas en la versión 1.7: premios (puntos y canjes),
 * mensajes con su fisioterapeuta, dolor fuera de sesión y acompañantes; y la
 * vista del ACOMPAÑANTE. Todas son de código común: se ven igual en Android,
 * iOS, escritorio y la web.
 */

// =========================================================================== PREMIOS

@Composable
fun RecompensasPantalla(viewModel: RecompensasViewModel) {
    val e by viewModel.estado.collectAsStateWithLifecycle()
    val amplia = LocalPantallaAmplia.current
    LaunchedEffect(Unit) { viewModel.cargar() }
    Surface(Modifier.fillMaxSize(), color = ColoresPhysio.Fondo) {
        ListaAdaptable(
            Modifier.fillMaxSize().safeDrawingPadding(),
            contentPadding = PaddingValues(16.dp),
            espacio = 12.dp,
        ) {
            completo { EncabezadoSeccion("Tus premios", "Ganas puntos con cada ejercicio, cada rutina completa y cada cita a la que asistes.") }
            e.aviso?.let { completo { MensajeInfo(it) } }
            val panel = e.panel
            when {
                e.cargando -> completo { Cargando("Contando tus puntos…") }
                e.error != null && panel == null -> completo { ErrorConReintento(e.error ?: "", viewModel::cargar) }
                panel != null -> {
                    item { TarjetaSaldo(panel.saldo) }
                    // En pantalla ancha las reglas van junto al saldo; en el teléfono, al final.
                    if (amplia) item { ReglasPuntos() }
                    completo { Text("Canjea tus puntos", style = MaterialTheme.typography.titleMedium, color = ColoresPhysio.Texto) }
                    if (panel.recompensas.isEmpty()) {
                        completo { XochiDice("La clínica todavía no tiene premios. ¡Sigue juntando puntos!", tamano = 72.dp) }
                    }
                    items(panel.recompensas, key = { "r${it.id}" }) { r ->
                        TarjetaRecompensa(r, panel.saldo.disponibles, r.id in e.pendientes) { viewModel.confirmar(r) }
                    }
                    if (panel.canjes.isNotEmpty()) {
                        completo { Text("Mis canjes", style = MaterialTheme.typography.titleMedium, color = ColoresPhysio.Texto) }
                        items(panel.canjes, key = { "c${it.id}" }) { FilaCanje(it, mostrarPaciente = false) }
                    }
                    if (!amplia) item { ReglasPuntos() }
                }
            }
        }
    }

    e.confirmando?.let { r ->
        DialogoSeccion(alCerrar = viewModel::cancelar) {
            Text("¿Canjear «${r.nombre}»?", style = MaterialTheme.typography.headlineSmall, color = ColoresPhysio.Texto)
            Text(
                "Se apartan ${r.costo} puntos. Recepción te la entrega en tu próxima cita y en ese momento se descuentan. " +
                    "Si no se puede entregar, los puntos regresan.",
                color = ColoresPhysio.TextoSecundario,
            )
            e.errorCanje?.let { Text(it, color = ColoresPhysio.Alerta) }
            BotonPildora(if (e.pidiendo) "Pidiendo…" else "Sí, canjear", viewModel::pedir, Modifier.fillMaxWidth(), icono = Iconos.Regalo, violeta = true, habilitado = !e.pidiendo)
            TextButton(onClick = viewModel::cancelar, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !e.pidiendo) { Text("Ahora no") }
        }
    }
}

@Composable
internal fun TarjetaSaldo(s: SaldoPuntos) {
    TarjetaSuave(fondo = ColoresPhysio.TinteVioleta, borde = ColoresPhysio.TinteVioleta) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text("${s.disponibles}", fontSize = 40.sp, fontWeight = FontWeight.Black, color = ColoresPhysio.Texto)
                Text("puntos disponibles", color = ColoresPhysio.Lavanda)
            }
            Column(horizontalAlignment = Alignment.End) {
                Etiqueta("Nivel ${s.nivel} · ${s.nombreNivel}", ColoresPhysio.Lila)
                Text(if (s.racha == 1) "1 día seguido" else "${s.racha} días seguidos", color = ColoresPhysio.TextoSecundario, fontSize = 13.sp)
            }
        }
        if (s.faltanParaSiguiente > 0) {
            val avance = 1f - s.faltanParaSiguiente.toFloat() / (s.faltanParaSiguiente + s.ganados).coerceAtLeast(1)
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(ColoresPhysio.SuperficieAlta)) {
                Box(Modifier.fillMaxWidth(avance.coerceIn(0.04f, 1f)).height(8.dp).clip(RoundedCornerShape(50)).background(ColoresPhysio.Violeta))
            }
            Text("Te faltan ${s.faltanParaSiguiente} puntos para el siguiente nivel.", fontSize = 13.sp, color = ColoresPhysio.TextoSecundario)
        } else {
            Text("¡Llegaste al nivel más alto!", fontSize = 13.sp, color = ColoresPhysio.Exito)
        }
        Text(
            "Ganados ${s.ganados} (${s.porSesiones} por ejercicios, ${s.porAsistencia} por asistencia)" +
                (if (s.apartados > 0) " · ${s.apartados} apartados" else "") +
                (if (s.gastados > 0) " · ${s.gastados} canjeados" else ""),
            fontSize = 12.sp,
            color = ColoresPhysio.TextoTenue,
        )
    }
}

@Composable
private fun TarjetaRecompensa(r: Recompensa, disponibles: Int, pendiente: Boolean, alCanjear: () -> Unit) {
    val alcanza = disponibles >= r.costo
    TarjetaSuave {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(r.nombre, color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                if (r.descripcion.isNotBlank()) Text(r.descripcion, color = ColoresPhysio.TextoSecundario, fontSize = 13.sp)
                r.vigenteHasta?.let { Text("Hasta el ${fechaLarga(it)}", color = ColoresPhysio.Pendiente, fontSize = 12.sp) }
            }
            Etiqueta("${r.costo} pts", ColoresPhysio.Lavanda)
        }
        when {
            pendiente -> Etiqueta("Pedida · recepción la está preparando", ColoresPhysio.Pendiente)
            alcanza -> BotonPildora("Canjear", alCanjear, Modifier.fillMaxWidth(), icono = Iconos.Regalo, compacta = true)
            else -> Text("Te faltan ${r.costo - disponibles} puntos", color = ColoresPhysio.TextoTenue, fontSize = 13.sp)
        }
    }
}

@Composable
internal fun FilaCanje(c: Canje, mostrarPaciente: Boolean, acciones: (@Composable () -> Unit)? = null) {
    TarjetaSuave {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(if (mostrarPaciente) c.paciente else c.recompensa, color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold)
                Text(
                    (if (mostrarPaciente) "${c.recompensa} · " else "") + "${c.costo} puntos · ${formatearFechaHora(c.creado)}",
                    color = ColoresPhysio.TextoSecundario,
                    fontSize = 13.sp,
                )
            }
            Etiqueta(c.estado.etiqueta, c.estado.color)
        }
        if (c.estado != EstadoCanje.PENDIENTE) {
            val quien = c.resueltoPor?.let { " por $it" }.orEmpty()
            Text(
                (if (c.estado == EstadoCanje.AUTORIZADO) "Entregada$quien" else "No se entregó$quien") + (c.nota?.let { ": $it" } ?: "."),
                color = ColoresPhysio.TextoTenue,
                fontSize = 12.sp,
            )
        }
        acciones?.invoke()
    }
}

val EstadoCanje.etiqueta: String
    get() = when (this) {
        EstadoCanje.PENDIENTE -> "Por autorizar"
        EstadoCanje.AUTORIZADO -> "Entregada"
        EstadoCanje.RECHAZADO -> "Rechazada"
    }

val EstadoCanje.color
    get() = when (this) {
        EstadoCanje.PENDIENTE -> ColoresPhysio.Pendiente
        EstadoCanje.AUTORIZADO -> ColoresPhysio.Exito
        EstadoCanje.RECHAZADO -> ColoresPhysio.TextoSecundario
    }

@Composable
private fun ReglasPuntos() {
    TarjetaSuave {
        Text("¿Cómo gano puntos?", color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold)
        listOf(
            "10 por cada ejercicio que haces",
            "20 extra si completas toda la rutina",
            "15 por cada cita a la que asistes",
            "Máximo 60 al día por ejercicios: descansar también es parte de tu recuperación",
            "Un día sin rutina a la semana no rompe tu racha",
        ).forEach { Text("• $it", color = ColoresPhysio.TextoSecundario, fontSize = 13.sp) }
    }
}

// =========================================================================== MENSAJES

/**
 * Conversación paciente ↔ fisioterapeuta. [soyPaciente] decide de qué lado van
 * los globos: los propios a la derecha, en violeta.
 */
@Composable
fun MensajesPantalla(viewModel: MensajesViewModel, titulo: String, soyPaciente: Boolean, alRegresar: () -> Unit) {
    val e by viewModel.estado.collectAsStateWithLifecycle()
    val lista = rememberLazyListState()
    LaunchedEffect(e.mensajes.size) { if (e.mensajes.isNotEmpty()) lista.animateScrollToItem(e.mensajes.size) }
    Surface(Modifier.fillMaxSize(), color = ColoresPhysio.Fondo) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                state = lista,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    EncabezadoSecundario(
                        titulo, alRegresar,
                        if (soyPaciente) "Para dudas de tu rutina. Si es una urgencia, llama a la clínica." else "Le llega como aviso al paciente.",
                    )
                }
                when {
                    e.cargando -> item { Cargando("Cargando mensajes…") }
                    e.error != null && e.mensajes.isEmpty() -> item { ErrorConReintento(e.error ?: "", viewModel::cargar) }
                    e.mensajes.isEmpty() -> item {
                        XochiDice(
                            if (soyPaciente) "Escríbele a tu fisioterapeuta: «¿Puedo hacer la rutina si me duele un poco?»"
                            else "Todavía no hay mensajes con este paciente.",
                            tamano = 72.dp,
                        )
                    }
                    else -> items(e.mensajes, key = { it.id }) { m -> GloboMensaje(m, propio = m.delPaciente == soyPaciente) }
                }
            }
            Row(
                Modifier.fillMaxWidth().background(ColoresPhysio.Superficie).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = e.texto,
                    onValueChange = viewModel::escribir,
                    placeholder = { Text("Escribe un mensaje") },
                    modifier = Modifier.weight(1f),
                    maxLines = 4,
                    enabled = !e.enviando,
                    supportingText = e.errorEnvio?.let { m -> { Text(m, color = ColoresPhysio.Alerta) } }
                        ?: if (e.texto.length > MAXIMO_MENSAJE - 60) ({ Text("${e.texto.length} / $MAXIMO_MENSAJE") }) else null,
                )
                BotonRedondo(Iconos.Adelante, "Enviar", viewModel::enviar, fondo = if (e.texto.isBlank()) ColoresPhysio.SuperficieAlta else ColoresPhysio.Violeta)
            }
        }
    }
}

@Composable
private fun GloboMensaje(m: Mensaje, propio: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (propio) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = 320.dp)
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = if (propio) 18.dp else 4.dp, bottomEnd = if (propio) 4.dp else 18.dp))
                .background(if (propio) ColoresPhysio.Violeta else ColoresPhysio.SuperficieAlta)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!propio) Text(m.autor, color = ColoresPhysio.Lila, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(m.texto, color = ColoresPhysio.Texto, fontSize = 15.sp)
            Text(
                formatearFechaHora(m.creado) + if (propio) (if (m.leido) " · Leído" else " · Enviado") else "",
                color = if (propio) ColoresPhysio.Lavanda else ColoresPhysio.TextoTenue,
                fontSize = 11.sp,
            )
        }
    }
}

// =========================================================================== DOLOR FUERA DE SESIÓN

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DolorPantalla(viewModel: DolorViewModel, alRegresar: () -> Unit) {
    val e by viewModel.estado.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = ColoresPhysio.Fondo) {
        ListaAdaptable(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding(),
            contentPadding = PaddingValues(16.dp),
            espacio = 12.dp,
        ) {
            completo { EncabezadoSecundario("¿Te duele?", alRegresar, "Anótalo aunque no estés haciendo tu rutina. Tu fisioterapeuta lo ve en tu ficha.") }
            completo {
                TarjetaSuave(Modifier.widthIn(max = 640.dp)) {
                    SelectorDolor("¿Qué tanto te duele ahora?", e.nivel, viewModel::elegirNivel)
                    Text("¿Dónde?", style = MaterialTheme.typography.titleSmall, color = ColoresPhysio.Texto)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ZONAS_DOLOR.forEach { z -> ChipOpcion(z, e.zona == z, { viewModel.escribirZona(if (e.zona == z) "" else z) }) }
                    }
                    OutlinedTextField(
                        value = e.zona,
                        onValueChange = viewModel::escribirZona,
                        label = { Text("Otra zona (opcional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !e.guardando,
                    )
                    OutlinedTextField(
                        value = e.nota,
                        onValueChange = viewModel::escribirNota,
                        label = { Text("¿Qué estabas haciendo? (opcional)") },
                        placeholder = { Text("Al subir escaleras") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3,
                        enabled = !e.guardando,
                    )
                    e.errorFormulario?.let { Text(it, color = ColoresPhysio.Alerta) }
                    BotonPildora(if (e.guardando) "Guardando…" else "Guardar", viewModel::guardar, Modifier.fillMaxWidth(), icono = Iconos.Check, violeta = true, habilitado = !e.guardando)
                }
            }
            e.aviso?.let { completo { MensajeInfo(it) } }
            when {
                e.cargando -> completo { Cargando("Cargando tus registros…") }
                e.error != null && e.registros.isEmpty() -> completo { ErrorConReintento(e.error ?: "", viewModel::cargar) }
                e.registros.isNotEmpty() -> {
                    completo { Text("Tus registros", style = MaterialTheme.typography.titleMedium, color = ColoresPhysio.Texto) }
                    items(e.registros, key = { it.id }) { FilaDolor(it) }
                }
            }
        }
    }
}

@Composable
internal fun FilaDolor(r: RegistroDolor) {
    val color = when {
        r.nivel >= 7 -> ColoresPhysio.Alerta
        r.nivel >= 4 -> ColoresPhysio.Pendiente
        else -> ColoresPhysio.Exito
    }
    TarjetaSuave {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("${r.nivel}", fontSize = 28.sp, fontWeight = FontWeight.Black, color = color)
            Column(Modifier.weight(1f)) {
                Text(r.zona ?: "Sin zona", color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold)
                Text(fechaHoraCorta(r.fechaHora), color = ColoresPhysio.TextoSecundario, fontSize = 13.sp)
            }
            Etiqueta("${r.nivel}/10", color)
        }
        r.nota?.let { Text("«$it»", color = ColoresPhysio.TextoSecundario, fontSize = 13.sp) }
    }
}

// =========================================================================== ACOMPAÑANTES (paciente)

@Composable
fun AcompanantesPantalla(viewModel: AcompanantesViewModel, alRegresar: () -> Unit) {
    val e by viewModel.estado.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = ColoresPhysio.Fondo) {
        ListaAdaptable(
            Modifier.fillMaxSize().safeDrawingPadding(),
            contentPadding = PaddingValues(16.dp),
            espacio = 12.dp,
        ) {
            completo {
                EncabezadoSecundario(
                    "Acompañantes", alRegresar,
                    "Un familiar o cuidador puede ver tus citas y si hiciste tu rutina. Nunca ve tus notas clínicas, y lo puedes quitar cuando quieras.",
                )
            }
            completo { BotonPildora("Invitar a alguien", viewModel::abrirFormulario, Modifier.widthIn(max = 420.dp).fillMaxWidth(), icono = Iconos.Mas, violeta = true, habilitado = e.vinculos.size < 3) }
            e.aviso?.let { completo { MensajeInfo(it) } }
            when {
                e.cargando -> completo { Cargando("Cargando…") }
                e.error != null && e.vinculos.isEmpty() -> completo { ErrorConReintento(e.error ?: "", viewModel::cargar) }
                e.vinculos.isEmpty() -> completo { XochiDice("Todavía no tienes acompañantes. Puedes invitar hasta 3.", tamano = 72.dp) }
                else -> items(e.vinculos, key = { it.id }) { v -> TarjetaVinculo(v) { viewModel.pedirQuitar(v) } }
            }
        }
    }

    if (e.formularioAbierto) {
        DialogoSeccion(alCerrar = viewModel::cerrarFormulario) {
            val nuevo = e.nuevo
            if (nuevo != null) {
                Text("Comparte este código", style = MaterialTheme.typography.headlineSmall, color = ColoresPhysio.Texto)
                Text(nuevo.codigo ?: "", fontSize = 34.sp, fontWeight = FontWeight.Black, color = ColoresPhysio.Lila)
                Text(
                    "${nuevo.acompanante} debe descargar PhysioGestion (o abrir la página web), tocar «Crear cuenta» y escribir este código. " +
                        (nuevo.venceEn?.let { "Vence el ${fechaHoraCorta(it)}." } ?: ""),
                    color = ColoresPhysio.TextoSecundario,
                )
                BotonPildora("Listo", viewModel::cerrarFormulario, Modifier.fillMaxWidth(), icono = null, violeta = true)
            } else {
                Text("Invitar acompañante", style = MaterialTheme.typography.headlineSmall, color = ColoresPhysio.Texto)
                OutlinedTextField(
                    value = e.nombre,
                    onValueChange = viewModel::escribirNombre,
                    label = { Text("Nombre completo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !e.invitando,
                )
                Text("Podrá ver", fontWeight = FontWeight.SemiBold, color = ColoresPhysio.Texto)
                PermisoAcompanante.entries.forEach { p ->
                    ChipOpcion(p.descripcion, p in e.permisos, { viewModel.alternarPermiso(p) }, Modifier.fillMaxWidth())
                }
                e.errorFormulario?.let { Text(it, color = ColoresPhysio.Alerta) }
                BotonPildora(if (e.invitando) "Creando código…" else "Crear código", viewModel::invitar, Modifier.fillMaxWidth(), icono = null, violeta = true, habilitado = !e.invitando)
                TextButton(onClick = viewModel::cerrarFormulario, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !e.invitando) { Text("Cancelar") }
            }
        }
    }

    e.porQuitar?.let { v ->
        DialogoSeccion(alCerrar = viewModel::cancelarQuitar) {
            Text("¿Quitar a ${v.acompanante}?", style = MaterialTheme.typography.headlineSmall, color = ColoresPhysio.Texto)
            Text("Dejará de ver tus citas y tu progreso en este momento.", color = ColoresPhysio.TextoSecundario)
            BotonPildora(if (e.quitando) "Quitando…" else "Sí, quitar", viewModel::quitar, Modifier.fillMaxWidth(), icono = null, habilitado = !e.quitando)
            TextButton(onClick = viewModel::cancelarQuitar, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !e.quitando) { Text("Cancelar") }
        }
    }
}

val PermisoAcompanante.descripcion: String
    get() = when (this) {
        PermisoAcompanante.CITAS -> "Mis citas (y sus cambios)"
        PermisoAcompanante.PROGRESO -> "Si hice mi rutina y mi racha"
    }

@Composable
private fun TarjetaVinculo(v: Vinculo, alQuitar: () -> Unit) {
    TarjetaSuave {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(v.acompanante, color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold)
                Text(v.permisos.joinToString(" · ") { it.descripcion }, color = ColoresPhysio.TextoSecundario, fontSize = 13.sp)
            }
            if (v.acompananteId == null) Etiqueta("Sin aceptar", ColoresPhysio.Pendiente) else Etiqueta("Activo", ColoresPhysio.Exito)
        }
        v.codigo?.let { Text("Código: $it", color = ColoresPhysio.Lila, fontWeight = FontWeight.Bold) }
        TextButton(onClick = alQuitar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Quitar acceso", color = ColoresPhysio.Alerta) }
    }
}

// =========================================================================== VISTA DEL ACOMPAÑANTE

@Composable
fun InicioAcompanantePantalla(
    usuario: Usuario,
    viewModel: InicioAcompananteViewModel,
    alCerrarSesion: () -> Unit,
    alCambiarContrasena: () -> Unit,
    avisosSinLeer: Int,
    alAbrirAvisos: () -> Unit,
) {
    val e by viewModel.estado.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.cargar() }
    Surface(Modifier.fillMaxSize(), color = ColoresPhysio.Fondo) {
        ListaAdaptable(
            Modifier.fillMaxSize().safeDrawingPadding(),
            contentPadding = PaddingValues(16.dp),
            espacio = 12.dp,
        ) {
            completo { EncabezadoRol("Acompañante", usuario, alCerrarSesion, alCambiarContrasena, avisosSinLeer, alAbrirAvisos) }
            when {
                e.cargando -> completo { Cargando("Cargando…") }
                e.error != null && e.pacientes.isEmpty() -> completo { ErrorConReintento(e.error ?: "", viewModel::cargar) }
                e.pacientes.isEmpty() -> completo {
                    XochiDice("Ya no tienes acceso a ningún paciente. Si fue un error, pídele que te invite de nuevo.", expresion = ExpresionXochi.FELIZ, tamano = 72.dp)
                }
                else -> items(e.pacientes, key = { it.vinculoId }) { TarjetaAcompanado(it) }
            }
            completo {
                Text(
                    "Solo ves lo que el paciente autorizó. Te avisamos cuando cambie una de sus citas.",
                    color = ColoresPhysio.TextoTenue,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun TarjetaAcompanado(r: ResumenAcompanado) {
    TarjetaSuave {
        Text(r.paciente, style = MaterialTheme.typography.titleLarge, color = ColoresPhysio.Texto)
        if (PermisoAcompanante.PROGRESO in r.permisos) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (r.hizoRutinaHoy == true) Etiqueta("Hoy ya hizo su rutina", ColoresPhysio.Exito)
                else Etiqueta("Hoy todavía no hace su rutina", ColoresPhysio.Pendiente)
                r.semaforo?.let { Etiqueta(it.etiqueta, it.color) }
            }
            Text(
                "${r.sesionesUltimos7Dias ?: 0} sesiones en los últimos 7 días · racha de ${r.racha ?: 0} días" +
                    (r.ultimaSesion?.let { " · última: ${fechaHoraCorta(it)}" } ?: ""),
                color = ColoresPhysio.TextoSecundario,
                fontSize = 13.sp,
            )
        }
        if (PermisoAcompanante.CITAS in r.permisos) {
            Text("Próximas citas", fontWeight = FontWeight.SemiBold, color = ColoresPhysio.Texto)
            if (r.proximasCitas.isEmpty()) Text("No tiene citas agendadas.", color = ColoresPhysio.TextoSecundario, fontSize = 13.sp)
            r.proximasCitas.take(3).forEach { FilaCitaAcompanante(it) }
        }
    }
}

@Composable
private fun FilaCitaAcompanante(c: Cita) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text("${fechaLarga(c.fecha)} · ${c.horario}", color = ColoresPhysio.Texto)
            Text("${c.fisioterapeuta} · ${c.motivo}", color = ColoresPhysio.TextoSecundario, fontSize = 13.sp)
        }
        Etiqueta(c.estado.etiqueta, c.estado.color)
    }
}

// =========================================================================== FECHAS

/** «2026-12-01» → «01/12/2026». */
internal fun fechaLarga(iso: String): String {
    val p = iso.take(10).split("-")
    return if (p.size == 3) "${p[2]}/${p[1]}/${p[0]}" else iso
}

/** «2026-12-01T19:30» → «01/12/2026 19:30». */
internal fun fechaHoraCorta(iso: String): String = fechaLarga(iso) + iso.drop(10).replace("T", " ").take(6)
