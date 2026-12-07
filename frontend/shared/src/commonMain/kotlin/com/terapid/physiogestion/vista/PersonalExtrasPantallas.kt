package com.terapid.physiogestion.vista

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.terapid.physiogestion.plataforma.ahoraEnMilisegundos
import com.terapid.physiogestion.plataforma.claveDelDia
import com.terapid.physiogestion.viewmodel.BitacoraUiState
import com.terapid.physiogestion.vista.componentes.CampoTexto
import com.terapid.physiogestion.vista.componentes.FilaDesplazable
import com.terapid.physiogestion.vista.componentes.Icono
import com.terapid.physiogestion.vista.componentes.tocable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.terapid.physiogestion.modelo.EntradaBitacora
import com.terapid.physiogestion.modelo.Recompensa
import com.terapid.physiogestion.modelo.RestablecerRespuesta
import com.terapid.physiogestion.plataforma.formatearFechaHora
import com.terapid.physiogestion.viewmodel.BitacoraViewModel
import com.terapid.physiogestion.viewmodel.CanjesViewModel
import com.terapid.physiogestion.viewmodel.HerramientasAdminViewModel
import com.terapid.physiogestion.viewmodel.PestanaCanjes
import com.terapid.physiogestion.viewmodel.SeguimientoFichaViewModel
import com.terapid.physiogestion.vista.componentes.BotonPildora
import com.terapid.physiogestion.vista.componentes.Cargando
import com.terapid.physiogestion.vista.componentes.ChipOpcion
import com.terapid.physiogestion.vista.componentes.EncabezadoSecundario
import com.terapid.physiogestion.vista.componentes.EncabezadoSeccion
import com.terapid.physiogestion.vista.componentes.ErrorConReintento
import com.terapid.physiogestion.vista.componentes.Etiqueta
import com.terapid.physiogestion.vista.componentes.Iconos
import com.terapid.physiogestion.vista.componentes.MensajeInfo
import com.terapid.physiogestion.vista.componentes.TarjetaSuave
import com.terapid.physiogestion.vista.componentes.XochiDice
import com.terapid.physiogestion.vista.componentes.color
import com.terapid.physiogestion.vista.componentes.etiqueta
import com.terapid.physiogestion.vista.tema.ColoresPhysio
import com.terapid.physiogestion.vista.componentes.ListaAdaptable
import com.terapid.physiogestion.vista.componentes.completo
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.layout.widthIn

/*
 * VISTAS del personal agregadas en la versión 1.7: canjes y catálogo de
 * recompensas (recepción y administración), bitácora (administración),
 * seguimiento en la ficha del paciente y herramientas de administración
 * (datos de demostración y contraseñas temporales).
 */

// =========================================================================== CANJES Y CATÁLOGO

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CanjesPantalla(viewModel: CanjesViewModel, alRegresar: (() -> Unit)?) {
    val e by viewModel.estado.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = ColoresPhysio.Fondo) {
        ListaAdaptable(
            Modifier.fillMaxSize().safeDrawingPadding(),
            contentPadding = PaddingValues(16.dp),
            espacio = 12.dp,
        ) {
            completo {
                val texto = "El paciente pide su premio en la app; al entregárselo, autorízalo para descontar los puntos."
                if (alRegresar != null) EncabezadoSecundario("Canjes de puntos", alRegresar, texto) else EncabezadoSeccion("Canjes de puntos", texto)
            }
            completo {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PestanaCanjes.entries.forEach { p ->
                        val n = if (p == PestanaCanjes.PENDIENTES) e.pendientes.size else 0
                        ChipOpcion(if (n > 0) "${p.etiqueta} ($n)" else p.etiqueta, e.pestana == p, { viewModel.elegirPestana(p) })
                    }
                }
            }
            e.aviso?.let { completo { MensajeInfo(it) } }
            when {
                e.cargando -> completo { Cargando("Cargando canjes…") }
                e.error != null -> completo { ErrorConReintento(e.error ?: "", viewModel::cargar) }
                e.pestana == PestanaCanjes.PENDIENTES -> {
                    if (e.pendientes.isEmpty()) completo { XochiDice("No hay canjes por autorizar.", tamano = 72.dp) }
                    items(e.pendientes, key = { it.id }) { c ->
                        FilaCanje(c, mostrarPaciente = true) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BotonPildora("Entregar", { viewModel.abrirResolucion(c, true) }, Modifier.weight(1f), icono = Iconos.Check, violeta = true, compacta = true)
                                BotonPildora("Rechazar", { viewModel.abrirResolucion(c, false) }, Modifier.weight(1f), icono = null, compacta = true)
                            }
                        }
                    }
                }
                e.pestana == PestanaCanjes.HISTORIAL -> {
                    if (e.resueltos.isEmpty()) completo { XochiDice("Todavía no se resuelve ningún canje.", tamano = 72.dp) }
                    items(e.resueltos, key = { it.id }) { FilaCanje(it, mostrarPaciente = true) }
                }
                else -> {
                    completo { BotonPildora("Agregar recompensa", viewModel::nuevaRecompensa, Modifier.widthIn(max = 420.dp).fillMaxWidth(), icono = Iconos.Mas, violeta = true) }
                    items(e.catalogo, key = { it.id }) { r -> FilaRecompensa(r) { viewModel.editarRecompensa(r) } }
                }
            }
        }
    }

    e.resolviendo?.let { r ->
        DialogoSeccion(alCerrar = viewModel::cerrarResolucion) {
            Text(
                if (r.autorizar) "¿Entregar «${r.canje.recompensa}»?" else "Rechazar el canje",
                style = MaterialTheme.typography.headlineSmall,
                color = ColoresPhysio.Texto,
            )
            Text(
                if (r.autorizar) "Se descuentan ${r.canje.costo} puntos a ${r.canje.paciente} y le llega un aviso. Hazlo cuando se lo entregues."
                else "Los puntos regresan a ${r.canje.paciente}. Escribe el motivo: se lo mandamos como aviso.",
                color = ColoresPhysio.TextoSecundario,
            )
            OutlinedTextField(
                value = r.nota,
                onValueChange = viewModel::escribirNota,
                label = { Text(if (r.autorizar) "Nota (opcional)" else "Motivo") },
                placeholder = { Text(if (r.autorizar) "Entregada en recepción" else "Se agotaron; pide otra") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3,
                enabled = !r.enviando,
            )
            r.error?.let { Text(it, color = ColoresPhysio.Alerta) }
            BotonPildora(
                if (r.enviando) "Guardando…" else if (r.autorizar) "Sí, entregar" else "Rechazar",
                viewModel::resolver, Modifier.fillMaxWidth(), icono = null, violeta = r.autorizar, habilitado = !r.enviando,
            )
            TextButton(onClick = viewModel::cerrarResolucion, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !r.enviando) { Text("Cancelar") }
        }
    }

    e.formulario?.let { f ->
        DialogoSeccion(alCerrar = viewModel::cerrarFormulario) {
            Text(if (f.id == null) "Nueva recompensa" else "Editar recompensa", style = MaterialTheme.typography.headlineSmall, color = ColoresPhysio.Texto)
            OutlinedTextField(
                value = f.nombre, onValueChange = { t -> viewModel.cambiarFormulario { it.copy(nombre = t.take(60)) } },
                label = { Text("Nombre") }, placeholder = { Text("Liga de resistencia") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), enabled = !f.guardando,
            )
            OutlinedTextField(
                value = f.descripcion, onValueChange = { t -> viewModel.cambiarFormulario { it.copy(descripcion = t.take(200)) } },
                label = { Text("Descripción (opcional)") }, modifier = Modifier.fillMaxWidth(), maxLines = 3, enabled = !f.guardando,
            )
            OutlinedTextField(
                value = f.costo, onValueChange = { t -> viewModel.cambiarFormulario { it.copy(costo = t.filter(Char::isDigit).take(5)) } },
                label = { Text("Costo en puntos") }, singleLine = true, modifier = Modifier.fillMaxWidth(), enabled = !f.guardando,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            OutlinedTextField(
                value = f.vigenteHasta, onValueChange = { t -> viewModel.cambiarFormulario { it.copy(vigenteHasta = t.take(10)) } },
                label = { Text("Vigente hasta (opcional)") }, placeholder = { Text("2026-12-31") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), enabled = !f.guardando,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Visible para los pacientes", color = ColoresPhysio.Texto, modifier = Modifier.weight(1f))
                Switch(checked = f.activa, onCheckedChange = { a -> viewModel.cambiarFormulario { it.copy(activa = a) } }, enabled = !f.guardando)
            }
            f.error?.let { Text(it, color = ColoresPhysio.Alerta) }
            BotonPildora(if (f.guardando) "Guardando…" else "Guardar", viewModel::guardarRecompensa, Modifier.fillMaxWidth(), icono = null, violeta = true, habilitado = !f.guardando)
            TextButton(onClick = viewModel::cerrarFormulario, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !f.guardando) { Text("Cancelar") }
        }
    }
}

@Composable
private fun FilaRecompensa(r: Recompensa, alEditar: () -> Unit) {
    TarjetaSuave(alPulsar = alEditar) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(r.nombre, color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold)
                if (r.descripcion.isNotBlank()) Text(r.descripcion, color = ColoresPhysio.TextoSecundario, fontSize = 13.sp)
                r.vigenteHasta?.let { Text("Hasta el ${fechaLarga(it)}", color = ColoresPhysio.Pendiente, fontSize = 12.sp) }
            }
            Etiqueta("${r.costo} pts", ColoresPhysio.Lavanda)
        }
        if (!r.activa) Etiqueta("Oculta para los pacientes", ColoresPhysio.TextoSecundario)
        Text("Toca para editar", color = ColoresPhysio.TextoTenue, fontSize = 12.sp)
    }
}

// =========================================================================== BITÁCORA

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BitacoraPantalla(viewModel: BitacoraViewModel, alRegresar: (() -> Unit)?) {
    val e by viewModel.estado.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = ColoresPhysio.Fondo) {
        LazyColumn(
            Modifier.fillMaxSize().safeDrawingPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                val texto = "Todo lo que se hizo en el sistema: quién, qué y cuándo. No guarda contraseñas ni datos de salud."
                if (alRegresar != null) EncabezadoSecundario("Bitácora", alRegresar, texto) else EncabezadoSeccion("Bitácora", texto)
            }
            item {
                FilaDesplazable {
                    ChipOpcion("Todo", e.filtro == null, { viewModel.filtrar(null) })
                    ChipOpcion(
                        if (e.problemas > 0) "No se completó (${e.problemas})" else "No se completó",
                        e.soloFallidas, { viewModel.filtrar(BitacoraUiState.FILTRO_PROBLEMAS) },
                    )
                    CATEGORIAS_BITACORA.forEach { (clave, nombre) -> ChipOpcion(nombre, e.filtro == clave, { viewModel.filtrar(clave) }) }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CampoTexto(e.busqueda, viewModel::buscar, "Buscar por persona o acción", modifier = Modifier.weight(1f))
                    TextButton(onClick = viewModel::cargar, modifier = Modifier.heightIn(min = 48.dp)) { Text("Actualizar") }
                }
            }
            when {
                e.cargando -> item { Cargando("Cargando bitácora…") }
                e.error != null -> item { ErrorConReintento(e.error ?: "", viewModel::cargar) }
                e.visibles.isEmpty() -> item { XochiDice("No hay movimientos con ese filtro.", tamano = 72.dp) }
                else -> items(e.visibles, key = { it.id }) { FilaBitacora(it, it.id in e.abiertas) { viewModel.alternarDetalle(it.id) } }
            }
        }
    }
}

/** Categorías de la bitácora (clave del servidor y nombre para el filtro). */
private val CATEGORIAS_BITACORA = listOf(
    "CITAS" to "Citas", "PACIENTES" to "Pacientes", "PAGOS" to "Pagos", "RUTINAS" to "Rutinas",
    "SESIONES" to "Ejercicios", "CUENTAS" to "Cuentas", "MENSAJES" to "Mensajes", "PREMIOS" to "Premios",
    "AVISOS" to "Avisos", "SISTEMA" to "Sistema",
)

private fun colorCategoria(c: String?) = when (c) {
    "CITAS" -> ColoresPhysio.AzulClaro
    "PACIENTES" -> ColoresPhysio.Durazno
    "PAGOS" -> ColoresPhysio.Exito
    "RUTINAS", "SESIONES" -> ColoresPhysio.Lavanda
    "MENSAJES" -> ColoresPhysio.Lila
    "PREMIOS" -> ColoresPhysio.Pendiente
    "CUENTAS" -> ColoresPhysio.Lila
    else -> ColoresPhysio.TextoSecundario
}

private fun iconoCategoria(c: String?) = when (c) {
    "CITAS" -> Iconos.Agenda
    "PACIENTES" -> Iconos.Pacientes
    "PAGOS" -> Iconos.Dinero
    "RUTINAS", "SESIONES" -> Iconos.Rutina
    "MENSAJES" -> Iconos.Mensaje
    "PREMIOS" -> Iconos.Regalo
    "CUENTAS" -> Iconos.Llave
    "AVISOS" -> Iconos.Campana
    else -> Iconos.Info
}

/**
 * Una entrada de la bitácora en palabras: qué pasó (grande), quién y cuándo (chico) y si
 * se hizo. El método, la ruta, el código y la IP van en «Ver detalle técnico».
 */
@Composable
private fun FilaBitacora(b: EntradaBitacora, abierta: Boolean, alAlternar: () -> Unit) {
    val (resultado, colorResultado) = when (b.resultado ?: if (b.estado in 200..399) "OK" else if (b.estado < 500) "RECHAZADO" else "ERROR") {
        "OK" -> "Hecho" to ColoresPhysio.Exito
        "RECHAZADO" -> "No se permitió" to ColoresPhysio.Pendiente
        else -> "Falló" to ColoresPhysio.Alerta
    }
    val color = colorCategoria(b.categoria)
    TarjetaSuave(borde = if (b.estado >= 500) ColoresPhysio.Alerta.copy(alpha = 0.5f) else ColoresPhysio.Borde) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).background(color.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) {
                Icono(iconoCategoria(b.categoria), null, tamano = 20.dp, color = color)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    b.descripcion ?: "${b.metodo} ${b.ruta.removePrefix("/api/v1")}",
                    color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                )
                val quien = b.nombre ?: b.usuario?.let { "@$it" } ?: "Sin sesión"
                val rol = b.rol?.etiqueta?.let { " · $it" } ?: ""
                val desde = when (b.cliente) { "web" -> " · desde la web"; "app" -> " · desde la app"; else -> "" }
                Text("$quien$rol$desde · ${cuandoBitacora(b.fecha)}", color = ColoresPhysio.TextoSecundario, fontSize = 13.sp)
                b.explicacion?.let { Text(it, color = colorResultado, fontSize = 13.sp) }
            }
            Etiqueta(resultado, colorResultado)
        }
        Text(
            if (abierta) "Ocultar detalle técnico ▴" else "Ver detalle técnico ▾",
            Modifier.tocable("Detalle técnico", alPulsar = alAlternar).heightIn(min = 40.dp).padding(top = 10.dp),
            color = ColoresPhysio.Lila, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        )
        if (abierta) {
            Column(
                Modifier.fillMaxWidth().background(ColoresPhysio.Fondo, RoundedCornerShape(12.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                val estilo = Modifier
                Text("${b.metodo} ${b.ruta}", estilo, color = ColoresPhysio.TextoSecundario, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                Text("Respuesta ${b.estado} · ${formatearFechaHora(b.fecha)}", estilo, color = ColoresPhysio.TextoTenue, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                Text("Usuario ${b.usuario?.let { "@$it" } ?: "—"} · ${b.cliente} · IP ${b.origen}", estilo, color = ColoresPhysio.TextoTenue, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
        }
    }
}

/** «Hoy 15:07», «Ayer 09:10» o la fecha completa. */
private fun cuandoBitacora(millis: Long): String {
    val dia = claveDelDia(millis)
    val hoy = claveDelDia(ahoraEnMilisegundos())
    val ayer = claveDelDia(ahoraEnMilisegundos() - 86_400_000L)
    val hora = formatearFechaHora(millis).takeLast(5)
    return when (dia) {
        hoy -> "hoy $hora"
        ayer -> "ayer $hora"
        else -> formatearFechaHora(millis)
    }
}

// =========================================================================== SEGUIMIENTO EN LA FICHA

/**
 * Bloque que se agrega a la ficha del paciente: mensajes, dolor fuera de sesión,
 * puntos, exportar el historial y (recepción y administración) contraseña temporal.
 */
@Composable
fun SeccionSeguimiento(viewModel: SeguimientoFichaViewModel, nombrePaciente: String, alAbrirMensajes: () -> Unit) {
    val e by viewModel.estado.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Seguimiento", style = MaterialTheme.typography.titleMedium, color = ColoresPhysio.Texto)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonPildora("Mensajes", alAbrirMensajes, Modifier.weight(1f), icono = Iconos.Mensaje, violeta = true, compacta = true)
            BotonPildora(
                if (e.exportando) "Exportando…" else "Exportar historial", { viewModel.exportar(nombrePaciente) }, Modifier.weight(1f),
                icono = Iconos.Descargar, compacta = true, habilitado = !e.exportando,
            )
        }
        if (viewModel.puedeRestablecer) {
            TarjetaSuave {
                Text("¿Olvidó su contraseña?", color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold)
                Text(
                    "Genera una contraseña temporal y dásela en persona. Al entrar, la app le pide crear una nueva.",
                    color = ColoresPhysio.TextoSecundario,
                    fontSize = 13.sp,
                )
                BotonPildora("Dar contraseña temporal", viewModel::pedirRestablecer, icono = Iconos.Llave, compacta = true)
            }
        }
        e.aviso?.let { MensajeInfo(it) }
        when {
            e.cargando -> Cargando("Cargando seguimiento…")
            e.error != null -> ErrorConReintento(e.error ?: "", viewModel::cargar)
            else -> {
                e.saldo?.let { s ->
                    TarjetaSuave {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${s.disponibles} puntos disponibles", color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold)
                                Text("Racha de ${s.racha} días · ${s.ganados} ganados", color = ColoresPhysio.TextoSecundario, fontSize = 13.sp)
                            }
                            Etiqueta("Nivel ${s.nivel} · ${s.nombreNivel}", ColoresPhysio.Lila)
                        }
                        e.canjes.firstOrNull()?.let { c ->
                            Text("Último canje: ${c.recompensa} (${c.estado.etiqueta.lowercase()})", color = ColoresPhysio.TextoTenue, fontSize = 12.sp)
                        }
                    }
                }
                Text("Dolor fuera de sesión", style = MaterialTheme.typography.titleSmall, color = ColoresPhysio.Texto)
                if (e.dolor.isEmpty()) Text("No ha registrado dolor fuera de sus sesiones.", color = ColoresPhysio.TextoSecundario, fontSize = 13.sp)
                e.dolor.take(5).forEach { FilaDolor(it) }
            }
        }
    }

    if (e.confirmarRestablecer) {
        DialogoSeccion(alCerrar = viewModel::cerrarRestablecer) {
            val t = e.temporal
            if (t != null) {
                ContrasenaTemporal(t)
                BotonPildora("Listo", viewModel::cerrarRestablecer, Modifier.fillMaxWidth(), icono = null, violeta = true)
            } else {
                Text("¿Dar contraseña temporal a $nombrePaciente?", style = MaterialTheme.typography.headlineSmall, color = ColoresPhysio.Texto)
                Text(
                    "Confirma su identidad antes (identificación o datos de su expediente). Su contraseña actual deja de funcionar y se cierran sus sesiones abiertas.",
                    color = ColoresPhysio.TextoSecundario,
                )
                BotonPildora(if (e.restableciendo) "Generando…" else "Sí, generar", viewModel::restablecer, Modifier.fillMaxWidth(), icono = null, violeta = true, habilitado = !e.restableciendo)
                TextButton(onClick = viewModel::cerrarRestablecer, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !e.restableciendo) { Text("Cancelar") }
            }
        }
    }
}

@Composable
internal fun ContrasenaTemporal(t: RestablecerRespuesta) {
    Text("Contraseña temporal de @${t.usuario}", style = MaterialTheme.typography.titleMedium, color = ColoresPhysio.Texto)
    Text(t.contrasenaTemporal, fontSize = 30.sp, fontWeight = FontWeight.Black, color = ColoresPhysio.Lila)
    Text(
        "Entrégala en persona. Solo se muestra esta vez; al entrar, la app le pedirá crear su propia contraseña.",
        color = ColoresPhysio.TextoSecundario,
        fontSize = 13.sp,
    )
}

// =========================================================================== HERRAMIENTAS DE ADMINISTRACIÓN

/** Tarjeta del panel de administración con los accesos de la versión 1.7. */
@Composable
fun TarjetaHerramientasAdmin(viewModel: HerramientasAdminViewModel, alAbrirCanjes: () -> Unit, alAbrirBitacora: () -> Unit) {
    TarjetaSuave {
        Text("Herramientas", color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonPildora("Canjes", alAbrirCanjes, Modifier.weight(1f), icono = Iconos.Regalo, compacta = true)
            BotonPildora("Bitácora", alAbrirBitacora, Modifier.weight(1f), icono = Iconos.Lista, compacta = true)
        }
        BotonPildora("Cargar datos de demostración", viewModel::pedirDemo, Modifier.fillMaxWidth(), icono = Iconos.Dinero, violeta = true, compacta = true)
    }
    DialogosHerramientasAdmin(viewModel)
}

@Composable
private fun DialogosHerramientasAdmin(viewModel: HerramientasAdminViewModel) {
    val e by viewModel.estado.collectAsStateWithLifecycle()
    if (e.confirmarDemo) {
        DialogoSeccion(alCerrar = viewModel::cerrarDemo) {
            val r = e.demo
            if (r != null) {
                Text(r.mensaje, style = MaterialTheme.typography.titleLarge, color = ColoresPhysio.Texto)
                Text(
                    "${r.pacientes} pacientes · ${r.citas} citas · ${r.sesiones} sesiones. Todas las cuentas usan la contraseña:",
                    color = ColoresPhysio.TextoSecundario,
                )
                Text(r.contrasena, fontSize = 28.sp, fontWeight = FontWeight.Black, color = ColoresPhysio.Lila)
                r.cuentas.forEach { c ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("@${c.usuario}", color = ColoresPhysio.Texto, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                        Etiqueta(c.rol.etiqueta, c.rol.color)
                    }
                }
                Text(
                    "Las cuentas de siempre (paciente, fisio, recepción…) conservan su contraseña y ahora tienen historial, mensajes, canjes y un acompañante.",
                    color = ColoresPhysio.TextoTenue,
                    fontSize = 12.sp,
                )
                BotonPildora("Listo", viewModel::cerrarDemo, Modifier.fillMaxWidth(), icono = null, violeta = true)
            } else {
                Text("¿Cargar datos de demostración?", style = MaterialTheme.typography.headlineSmall, color = ColoresPhysio.Texto)
                Text(
                    "Agrega 5 pacientes de prueba con 2 semanas de sesiones, citas, mensajes, dolor, canjes y un acompañante. " +
                        "No borra nada y, si ya se cargaron, no los repite. Úsalo solo en la clínica de prueba.",
                    color = ColoresPhysio.TextoSecundario,
                )
                e.errorDemo?.let { Text(it, color = ColoresPhysio.Alerta) }
                BotonPildora(if (e.cargandoDemo) "Cargando…" else "Sí, cargar", viewModel::cargarDemo, Modifier.fillMaxWidth(), icono = null, violeta = true, habilitado = !e.cargandoDemo)
                TextButton(onClick = viewModel::cerrarDemo, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !e.cargandoDemo) { Text("Cancelar") }
            }
        }
    }
    e.porRestablecer?.let { u ->
        DialogoSeccion(alCerrar = viewModel::cerrarRestablecer) {
            val t = e.temporal
            if (t != null) {
                ContrasenaTemporal(t)
                BotonPildora("Listo", viewModel::cerrarRestablecer, Modifier.fillMaxWidth(), icono = null, violeta = true)
            } else {
                Text("¿Contraseña temporal para ${u.nombre}?", style = MaterialTheme.typography.headlineSmall, color = ColoresPhysio.Texto)
                Text("Su contraseña actual deja de funcionar y se cierran sus sesiones abiertas.", color = ColoresPhysio.TextoSecundario)
                e.errorRestablecer?.let { Text(it, color = ColoresPhysio.Alerta) }
                BotonPildora(if (e.restableciendo) "Generando…" else "Sí, generar", viewModel::restablecer, Modifier.fillMaxWidth(), icono = null, violeta = true, habilitado = !e.restableciendo)
                TextButton(onClick = viewModel::cerrarRestablecer, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !e.restableciendo) { Text("Cancelar") }
            }
        }
    }
}
