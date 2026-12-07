package com.terapid.physiogestion.servicios

import com.terapid.physiogestion.datos.AlmacenDocumentos
import com.terapid.physiogestion.datos.AlmacenEnMemoria
import com.terapid.physiogestion.datos.Coleccion
import com.terapid.physiogestion.modelos.CitaPorCobrar
import com.terapid.physiogestion.modelos.CobroSolicitud
import com.terapid.physiogestion.modelos.ConceptoCobro
import com.terapid.physiogestion.modelos.CorteCaja
import com.terapid.physiogestion.modelos.EstadoCita
import com.terapid.physiogestion.modelos.EstadoPago
import com.terapid.physiogestion.modelos.MetodoPago
import com.terapid.physiogestion.modelos.Pago
import com.terapid.physiogestion.modelos.PartePago
import com.terapid.physiogestion.modelos.Rol
import com.terapid.physiogestion.modelos.ServicioClinica
import com.terapid.physiogestion.modelos.ServicioSolicitud
import com.terapid.physiogestion.modelos.TipoAviso
import com.terapid.physiogestion.modelos.TotalPorCobrador
import com.terapid.physiogestion.modelos.TotalPorMetodo
import com.terapid.physiogestion.modelos.UsuarioPublico
import com.terapid.physiogestion.plugins.AccesoDenegado
import com.terapid.physiogestion.plugins.Conflicto
import com.terapid.physiogestion.plugins.DatosNoProcesables
import io.ktor.server.plugins.NotFoundException
import kotlinx.serialization.json.Json
import java.text.Normalizer
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * CAJA DE RECEPCIÓN (a recepción es a quien le pagan).
 *
 *  - Lista de precios de los servicios (la edita administración).
 *  - Cobro con uno o varios métodos de pago, descuento con motivo, cambio en efectivo,
 *    meses sin intereses, factura (RFC) y liga con la cita que se está cobrando.
 *  - Recibo de texto para imprimir o mandar.
 *  - Corte de caja del día: total, por método y por persona, y cuánto efectivo debe haber.
 *  - Citas del día que todavía no se cobran.
 *
 * Los cobros con tarjeta se hacen en la terminal de la clínica; aquí se registra el
 * resultado (últimos 4 dígitos y autorización). Por seguridad se rechaza cualquier texto
 * que parezca el número completo de una tarjeta.
 */
class CajaServicio(
    private val clinica: ClinicaServicio,
    private val avisos: AvisosServicio,
    private val reloj: Clock = Clock.systemUTC(),
    almacen: AlmacenDocumentos = AlmacenEnMemoria(),
    json: Json = Json { ignoreUnknownKeys = true },
) {
    companion object {
        val MESES_PERMITIDOS = setOf(3, 6, 9, 12, 18, 24)
        /** $100,000.00 por renglón como máximo (evita ceros de más por error). */
        const val PRECIO_MAXIMO = 10_000_000L
        private val ES_MX: Locale = Locale.forLanguageTag("es-MX")
        private val RFC = Regex("^[A-ZÑ&]{3,4}\\d{6}[A-Z0-9]{3}$")
        private val TARJETA = Regex("\\d{13,19}")
        private val FECHA_RECIBO = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", ES_MX)

        /** Lista de precios inicial (la clínica la ajusta en Caja › Precios). */
        val SERVICIOS_INICIALES = listOf(
            ServicioClinica(1, "Valoración inicial", 70_000, 60),
            ServicioClinica(2, "Sesión de fisioterapia", 55_000, 50),
            ServicioClinica(3, "Sesión de rehabilitación deportiva", 65_000, 50),
            ServicioClinica(4, "Valoración de avance", 45_000, 30),
            ServicioClinica(5, "Electroterapia (complemento)", 25_000, 20),
            ServicioClinica(6, "Vendaje neuromuscular", 20_000, 15),
            ServicioClinica(7, "Paquete de 5 sesiones", 250_000),
            ServicioClinica(8, "Paquete de 10 sesiones", 480_000),
        )

        /** 65000 -> «$650.00». */
        fun pesos(centavos: Long): String {
            val signo = if (centavos < 0) "-" else ""
            val c = kotlin.math.abs(centavos)
            val enteros = (c / 100).toString().reversed().chunked(3).joinToString(",").reversed()
            return "$signo$$enteros.${(c % 100).toString().padStart(2, '0')}"
        }

        fun nombreMetodo(m: MetodoPago): String = when (m) {
            MetodoPago.EFECTIVO -> "Efectivo"
            MetodoPago.TARJETA_DEBITO -> "Tarjeta de débito"
            MetodoPago.TARJETA_CREDITO -> "Tarjeta de crédito"
            MetodoPago.TRANSFERENCIA -> "Transferencia SPEI"
            MetodoPago.DEPOSITO -> "Depósito"
            MetodoPago.PAGO_QR -> "Pago con QR"
            MetodoPago.LIGA_DE_PAGO -> "Liga de pago"
            MetodoPago.CHEQUE -> "Cheque"
            MetodoPago.VALE -> "Vale o tarjeta de regalo"
            MetodoPago.ASEGURADORA -> "Aseguradora o convenio"
            MetodoPago.CORTESIA -> "Cortesía"
        }

        /** true si el texto trae algo que parece un número de tarjeta completo (Luhn). */
        fun pareceTarjeta(texto: String?): Boolean {
            if (texto == null) return false
            val digitos = texto.replace(Regex("[\\s-]"), "")
            return TARJETA.findAll(digitos).any { luhn(it.value) }
        }

        private fun luhn(n: String): Boolean {
            var suma = 0
            n.reversed().forEachIndexed { i, ch ->
                var d = ch - '0'
                if (i % 2 == 1) {
                    d *= 2
                    if (d > 9) d -= 9
                }
                suma += d
            }
            return suma % 10 == 0
        }
    }

    private val colServicios = Coleccion(almacen, "servicios_clinica", ServicioClinica.serializer(), json) { it.id.toString() }
    private val colPagos = Coleccion(almacen, "pagos", Pago.serializer(), json) { it.id.toString() }
    private val servicios = ConcurrentHashMap<Int, ServicioClinica>().apply { colServicios.cargar(SERVICIOS_INICIALES).forEach { put(it.id, it) } }
    private val pagos = ConcurrentHashMap<Int, Pago>().apply { colPagos.cargar().forEach { put(it.id, it) } }
    private val siguientePago = AtomicInteger((pagos.keys.maxOrNull() ?: 0) + 1)
    private val siguienteServicio = AtomicInteger((servicios.keys.maxOrNull() ?: 0) + 1)

    private fun ahora(): LocalDateTime = LocalDateTime.now(reloj.withZone(ClinicaServicio.ZONA)).withNano(0)

    // ======================================================================= LISTA DE PRECIOS

    fun servicios(incluirInactivos: Boolean = false): List<ServicioClinica> =
        servicios.values.filter { incluirInactivos || it.activo }.sortedBy { it.id }

    fun nombreServicio(id: Int): String? = servicios[id]?.nombre

    fun crearServicio(s: ServicioSolicitud): ServicioClinica = guardarServicio(siguienteServicio.getAndIncrement(), s)

    fun editarServicio(id: Int, s: ServicioSolicitud): ServicioClinica {
        if (!servicios.containsKey(id)) throw NotFoundException("Ese servicio no existe.")
        return guardarServicio(id, s)
    }

    private fun guardarServicio(id: Int, s: ServicioSolicitud): ServicioClinica {
        val nombre = s.nombre.trim()
        if (nombre.length !in 3..60) throw DatosNoProcesables("El nombre del servicio debe tener de 3 a 60 caracteres.")
        if (s.precio !in 0..PRECIO_MAXIMO) throw DatosNoProcesables("El precio debe estar entre $0 y ${pesos(PRECIO_MAXIMO)}.")
        if (s.duracionMinutos != null && s.duracionMinutos !in 5..240) throw DatosNoProcesables("La duración va de 5 a 240 minutos.")
        if (servicios.values.any { it.id != id && it.activo && s.activo && it.nombre.equals(nombre, ignoreCase = true) }) {
            throw Conflicto("Ya hay un servicio con ese nombre.")
        }
        val sv = ServicioClinica(id, nombre, s.precio, s.duracionMinutos, s.activo)
        servicios[id] = sv
        colServicios.guardar(sv)
        return sv
    }

    // ======================================================================= COBRO

    @Synchronized
    fun cobrar(s: CobroSolicitud, quien: UsuarioPublico, avisar: Boolean = true): Pago {
        // ---- Quién paga y qué cita se cobra
        val cita = s.citaId?.let { clinica.citaONula(it) ?: throw NotFoundException("Esa cita no existe.") }
        if (cita != null) {
            if (cita.estado == EstadoCita.CANCELADA) throw DatosNoProcesables("Esa cita está cancelada; no se puede cobrar.")
            pagoDeCita(cita.id)?.let { throw Conflicto("Esa cita ya se cobró (recibo ${it.folio}).") }
        }
        val pacienteId = s.pacienteId ?: cita?.pacienteId
        val nombre = when {
            pacienteId != null -> runCatching { clinica.paciente(pacienteId).nombre }.getOrNull() ?: cita?.paciente
                ?: throw NotFoundException("Ese paciente no existe.")
            else -> (s.paciente ?: cita?.paciente)?.trim()?.takeIf { it.length in 3..80 }
                ?: throw DatosNoProcesables("Escribe el nombre de quien paga (de 3 a 80 caracteres).")
        }

        // ---- Conceptos
        if (s.conceptos.isEmpty()) throw DatosNoProcesables("Agrega al menos un servicio o concepto.")
        if (s.conceptos.size > 10) throw DatosNoProcesables("Un cobro lleva máximo 10 conceptos.")
        val conceptos = s.conceptos.map { c ->
            if (c.cantidad !in 1..20) throw DatosNoProcesables("La cantidad va de 1 a 20.")
            val servicio = c.servicioId?.let { id -> servicios[id]?.takeIf { it.activo } ?: throw DatosNoProcesables("Ese servicio ya no está en la lista de precios.") }
            val descripcion = (c.descripcion?.trim()?.takeIf { it.isNotEmpty() } ?: servicio?.nombre)
                ?.takeIf { it.length in 2..80 } ?: throw DatosNoProcesables("Cada concepto necesita una descripción de 2 a 80 caracteres.")
            val precio = c.precioUnitario ?: servicio?.precio ?: throw DatosNoProcesables("Indica el precio de «$descripcion».")
            if (precio !in 0..PRECIO_MAXIMO) throw DatosNoProcesables("El precio de «$descripcion» no es válido.")
            ConceptoCobro(servicio?.id, descripcion, c.cantidad, precio, precio * c.cantidad)
        }
        val subtotal = conceptos.sumOf { it.importe }

        // ---- Descuento
        if (s.descuento !in 0..subtotal) throw DatosNoProcesables("El descuento no puede ser mayor que el subtotal (${pesos(subtotal)}).")
        val motivoDescuento = s.motivoDescuento?.trim()?.takeIf { it.isNotEmpty() }
        if (s.descuento > 0 && (motivoDescuento == null || motivoDescuento.length !in 3..120)) {
            throw DatosNoProcesables("Escribe el motivo del descuento (de 3 a 120 caracteres).")
        }
        val total = subtotal - s.descuento

        // ---- Formas de pago
        val partes = validarPartes(s.partes, total)
        val cambio = partes.sumOf { it.cambio ?: 0 }

        // ---- Factura y nota
        val rfc = s.rfc?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
        if (s.requiereFactura && (rfc == null || !RFC.matches(rfc))) throw DatosNoProcesables("El RFC no es válido (por ejemplo, GOVP800101AB1).")
        val nota = s.nota?.trim()?.takeIf { it.isNotEmpty() }
        if (nota != null && nota.length > 200) throw DatosNoProcesables("La nota puede tener máximo 200 caracteres.")
        if (pareceTarjeta(nota) || pareceTarjeta(motivoDescuento)) throw DatosNoProcesables(MENSAJE_TARJETA)

        val id = siguientePago.getAndIncrement()
        val pago = Pago(
            id = id,
            folio = "F-" + id.toString().padStart(6, '0'),
            fecha = ahora().toString(),
            creado = reloj.millis(),
            pacienteId = pacienteId,
            paciente = nombre,
            citaId = cita?.id,
            conceptos = conceptos,
            subtotal = subtotal,
            descuento = s.descuento,
            motivoDescuento = motivoDescuento,
            total = total,
            partes = partes,
            cambio = cambio,
            cobradoPorId = quien.id,
            cobradoPor = quien.nombre,
            requiereFactura = s.requiereFactura,
            rfc = if (s.requiereFactura) rfc else null,
            nota = nota,
        )
        guardar(pago)
        if (avisar) avisos.cuentaDe(pacienteId)?.let {
            avisos.aviso(
                it, TipoAviso.PAGO, "Recibimos tu pago",
                "Recibo ${pago.folio} por ${pesos(total)} (${partes.joinToString(" + ") { p -> nombreMetodo(p.metodo).lowercase() }}). ¡Gracias!",
                pacienteId, cita?.id,
            )
        }
        return pago
    }

    private val MENSAJE_TARJETA = "Por seguridad no se guarda el número completo de una tarjeta: escribe solo los últimos 4 dígitos."

    private fun validarPartes(partes: List<PartePago>, total: Long): List<PartePago> {
        if (partes.isEmpty()) throw DatosNoProcesables("Elige cómo pagó el paciente.")
        if (partes.size > 4) throw DatosNoProcesables("Un cobro se puede dividir en máximo 4 formas de pago.")
        if (partes.count { it.metodo == MetodoPago.EFECTIVO } > 1) throw DatosNoProcesables("Junta todo el efectivo en una sola parte.")
        val limpias = partes.map { p ->
            fun texto(v: String?) = v?.trim()?.takeIf { it.isNotEmpty() }
            val referencia = texto(p.referencia)
            val institucion = texto(p.institucion)
            val terminal = texto(p.terminal)
            val autorizacion = texto(p.autorizacion)?.uppercase()
            listOf(referencia, institucion, terminal, autorizacion).forEach { if (pareceTarjeta(it)) throw DatosNoProcesables(MENSAJE_TARJETA) }
            if (p.monto < 0 || (p.monto == 0L && total > 0)) throw DatosNoProcesables("Cada forma de pago debe tener un monto mayor a $0.")
            val nombre = nombreMetodo(p.metodo)
            fun exigir(valor: String?, que: String, rango: IntRange = 4..40): String {
                if (valor == null || valor.length !in rango) throw DatosNoProcesables("$nombre: escribe $que (de ${rango.first} a ${rango.last} caracteres).")
                return valor
            }
            when (p.metodo) {
                MetodoPago.EFECTIVO -> {
                    val recibido = p.recibido ?: p.monto
                    if (recibido < p.monto) throw DatosNoProcesables("Efectivo: lo recibido (${pesos(recibido)}) es menos de lo que se cobra (${pesos(p.monto)}).")
                    if (recibido > p.monto + 2_000_000) throw DatosNoProcesables("Efectivo: revisa lo recibido; el cambio sería de más de $20,000.")
                    PartePago(p.metodo, p.monto, recibido = recibido, cambio = recibido - p.monto)
                }
                MetodoPago.TARJETA_DEBITO, MetodoPago.TARJETA_CREDITO -> {
                    val ultimos = texto(p.ultimos4)
                    if (ultimos == null || !Regex("^\\d{4}$").matches(ultimos)) throw DatosNoProcesables("$nombre: escribe los últimos 4 dígitos de la tarjeta.")
                    if (autorizacion == null || !Regex("^[A-Z0-9]{4,12}$").matches(autorizacion)) {
                        throw DatosNoProcesables("$nombre: escribe el número de autorización del voucher (de 4 a 12 letras o números).")
                    }
                    val meses = p.meses?.takeIf { it > 1 }
                    if (meses != null && p.metodo == MetodoPago.TARJETA_DEBITO) throw DatosNoProcesables("Los meses sin intereses solo aplican con tarjeta de crédito.")
                    if (meses != null && meses !in MESES_PERMITIDOS) throw DatosNoProcesables("Meses sin intereses: elige 3, 6, 9, 12, 18 o 24.")
                    if (terminal != null && terminal.length > 40) throw DatosNoProcesables("El nombre de la terminal es muy largo.")
                    PartePago(p.metodo, p.monto, ultimos4 = ultimos, autorizacion = autorizacion, meses = meses, terminal = terminal)
                }
                MetodoPago.TRANSFERENCIA -> {
                    val clave = exigir(referencia, "la clave de rastreo o referencia", 6..30)
                    PartePago(p.metodo, p.monto, referencia = clave, institucion = institucion?.take(40))
                }
                MetodoPago.DEPOSITO -> PartePago(p.metodo, p.monto, referencia = exigir(referencia, "el folio del comprobante"), institucion = institucion?.take(40))
                MetodoPago.PAGO_QR, MetodoPago.LIGA_DE_PAGO -> PartePago(
                    p.metodo, p.monto,
                    referencia = exigir(referencia, "la referencia o el número de operación"),
                    institucion = exigir(institucion, "el proveedor (CoDi, DiMo, Mercado Pago, Clip…)", 2..40),
                )
                MetodoPago.CHEQUE -> PartePago(
                    p.metodo, p.monto,
                    referencia = exigir(referencia, "el número de cheque", 3..20),
                    institucion = exigir(institucion, "el banco", 2..40),
                )
                MetodoPago.VALE -> PartePago(p.metodo, p.monto, referencia = exigir(referencia, "el folio del vale", 3..30))
                MetodoPago.ASEGURADORA -> PartePago(
                    p.metodo, p.monto,
                    referencia = exigir(referencia, "la póliza o el número de autorización", 3..40),
                    institucion = exigir(institucion, "la aseguradora o empresa", 2..60),
                )
                MetodoPago.CORTESIA -> PartePago(p.metodo, p.monto, referencia = exigir(referencia, "el motivo de la cortesía", 3..120))
            }
        }
        val suma = limpias.sumOf { it.monto }
        if (suma != total) {
            throw DatosNoProcesables(
                if (suma < total) "Faltan ${pesos(total - suma)}: las formas de pago suman ${pesos(suma)} y el total es ${pesos(total)}."
                else "Sobran ${pesos(suma - total)}: las formas de pago suman ${pesos(suma)} y el total es ${pesos(total)}."
            )
        }
        return limpias
    }

    /** Cancela un cobro (se queda en el historial como CANCELADO). Recepción solo los del día. */
    @Synchronized
    fun cancelar(id: Int, motivo: String, quien: UsuarioPublico): Pago {
        val p = pago(id)
        if (p.estado == EstadoPago.CANCELADO) throw Conflicto("Ese cobro ya estaba cancelado.")
        val texto = motivo.trim()
        if (texto.length !in 5..200) throw DatosNoProcesables("Escribe por qué se cancela (de 5 a 200 caracteres).")
        if (quien.rol == Rol.RECEPCIONISTA && !p.fecha.startsWith(clinica.hoy().toString())) {
            throw AccesoDenegado("Recepción solo puede cancelar cobros del mismo día; pide a administración que lo cancele.")
        }
        val cancelado = p.copy(estado = EstadoPago.CANCELADO, motivoCancelacion = texto, canceladoPor = quien.nombre, canceladoEn = reloj.millis())
        guardar(cancelado)
        avisos.cuentaDe(p.pacienteId)?.let {
            avisos.aviso(it, TipoAviso.PAGO, "Se canceló un pago", "El recibo ${p.folio} por ${pesos(p.total)} quedó cancelado. Motivo: $texto", p.pacienteId, p.citaId)
        }
        return cancelado
    }

    // ======================================================================= CONSULTAS

    fun pago(id: Int): Pago = pagos[id] ?: throw NotFoundException("Ese cobro no existe.")

    fun descripcionPago(id: Int): String? = pagos[id]?.let { "el cobro ${it.folio} de ${it.paciente} (${pesos(it.total)})" }

    /** El cobro que hizo esa persona en ese momento (para la bitácora). */
    fun cobroDe(usuarioId: Int?, momento: Long): String? = pagos.values
        .filter { it.cobradoPorId == usuarioId && kotlin.math.abs(it.creado - momento) <= 5_000 }
        .minByOrNull { kotlin.math.abs(it.creado - momento) }
        ?.let { descripcionPago(it.id) }

    fun pagoDeCita(citaId: Int): Pago? = pagos.values.firstOrNull { it.citaId == citaId && it.estado == EstadoPago.PAGADO }

    /** Cobros de un día (más recientes primero); opcionalmente de un paciente. */
    fun pagosDelDia(fecha: LocalDate, pacienteId: Int? = null): List<Pago> =
        pagos.values.filter { it.fecha.startsWith(fecha.toString()) && (pacienteId == null || it.pacienteId == pacienteId) }
            .sortedByDescending { it.id }

    /** Todos los cobros de un paciente (para él y para recepción). */
    fun pagosDe(pacienteId: Int): List<Pago> = pagos.values.filter { it.pacienteId == pacienteId }.sortedWith(compareByDescending<Pago> { it.fecha }.thenByDescending { it.id })

    /** Búsqueda por folio o por nombre (sin importar acentos). */
    fun buscar(texto: String, limite: Int = 50): List<Pago> {
        val q = sinAcentos(texto.trim())
        if (q.isEmpty()) return emptyList()
        val palabras = q.split(' ').filter { it.isNotBlank() }
        return pagos.values.filter { p ->
            val donde = sinAcentos("${p.folio} ${p.paciente}")
            palabras.all { donde.contains(it) }
        }.sortedWith(compareByDescending<Pago> { it.fecha }.thenByDescending { it.id }).take(limite)
    }

    fun corte(fecha: LocalDate): CorteCaja {
        val delDia = pagosDelDia(fecha)
        val validos = delDia.filter { it.estado == EstadoPago.PAGADO }
        val partes = validos.flatMap { it.partes }
        return CorteCaja(
            fecha = fecha.toString(),
            operaciones = validos.size,
            cancelados = delDia.size - validos.size,
            total = validos.sumOf { it.total },
            efectivoEsperado = partes.filter { it.metodo == MetodoPago.EFECTIVO }.sumOf { it.monto },
            tarjetas = partes.filter { it.metodo == MetodoPago.TARJETA_DEBITO || it.metodo == MetodoPago.TARJETA_CREDITO }.sumOf { it.monto },
            porMetodo = partes.groupBy { it.metodo }.map { (m, ps) -> TotalPorMetodo(m, ps.size, ps.sumOf { it.monto }) }.sortedByDescending { it.total },
            porCobrador = validos.groupBy { it.cobradoPor }.map { (n, ps) -> TotalPorCobrador(n, ps.size, ps.sumOf { it.total }) }.sortedByDescending { it.total },
            pagos = delDia,
        )
    }

    /** Citas del día (no canceladas ni «no asistió») que todavía no se cobran, con el precio sugerido. */
    fun porCobrar(fecha: LocalDate): List<CitaPorCobrar> =
        clinica.citasDelDia(fecha)
            .filter { it.estado != EstadoCita.CANCELADA && it.estado != EstadoCita.NO_ASISTIO && pagoDeCita(it.id) == null }
            .map { c ->
                val sv = servicioPara(c.motivo)
                CitaPorCobrar(c, sv?.id, sv?.nombre, sv?.precio ?: 0)
            }

    /** El servicio que corresponde al motivo de la cita («Valoración inicial» -> Valoración inicial). */
    fun servicioPara(motivo: String): ServicioClinica? {
        val m = sinAcentos(motivo)
        val activos = servicios(false)
        return activos.firstOrNull { sinAcentos(it.nombre) == m }
            ?: activos.firstOrNull { m.contains("valoracion") && m.contains("inicial") && sinAcentos(it.nombre).contains("valoracion inicial") }
            ?: activos.firstOrNull { m.contains("valoracion") && sinAcentos(it.nombre).contains("valoracion de avance") }
            ?: activos.firstOrNull { m.contains("deport") && sinAcentos(it.nombre).contains("deport") }
            ?: activos.firstOrNull { sinAcentos(it.nombre) == "sesion de fisioterapia" }
            ?: activos.firstOrNull()
    }

    /** Recibo en texto (para imprimir, mandar por WhatsApp o guardar). */
    fun recibo(p: Pago): String = buildString {
        val fecha = runCatching { LocalDateTime.parse(p.fecha).format(FECHA_RECIBO) }.getOrDefault(p.fecha)
        appendLine("TERAPID · PhysioGestion")
        appendLine("Comprobante de pago (no es factura)")
        appendLine("========================================")
        appendLine("Recibo: ${p.folio}")
        appendLine("Fecha:  $fecha")
        appendLine("Paciente: ${p.paciente}")
        if (p.estado == EstadoPago.CANCELADO) appendLine("*** CANCELADO: ${p.motivoCancelacion} ***")
        appendLine("----------------------------------------")
        p.conceptos.forEach { c ->
            appendLine("${c.cantidad} x ${c.descripcion}")
            appendLine("      ${pesos(c.precioUnitario)} c/u".padEnd(28) + pesos(c.importe).padStart(12))
        }
        appendLine("----------------------------------------")
        appendLine("Subtotal".padEnd(28) + pesos(p.subtotal).padStart(12))
        if (p.descuento > 0) appendLine("Descuento (${p.motivoDescuento})".take(28).padEnd(28) + ("-" + pesos(p.descuento)).padStart(12))
        appendLine("TOTAL".padEnd(28) + pesos(p.total).padStart(12))
        appendLine("----------------------------------------")
        p.partes.forEach { parte ->
            val detalle = when (parte.metodo) {
                MetodoPago.EFECTIVO -> " (recibido ${pesos(parte.recibido ?: parte.monto)}, cambio ${pesos(parte.cambio ?: 0)})"
                MetodoPago.TARJETA_DEBITO, MetodoPago.TARJETA_CREDITO ->
                    " •••• ${parte.ultimos4} aut. ${parte.autorizacion}" + (parte.meses?.let { " a $it MSI" } ?: "")
                MetodoPago.CORTESIA -> " (${parte.referencia})"
                else -> listOfNotNull(parte.institucion, parte.referencia).joinToString(" ", prefix = " (", postfix = ")")
            }
            appendLine("${nombreMetodo(parte.metodo)}: ${pesos(parte.monto)}$detalle")
        }
        if (p.requiereFactura) appendLine("Factura solicitada · RFC ${p.rfc}")
        p.nota?.let { appendLine("Nota: $it") }
        appendLine("Atendió: ${p.cobradoPor}")
        appendLine("========================================")
        appendLine("¡Gracias por tu pago!")
    }

    private fun guardar(p: Pago) {
        pagos[p.id] = p
        colPagos.guardar(p)
    }

    // ======================================================================= DEMOSTRACIÓN

    fun hayPagos(): Boolean = pagos.isNotEmpty()

    /** Cobro de demostración con fecha en el pasado (sin aviso al paciente). */
    fun pagoDemo(s: CobroSolicitud, quien: UsuarioPublico, fecha: LocalDateTime): Pago {
        val p = cobrar(s, quien, avisar = false)
        val ajustado = p.copy(fecha = fecha.withNano(0).toString())
        guardar(ajustado)
        return ajustado
    }

    private fun sinAcentos(t: String): String =
        Normalizer.normalize(t.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace(Regex("\\s+"), " ").trim()
}
