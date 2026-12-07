package com.terapid.physiogestion.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.terapid.physiogestion.datos.CajaRepositorio
import com.terapid.physiogestion.datos.ClinicaRepositorio
import com.terapid.physiogestion.modelo.Cita
import com.terapid.physiogestion.modelo.CitaPorCobrar
import com.terapid.physiogestion.modelo.CobroSolicitud
import com.terapid.physiogestion.modelo.ConceptoSolicitud
import com.terapid.physiogestion.modelo.CorteCaja
import com.terapid.physiogestion.modelo.MetodoPago
import com.terapid.physiogestion.modelo.PacienteResumen
import com.terapid.physiogestion.modelo.Pago
import com.terapid.physiogestion.modelo.PartePago
import com.terapid.physiogestion.modelo.PeriodoSeguimiento
import com.terapid.physiogestion.modelo.SeguimientoPeriodo
import com.terapid.physiogestion.modelo.ServicioClinica
import com.terapid.physiogestion.modelo.ServicioSolicitud
import com.terapid.physiogestion.modelo.centavosDe
import com.terapid.physiogestion.modelo.pesos
import com.terapid.physiogestion.modelo.textoDeCentavos
import com.terapid.physiogestion.plataforma.ahoraEnMilisegundos
import com.terapid.physiogestion.plataforma.claveDelDia
import com.terapid.physiogestion.plataforma.exportarArchivo
import com.terapid.physiogestion.servicio.ReglasAgenda
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/*
 * VIEWMODELS de la versión 1.8: caja de recepción, nuevo cobro, «Mis pagos» del
 * paciente y seguimiento por periodo.
 */

private fun ViewModel.probar(alFallar: (String) -> Unit, bloque: suspend () -> Unit): Job =
    viewModelScope.launch {
        try {
            bloque()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            alFallar(mensajeDe(e))
        }
    }

private fun hoy(): String = claveDelDia(ahoraEnMilisegundos())

/** Descarga el recibo y lo guarda o comparte según la plataforma. Devuelve qué pasó. */
internal suspend fun guardarRecibo(caja: CajaRepositorio, pago: Pago, propio: Boolean): String =
    exportarArchivo("recibo-${pago.folio}.txt", caja.recibo(pago.id, propio), "text/plain")

// =========================================================================== CAJA (recepción y administración)

enum class PestanaCaja(val etiqueta: String) { POR_COBRAR("Por cobrar"), COBROS("Cobros"), CORTE("Corte del día"), PRECIOS("Precios") }

/** Servicio que se está editando en «Precios» (id null = nuevo). */
data class ServicioEditable(val id: Int?, val nombre: String, val precio: String, val activo: Boolean = true)

data class CajaUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val pestana: PestanaCaja = PestanaCaja.POR_COBRAR,
    val hoy: String = "",
    val fecha: String = "",
    val porCobrar: List<CitaPorCobrar> = emptyList(),
    val pagos: List<Pago> = emptyList(),
    val corte: CorteCaja? = null,
    val servicios: List<ServicioClinica> = emptyList(),
    val busqueda: String = "",
    val encontrados: List<Pago>? = null,
    /** Cobro que se está por cancelar (diálogo). */
    val cancelando: Pago? = null,
    val motivo: String = "",
    val errorCancelar: String? = null,
    val viendo: Pago? = null,
    val editando: ServicioEditable? = null,
    val errorServicio: String? = null,
    val aviso: String? = null,
    val puedeEditarPrecios: Boolean = false,
) {
    val esHoy: Boolean get() = fecha == hoy
}

class CajaViewModel(
    private val caja: CajaRepositorio,
    val puedeEditarPrecios: Boolean,
) : ViewModel() {
    private val _estado = MutableStateFlow(CajaUiState(hoy = hoy(), fecha = hoy(), puedeEditarPrecios = puedeEditarPrecios))
    val estado: StateFlow<CajaUiState> = _estado.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        // «Hoy» lo decide el servidor (hora de la clínica), por si el teléfono tiene otra zona horaria.
        val fecha = _estado.value.fecha.takeIf { it != _estado.value.hoy }
        _estado.update { it.copy(cargando = it.corte == null, error = null) }
        probar({ m -> _estado.update { it.copy(cargando = false, error = m) } }) {
            val porCobrar = caja.porCobrar(fecha)
            val corte = caja.corte(fecha)
            val servicios = caja.servicios(todos = puedeEditarPrecios)
            _estado.update { it.copy(cargando = false, porCobrar = porCobrar, corte = corte, pagos = corte.pagos, servicios = servicios) }
        }
    }

    fun elegirPestana(p: PestanaCaja) = _estado.update { it.copy(pestana = p, aviso = null) }

    /** Cambia de día (cobros y corte de otro día). */
    fun moverDia(dias: Int) {
        val nueva = ReglasAgenda.sumarDias(_estado.value.fecha, dias)
        if (nueva > _estado.value.hoy) return
        _estado.update { it.copy(fecha = nueva, corte = null) }
        cargar()
    }

    fun buscar(texto: String) {
        _estado.update { it.copy(busqueda = texto.take(40), encontrados = if (texto.isBlank()) null else it.encontrados) }
        if (texto.trim().length < 2) return
        probar({ m -> _estado.update { it.copy(aviso = m) } }) {
            val r = caja.buscarPagos(texto)
            _estado.update { if (it.busqueda == texto) it.copy(encontrados = r) else it }
        }
    }

    fun ver(p: Pago?) = _estado.update { it.copy(viendo = p, aviso = null) }

    fun recibo(p: Pago) {
        probar({ m -> _estado.update { it.copy(aviso = m) } }) {
            val r = guardarRecibo(caja, p, propio = false)
            _estado.update { it.copy(aviso = r) }
        }
    }

    // ---- Cancelar
    fun pedirCancelar(p: Pago) = _estado.update { it.copy(cancelando = p, motivo = "", errorCancelar = null, viendo = null) }
    fun cambiarMotivo(t: String) = _estado.update { it.copy(motivo = t.take(200)) }
    fun cerrarCancelar() = _estado.update { it.copy(cancelando = null) }
    fun cancelar() {
        val p = _estado.value.cancelando ?: return
        val motivo = _estado.value.motivo.trim()
        if (motivo.length < 5) {
            _estado.update { it.copy(errorCancelar = "Escribe por qué se cancela (mínimo 5 letras).") }
            return
        }
        probar({ m -> _estado.update { it.copy(errorCancelar = m) } }) {
            caja.cancelar(p.id, motivo)
            _estado.update { it.copy(cancelando = null, aviso = "Se canceló el cobro ${p.folio}.") }
            cargar()
        }
    }

    // ---- Precios (solo administración)
    fun editar(s: ServicioClinica?) = _estado.update {
        it.copy(editando = s?.let { v -> ServicioEditable(v.id, v.nombre, textoDeCentavos(v.precio), v.activo) } ?: ServicioEditable(null, "", ""), errorServicio = null)
    }
    fun cambiarEdicion(e: ServicioEditable) = _estado.update { it.copy(editando = e) }
    fun cerrarEdicion() = _estado.update { it.copy(editando = null) }
    fun guardarServicio() {
        val e = _estado.value.editando ?: return
        val precio = centavosDe(e.precio)
        if (e.nombre.trim().length < 3) return _estado.update { it.copy(errorServicio = "Escribe el nombre del servicio.") }
        if (precio == null) return _estado.update { it.copy(errorServicio = "Escribe el precio, por ejemplo 550 o 550.50.") }
        probar({ m -> _estado.update { it.copy(errorServicio = m) } }) {
            caja.guardarServicio(e.id, ServicioSolicitud(e.nombre.trim(), precio, activo = e.activo))
            _estado.update { it.copy(editando = null, aviso = "Precio guardado.") }
            cargar()
        }
    }
}

// =========================================================================== NUEVO COBRO

data class RenglonCobro(val clave: Int, val servicioId: Int?, val descripcion: String, val cantidad: Int, val precio: Long) {
    val importe: Long get() = precio * cantidad
}

/** Una forma de pago mientras se llena (los montos como texto, como los escribe recepción). */
data class ParteEditable(
    val clave: Int,
    val metodo: MetodoPago = MetodoPago.EFECTIVO,
    val monto: String = "",
    val recibido: String = "",
    val ultimos4: String = "",
    val autorizacion: String = "",
    val meses: Int? = null,
    val referencia: String = "",
    val institucion: String = "",
    val terminal: String = "",
) {
    val montoCentavos: Long get() = centavosDe(monto) ?: 0
    val recibidoCentavos: Long? get() = centavosDe(recibido)
    val cambio: Long get() = if (metodo == MetodoPago.EFECTIVO) ((recibidoCentavos ?: montoCentavos) - montoCentavos).coerceAtLeast(0) else 0

    fun aParte() = PartePago(
        metodo = metodo,
        monto = montoCentavos,
        recibido = if (metodo == MetodoPago.EFECTIVO) recibidoCentavos ?: montoCentavos else null,
        ultimos4 = ultimos4.trim().takeIf { metodo.esTarjeta && it.isNotEmpty() },
        autorizacion = autorizacion.trim().takeIf { metodo.esTarjeta && it.isNotEmpty() },
        meses = meses.takeIf { metodo == MetodoPago.TARJETA_CREDITO },
        referencia = referencia.trim().takeIf { metodo.etiquetaReferencia != null && it.isNotEmpty() },
        institucion = institucion.trim().takeIf { metodo.etiquetaInstitucion != null && it.isNotEmpty() },
        terminal = terminal.trim().takeIf { metodo.esTarjeta && it.isNotEmpty() },
    )
}

data class NuevoCobroUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val servicios: List<ServicioClinica> = emptyList(),
    val pacientes: List<PacienteResumen> = emptyList(),
    val cita: Cita? = null,
    val pacienteId: Int? = null,
    val nombre: String = "",
    val busqueda: String = "",
    val renglones: List<RenglonCobro> = emptyList(),
    val otroDescripcion: String = "",
    val otroPrecio: String = "",
    val conDescuento: Boolean = false,
    val descuento: String = "",
    val motivoDescuento: String = "",
    val partes: List<ParteEditable> = listOf(ParteEditable(0)),
    val requiereFactura: Boolean = false,
    val rfc: String = "",
    val nota: String = "",
    val aviso: String? = null,
    val enviando: Boolean = false,
    val pago: Pago? = null,
    val avisoRecibo: String? = null,
) {
    val subtotal: Long get() = renglones.sumOf { it.importe }
    val descuentoCentavos: Long get() = if (conDescuento) (centavosDe(descuento) ?: 0).coerceAtMost(subtotal) else 0
    val total: Long get() = subtotal - descuentoCentavos
    val pagado: Long get() = partes.sumOf { it.montoCentavos }
    val falta: Long get() = total - pagado
    val cambio: Long get() = partes.sumOf { it.cambio }

    /** Pacientes que coinciden con lo escrito (sin acentos, en cualquier orden). */
    val sugerencias: List<PacienteResumen>
        get() {
            val q = sinAcentos(busqueda)
            if (q.length < 2 || pacienteId != null) return emptyList()
            val palabras = q.split(' ').filter { it.isNotBlank() }
            return pacientes.filter { p -> palabras.all { sinAcentos(p.nombre).contains(it) } }.take(6)
        }

    /** Primer problema que impide cobrar, en palabras (null = listo). */
    val problema: String?
        get() = when {
            pacienteId == null && nombre.trim().length < 3 -> "Elige al paciente o escribe el nombre de quien paga."
            renglones.isEmpty() -> "Agrega al menos un servicio."
            conDescuento && descuentoCentavos > 0 && motivoDescuento.trim().length < 3 -> "Escribe el motivo del descuento."
            falta > 0 -> "Faltan ${pesos(falta)} por cubrir con las formas de pago."
            falta < 0 -> "Las formas de pago suman ${pesos(-falta)} de más."
            else -> partes.firstNotNullOfOrNull { problemaDe(it) }
                ?: if (requiereFactura && rfc.trim().length !in 12..13) "Escribe el RFC completo (12 o 13 caracteres)." else null
        }

    private fun problemaDe(p: ParteEditable): String? {
        val m = p.metodo
        return when {
            p.montoCentavos <= 0 && total > 0 -> "${m.nombre}: escribe el monto."
            m == MetodoPago.EFECTIVO && (p.recibidoCentavos ?: p.montoCentavos) < p.montoCentavos -> "Efectivo: lo recibido es menos de lo que se cobra."
            m.esTarjeta && !Regex("^\\d{4}$").matches(p.ultimos4.trim()) -> "${m.nombre}: escribe los últimos 4 dígitos de la tarjeta."
            m.esTarjeta && p.autorizacion.trim().length !in 4..12 -> "${m.nombre}: escribe el número de autorización del voucher."
            m.etiquetaReferencia != null && p.referencia.trim().length < 3 -> "${m.nombre}: escribe ${m.etiquetaReferencia!!.lowercase()}."
            m.etiquetaInstitucion != null && !m.etiquetaInstitucion!!.contains("opcional") && p.institucion.trim().length < 2 ->
                "${m.nombre}: escribe ${m.etiquetaInstitucion!!.substringBefore(" (").lowercase()}."
            else -> null
        }
    }
}

class NuevoCobroViewModel(
    private val caja: CajaRepositorio,
    private val clinica: ClinicaRepositorio,
    private val citaId: Int?,
) : ViewModel() {
    private val _estado = MutableStateFlow(NuevoCobroUiState())
    val estado: StateFlow<NuevoCobroUiState> = _estado.asStateFlow()
    private var siguienteClave = 1

    init {
        cargar()
    }

    fun cargar() {
        _estado.update { it.copy(cargando = true, error = null) }
        probar({ m -> _estado.update { it.copy(cargando = false, error = m) } }) {
            val servicios = caja.servicios()
            val pacientes = runCatching { clinica.pacientes() }.getOrDefault(emptyList())
            // La cita se busca en «hoy» de la clínica y, si el teléfono tiene otra zona horaria, en su «hoy».
            val pendiente = citaId?.let { id ->
                caja.porCobrar().firstOrNull { it.cita.id == id } ?: caja.porCobrar(hoy()).firstOrNull { it.cita.id == id }
            }
            _estado.update { e ->
                var nuevo = e.copy(cargando = false, servicios = servicios, pacientes = pacientes)
                if (pendiente != null) {
                    val c = pendiente.cita
                    nuevo = nuevo.copy(cita = c, pacienteId = c.pacienteId, nombre = c.paciente)
                    val sv = servicios.firstOrNull { it.id == pendiente.servicioId }
                    if (sv != null) nuevo = nuevo.copy(renglones = listOf(RenglonCobro(siguienteClave++, sv.id, sv.nombre, 1, sv.precio)))
                }
                nuevo.conMontoAutomatico()
            }
        }
    }

    // ---- Quién paga
    fun buscarPaciente(t: String) = _estado.update { it.copy(busqueda = t.take(60), nombre = t.take(80), pacienteId = null) }
    fun elegirPaciente(p: PacienteResumen) = _estado.update { it.copy(pacienteId = p.pacienteId, nombre = p.nombre, busqueda = p.nombre) }
    fun quitarPaciente() = _estado.update { if (it.cita != null) it else it.copy(pacienteId = null, nombre = "", busqueda = "") }

    // ---- Qué se cobra
    fun agregar(s: ServicioClinica) = _estado.update { e ->
        val ya = e.renglones.firstOrNull { it.servicioId == s.id }
        val renglones = if (ya != null) e.renglones.map { if (it.clave == ya.clave) it.copy(cantidad = (it.cantidad + 1).coerceAtMost(20)) else it }
        else e.renglones + RenglonCobro(siguienteClave++, s.id, s.nombre, 1, s.precio)
        e.copy(renglones = renglones, aviso = null).conMontoAutomatico()
    }

    fun cambiarCantidad(clave: Int, delta: Int) = _estado.update { e ->
        e.copy(renglones = e.renglones.mapNotNull { r -> if (r.clave != clave) r else r.copy(cantidad = r.cantidad + delta).takeIf { it.cantidad > 0 } }).conMontoAutomatico()
    }

    fun cambiarOtro(descripcion: String = _estado.value.otroDescripcion, precio: String = _estado.value.otroPrecio) =
        _estado.update { it.copy(otroDescripcion = descripcion.take(80), otroPrecio = precio.take(12)) }

    fun agregarOtro() {
        val e = _estado.value
        val precio = centavosDe(e.otroPrecio)
        if (e.otroDescripcion.trim().length < 2 || precio == null) {
            _estado.update { it.copy(aviso = "Escribe qué es y cuánto cuesta (por ejemplo, «Faja lumbar» y 350).") }
            return
        }
        _estado.update {
            it.copy(renglones = it.renglones + RenglonCobro(siguienteClave++, null, e.otroDescripcion.trim(), 1, precio), otroDescripcion = "", otroPrecio = "", aviso = null)
                .conMontoAutomatico()
        }
    }

    // ---- Descuento
    fun alternarDescuento() = _estado.update { it.copy(conDescuento = !it.conDescuento).conMontoAutomatico() }
    fun cambiarDescuento(monto: String = _estado.value.descuento, motivo: String = _estado.value.motivoDescuento) =
        _estado.update { it.copy(descuento = monto.take(12), motivoDescuento = motivo.take(120)).conMontoAutomatico() }

    /** Descuento en porcentaje (10 %, 15 %…). */
    fun descuentoPorcentaje(pct: Int) = _estado.update {
        it.copy(conDescuento = true, descuento = textoDeCentavos(it.subtotal * pct / 100), motivoDescuento = it.motivoDescuento.ifBlank { "Descuento del $pct %" })
            .conMontoAutomatico()
    }

    // ---- Cómo pagó
    fun cambiarParte(p: ParteEditable) = _estado.update { e ->
        val partes = e.partes.map { if (it.clave == p.clave) p else it }
        e.copy(partes = partes, aviso = null).let { if (partes.size == 1) it.conMontoAutomatico() else it }
    }

    fun elegirMetodo(clave: Int, m: MetodoPago) = _estado.update { e ->
        e.copy(partes = e.partes.map { if (it.clave == clave) ParteEditable(it.clave, m, it.monto) else it }, aviso = null).conMontoAutomatico()
    }

    /** Dividir el pago: otra forma de pago por lo que falta. */
    fun dividir() = _estado.update { e ->
        if (e.partes.size >= 4) return@update e
        val falta = e.falta.coerceAtLeast(0)
        val usados = e.partes.map { it.metodo }.toSet()
        val metodo = listOf(MetodoPago.TARJETA_DEBITO, MetodoPago.TARJETA_CREDITO, MetodoPago.TRANSFERENCIA, MetodoPago.EFECTIVO).first { it !in usados }
        e.copy(partes = e.partes + ParteEditable(siguienteClave++, metodo, if (falta > 0) textoDeCentavos(falta) else ""))
    }

    fun quitarParte(clave: Int) = _estado.update { e ->
        if (e.partes.size <= 1) e else e.copy(partes = e.partes.filterNot { it.clave == clave }).conMontoAutomatico()
    }

    fun cambiarFactura(requiere: Boolean = _estado.value.requiereFactura, rfc: String = _estado.value.rfc) =
        _estado.update { it.copy(requiereFactura = requiere, rfc = rfc.uppercase().filter { c -> c.isLetterOrDigit() || c == '&' || c == 'Ñ' }.take(13)) }

    fun cambiarNota(t: String) = _estado.update { it.copy(nota = t.take(200)) }

    // ---- Cobrar
    fun cobrar() {
        val e = _estado.value
        if (e.enviando || e.pago != null) return
        e.problema?.let { p -> return _estado.update { it.copy(aviso = p) } }
        _estado.update { it.copy(enviando = true, aviso = null) }
        probar({ m -> _estado.update { it.copy(enviando = false, aviso = m) } }) {
            val pago = caja.cobrar(
                CobroSolicitud(
                    pacienteId = e.pacienteId,
                    paciente = if (e.pacienteId == null) e.nombre.trim() else null,
                    citaId = e.cita?.id,
                    conceptos = e.renglones.map { ConceptoSolicitud(it.servicioId, if (it.servicioId == null) it.descripcion else null, it.cantidad, if (it.servicioId == null) it.precio else null) },
                    descuento = e.descuentoCentavos,
                    motivoDescuento = e.motivoDescuento.trim().takeIf { e.descuentoCentavos > 0 },
                    partes = e.partes.map { it.aParte() },
                    requiereFactura = e.requiereFactura,
                    rfc = e.rfc.trim().takeIf { e.requiereFactura },
                    nota = e.nota.trim().takeIf { it.isNotEmpty() },
                )
            )
            _estado.update { it.copy(enviando = false, pago = pago) }
        }
    }

    fun recibo() {
        val p = _estado.value.pago ?: return
        probar({ m -> _estado.update { it.copy(avisoRecibo = m) } }) {
            val r = guardarRecibo(caja, p, propio = false)
            _estado.update { it.copy(avisoRecibo = r) }
        }
    }

    /** Con una sola forma de pago, su monto siempre es el total (recepción no tiene que escribirlo). */
    private fun NuevoCobroUiState.conMontoAutomatico(): NuevoCobroUiState =
        if (partes.size == 1) copy(partes = listOf(partes[0].copy(monto = textoDeCentavos(total)))) else this
}

// =========================================================================== MIS PAGOS (paciente)

data class MisPagosUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val pagos: List<Pago> = emptyList(),
    val aviso: String? = null,
) {
    val totalPagado: Long get() = pagos.filterNot { it.cancelado }.sumOf { it.total }
}

class MisPagosViewModel(private val caja: CajaRepositorio) : ViewModel() {
    private val _estado = MutableStateFlow(MisPagosUiState())
    val estado: StateFlow<MisPagosUiState> = _estado.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        _estado.update { it.copy(cargando = it.pagos.isEmpty(), error = null) }
        probar({ m -> _estado.update { it.copy(cargando = false, error = m) } }) {
            val pagos = caja.misPagos()
            _estado.update { it.copy(cargando = false, pagos = pagos) }
        }
    }

    fun recibo(p: Pago) {
        probar({ m -> _estado.update { it.copy(aviso = m) } }) {
            val r = guardarRecibo(caja, p, propio = true)
            _estado.update { it.copy(aviso = r) }
        }
    }
}

// =========================================================================== SEGUIMIENTO POR PERIODO

data class SeguimientoPeriodoUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val periodo: PeriodoSeguimiento = PeriodoSeguimiento.MES,
    val fecha: String? = null,
    val datos: SeguimientoPeriodo? = null,
)

/** [pacienteId] null = el seguimiento del propio paciente. */
class SeguimientoPeriodoViewModel(
    private val caja: CajaRepositorio,
    private val pacienteId: Int?,
) : ViewModel() {
    private val _estado = MutableStateFlow(SeguimientoPeriodoUiState())
    val estado: StateFlow<SeguimientoPeriodoUiState> = _estado.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        val e = _estado.value
        _estado.update { it.copy(cargando = true, error = null) }
        probar({ m -> _estado.update { it.copy(cargando = false, error = m) } }) {
            val d = caja.seguimiento(pacienteId, e.periodo, e.fecha)
            _estado.update { it.copy(cargando = false, datos = d, fecha = d.fecha) }
        }
    }

    fun elegirPeriodo(p: PeriodoSeguimiento) {
        if (p == _estado.value.periodo) return
        _estado.update { it.copy(periodo = p) }
        cargar()
    }

    fun anterior() {
        val d = _estado.value.datos ?: return
        _estado.update { it.copy(fecha = d.anterior) }
        cargar()
    }

    fun siguiente() {
        val s = _estado.value.datos?.siguiente ?: return
        _estado.update { it.copy(fecha = s) }
        cargar()
    }

    /** Ver un día de la gráfica (desde la semana o el mes) o un mes (desde el año). */
    fun abrir(clave: String) {
        val p = _estado.value.periodo
        val (periodo, fecha) = when (p) {
            PeriodoSeguimiento.SEMANA, PeriodoSeguimiento.MES -> PeriodoSeguimiento.DIA to clave
            PeriodoSeguimiento.ANIO -> PeriodoSeguimiento.MES to "$clave-01"
            PeriodoSeguimiento.DIA -> return
        }
        _estado.update { it.copy(periodo = periodo, fecha = fecha) }
        cargar()
    }
}
