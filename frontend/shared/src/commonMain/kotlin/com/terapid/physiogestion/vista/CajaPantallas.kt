package com.terapid.physiogestion.vista

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.terapid.physiogestion.modelo.CitaPorCobrar
import com.terapid.physiogestion.modelo.MetodoPago
import com.terapid.physiogestion.modelo.Pago
import com.terapid.physiogestion.modelo.centavosDe
import com.terapid.physiogestion.modelo.pesos
import com.terapid.physiogestion.modelo.textoDeCentavos
import com.terapid.physiogestion.servicio.ReglasAgenda
import com.terapid.physiogestion.viewmodel.CajaViewModel
import com.terapid.physiogestion.viewmodel.MisPagosViewModel
import com.terapid.physiogestion.viewmodel.NuevoCobroViewModel
import com.terapid.physiogestion.viewmodel.ParteEditable
import com.terapid.physiogestion.viewmodel.PestanaCaja
import com.terapid.physiogestion.vista.componentes.Interruptor
import com.terapid.physiogestion.vista.componentes.BotonPildora
import com.terapid.physiogestion.vista.componentes.Cargando
import com.terapid.physiogestion.vista.componentes.CampoTexto
import com.terapid.physiogestion.vista.componentes.ChipOpcion
import com.terapid.physiogestion.vista.componentes.DosColumnas
import com.terapid.physiogestion.vista.componentes.EncabezadoSecundario
import com.terapid.physiogestion.vista.componentes.EncabezadoSeccion
import com.terapid.physiogestion.vista.componentes.ErrorConReintento
import com.terapid.physiogestion.vista.componentes.Etiqueta
import com.terapid.physiogestion.vista.componentes.FilaOpciones
import com.terapid.physiogestion.vista.componentes.BotonContorno
import com.terapid.physiogestion.vista.componentes.Icono
import com.terapid.physiogestion.vista.componentes.Iconos
import com.terapid.physiogestion.vista.componentes.ListaAdaptable
import com.terapid.physiogestion.vista.componentes.MensajeError
import com.terapid.physiogestion.vista.componentes.MensajeInfo
import com.terapid.physiogestion.vista.componentes.TarjetaSuave
import com.terapid.physiogestion.vista.componentes.XochiDice
import com.terapid.physiogestion.vista.componentes.color
import com.terapid.physiogestion.vista.componentes.completo
import com.terapid.physiogestion.vista.componentes.etiqueta
import com.terapid.physiogestion.vista.componentes.tocable
import com.terapid.physiogestion.vista.tema.ColoresPhysio

/*
 * CAJA DE RECEPCIÓN: cobrar es lo primero que se ve. Las pestañas de arriba muestran
 * las citas de hoy que faltan por cobrar, los cobros del día, el corte y la lista de precios.
 */

@Composable
fun CajaPantalla(
    viewModel: CajaViewModel,
    alCobrar: (citaId: Int?) -> Unit,
    alRegresar: (() -> Unit)? = null,
) {
    val e by viewModel.estado.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = ColoresPhysio.Fondo) {
        ListaAdaptable(Modifier.fillMaxSize().safeDrawingPadding(), anchoColumna = 340.dp) {
            completo("encabezado") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val texto = "Aquí se cobra a los pacientes y se hace el corte del día."
                    if (alRegresar != null) EncabezadoSecundario("Caja", alRegresar, texto) else EncabezadoSeccion("Caja", texto)
                    BotonPildora("Nuevo cobro", { alCobrar(null) }, Modifier.widthIn(max = 420.dp).fillMaxWidth(), icono = Iconos.Mas, violeta = true)
                    com.terapid.physiogestion.vista.componentes.BotonAyuda(com.terapid.physiogestion.vista.componentes.Ayudas.CAJA)
                    FilaOpciones {
                        PestanaCaja.entries.forEach { p ->
                            val texto = when (p) {
                                PestanaCaja.POR_COBRAR -> if (e.porCobrar.isNotEmpty()) "Por cobrar (${e.porCobrar.size})" else p.etiqueta
                                PestanaCaja.COBROS -> if (e.pagos.isNotEmpty()) "Cobros (${e.pagos.size})" else p.etiqueta
                                else -> p.etiqueta
                            }
                            ChipOpcion(texto, e.pestana == p, { viewModel.elegirPestana(p) })
                        }
                    }
                    if (e.pestana == PestanaCaja.COBROS || e.pestana == PestanaCaja.CORTE) SelectorDiaCaja(e.fecha, e.hoy, viewModel::moverDia)
                    e.aviso?.let { MensajeInfo(it) }
                }
            }
            when {
                e.cargando -> completo { Cargando("Abriendo la caja…") }
                e.error != null -> completo { ErrorConReintento(e.error ?: "", viewModel::cargar) }
                e.pestana == PestanaCaja.POR_COBRAR -> {
                    if (e.porCobrar.isEmpty()) completo { XochiDice("No hay citas pendientes de cobro hoy. ¡Todo al corriente!", tamano = 80.dp) }
                    items(e.porCobrar, key = { "cita-${it.cita.id}" }) { TarjetaPorCobrar(it) { alCobrar(it.cita.id) } }
                }
                e.pestana == PestanaCaja.COBROS -> {
                    completo("buscar") {
                        CampoTexto(e.busqueda, viewModel::buscar, "Buscar recibo por folio o nombre", modifier = Modifier.fillMaxWidth())
                    }
                    val lista = e.encontrados ?: e.pagos
                    if (lista.isEmpty()) completo { Text(if (e.encontrados != null) "No se encontró ningún cobro." else "No hay cobros este día.", color = ColoresPhysio.TextoSecundario) }
                    items(lista, key = { "pago-${it.id}" }) { p -> TarjetaPago(p, alVer = { viewModel.ver(p) }) }
                }
                e.pestana == PestanaCaja.CORTE -> e.corte?.let { c -> completo("corte") { CorteDelDia(c) } }
                e.pestana == PestanaCaja.PRECIOS -> {
                    if (e.puedeEditarPrecios) completo { BotonPildora("Agregar servicio", { viewModel.editar(null) }, Modifier.widthIn(max = 420.dp).fillMaxWidth(), icono = Iconos.Mas, compacta = true) }
                    else completo { Text("Solo administración cambia los precios.", color = ColoresPhysio.TextoSecundario, fontSize = 13.sp) }
                    items(e.servicios, key = { "sv-${it.id}" }) { s ->
                        TarjetaSuave(alPulsar = if (e.puedeEditarPrecios) ({ viewModel.editar(s) }) else null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(s.nombre, color = if (s.activo) ColoresPhysio.Texto else ColoresPhysio.TextoTenue, fontWeight = FontWeight.SemiBold)
                                    s.duracionMinutos?.let { Text("$it minutos", color = ColoresPhysio.TextoSecundario, fontSize = 13.sp) }
                                    if (!s.activo) Text("Ya no se ofrece", color = ColoresPhysio.TextoTenue, fontSize = 12.sp)
                                }
                                Text(pesos(s.precio), color = ColoresPhysio.Exito, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    e.viendo?.let { p ->
        DialogoSeccion(alCerrar = { viewModel.ver(null) }) {
            DetallePago(p)
            BotonPildora("Descargar recibo", { viewModel.recibo(p) }, Modifier.fillMaxWidth(), icono = Iconos.Descargar, violeta = true)
            if (!p.cancelado) TextButton(onClick = { viewModel.pedirCancelar(p) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Cancelar este cobro", color = ColoresPhysio.Alerta)
            }
            TextButton(onClick = { viewModel.ver(null) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Cerrar") }
        }
    }
    e.cancelando?.let { p ->
        DialogoSeccion(alCerrar = viewModel::cerrarCancelar) {
            Text("¿Cancelar el cobro ${p.folio}?", style = MaterialTheme.typography.headlineSmall, color = ColoresPhysio.Texto)
            Text(
                "${p.paciente} · ${pesos(p.total)}. Queda en el historial como cancelado y sale del corte. Si se pagó en efectivo, devuelve el dinero; si fue con tarjeta, cancélalo también en la terminal.",
                color = ColoresPhysio.TextoSecundario,
            )
            CampoTexto(e.motivo, viewModel::cambiarMotivo, "¿Por qué se cancela?", modifier = Modifier.fillMaxWidth())
            MensajeError(e.errorCancelar)
            BotonPildora("Sí, cancelar cobro", viewModel::cancelar, Modifier.fillMaxWidth(), icono = null)
            TextButton(onClick = viewModel::cerrarCancelar, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("No, regresar") }
        }
    }
    e.editando?.let { s ->
        DialogoSeccion(alCerrar = viewModel::cerrarEdicion) {
            Text(if (s.id == null) "Servicio nuevo" else "Editar servicio", style = MaterialTheme.typography.headlineSmall, color = ColoresPhysio.Texto)
            CampoTexto(s.nombre, { viewModel.cambiarEdicion(s.copy(nombre = it.take(60))) }, "Nombre", modifier = Modifier.fillMaxWidth(), mayusculas = KeyboardCapitalization.Sentences)
            CampoTexto(s.precio, { viewModel.cambiarEdicion(s.copy(precio = it.take(12))) }, "Precio en pesos", modifier = Modifier.fillMaxWidth(), teclado = KeyboardType.Decimal)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Se ofrece en la clínica", Modifier.weight(1f), color = ColoresPhysio.Texto)
                Interruptor(s.activo, { viewModel.cambiarEdicion(s.copy(activo = it)) })
            }
            MensajeError(e.errorServicio)
            BotonPildora("Guardar", viewModel::guardarServicio, Modifier.fillMaxWidth(), icono = Iconos.Check, violeta = true)
            TextButton(onClick = viewModel::cerrarEdicion, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Cancelar") }
        }
    }
}

@Composable
private fun SelectorDiaCaja(fecha: String, hoy: String, alMover: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { alMover(-1) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("‹ Día anterior") }
        Text(ReglasAgenda.etiquetaDia(fecha, hoy), Modifier.weight(1f), color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold)
        if (fecha < hoy) TextButton(onClick = { alMover(1) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Siguiente ›") }
    }
}

@Composable
private fun TarjetaPorCobrar(p: CitaPorCobrar, alCobrar: () -> Unit) {
    TarjetaSuave(alPulsar = alCobrar) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(p.cita.paciente, color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Text("${p.cita.hora} · ${p.cita.motivo}", color = ColoresPhysio.TextoSecundario, fontSize = 14.sp)
                Text(p.cita.fisioterapeuta, color = ColoresPhysio.TextoTenue, fontSize = 13.sp)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(pesos(p.sugerido), color = ColoresPhysio.Exito, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Etiqueta(p.cita.estado.etiqueta, p.cita.estado.color)
            }
        }
        BotonPildora("Cobrar", alCobrar, Modifier.fillMaxWidth(), icono = null, violeta = true, compacta = true)
    }
}

@Composable
private fun TarjetaPago(p: Pago, alVer: () -> Unit) {
    TarjetaSuave(alPulsar = alVer, borde = if (p.cancelado) ColoresPhysio.Alerta.copy(alpha = 0.4f) else ColoresPhysio.Borde) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(p.paciente, color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold)
                Text("${p.folio} · ${p.fecha.substringAfter('T').take(5)} · ${p.formasDePago}", color = ColoresPhysio.TextoSecundario, fontSize = 13.sp)
                Text("Cobró ${p.cobradoPor}", color = ColoresPhysio.TextoTenue, fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(pesos(p.total), color = if (p.cancelado) ColoresPhysio.TextoTenue else ColoresPhysio.Exito, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                if (p.cancelado) Etiqueta("Cancelado", ColoresPhysio.Alerta)
            }
        }
    }
}

@Composable
private fun CorteDelDia(c: com.terapid.physiogestion.modelo.CorteCaja) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TarjetaSuave(fondo = ColoresPhysio.FondoExito, borde = ColoresPhysio.Exito.copy(alpha = 0.4f)) {
            Text("Total cobrado", color = ColoresPhysio.TextoSecundario)
            Text(pesos(c.total), color = ColoresPhysio.Exito, fontWeight = FontWeight.Bold, fontSize = 34.sp)
            Text(
                "${c.operaciones} ${if (c.operaciones == 1) "cobro" else "cobros"}" + if (c.cancelados > 0) " · ${c.cancelados} cancelado${if (c.cancelados == 1) "" else "s"}" else "",
                color = ColoresPhysio.TextoSecundario,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TarjetaSuave(Modifier.weight(1f)) {
                Text("Efectivo en el cajón", color = ColoresPhysio.TextoSecundario, fontSize = 13.sp)
                Text(pesos(c.efectivoEsperado), color = ColoresPhysio.Texto, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            }
            TarjetaSuave(Modifier.weight(1f)) {
                Text("En vouchers de tarjeta", color = ColoresPhysio.TextoSecundario, fontSize = 13.sp)
                Text(pesos(c.tarjetas), color = ColoresPhysio.Texto, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            }
        }
        if (c.porMetodo.isNotEmpty()) {
            TarjetaSuave {
                Text("Por forma de pago", color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold)
                c.porMetodo.forEach { m ->
                    Row {
                        Text("${m.metodo.nombre} (${m.operaciones})", Modifier.weight(1f), color = ColoresPhysio.TextoSecundario)
                        Text(pesos(m.total), color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (c.porCobrador.size > 1) {
            TarjetaSuave {
                Text("Por persona", color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold)
                c.porCobrador.forEach { p ->
                    Row {
                        Text("${p.nombre} (${p.operaciones})", Modifier.weight(1f), color = ColoresPhysio.TextoSecundario)
                        Text(pesos(p.total), color = ColoresPhysio.Texto)
                    }
                }
            }
        }
        Text(
            "Cuenta el efectivo del cajón (sin el fondo para cambio) y compáralo con «Efectivo en el cajón». Los vouchers de la terminal deben sumar lo de tarjeta.",
            color = ColoresPhysio.TextoTenue, fontSize = 13.sp,
        )
    }
}

/** El recibo en pantalla. */
@Composable
internal fun DetallePago(p: Pago) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Recibo ${p.folio}", style = MaterialTheme.typography.headlineSmall, color = ColoresPhysio.Texto)
                Text("${p.fecha.take(10).split('-').reversed().joinToString("/")} ${p.fecha.substringAfter('T').take(5)} · ${p.paciente}", color = ColoresPhysio.TextoSecundario, fontSize = 13.sp)
            }
            if (p.cancelado) Etiqueta("Cancelado", ColoresPhysio.Alerta) else Etiqueta("Pagado", ColoresPhysio.Exito)
        }
        p.motivoCancelacion?.let { Text("Motivo: $it", color = ColoresPhysio.Alerta, fontSize = 13.sp) }
        Box(Modifier.fillMaxWidth().background(ColoresPhysio.Fondo, RoundedCornerShape(14.dp)).padding(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                p.conceptos.forEach { c ->
                    Row {
                        Text("${c.cantidad} × ${c.descripcion}", Modifier.weight(1f), color = ColoresPhysio.Texto)
                        Text(pesos(c.importe), color = ColoresPhysio.Texto)
                    }
                }
                if (p.descuento > 0) Row {
                    Text("Descuento · ${p.motivoDescuento ?: ""}", Modifier.weight(1f), color = ColoresPhysio.TextoSecundario)
                    Text("-${pesos(p.descuento)}", color = ColoresPhysio.TextoSecundario)
                }
                Row {
                    Text("Total", Modifier.weight(1f), color = ColoresPhysio.Texto, fontWeight = FontWeight.Bold)
                    Text(pesos(p.total), color = ColoresPhysio.Exito, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
        }
        p.partes.forEach { parte ->
            val detalle = when {
                parte.metodo == MetodoPago.EFECTIVO -> "recibido ${pesos(parte.recibido ?: parte.monto)} · cambio ${pesos(parte.cambio ?: 0)}"
                parte.metodo.esTarjeta -> "•••• ${parte.ultimos4} · aut. ${parte.autorizacion}" + (parte.meses?.let { " · $it MSI" } ?: "") + (parte.terminal?.let { " · $it" } ?: "")
                else -> listOfNotNull(parte.institucion, parte.referencia).joinToString(" · ")
            }
            Text("${parte.metodo.nombre}: ${pesos(parte.monto)}" + if (detalle.isNotEmpty()) " ($detalle)" else "", color = ColoresPhysio.TextoSecundario, fontSize = 14.sp)
        }
        if (p.requiereFactura) Text("Pidió factura · RFC ${p.rfc}", color = ColoresPhysio.Pendiente, fontSize = 13.sp)
        p.nota?.let { Text("Nota: $it", color = ColoresPhysio.TextoTenue, fontSize = 13.sp) }
        if (p.cobradoPor.isNotEmpty()) Text("Cobró ${p.cobradoPor}", color = ColoresPhysio.TextoTenue, fontSize = 12.sp)
    }
}

// =========================================================================== NUEVO COBRO

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NuevoCobroPantalla(viewModel: NuevoCobroViewModel, alRegresar: () -> Unit, alOtroCobro: () -> Unit) {
    val e by viewModel.estado.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = ColoresPhysio.Fondo) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            EncabezadoSecundario("Nuevo cobro", alRegresar, "Tres pasos: quién paga, qué se cobra y cómo pagó.")
            when {
                e.cargando -> Cargando("Preparando la caja…")
                e.error != null -> ErrorConReintento(e.error ?: "", viewModel::cargar)
                else -> DosColumnas(anchoMinimo = 900.dp, pesoIzquierda = 1.1f, izquierda = {
                    // ---------------- 1. Quién paga
                    Paso(1, "¿Quién paga?") {
                        if (e.pacienteId != null || e.cita != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(e.nombre, color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                                    e.cita?.let { Text("Cita de hoy ${it.hora} · ${it.motivo}", color = ColoresPhysio.TextoSecundario, fontSize = 13.sp) }
                                }
                                if (e.cita == null) TextButton(onClick = viewModel::quitarPaciente, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cambiar") }
                            }
                        } else {
                            CampoTexto(e.busqueda, viewModel::buscarPaciente, "Nombre del paciente", modifier = Modifier.fillMaxWidth(), mayusculas = KeyboardCapitalization.Words)
                            e.sugerencias.forEach { p ->
                                Text(
                                    p.nombre,
                                    Modifier.fillMaxWidth().background(ColoresPhysio.SuperficieAlta, RoundedCornerShape(12.dp)).tocable(p.nombre, alPulsar = { viewModel.elegirPaciente(p) }).padding(14.dp),
                                    color = ColoresPhysio.Texto,
                                )
                            }
                            if (e.busqueda.length >= 3 && e.sugerencias.isEmpty()) {
                                Text("No está registrado: se cobrará a nombre de «${e.nombre.trim()}».", color = ColoresPhysio.TextoTenue, fontSize = 13.sp)
                            }
                        }
                    }
                    // ---------------- 2. Qué se cobra
                    Paso(2, "¿Qué se cobra?") {
                        Text("Toca un servicio para agregarlo:", color = ColoresPhysio.TextoSecundario, fontSize = 13.sp)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            e.servicios.forEach { s ->
                                Text(
                                    "${s.nombre} · ${pesos(s.precio)}",
                                    Modifier.background(ColoresPhysio.SuperficieAlta, RoundedCornerShape(50)).border(1.dp, ColoresPhysio.BordeFuerte, RoundedCornerShape(50))
                                        .tocable("Agregar ${s.nombre}", alPulsar = { viewModel.agregar(s) }).padding(horizontal = 14.dp, vertical = 10.dp),
                                    color = ColoresPhysio.Texto, fontSize = 14.sp,
                                )
                            }
                        }
                        e.renglones.forEach { r ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(r.descripcion, Modifier.weight(1f), color = ColoresPhysio.Texto)
                                BotonCantidad("−") { viewModel.cambiarCantidad(r.clave, -1) }
                                Text("${r.cantidad}", color = ColoresPhysio.Texto, fontWeight = FontWeight.Bold)
                                BotonCantidad("+") { viewModel.cambiarCantidad(r.clave, 1) }
                                Text(pesos(r.importe), Modifier.width(96.dp), color = ColoresPhysio.Exito, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        // El concepto a todo lo ancho; abajo el precio y el botón (antes «Precio» se partía en «Preci / o»).
                        CampoTexto(e.otroDescripcion, { viewModel.cambiarOtro(descripcion = it) }, "Otro concepto", modifier = Modifier.fillMaxWidth(), mayusculas = KeyboardCapitalization.Sentences)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            CampoTexto(e.otroPrecio, { viewModel.cambiarOtro(precio = it) }, "Precio", modifier = Modifier.weight(1f), teclado = KeyboardType.Decimal)
                            BotonContorno("Agregar", viewModel::agregarOtro)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Descuento", Modifier.weight(1f), color = ColoresPhysio.Texto)
                            Interruptor(e.conDescuento, { viewModel.alternarDescuento() })
                        }
                        if (e.conDescuento) {
                            FilaOpciones { listOf(5, 10, 15, 20).forEach { pct -> ChipOpcion("$pct %", false, { viewModel.descuentoPorcentaje(pct) }) } }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CampoTexto(e.descuento, { viewModel.cambiarDescuento(monto = it) }, "Monto", modifier = Modifier.weight(0.7f), teclado = KeyboardType.Decimal)
                                CampoTexto(e.motivoDescuento, { viewModel.cambiarDescuento(motivo = it) }, "Motivo (premio, convenio…)", modifier = Modifier.weight(1.3f), mayusculas = KeyboardCapitalization.Sentences)
                            }
                        }
                    }
                }, derecha = {
                    // ---------------- Total
                    TarjetaSuave(fondo = ColoresPhysio.TinteVioleta, borde = ColoresPhysio.Violeta.copy(alpha = 0.5f)) {
                        Text("Total a cobrar", color = ColoresPhysio.TextoSecundario)
                        Text(pesos(e.total), color = ColoresPhysio.Texto, fontWeight = FontWeight.Bold, fontSize = 38.sp)
                        if (e.descuentoCentavos > 0) Text("Subtotal ${pesos(e.subtotal)} − descuento ${pesos(e.descuentoCentavos)}", color = ColoresPhysio.TextoSecundario, fontSize = 13.sp)
                    }
                    // ---------------- 3. Cómo pagó
                    Paso(3, "¿Cómo pagó?") {
                        e.partes.forEachIndexed { i, parte ->
                            FormaDePago(
                                parte = parte,
                                numero = if (e.partes.size > 1) i + 1 else null,
                                unica = e.partes.size == 1,
                                alCambiar = viewModel::cambiarParte,
                                alElegir = { viewModel.elegirMetodo(parte.clave, it) },
                                alQuitar = { viewModel.quitarParte(parte.clave) },
                            )
                        }
                        if (e.partes.size > 1) {
                            val color = if (e.falta == 0L) ColoresPhysio.Exito else ColoresPhysio.Pendiente
                            Text(
                                when {
                                    e.falta > 0 -> "Faltan ${pesos(e.falta)}"
                                    e.falta < 0 -> "Sobran ${pesos(-e.falta)}"
                                    else -> "Las formas de pago cubren el total ✓"
                                },
                                color = color, fontWeight = FontWeight.SemiBold,
                            )
                        }
                        if (e.partes.size < 4) TextButton(onClick = viewModel::dividir, modifier = Modifier.heightIn(min = 48.dp)) { Text("Pagó con dos formas (dividir el pago)") }
                    }
                    // ---------------- Factura y nota
                    TarjetaSuave {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("¿Necesita factura?", Modifier.weight(1f), color = ColoresPhysio.Texto)
                            Interruptor(e.requiereFactura, { viewModel.cambiarFactura(requiere = it) })
                        }
                        if (e.requiereFactura) CampoTexto(e.rfc, { viewModel.cambiarFactura(rfc = it) }, "RFC", modifier = Modifier.fillMaxWidth(), mayusculas = KeyboardCapitalization.Characters)
                        CampoTexto(e.nota, viewModel::cambiarNota, "Nota (opcional)", modifier = Modifier.fillMaxWidth(), mayusculas = KeyboardCapitalization.Sentences)
                    }
                    e.aviso?.let { MensajeError(it) }
                    BotonPildora(
                        if (e.enviando) "Cobrando…" else "Cobrar ${pesos(e.total)}",
                        viewModel::cobrar, Modifier.fillMaxWidth(), icono = Iconos.Check, violeta = true, habilitado = !e.enviando,
                    )
                    Text("Nunca escribas el número completo de la tarjeta: solo los últimos 4 dígitos.", color = ColoresPhysio.TextoTenue, fontSize = 12.sp)
                })
            }
        }
    }

    e.pago?.let { p ->
        DialogoSeccion(alCerrar = alRegresar) {
            Box(Modifier.size(56.dp).background(ColoresPhysio.FondoExito, CircleShape), contentAlignment = Alignment.Center) {
                Icono(Iconos.Check, null, tamano = 28.dp, color = ColoresPhysio.Exito)
            }
            if (p.cambio > 0) {
                Text("Entrega de cambio: ${pesos(p.cambio)}", color = ColoresPhysio.Pendiente, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            }
            DetallePago(p)
            e.avisoRecibo?.let { MensajeInfo(it) }
            BotonPildora("Descargar o mandar recibo", viewModel::recibo, Modifier.fillMaxWidth(), icono = Iconos.Descargar, violeta = true)
            BotonPildora("Otro cobro", alOtroCobro, Modifier.fillMaxWidth(), icono = Iconos.Mas)
            TextButton(onClick = alRegresar, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Listo") }
        }
    }
}

@Composable
private fun Paso(numero: Int, titulo: String, contenido: @Composable ColumnScope.() -> Unit) {
    TarjetaSuave {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(30.dp).background(ColoresPhysio.Violeta, CircleShape), contentAlignment = Alignment.Center) {
                Text("$numero", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Text(titulo, color = ColoresPhysio.Texto, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        contenido()
    }
}

@Composable
private fun BotonCantidad(texto: String, alPulsar: () -> Unit) {
    Box(
        Modifier.size(40.dp).background(ColoresPhysio.SuperficieAlta, CircleShape).tocable(if (texto == "+") "Uno más" else "Uno menos", alPulsar = alPulsar),
        contentAlignment = Alignment.Center,
    ) { Text(texto, color = ColoresPhysio.Texto, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
}

/** Una forma de pago: el método en chips y solo los campos que ese método necesita. */
@Composable
private fun FormaDePago(
    parte: ParteEditable,
    numero: Int?,
    unica: Boolean,
    alCambiar: (ParteEditable) -> Unit,
    alElegir: (MetodoPago) -> Unit,
    alQuitar: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().background(ColoresPhysio.Fondo, RoundedCornerShape(16.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (numero != null) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Forma de pago $numero", Modifier.weight(1f), color = ColoresPhysio.Lila, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = alQuitar, modifier = Modifier.heightIn(min = 40.dp)) { Text("Quitar") }
        }
        FilaOpciones { MetodoPago.entries.forEach { m -> ChipOpcion(m.nombre, parte.metodo == m, { alElegir(m) }) } }
        Text(parte.metodo.ayuda, color = ColoresPhysio.TextoSecundario, fontSize = 13.sp)
        if (!unica) CampoTexto(parte.monto, { alCambiar(parte.copy(monto = it.take(12))) }, "Monto de esta parte", modifier = Modifier.fillMaxWidth(), teclado = KeyboardType.Decimal)
        when {
            parte.metodo == MetodoPago.EFECTIVO -> {
                CampoTexto(parte.recibido, { alCambiar(parte.copy(recibido = it.take(12))) }, "¿Con cuánto pagó?", modifier = Modifier.fillMaxWidth(), teclado = KeyboardType.Decimal)
                FilaOpciones {
                    ChipOpcion("Exacto", parte.recibido.isEmpty() || centavosDe(parte.recibido) == parte.montoCentavos, { alCambiar(parte.copy(recibido = textoDeCentavos(parte.montoCentavos))) })
                    listOf(20_000L, 50_000L, 100_000L, 200_000L).filter { it > parte.montoCentavos }.take(3).forEach { b ->
                        ChipOpcion(pesos(b).removeSuffix(".00"), centavosDe(parte.recibido) == b, { alCambiar(parte.copy(recibido = textoDeCentavos(b))) })
                    }
                }
                if (parte.cambio > 0) Text("Cambio: ${pesos(parte.cambio)}", color = ColoresPhysio.Pendiente, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
            parte.metodo.esTarjeta -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CampoTexto(parte.ultimos4, { alCambiar(parte.copy(ultimos4 = it.filter(Char::isDigit).take(4))) }, "Últimos 4", modifier = Modifier.weight(0.8f), teclado = KeyboardType.Number)
                    CampoTexto(parte.autorizacion, { alCambiar(parte.copy(autorizacion = it.uppercase().filter(Char::isLetterOrDigit).take(12))) }, "Autorización", modifier = Modifier.weight(1.2f), mayusculas = KeyboardCapitalization.Characters)
                }
                FilaOpciones {
                    listOf("Clip", "Mercado Pago", "Terminal del banco").forEach { t -> ChipOpcion(t, parte.terminal == t, { alCambiar(parte.copy(terminal = t)) }) }
                }
                if (parte.metodo == MetodoPago.TARJETA_CREDITO) {
                    Text("¿A meses sin intereses?", color = ColoresPhysio.Texto, fontSize = 14.sp)
                    FilaOpciones {
                        ChipOpcion("Una sola exhibición", parte.meses == null, { alCambiar(parte.copy(meses = null)) })
                        listOf(3, 6, 9, 12).forEach { m -> ChipOpcion("$m meses", parte.meses == m, { alCambiar(parte.copy(meses = m)) }) }
                    }
                }
            }
            else -> {
                parte.metodo.etiquetaInstitucion?.let { etq ->
                    val sugeridas = when (parte.metodo) {
                        MetodoPago.PAGO_QR -> listOf("CoDi", "DiMo", "Mercado Pago")
                        MetodoPago.LIGA_DE_PAGO -> listOf("Mercado Pago", "Clip", "PayPal", "Stripe")
                        MetodoPago.ASEGURADORA -> listOf("GNP", "AXA", "MetLife", "Seguros Monterrey")
                        else -> emptyList()
                    }
                    if (sugeridas.isNotEmpty()) FilaOpciones { sugeridas.forEach { s -> ChipOpcion(s, parte.institucion == s, { alCambiar(parte.copy(institucion = s)) }) } }
                    CampoTexto(parte.institucion, { alCambiar(parte.copy(institucion = it.take(60))) }, etq, modifier = Modifier.fillMaxWidth(), mayusculas = KeyboardCapitalization.Words)
                }
                parte.metodo.etiquetaReferencia?.let { etq ->
                    CampoTexto(parte.referencia, { alCambiar(parte.copy(referencia = it.take(120))) }, etq, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

// =========================================================================== MIS PAGOS (paciente)

@Composable
fun MisPagosPantalla(viewModel: MisPagosViewModel, alRegresar: () -> Unit) {
    val e by viewModel.estado.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = ColoresPhysio.Fondo) {
        ListaAdaptable(Modifier.fillMaxSize().safeDrawingPadding(), contentPadding = PaddingValues(16.dp)) {
            completo("encabezado") { EncabezadoSecundario("Mis pagos", alRegresar, "Lo que has pagado en la clínica, con su recibo.") }
            e.aviso?.let { a -> completo("aviso") { MensajeInfo(a) } }
            when {
                e.cargando -> completo { Cargando("Cargando tus pagos…") }
                e.error != null -> completo { ErrorConReintento(e.error ?: "", viewModel::cargar) }
                e.pagos.isEmpty() -> completo { XochiDice("Todavía no tienes pagos registrados.", tamano = 80.dp) }
                else -> {
                    completo("total") { Text("Total pagado: ${pesos(e.totalPagado)}", color = ColoresPhysio.Texto, fontWeight = FontWeight.SemiBold) }
                    items(e.pagos, key = { it.id }) { p ->
                        TarjetaSuave {
                            DetallePago(p)
                            BotonPildora("Descargar recibo", { viewModel.recibo(p) }, Modifier.fillMaxWidth(), icono = Iconos.Descargar, compacta = true)
                        }
                    }
                }
            }
        }
    }
}
