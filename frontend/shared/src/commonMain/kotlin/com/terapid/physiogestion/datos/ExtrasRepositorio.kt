package com.terapid.physiogestion.datos

import com.terapid.physiogestion.datos.remoto.ExtrasApi
import com.terapid.physiogestion.datos.remoto.SesionVencida
import com.terapid.physiogestion.modelo.Canje
import com.terapid.physiogestion.modelo.EntradaBitacora
import com.terapid.physiogestion.modelo.EstadoCanje
import com.terapid.physiogestion.modelo.Mensaje
import com.terapid.physiogestion.modelo.PanelRecompensas
import com.terapid.physiogestion.modelo.PermisoAcompanante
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

/**
 * Funciones de la versión 1.7 (recompensas, mensajes, dolor, historial,
 * acompañante, bitácora y recuperación en recepción). Igual que el resto de
 * los repositorios: usa el token del [GestorSesion] y, si el servidor lo
 * rechaza, cierra la sesión.
 */
class ExtrasRepositorio(
    private val api: ExtrasApi,
    private val gestor: GestorSesion,
) {
    // ---- Recompensas ----
    suspend fun misPuntos(): PanelRecompensas = conSesion { api.misPuntos(it) }
    suspend fun puntosDe(pacienteId: Int): PanelRecompensas = conSesion { api.puntosDe(it, pacienteId) }
    suspend fun recompensas(): List<Recompensa> = conSesion { api.recompensas(it) }
    suspend fun guardarRecompensa(id: Int?, s: RecompensaSolicitud): Recompensa =
        conSesion { if (id == null) api.crearRecompensa(it, s) else api.editarRecompensa(it, id, s) }
    suspend fun canjes(estado: EstadoCanje? = null): List<Canje> = conSesion { api.canjes(it, estado) }
    suspend fun pedirCanje(recompensaId: Int): Canje = conSesion { api.pedirCanje(it, recompensaId) }
    suspend fun resolverCanje(id: Int, autorizar: Boolean, nota: String?): Canje =
        conSesion { api.resolverCanje(it, id, ResolverCanje(autorizar, nota?.trim()?.takeIf { n -> n.isNotEmpty() })) }

    // ---- Mensajes y dolor: pacienteId null = la conversación del propio paciente ----
    suspend fun mensajes(pacienteId: Int?): List<Mensaje> =
        conSesion { if (pacienteId == null) api.misMensajes(it) else api.mensajesDe(it, pacienteId) }
    suspend fun escribir(pacienteId: Int?, texto: String): Mensaje =
        conSesion { if (pacienteId == null) api.escribirAMiFisio(it, texto.trim()) else api.escribirAlPaciente(it, pacienteId, texto.trim()) }
    suspend fun dolor(pacienteId: Int?): List<RegistroDolor> =
        conSesion { if (pacienteId == null) api.miDolor(it) else api.dolorDe(it, pacienteId) }
    suspend fun registrarDolor(nivel: Int, zona: String, nota: String): RegistroDolor = conSesion {
        api.registrarDolor(it, RegistroDolorSolicitud(nivel, zona.trim().takeIf(String::isNotEmpty), nota.trim().takeIf(String::isNotEmpty)))
    }
    suspend fun historialCsv(pacienteId: Int?): String = conSesion { api.historialCsv(it, pacienteId) }

    // ---- Acompañante ----
    suspend fun acompanantes(): List<Vinculo> = conSesion { api.acompanantes(it) }
    suspend fun invitarAcompanante(nombre: String, permisos: List<PermisoAcompanante>): Vinculo =
        conSesion { api.invitarAcompanante(it, VinculoSolicitud(nombre.trim(), permisos)) }
    suspend fun quitarAcompanante(id: Int): Vinculo = conSesion { api.quitarAcompanante(it, id) }
    suspend fun comoAcompanante(): List<ResumenAcompanado> = conSesion { api.comoAcompanante(it) }

    // ---- Administración y recepción ----
    suspend fun bitacora(usuarioId: Int? = null, limite: Int = 200): List<EntradaBitacora> = conSesion { api.bitacora(it, usuarioId, limite) }
    suspend fun restablecerUsuario(usuarioId: Int): RestablecerRespuesta = conSesion { api.restablecerUsuario(it, usuarioId) }
    suspend fun restablecerPaciente(pacienteId: Int): RestablecerRespuesta = conSesion { api.restablecerPaciente(it, pacienteId) }
    suspend fun cargarDemo(): ResultadoDemo = conSesion { api.cargarDemo(it) }

    private suspend fun <T> conSesion(llamada: suspend (String) -> T): T =
        try {
            llamada(gestor.token())
        } catch (e: SesionVencida) {
            gestor.cerrar(e.message)
            throw e
        }
}
