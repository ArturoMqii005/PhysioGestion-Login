package com.terapid.physiogestion.rutas

import com.terapid.physiogestion.modelos.CanjeSolicitud
import com.terapid.physiogestion.modelos.EstadoCanje
import com.terapid.physiogestion.modelos.MensajeSolicitud
import com.terapid.physiogestion.modelos.RecompensaSolicitud
import com.terapid.physiogestion.modelos.RegistroDolorSolicitud
import com.terapid.physiogestion.modelos.ResolverCanje
import com.terapid.physiogestion.modelos.Rol
import com.terapid.physiogestion.modelos.VinculoSolicitud
import com.terapid.physiogestion.plugins.AccesoDenegado
import com.terapid.physiogestion.plugins.exigirRol
import com.terapid.physiogestion.plugins.usuarioActual
import com.terapid.physiogestion.servicios.AcompanantesServicio
import com.terapid.physiogestion.servicios.AutenticacionServicio
import com.terapid.physiogestion.servicios.BitacoraServicio
import com.terapid.physiogestion.servicios.ClinicaServicio
import com.terapid.physiogestion.servicios.DatosDemoServicio
import com.terapid.physiogestion.servicios.RecompensasServicio
import com.terapid.physiogestion.servicios.SeguimientoClinicoServicio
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
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route

private val PERSONAL = arrayOf(Rol.ADMINISTRADOR, Rol.RECEPCIONISTA, Rol.FISIOTERAPEUTA)

private fun ApplicationCall.entero(nombre: String): Int =
    parameters[nombre]?.toIntOrNull() ?: throw BadRequestException("El parámetro $nombre debe ser un número.")

/** El personal que puede ver al paciente (su fisioterapeuta, recepción y administración). */
private fun ApplicationCall.pacienteVisible(clinica: ClinicaServicio): Int {
    val usuario = exigirRol(*PERSONAL)
    val id = entero("id")
    if (!clinica.puedeVer(usuario, id)) throw AccesoDenegado()
    return id
}

/** Historial en CSV como archivo descargable («historial-jorge-ramirez-cruz.csv»). */
private suspend fun ApplicationCall.responderHistorial(id: Int, clinica: ClinicaServicio, seguimiento: SeguimientoClinicoServicio) {
    val nombre = clinica.paciente(id).nombre.lowercase()
        .replace('á', 'a').replace('é', 'e').replace('í', 'i').replace('ó', 'o').replace('ú', 'u').replace('ñ', 'n')
        .replace(Regex("[^a-z0-9]+"), "-").trim('-')
    response.header(
        HttpHeaders.ContentDisposition,
        ContentDisposition.Attachment.withParameter(ContentDisposition.Parameters.FileName, "historial-$nombre.csv").toString(),
    )
    respondText(seguimiento.historialCsv(id), ContentType.Text.CSV.withCharset(Charsets.UTF_8))
}

/**
 * Funciones del ERS agregadas en la versión 1.7 (con token):
 *
 *  Recompensas (RF-505 a RF-508)
 *   GET  /puntos                          PACIENTE: saldo, recompensas vigentes y sus canjes
 *   GET  /pacientes/{id}/puntos           personal
 *   GET  /recompensas                     todos; POST y PUT /recompensas/{id}: ADMINISTRADOR, RECEPCIONISTA
 *   POST /canjes                          PACIENTE { recompensaId } -> PENDIENTE (aparta los puntos)
 *   GET  /canjes?estado=                  ADMINISTRADOR, RECEPCIONISTA
 *   POST /canjes/{id}/resolver            ADMINISTRADOR, RECEPCIONISTA { autorizar, nota }
 *  Mensajes y dolor (RF-604 a RF-606)
 *   GET/POST /mensajes                    PACIENTE: su conversación / escribir a su fisioterapeuta
 *   GET/POST /pacientes/{id}/mensajes     personal
 *   GET/POST /dolor                       PACIENTE: registrar dolor fuera de sesión
 *   GET  /pacientes/{id}/dolor            personal
 *  Historial (RF-607)
 *   GET  /historial.csv                   PACIENTE: su propio historial (derecho de acceso)
 *   GET  /pacientes/{id}/historial.csv    personal: archivo para Excel
 *  Acompañante (RF-901, RF-902)
 *   GET/POST /acompanantes                PACIENTE: sus acompañantes / invitar uno (código)
 *   DELETE /acompanantes/{id}             PACIENTE: quitarle el acceso
 *   GET  /acompanante                     ACOMPANANTE: lo que puede ver de cada paciente
 *  Administración
 *   GET  /bitacora?usuarioId=&limite=     ADMINISTRADOR (RF-1002)
 *   POST /usuarios/{id}/restablecer-contrasena    ADMINISTRADOR: contraseña temporal
 *   POST /pacientes/{id}/restablecer-contrasena   ADMINISTRADOR, RECEPCIONISTA (recuperación en recepción)
 *   POST /admin/datos-demo                ADMINISTRADOR: carga los datos de demostración
 */
fun Route.rutasExtras(
    autenticacion: AutenticacionServicio,
    clinica: ClinicaServicio,
    recompensas: RecompensasServicio,
    seguimiento: SeguimientoClinicoServicio,
    acompanantes: AcompanantesServicio,
    bitacora: BitacoraServicio,
    demo: DatosDemoServicio,
) {
    // ------------------------------------------------------------------ Recompensas
    get("/puntos") {
        val u = call.exigirRol(Rol.PACIENTE)
        call.respond(recompensas.panel(u.pacienteId ?: throw AccesoDenegado(), paraPaciente = true))
    }
    route("/recompensas") {
        get {
            val u = call.usuarioActual()
            call.respond(if (u.rol == Rol.PACIENTE) recompensas.vigentes() else recompensas.catalogo())
        }
        post {
            call.exigirRol(Rol.ADMINISTRADOR, Rol.RECEPCIONISTA)
            call.respond(HttpStatusCode.Created, recompensas.crear(call.receive<RecompensaSolicitud>()))
        }
        put("/{id}") {
            call.exigirRol(Rol.ADMINISTRADOR, Rol.RECEPCIONISTA)
            call.respond(recompensas.editar(call.entero("id"), call.receive<RecompensaSolicitud>()))
        }
    }
    route("/canjes") {
        get {
            call.exigirRol(Rol.ADMINISTRADOR, Rol.RECEPCIONISTA)
            val estado = call.request.queryParameters["estado"]?.let { e -> EstadoCanje.entries.firstOrNull { it.name == e } }
            call.respond(recompensas.canjes(estado))
        }
        post {
            val u = call.exigirRol(Rol.PACIENTE)
            call.respond(HttpStatusCode.Created, recompensas.solicitarCanje(u, call.receive<CanjeSolicitud>().recompensaId))
        }
        post("/{id}/resolver") {
            val u = call.exigirRol(Rol.ADMINISTRADOR, Rol.RECEPCIONISTA)
            call.respond(recompensas.resolver(call.entero("id"), call.receive<ResolverCanje>(), u))
        }
    }

    // ------------------------------------------------------------------ Mensajes y dolor del paciente
    route("/mensajes") {
        get {
            val u = call.exigirRol(Rol.PACIENTE)
            val pid = u.pacienteId ?: throw AccesoDenegado()
            seguimiento.marcarLeidos(pid, lectorEsPaciente = true)
            call.respond(seguimiento.conversacion(pid))
        }
        post {
            val u = call.exigirRol(Rol.PACIENTE)
            call.respond(HttpStatusCode.Created, seguimiento.escribirAlFisioterapeuta(u, call.receive<MensajeSolicitud>().texto))
        }
    }
    route("/dolor") {
        get {
            val u = call.exigirRol(Rol.PACIENTE)
            call.respond(seguimiento.dolorDe(u.pacienteId ?: throw AccesoDenegado()))
        }
        post {
            val u = call.exigirRol(Rol.PACIENTE)
            call.respond(HttpStatusCode.Created, seguimiento.registrarDolor(u, call.receive<RegistroDolorSolicitud>()))
        }
    }

    get("/historial.csv") {
        val u = call.exigirRol(Rol.PACIENTE)
        call.responderHistorial(u.pacienteId ?: throw AccesoDenegado(), clinica, seguimiento)
    }

    // ------------------------------------------------------------------ Lo mismo, visto por el personal
    route("/pacientes/{id}") {
        get("/puntos") { call.respond(recompensas.panel(call.pacienteVisible(clinica), paraPaciente = false)) }
        get("/mensajes") {
            val id = call.pacienteVisible(clinica)
            seguimiento.marcarLeidos(id, lectorEsPaciente = false)
            call.respond(seguimiento.conversacion(id))
        }
        post("/mensajes") {
            val id = call.pacienteVisible(clinica)
            call.respond(HttpStatusCode.Created, seguimiento.escribirAlPaciente(call.usuarioActual(), id, call.receive<MensajeSolicitud>().texto))
        }
        get("/dolor") { call.respond(seguimiento.dolorDe(call.pacienteVisible(clinica))) }
        get("/historial.csv") { call.responderHistorial(call.pacienteVisible(clinica), clinica, seguimiento) }
        post("/restablecer-contrasena") {
            val u = call.exigirRol(Rol.ADMINISTRADOR, Rol.RECEPCIONISTA)
            val id = call.entero("id")
            val cuenta = autenticacion.usuarios().firstOrNull { it.rol == Rol.PACIENTE && it.pacienteId == id }
                ?: throw io.ktor.server.plugins.NotFoundException("Ese paciente todavía no tiene cuenta.")
            call.respond(autenticacion.restablecerPorPersonal(cuenta.id, u))
        }
    }
    post("/usuarios/{id}/restablecer-contrasena") {
        val u = call.exigirRol(Rol.ADMINISTRADOR)
        call.respond(autenticacion.restablecerPorPersonal(call.entero("id"), u))
    }

    // ------------------------------------------------------------------ Acompañante
    route("/acompanantes") {
        get {
            val u = call.exigirRol(Rol.PACIENTE)
            call.respond(acompanantes.delPaciente(u.pacienteId ?: throw AccesoDenegado()))
        }
        post {
            val u = call.exigirRol(Rol.PACIENTE)
            call.respond(HttpStatusCode.Created, acompanantes.invitar(u, call.receive<VinculoSolicitud>()))
        }
        delete("/{id}") {
            val u = call.exigirRol(Rol.PACIENTE)
            call.respond(acompanantes.revocar(u, call.entero("id")))
        }
    }
    get("/acompanante") { call.respond(acompanantes.resumen(call.exigirRol(Rol.ACOMPANANTE))) }

    // ------------------------------------------------------------------ Administración
    get("/bitacora") {
        call.exigirRol(Rol.ADMINISTRADOR)
        call.respond(bitacora.listar(call.request.queryParameters["usuarioId"]?.toIntOrNull(), call.request.queryParameters["limite"]?.toIntOrNull() ?: 200))
    }
    post("/admin/datos-demo") {
        call.exigirRol(Rol.ADMINISTRADOR)
        call.respond(demo.cargar())
    }
}
