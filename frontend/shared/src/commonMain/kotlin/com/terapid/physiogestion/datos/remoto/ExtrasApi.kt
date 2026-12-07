package com.terapid.physiogestion.datos.remoto

import com.terapid.physiogestion.modelo.Canje
import com.terapid.physiogestion.modelo.CanjeSolicitud
import com.terapid.physiogestion.modelo.EntradaBitacora
import com.terapid.physiogestion.modelo.EstadoCanje
import com.terapid.physiogestion.modelo.Mensaje
import com.terapid.physiogestion.modelo.MensajeSolicitud
import com.terapid.physiogestion.modelo.PanelRecompensas
import com.terapid.physiogestion.modelo.Recompensa
import com.terapid.physiogestion.modelo.RecompensaSolicitud
import com.terapid.physiogestion.modelo.RegistroDolor
import com.terapid.physiogestion.modelo.RegistroDolorSolicitud
import com.terapid.physiogestion.modelo.ResolverCanje
import com.terapid.physiogestion.modelo.RestablecerRespuesta
import com.terapid.physiogestion.modelo.ResultadoDemo
import com.terapid.physiogestion.modelo.ResumenAcompanado
import com.terapid.physiogestion.modelo.Vinculo
import com.terapid.physiogestion.modelo.VinculoSolicitud
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType

/**
 * CONSUMO DE API de la versión 1.7: recompensas y canjes, mensajes, dolor
 * fuera de sesión, historial en CSV, acompañante, bitácora, recuperación en
 * recepción y datos de demostración. Todas las rutas piden token.
 */
class ExtrasApi(private val cliente: HttpClient) {

    // ---- Recompensas ----
    suspend fun misPuntos(t: String): PanelRecompensas = leer("puntos", t)
    suspend fun puntosDe(t: String, pacienteId: Int): PanelRecompensas = leer("pacientes/$pacienteId/puntos", t)
    suspend fun recompensas(t: String): List<Recompensa> = leer("recompensas", t)
    suspend fun crearRecompensa(t: String, s: RecompensaSolicitud): Recompensa = enviar("recompensas", s, t)
    suspend fun editarRecompensa(t: String, id: Int, s: RecompensaSolicitud): Recompensa = llamarApi {
        cliente.put(ConfiguracionApi.api("recompensas/$id")) {
            bearerAuth(t)
            contentType(ContentType.Application.Json)
            setBody(s)
        }.body()
    }
    suspend fun canjes(t: String, estado: EstadoCanje?): List<Canje> = llamarApi {
        cliente.get(ConfiguracionApi.api("canjes")) {
            bearerAuth(t)
            estado?.let { parameter("estado", it.name) }
        }.body()
    }
    suspend fun pedirCanje(t: String, recompensaId: Int): Canje = enviar("canjes", CanjeSolicitud(recompensaId), t)
    suspend fun resolverCanje(t: String, id: Int, s: ResolverCanje): Canje = enviar("canjes/$id/resolver", s, t)

    // ---- Mensajes y dolor ----
    suspend fun misMensajes(t: String): List<Mensaje> = leer("mensajes", t)
    suspend fun escribirAMiFisio(t: String, texto: String): Mensaje = enviar("mensajes", MensajeSolicitud(texto), t)
    suspend fun mensajesDe(t: String, pacienteId: Int): List<Mensaje> = leer("pacientes/$pacienteId/mensajes", t)
    suspend fun escribirAlPaciente(t: String, pacienteId: Int, texto: String): Mensaje =
        enviar("pacientes/$pacienteId/mensajes", MensajeSolicitud(texto), t)
    suspend fun miDolor(t: String): List<RegistroDolor> = leer("dolor", t)
    suspend fun registrarDolor(t: String, s: RegistroDolorSolicitud): RegistroDolor = enviar("dolor", s, t)
    suspend fun dolorDe(t: String, pacienteId: Int): List<RegistroDolor> = leer("pacientes/$pacienteId/dolor", t)

    /** Texto del CSV (con BOM para que Excel respete los acentos). Null = el historial del propio paciente. */
    suspend fun historialCsv(t: String, pacienteId: Int?): String = llamarApi {
        cliente.get(ConfiguracionApi.api(if (pacienteId == null) "historial.csv" else "pacientes/$pacienteId/historial.csv")) {
            bearerAuth(t)
        }.bodyAsText()
    }

    // ---- Acompañante ----
    suspend fun acompanantes(t: String): List<Vinculo> = leer("acompanantes", t)
    suspend fun invitarAcompanante(t: String, s: VinculoSolicitud): Vinculo = enviar("acompanantes", s, t)
    suspend fun quitarAcompanante(t: String, id: Int): Vinculo = llamarApi {
        cliente.delete(ConfiguracionApi.api("acompanantes/$id")) { bearerAuth(t) }.body()
    }
    suspend fun comoAcompanante(t: String): List<ResumenAcompanado> = leer("acompanante", t)

    // ---- Administración y recepción ----
    suspend fun bitacora(t: String, usuarioId: Int?, limite: Int): List<EntradaBitacora> = llamarApi {
        cliente.get(ConfiguracionApi.api("bitacora")) {
            bearerAuth(t)
            usuarioId?.let { parameter("usuarioId", it) }
            parameter("limite", limite)
        }.body()
    }
    suspend fun restablecerUsuario(t: String, usuarioId: Int): RestablecerRespuesta = sinCuerpo("usuarios/$usuarioId/restablecer-contrasena", t)
    suspend fun restablecerPaciente(t: String, pacienteId: Int): RestablecerRespuesta = sinCuerpo("pacientes/$pacienteId/restablecer-contrasena", t)
    suspend fun cargarDemo(t: String): ResultadoDemo = sinCuerpo("admin/datos-demo", t)

    private suspend inline fun <reified R> leer(ruta: String, token: String): R = llamarApi {
        cliente.get(ConfiguracionApi.api(ruta)) { bearerAuth(token) }.body()
    }

    private suspend inline fun <reified S, reified R> enviar(ruta: String, cuerpo: S, token: String): R = llamarApi {
        cliente.post(ConfiguracionApi.api(ruta)) {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody(cuerpo)
        }.body()
    }

    private suspend inline fun <reified R> sinCuerpo(ruta: String, token: String): R = llamarApi {
        cliente.post(ConfiguracionApi.api(ruta)) { bearerAuth(token) }.body()
    }
}
