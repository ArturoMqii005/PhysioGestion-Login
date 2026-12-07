package com.terapid.physiogestion.datos.remoto

import com.terapid.physiogestion.modelo.CancelarPagoSolicitud
import com.terapid.physiogestion.modelo.CitaPorCobrar
import com.terapid.physiogestion.modelo.CobroSolicitud
import com.terapid.physiogestion.modelo.CorteCaja
import com.terapid.physiogestion.modelo.Pago
import com.terapid.physiogestion.modelo.PeriodoSeguimiento
import com.terapid.physiogestion.modelo.SeguimientoPeriodo
import com.terapid.physiogestion.modelo.ServicioClinica
import com.terapid.physiogestion.modelo.ServicioSolicitud
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType

/**
 * CONSUMO DE API de la versión 1.8: caja de recepción (precios, cobros, recibos,
 * corte y citas por cobrar), «Mis pagos» del paciente y seguimiento por periodo.
 */
class CajaApi(private val cliente: HttpClient) {

    suspend fun servicios(t: String, todos: Boolean): List<ServicioClinica> = llamarApi {
        cliente.get(ConfiguracionApi.api("caja/servicios")) {
            bearerAuth(t)
            if (todos) parameter("todos", "true")
        }.body()
    }
    suspend fun crearServicio(t: String, s: ServicioSolicitud): ServicioClinica = enviar("caja/servicios", s, t)
    suspend fun editarServicio(t: String, id: Int, s: ServicioSolicitud): ServicioClinica = llamarApi {
        cliente.put(ConfiguracionApi.api("caja/servicios/$id")) {
            bearerAuth(t)
            contentType(ContentType.Application.Json)
            setBody(s)
        }.body()
    }

    suspend fun cobrar(t: String, s: CobroSolicitud): Pago = enviar("caja/pagos", s, t)
    suspend fun pagos(t: String, fecha: String?, pacienteId: Int?, busqueda: String?): List<Pago> = llamarApi {
        cliente.get(ConfiguracionApi.api("caja/pagos")) {
            bearerAuth(t)
            fecha?.let { parameter("fecha", it) }
            pacienteId?.let { parameter("pacienteId", it) }
            busqueda?.let { parameter("q", it) }
        }.body()
    }
    suspend fun cancelar(t: String, id: Int, motivo: String): Pago = enviar("caja/pagos/$id/cancelar", CancelarPagoSolicitud(motivo), t)
    suspend fun corte(t: String, fecha: String?): CorteCaja = llamarApi {
        cliente.get(ConfiguracionApi.api("caja/corte")) {
            bearerAuth(t)
            fecha?.let { parameter("fecha", it) }
        }.body()
    }
    suspend fun porCobrar(t: String, fecha: String?): List<CitaPorCobrar> = llamarApi {
        cliente.get(ConfiguracionApi.api("caja/por-cobrar")) {
            bearerAuth(t)
            fecha?.let { parameter("fecha", it) }
        }.body()
    }

    /** Recibo en texto. [propio] = el paciente pide el suyo. */
    suspend fun recibo(t: String, id: Int, propio: Boolean): String = llamarApi {
        cliente.get(ConfiguracionApi.api(if (propio) "mis-pagos/$id/recibo" else "caja/pagos/$id/recibo")) { bearerAuth(t) }.bodyAsText()
    }
    suspend fun misPagos(t: String): List<Pago> = llamarApi { cliente.get(ConfiguracionApi.api("mis-pagos")) { bearerAuth(t) }.body() }

    /** Seguimiento por periodo; [pacienteId] null = el del propio paciente. */
    suspend fun seguimiento(t: String, pacienteId: Int?, periodo: PeriodoSeguimiento, fecha: String?): SeguimientoPeriodo = llamarApi {
        cliente.get(ConfiguracionApi.api(if (pacienteId == null) "seguimiento" else "pacientes/$pacienteId/seguimiento")) {
            bearerAuth(t)
            parameter("periodo", periodo.name)
            fecha?.let { parameter("fecha", it) }
        }.body()
    }

    private suspend inline fun <reified S, reified R> enviar(ruta: String, cuerpo: S, token: String): R = llamarApi {
        cliente.post(ConfiguracionApi.api(ruta)) {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(cuerpo)
        }.body()
    }
}
