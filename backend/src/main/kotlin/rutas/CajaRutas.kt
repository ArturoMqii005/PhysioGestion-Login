package com.terapid.physiogestion.rutas

import com.terapid.physiogestion.modelos.CancelarPagoSolicitud
import com.terapid.physiogestion.modelos.CobroSolicitud
import com.terapid.physiogestion.modelos.PeriodoSeguimiento
import com.terapid.physiogestion.modelos.Rol
import com.terapid.physiogestion.modelos.ServicioSolicitud
import com.terapid.physiogestion.plugins.AccesoDenegado
import com.terapid.physiogestion.plugins.exigirRol
import com.terapid.physiogestion.servicios.CajaServicio
import com.terapid.physiogestion.servicios.ClinicaServicio
import com.terapid.physiogestion.servicios.SeguimientoPeriodoServicio
import io.ktor.http.ContentDisposition
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.withCharset
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import java.time.LocalDate

/**
 * CAJA (versión 1.8):
 *
 *   GET  /caja/servicios                  personal: lista de precios (?todos=true incluye los inactivos)
 *   POST /caja/servicios                  ADMINISTRADOR: servicio nuevo
 *   PUT  /caja/servicios/{id}             ADMINISTRADOR: cambiar nombre, precio o desactivar
 *   POST /caja/pagos                      RECEPCIONISTA, ADMINISTRADOR: registrar un cobro -> 201
 *   GET  /caja/pagos?fecha=&pacienteId=&q=  cobros del día, de un paciente o por folio/nombre
 *   GET  /caja/pagos/{id}                 un cobro
 *   GET  /caja/pagos/{id}/recibo          recibo de texto («recibo-F-000012.txt»)
 *   POST /caja/pagos/{id}/cancelar        RECEPCIONISTA (mismo día) y ADMINISTRADOR, con motivo
 *   GET  /caja/corte?fecha=               corte de caja del día
 *   GET  /caja/por-cobrar?fecha=          citas del día sin cobrar, con el precio sugerido
 *   GET  /mis-pagos                       PACIENTE: sus pagos · GET /mis-pagos/{id}/recibo
 *
 * SEGUIMIENTO POR PERIODO:
 *
 *   GET  /pacientes/{id}/seguimiento?periodo=DIA|SEMANA|MES|ANIO&fecha=   FISIOTERAPEUTA (los que atiende), ADMINISTRADOR
 *   GET  /seguimiento?periodo=&fecha=     PACIENTE: el suyo
 */
fun Route.rutasCaja(caja: CajaServicio, clinica: ClinicaServicio, periodo: SeguimientoPeriodoServicio) {
    route("/caja") {
        route("/servicios") {
            get {
                call.exigirRol(Rol.ADMINISTRADOR, Rol.RECEPCIONISTA, Rol.FISIOTERAPEUTA)
                call.respond(caja.servicios(incluirInactivos = call.request.queryParameters["todos"] == "true"))
            }
            post {
                call.exigirRol(Rol.ADMINISTRADOR)
                call.respond(HttpStatusCode.Created, caja.crearServicio(call.receive<ServicioSolicitud>()))
            }
            put("/{id}") {
                call.exigirRol(Rol.ADMINISTRADOR)
                call.respond(caja.editarServicio(call.numero("id"), call.receive<ServicioSolicitud>()))
            }
        }
        route("/pagos") {
            post {
                val u = call.exigirRol(Rol.RECEPCIONISTA, Rol.ADMINISTRADOR)
                call.respond(HttpStatusCode.Created, caja.cobrar(call.receive<CobroSolicitud>(), u))
            }
            get {
                call.exigirRol(Rol.RECEPCIONISTA, Rol.ADMINISTRADOR)
                val q = call.request.queryParameters["q"]
                val pacienteId = call.request.queryParameters["pacienteId"]?.toIntOrNull()
                call.respond(
                    when {
                        !q.isNullOrBlank() -> caja.buscar(q)
                        pacienteId != null && call.request.queryParameters["fecha"] == null -> caja.pagosDe(pacienteId)
                        else -> caja.pagosDelDia(call.fecha(clinica), pacienteId)
                    }
                )
            }
            get("/{id}") {
                call.exigirRol(Rol.RECEPCIONISTA, Rol.ADMINISTRADOR)
                call.respond(caja.pago(call.numero("id")))
            }
            get("/{id}/recibo") {
                call.exigirRol(Rol.RECEPCIONISTA, Rol.ADMINISTRADOR)
                call.responderRecibo(caja, caja.pago(call.numero("id")))
            }
            post("/{id}/cancelar") {
                val u = call.exigirRol(Rol.RECEPCIONISTA, Rol.ADMINISTRADOR)
                call.respond(caja.cancelar(call.numero("id"), call.receive<CancelarPagoSolicitud>().motivo, u))
            }
        }
        get("/corte") {
            call.exigirRol(Rol.RECEPCIONISTA, Rol.ADMINISTRADOR)
            call.respond(caja.corte(call.fecha(clinica)))
        }
        get("/por-cobrar") {
            call.exigirRol(Rol.RECEPCIONISTA, Rol.ADMINISTRADOR)
            call.respond(caja.porCobrar(call.fecha(clinica)))
        }
    }

    route("/mis-pagos") {
        get {
            val u = call.exigirRol(Rol.PACIENTE)
            call.respond(caja.pagosDe(u.pacienteId ?: throw AccesoDenegado()))
        }
        get("/{id}/recibo") {
            val u = call.exigirRol(Rol.PACIENTE)
            val p = caja.pago(call.numero("id"))
            if (p.pacienteId == null || p.pacienteId != u.pacienteId) throw AccesoDenegado("Ese recibo no es tuyo.")
            call.responderRecibo(caja, p)
        }
    }

    get("/pacientes/{id}/seguimiento") {
        val u = call.exigirRol(Rol.FISIOTERAPEUTA, Rol.ADMINISTRADOR)
        val id = call.numero("id")
        // Recepción no ve datos de salud; el fisioterapeuta, solo a quien atiende.
        if (!clinica.puedeVer(u, id)) throw AccesoDenegado("Ese paciente no está en tu seguimiento.")
        call.respond(periodo.calcular(id, call.periodo(), call.fechaOpcional(), paraPaciente = false))
    }
    get("/seguimiento") {
        val u = call.exigirRol(Rol.PACIENTE)
        call.respond(periodo.calcular(u.pacienteId ?: throw AccesoDenegado(), call.periodo(), call.fechaOpcional(), paraPaciente = true))
    }
}

private suspend fun ApplicationCall.responderRecibo(caja: CajaServicio, p: com.terapid.physiogestion.modelos.Pago) {
    response.header(
        HttpHeaders.ContentDisposition,
        ContentDisposition.Attachment.withParameter(ContentDisposition.Parameters.FileName, "recibo-${p.folio}.txt").toString(),
    )
    respondText(caja.recibo(p), ContentType.Text.Plain.withCharset(Charsets.UTF_8))
}

private fun ApplicationCall.numero(nombre: String): Int =
    parameters[nombre]?.toIntOrNull() ?: throw BadRequestException("El parámetro $nombre debe ser un número.")

private fun ApplicationCall.fechaOpcional(): LocalDate? = request.queryParameters["fecha"]?.let {
    runCatching { LocalDate.parse(it) }.getOrElse { throw BadRequestException("La fecha debe tener el formato 2026-11-30.") }
}

private fun ApplicationCall.fecha(clinica: ClinicaServicio): LocalDate = fechaOpcional() ?: clinica.hoy()

private fun ApplicationCall.periodo(): PeriodoSeguimiento = request.queryParameters["periodo"]?.let { p ->
    PeriodoSeguimiento.entries.firstOrNull { it.name.equals(p, ignoreCase = true) } ?: throw BadRequestException("El periodo debe ser DIA, SEMANA, MES o ANIO.")
} ?: PeriodoSeguimiento.MES
