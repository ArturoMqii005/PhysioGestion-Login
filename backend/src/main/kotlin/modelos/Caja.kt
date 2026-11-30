package com.terapid.physiogestion.modelos

import kotlinx.serialization.Serializable

/*
 * CAJA DE RECEPCIÓN: lista de precios, cobros (con uno o varios métodos de pago),
 * recibo, corte de caja del día y citas por cobrar.
 *
 * Todas las cantidades van en CENTAVOS (65000 = $650.00 MXN) para no perder centavos
 * con decimales. Nunca se guarda el número completo de una tarjeta: solo los últimos
 * 4 dígitos y el número de autorización que da la terminal.
 */

/** Formas de pago que acepta la clínica. */
@Serializable
enum class MetodoPago {
    /** Billetes y monedas: se registra cuánto dio y el cambio. */
    EFECTIVO,

    /** Tarjeta de débito en la terminal (Clip, Mercado Pago Point, la del banco). */
    TARJETA_DEBITO,

    /** Tarjeta de crédito en la terminal; puede ser a meses sin intereses. */
    TARJETA_CREDITO,

    /** Transferencia SPEI: se anota la clave de rastreo. */
    TRANSFERENCIA,

    /** Depósito en ventanilla, practicaja u OXXO: se anota el folio del comprobante. */
    DEPOSITO,

    /** Código QR: CoDi, DiMo o Mercado Pago. */
    PAGO_QR,

    /** Liga de pago enviada al paciente (Mercado Pago, Clip, PayPal, Stripe). */
    LIGA_DE_PAGO,

    /** Cheque: banco y número. */
    CHEQUE,

    /** Vale o tarjeta de regalo de la clínica. */
    VALE,

    /** Aseguradora o convenio con empresa: nombre y número de póliza o autorización. */
    ASEGURADORA,

    /** Sin costo para el paciente (con el motivo). */
    CORTESIA,
}

/** Servicio de la lista de precios (ADMINISTRADOR la edita). */
@Serializable
data class ServicioClinica(
    val id: Int,
    val nombre: String,
    /** Centavos. */
    val precio: Long,
    val duracionMinutos: Int? = null,
    val activo: Boolean = true,
)

/** POST y PUT /caja/servicios. */
@Serializable
data class ServicioSolicitud(
    val nombre: String,
    val precio: Long,
    val duracionMinutos: Int? = null,
    val activo: Boolean = true,
)

/** Renglón del cobro. */
@Serializable
data class ConceptoCobro(
    val servicioId: Int? = null,
    val descripcion: String,
    val cantidad: Int = 1,
    /** Centavos. */
    val precioUnitario: Long,
    val importe: Long,
)

/** Renglón tal como lo manda la app: con servicio de la lista o con descripción libre. */
@Serializable
data class ConceptoSolicitud(
    val servicioId: Int? = null,
    val descripcion: String? = null,
    val cantidad: Int = 1,
    /** Si no se manda, se usa el precio de la lista. */
    val precioUnitario: Long? = null,
)

/**
 * Una parte del pago: un mismo cobro puede pagarse con varios métodos (por ejemplo,
 * $300 en efectivo y el resto con tarjeta).
 */
@Serializable
data class PartePago(
    val metodo: MetodoPago,
    /** Lo que se aplica al cobro, en centavos (sin el cambio). */
    val monto: Long,
    /** EFECTIVO: lo que entregó el paciente. */
    val recibido: Long? = null,
    /** EFECTIVO: cambio que se le dio (lo calcula el servidor). */
    val cambio: Long? = null,
    /** TARJETA: solo los últimos 4 dígitos. */
    val ultimos4: String? = null,
    /** TARJETA: número de autorización del voucher. */
    val autorizacion: String? = null,
    /** TARJETA_CREDITO: meses sin intereses (3, 6, 9, 12, 18 o 24). */
    val meses: Int? = null,
    /** Clave de rastreo SPEI, folio de depósito, referencia del QR o de la liga, número de cheque, póliza o motivo de cortesía. */
    val referencia: String? = null,
    /** Banco, aseguradora o proveedor (CoDi, Mercado Pago, Clip…). */
    val institucion: String? = null,
    /** TARJETA: terminal donde se cobró (Clip, Mercado Pago Point, BBVA…). */
    val terminal: String? = null,
)

@Serializable
enum class EstadoPago { PAGADO, CANCELADO }

/** Cobro registrado en caja. */
@Serializable
data class Pago(
    val id: Int,
    /** «F-000123»: número del recibo. */
    val folio: String,
    /** Fecha y hora de la clínica («2026-11-30T15:07:00»). */
    val fecha: String,
    val creado: Long,
    val pacienteId: Int? = null,
    val paciente: String,
    val citaId: Int? = null,
    val conceptos: List<ConceptoCobro>,
    val subtotal: Long,
    val descuento: Long = 0,
    val motivoDescuento: String? = null,
    val total: Long,
    val partes: List<PartePago>,
    /** Cambio entregado en efectivo. */
    val cambio: Long = 0,
    val cobradoPorId: Int,
    val cobradoPor: String,
    val estado: EstadoPago = EstadoPago.PAGADO,
    val motivoCancelacion: String? = null,
    val canceladoPor: String? = null,
    val canceladoEn: Long? = null,
    val requiereFactura: Boolean = false,
    val rfc: String? = null,
    val nota: String? = null,
)

/** POST /caja/pagos (RECEPCIONISTA, ADMINISTRADOR). */
@Serializable
data class CobroSolicitud(
    val pacienteId: Int? = null,
    /** Nombre de quien paga si no tiene expediente (por ejemplo, primera consulta). */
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

/** POST /caja/pagos/{id}/cancelar. */
@Serializable
data class CancelarPagoSolicitud(val motivo: String)

@Serializable
data class TotalPorMetodo(val metodo: MetodoPago, val operaciones: Int, val total: Long)

@Serializable
data class TotalPorCobrador(val nombre: String, val operaciones: Int, val total: Long)

/** GET /caja/corte?fecha=: lo cobrado en el día, por método y por persona. */
@Serializable
data class CorteCaja(
    val fecha: String,
    val operaciones: Int,
    val cancelados: Int,
    val total: Long,
    /** Lo que debe haber en el cajón (efectivo cobrado, ya sin el cambio). */
    val efectivoEsperado: Long,
    /** Lo que debe aparecer en los vouchers de las terminales. */
    val tarjetas: Long,
    val porMetodo: List<TotalPorMetodo>,
    val porCobrador: List<TotalPorCobrador>,
    val pagos: List<Pago>,
)

/** GET /caja/por-cobrar?fecha=: citas del día que todavía no se cobran. */
@Serializable
data class CitaPorCobrar(
    val cita: Cita,
    val servicioId: Int? = null,
    val servicio: String? = null,
    /** Precio sugerido en centavos (el del servicio que corresponde al motivo de la cita). */
    val sugerido: Long = 0,
)
