package com.terapid.physiogestion.servicios

import com.terapid.physiogestion.datos.AlmacenDocumentos
import com.terapid.physiogestion.datos.AlmacenEnMemoria
import com.terapid.physiogestion.datos.Coleccion
import com.terapid.physiogestion.modelos.Aviso
import com.terapid.physiogestion.modelos.EntradaBitacora
import com.terapid.physiogestion.modelos.Invitacion
import com.terapid.physiogestion.modelos.PermisoAcompanante
import com.terapid.physiogestion.modelos.ResumenAcompanado
import com.terapid.physiogestion.modelos.Rol
import com.terapid.physiogestion.modelos.TipoAviso
import com.terapid.physiogestion.modelos.UsuarioPublico
import com.terapid.physiogestion.modelos.UsuarioRegistrado
import com.terapid.physiogestion.modelos.Vinculo
import com.terapid.physiogestion.modelos.VinculoSolicitud
import com.terapid.physiogestion.plugins.AccesoDenegado
import com.terapid.physiogestion.plugins.DatosNoProcesables
import io.ktor.server.plugins.NotFoundException
import kotlinx.serialization.json.Json
import java.time.Clock
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * ACOMPAÑANTE (RF-901, RF-902): el paciente invita a un familiar o cuidador con un código.
 * El acompañante crea su cuenta con ese código y ve solo lo que el paciente autorizó:
 * CITAS (y recibe sus avisos de citas) y PROGRESO (si hizo su rutina, racha y semáforo).
 * Al revocar el vínculo pierde el acceso en ese mismo momento: cada consulta revisa el vínculo.
 */
class AcompanantesServicio(
    private val cuentas: AutenticacionServicio,
    private val clinica: ClinicaServicio,
    private val sesiones: SesionesServicio,
    private val avisos: AvisosServicio,
    private val recompensas: RecompensasServicio,
    private val reloj: Clock = Clock.systemUTC(),
    almacen: AlmacenDocumentos = AlmacenEnMemoria(),
    json: Json = Json { ignoreUnknownKeys = true },
) {
    companion object {
        const val MAXIMO_POR_PACIENTE = 3

        /** Avisos del paciente que también recibe el acompañante con permiso CITAS. */
        private val AVISOS_DE_CITAS = setOf(TipoAviso.CITA_NUEVA, TipoAviso.CITA_REPROGRAMADA, TipoAviso.CITA_CANCELADA, TipoAviso.SOLICITUD_RESUELTA)
    }

    private val col = Coleccion(almacen, "acompanantes", Vinculo.serializer(), json) { it.id.toString() }
    private val vinculos = ConcurrentHashMap<Int, Vinculo>().apply { col.cargar().forEach { put(it.id, it) } }
    private val siguiente = AtomicInteger((vinculos.keys.maxOrNull() ?: 0) + 1)

    init {
        cuentas.acompananteVigente = { codigo -> vinculos.values.any { it.codigo == codigo && it.activo } }
        cuentas.alRegistrarAcompanante = ::activar
    }

    fun delPaciente(pacienteId: Int): List<Vinculo> = vinculos.values.filter { it.pacienteId == pacienteId && it.activo }.sortedBy { it.id }

    @Synchronized
    fun invitar(paciente: UsuarioPublico, s: VinculoSolicitud): Vinculo {
        val pacienteId = paciente.pacienteId ?: throw AccesoDenegado()
        if (s.permisos.isEmpty()) throw DatosNoProcesables("Elige al menos qué podrá ver tu acompañante.")
        if (delPaciente(pacienteId).size >= MAXIMO_POR_PACIENTE) throw DatosNoProcesables("Puedes tener hasta $MAXIMO_POR_PACIENTE acompañantes.")
        val invitacion = cuentas.crearInvitacionAcompanante(pacienteId, s.nombre, paciente.nombre)
        val v = Vinculo(
            id = siguiente.getAndIncrement(),
            pacienteId = pacienteId,
            paciente = paciente.nombre,
            acompanante = invitacion.nombrePaciente,
            permisos = s.permisos.distinct(),
            codigo = invitacion.codigo,
            venceEn = invitacion.venceEn,
            creado = reloj.millis(),
        )
        guardar(v)
        return v
    }

    /** Lo llama el registro: el código ya se usó y el vínculo queda activo con la cuenta nueva. */
    private fun activar(cuenta: UsuarioRegistrado, invitacion: Invitacion) {
        val v = vinculos.values.firstOrNull { it.codigo == invitacion.codigo && it.activo } ?: return
        guardar(v.copy(acompananteId = cuenta.id, usuarioAcompanante = cuenta.usuario, codigo = null, venceEn = null))
        cuentas.usuarios().firstOrNull { it.rol == Rol.PACIENTE && it.pacienteId == v.pacienteId }?.let {
            avisos.aviso(it.id, TipoAviso.ACOMPANANTE, "${cuenta.nombre} ya es tu acompañante", "Puede ver: ${permisosTexto(v.permisos)}. Lo puedes quitar cuando quieras.", v.pacienteId)
        }
    }

    /** RF-902: el acompañante deja de ver al paciente en ese momento. */
    @Synchronized
    fun revocar(paciente: UsuarioPublico, vinculoId: Int): Vinculo {
        val v = vinculos[vinculoId]?.takeIf { it.pacienteId == paciente.pacienteId && it.activo } ?: throw NotFoundException("Ese acompañante no existe.")
        v.codigo?.let(cuentas::cancelarInvitacion)
        val revocado = v.copy(activo = false, codigo = null)
        guardar(revocado)
        v.acompananteId?.let { avisos.aviso(it, TipoAviso.ACOMPANANTE, "${v.paciente} quitó tu acceso", "Ya no verás sus citas ni su progreso.") }
        return revocado
    }

    /** Pantalla del acompañante: un resumen por paciente, solo con lo autorizado. */
    fun resumen(acompanante: UsuarioPublico): List<ResumenAcompanado> {
        if (acompanante.rol != Rol.ACOMPANANTE) throw AccesoDenegado()
        val hoy = clinica.hoy()
        return vinculos.values.filter { it.acompananteId == acompanante.id && it.activo }.map { v ->
            val citas = PermisoAcompanante.CITAS in v.permisos
            val progreso = PermisoAcompanante.PROGRESO in v.permisos
            val delPaciente = if (progreso) sesiones.deUnPaciente(v.pacienteId) else emptyList()
            val desde = hoy.minusDays(6).toString()
            ResumenAcompanado(
                vinculoId = v.id,
                pacienteId = v.pacienteId,
                paciente = v.paciente,
                permisos = v.permisos,
                proximasCitas = if (citas) clinica.proximasDe(v.pacienteId) else emptyList(),
                ultimaSesion = if (progreso) delPaciente.lastOrNull()?.fechaHoraInicio else null,
                sesionesUltimos7Dias = if (progreso) delPaciente.count { it.fechaHoraInicio.take(10) >= desde } else null,
                hizoRutinaHoy = if (progreso) delPaciente.any { it.fechaHoraInicio.startsWith(hoy.toString()) } else null,
                semaforo = if (progreso) delPaciente.lastOrNull()?.semaforo else null,
                racha = if (progreso) recompensas.racha(v.pacienteId) else null,
            )
        }
    }

    /**
     * Copia al acompañante (con permiso CITAS) los avisos de citas del paciente. Se conecta a
     * AvisosServicio.alCrear; las copias son para cuentas ACOMPANANTE y no se vuelven a copiar.
     */
    fun alAviso(aviso: Aviso) {
        if (aviso.tipo !in AVISOS_DE_CITAS) return
        val cuenta = cuentas.usuario(aviso.usuarioId)?.takeIf { it.rol == Rol.PACIENTE } ?: return
        val pacienteId = cuenta.pacienteId ?: return
        delPaciente(pacienteId).filter { it.acompananteId != null && PermisoAcompanante.CITAS in it.permisos }.forEach {
            avisos.aviso(it.acompananteId!!, aviso.tipo, "${cuenta.nombre}: ${aviso.titulo}", aviso.mensaje, pacienteId, aviso.citaId)
        }
    }

    /** Datos de demostración: vínculo ya activo. */
    fun vinculoDemo(pacienteId: Int, paciente: String, cuenta: UsuarioRegistrado, permisos: List<PermisoAcompanante>): Vinculo =
        vinculos.values.firstOrNull { it.acompananteId == cuenta.id && it.pacienteId == pacienteId && it.activo }
            ?: Vinculo(siguiente.getAndIncrement(), pacienteId, paciente, cuenta.nombre, cuenta.id, cuenta.usuario, permisos, creado = reloj.millis()).also(::guardar)

    private fun permisosTexto(p: List<PermisoAcompanante>) = p.joinToString(" y ") { if (it == PermisoAcompanante.CITAS) "tus citas" else "tu progreso" }

    private fun guardar(v: Vinculo) {
        vinculos[v.id] = v
        col.guardar(v)
    }
}

/**
 * BITÁCORA (RF-1002): toda operación que cambia datos (POST, PUT, PATCH, DELETE en /api)
 * queda registrada con usuario, fecha y hora, ruta, resultado y origen. No guarda el cuerpo
 * de la petición: ahí viajan contraseñas y datos de salud.
 */
class BitacoraServicio(
    private val reloj: Clock = Clock.systemUTC(),
    almacen: AlmacenDocumentos = AlmacenEnMemoria(),
    json: Json = Json { ignoreUnknownKeys = true },
) {
    companion object {
        const val MAXIMO = 5_000
    }

    private val col = Coleccion(almacen, "bitacora", EntradaBitacora.serializer(), json) { it.id.toString() }
    private val entradas = ConcurrentHashMap<Long, EntradaBitacora>().apply { col.cargar().forEach { put(it.id, it) } }
    private val siguiente = AtomicLong((entradas.keys.maxOrNull() ?: 0L) + 1)

    fun registrar(usuario: UsuarioPublico?, metodo: String, ruta: String, estado: Int, origen: String, agente: String?) {
        val cliente = when {
            agente == null -> "otro"
            agente.contains("Ktor", ignoreCase = true) || agente.contains("okhttp", ignoreCase = true) -> "app"
            agente.contains("Mozilla", ignoreCase = true) -> "web"
            else -> "otro"
        }
        val e = EntradaBitacora(
            siguiente.getAndIncrement(), reloj.millis(), usuario?.id, usuario?.usuario, metodo,
            DescriptorBitacora.ocultarRuta(ruta).take(200), estado, origen.take(60), cliente,
            nombre = usuario?.nombre, rol = usuario?.rol,
        )
        entradas[e.id] = e
        runCatching { col.guardar(e) }
        // Conserva las más recientes.
        if (entradas.size > MAXIMO) {
            entradas.keys.sorted().take(entradas.size - MAXIMO).forEach { id ->
                entradas.remove(id)
                runCatching { col.borrar(id.toString()) }
            }
        }
    }

    /** Lo conecta Application: busca los nombres de pacientes, citas, premios y cobros. */
    var descriptor: DescriptorBitacora? = null

    fun listar(usuarioId: Int? = null, limite: Int = 200): List<EntradaBitacora> =
        entradas.values.filter { usuarioId == null || it.usuarioId == usuarioId }.sortedByDescending { it.id }.take(limite.coerceIn(1, 1000))
            .map { e -> descriptor?.let { d -> runCatching { d.describir(e) }.getOrNull() } ?: e }
}
