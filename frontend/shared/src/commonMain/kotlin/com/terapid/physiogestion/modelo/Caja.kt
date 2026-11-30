package com.terapid.physiogestion.modelo

import kotlinx.serialization.Serializable

/*
 * CAJA DE RECEPCIÓN. Copia de backend/src/main/kotlin/modelos/Caja.kt.
 * Las cantidades van en centavos (65000 = $650.00).
 */

@Serializable
enum class MetodoPago(
    val nombre: String,
    /** Qué se le pide a recepción, en palabras. */
    val ayuda: String,
) {
    EFECTIVO("Efectivo", "Escribe cuánto te dio para calcular el cambio."),
    TARJETA_DEBITO("Débito", "Cóbralo en la terminal y copia del voucher los últimos 4 dígitos y la autorización."),
    TARJETA_CREDITO("Crédito", "Cóbralo en la terminal (si es a meses, elígelo ahí también) y copia los últimos 4 dígitos y la autorización."),
    TRANSFERENCIA("Transferencia", "Pide la clave de rastreo SPEI del comprobante del paciente."),
    DEPOSITO("Depósito", "Anota el folio del comprobante (banco, practicaja u OXXO)."),
    PAGO_QR("QR", "CoDi, DiMo o Mercado Pago: anota el proveedor y el número de operación."),
    LIGA_DE_PAGO("Liga de pago", "Mercado Pago, Clip, PayPal o Stripe: anota el proveedor y la referencia del pago."),
    CHEQUE("Cheque", "Anota el banco y el número de cheque."),
    VALE("Vale", "Vale o tarjeta de regalo de la clínica: anota su folio."),
    ASEGURADORA("Aseguradora", "Seguro o convenio con empresa: anota el nombre y la póliza o autorización."),
    CORTESIA("Cortesía", "Sin costo para el paciente: escribe el motivo."),
    ;

    val esTarjeta: Boolean get() = this == TARJETA_DEBITO || this == TARJETA_CREDITO

    /** Etiqueta del campo «referencia» para este método (null si no se pide). */
    val etiquetaReferencia: String?
        get() = when (this) {
            TRANSFERENCIA -> "Clave de rastreo"
            DEPOSITO -> "Folio del comprobante"
            PAGO_QR, LIGA_DE_PAGO -> "Número de operación"
            CHEQUE -> "Número de cheque"
            VALE -> "Folio del vale"
            ASEGURADORA -> "Póliza o autorización"
            CORTESIA -> "Motivo de la cortesía"
            else -> null
        }

    /** Etiqueta del campo «institución» (null si no se pide). */
    val etiquetaInstitucion: String?
        get() = when (this) {
            TRANSFERENCIA, DEPOSITO -> "Banco (opcional)"
            PAGO_QR -> "Proveedor (CoDi, DiMo, Mercado Pago)"
            LIGA_DE_PAGO -> "Proveedor (Mercado Pago, Clip, PayPal)"
            CHEQUE -> "Banco"
            ASEGURADORA -> "Aseguradora o empresa"
            else -> null
        }
}

@Serializable
data class ServicioClinica(
    val id: Int,
    val nombre: String,
    val precio: Long,
    val duracionMinutos: Int? = null,
    val activo: Boolean = true,
)

@Serializable
data class ServicioSolicitud(val nombre: String, val precio: Long, val duracionMinutos: Int? = null, val activo: Boolean = true)

@Serializable
data class ConceptoCobro(
    val servicioId: Int? = null,
    val descripcion: String,
    val cantidad: Int = 1,
    val precioUnitario: Long,
    val importe: Long,
)

@Serializable
data class ConceptoSolicitud(
    val servicioId: Int? = null,
    val descripcion: String? = null,
    val cantidad: Int = 1,
    val precioUnitario: Long? = null,
)

@Serializable
data class PartePago(
    val metodo: MetodoPago,
    val monto: Long,
    val recibido: Long? = null,
    val cambio: Long? = null,
    val ultimos4: String? = null,
    val autorizacion: String? = null,
    val meses: Int? = null,
    val referencia: String? = null,
    val institucion: String? = null,
    val terminal: String? = null,
)

@Serializable
enum class EstadoPago { PAGADO, CANCELADO }

@Serializable
data class Pago(
    val id: Int,
    val folio: String,
    val fecha: String,
    val creado: Long = 0,
    val pacienteId: Int? = null,
    val paciente: String,
    val citaId: Int? = null,
    val conceptos: List<ConceptoCobro> = emptyList(),
    val subtotal: Long,
    val descuento: Long = 0,
    val motivoDescuento: String? = null,
    val total: Long,
    val partes: List<PartePago> = emptyList(),
    val cambio: Long = 0,
    val cobradoPorId: Int = 0,
    val cobradoPor: String = "",
    val estado: EstadoPago = EstadoPago.PAGADO,
    val motivoCancelacion: String? = null,
    val canceladoPor: String? = null,
    val canceladoEn: Long? = null,
    val requiereFactura: Boolean = false,
    val rfc: String? = null,
    val nota: String? = null,
) {
    val cancelado: Boolean get() = estado == EstadoPago.CANCELADO

    /** «Efectivo + Crédito (3 MSI)». */
    val formasDePago: String
        get() = partes.joinToString(" + ") { p -> p.metodo.nombre + (p.meses?.let { " ($it MSI)" } ?: "") }
}

@Serializable
data class CobroSolicitud(
    val pacienteId: Int? = null,
    val paciente: String? = null,
    val citaId: Int? = null,
    val conceptos: List<ConceptoSolicitud>,
    val descuento: Long = 0,
    val motivoDescuento: String? = null,
    val partes: List<PartePago>,
    val requiereFactura: Boolean = false,
    val rfc: String? = null,
    val nota: String? = null,
)

@Serializable
data class CancelarPagoSolicitud(val motivo: String)

@Serializable
data class TotalPorMetodo(val metodo: MetodoPago, val operaciones: Int, val total: Long)

@Serializable
data class TotalPorCobrador(val nombre: String, val operaciones: Int, val total: Long)

@Serializable
data class CorteCaja(
    val fecha: String,
    val operaciones: Int,
    val cancelados: Int,
    val total: Long,
    val efectivoEsperado: Long,
    val tarjetas: Long = 0,
    val porMetodo: List<TotalPorMetodo> = emptyList(),
    val porCobrador: List<TotalPorCobrador> = emptyList(),
    val pagos: List<Pago> = emptyList(),
)

@Serializable
data class CitaPorCobrar(
    val cita: Cita,
    val servicioId: Int? = null,
    val servicio: String? = null,
    val sugerido: Long = 0,
)

/** 65000 -> «$650.00». */
fun pesos(centavos: Long): String {
    val signo = if (centavos < 0) "-" else ""
    val c = if (centavos < 0) -centavos else centavos
    val enteros = (c / 100).toString().reversed().chunked(3).joinToString(",").reversed()
    return "$signo$$enteros.${(c % 100).toString().padStart(2, '0')}"
}

/** «650», «650.5», «$1,250.00» -> centavos; null si no es una cantidad. */
fun centavosDe(texto: String): Long? {
    val limpio = texto.replace("$", "").replace(",", "").replace(" ", "").trim()
    if (limpio.isEmpty()) return null
    val partes = limpio.split('.')
    if (partes.size > 2 || partes.any { p -> p.any { !it.isDigit() } }) return null
    val enteros = partes[0].ifEmpty { "0" }.toLongOrNull() ?: return null
    val dec = partes.getOrNull(1)?.take(2)?.padEnd(2, '0') ?: "00"
    if (enteros > 1_000_000) return null
    return enteros * 100 + dec.toLong()
}

/** 65000 -> «650.00» (para escribir en un campo). */
fun textoDeCentavos(centavos: Long): String = "${centavos / 100}.${(centavos % 100).toString().padStart(2, '0')}"
