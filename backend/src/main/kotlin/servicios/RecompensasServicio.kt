package com.terapid.physiogestion.servicios

import com.terapid.physiogestion.datos.AlmacenDocumentos
import com.terapid.physiogestion.datos.AlmacenEnMemoria
import com.terapid.physiogestion.datos.Coleccion
import com.terapid.physiogestion.modelos.Canje
import com.terapid.physiogestion.modelos.EstadoCanje
import com.terapid.physiogestion.modelos.EstadoCita
import com.terapid.physiogestion.modelos.PanelRecompensas
import com.terapid.physiogestion.modelos.Recompensa
import com.terapid.physiogestion.modelos.RecompensaSolicitud
import com.terapid.physiogestion.modelos.ResolverCanje
import com.terapid.physiogestion.modelos.Rol
import com.terapid.physiogestion.modelos.SaldoPuntos
import com.terapid.physiogestion.modelos.TipoAviso
import com.terapid.physiogestion.modelos.UsuarioPublico
import com.terapid.physiogestion.plugins.Conflicto
import com.terapid.physiogestion.plugins.DatosNoProcesables
import io.ktor.server.plugins.NotFoundException
import kotlinx.serialization.json.Json
import java.time.Clock
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * GAMIFICACIÓN (RF-501 a RF-508): los puntos se calculan en el servidor con las sesiones
 * y las asistencias, con las mismas reglas que la app (ReglasPuntos): 10 por ejercicio,
 * 20 extra por rutina completa, tope de 60 al día; 15 por cita atendida.
 *
 * El paciente pide un canje y sus puntos quedan APARTADOS; solo al autorizarlo recepción
 * se descuentan (RF-506). Un canje sin autorización nunca se concreta (RF-507).
 */
class RecompensasServicio(
    private val cuentas: AutenticacionServicio,
    private val clinica: ClinicaServicio,
    private val sesiones: SesionesServicio,
    private val avisos: AvisosServicio,
    private val reloj: Clock = Clock.systemUTC(),
    almacen: AlmacenDocumentos = AlmacenEnMemoria(),
    json: Json = Json { ignoreUnknownKeys = true },
) {
    companion object {
        const val POR_EJERCICIO = 10
        const val BONO_RUTINA_COMPLETA = 20
        const val TOPE_DIARIO = 60
        const val POR_ASISTENCIA = 15

        /** Nivel y puntos ganados (históricos) a partir de los cuales se alcanza. */
        val NIVELES = listOf(0 to "Brote", 150 to "Explorador", 400 to "Constante", 800 to "Imparable", 1500 to "Leyenda")
    }

    private val colRecompensas = Coleccion(almacen, "recompensas", Recompensa.serializer(), json) { it.id.toString() }
    private val colCanjes = Coleccion(almacen, "canjes", Canje.serializer(), json) { it.id.toString() }
    private val recompensas = ConcurrentHashMap<Int, Recompensa>().apply { colRecompensas.cargar().forEach { put(it.id, it) } }
    private val canjes = ConcurrentHashMap<Int, Canje>().apply { colCanjes.cargar().forEach { put(it.id, it) } }
    private val siguienteRecompensa = AtomicInteger((recompensas.keys.maxOrNull() ?: 0) + 1)
    private val siguienteCanje = AtomicInteger((canjes.keys.maxOrNull() ?: 0) + 1)

    private fun hoy(): LocalDate = clinica.hoy()

    // ======================================================================= PUNTOS

    fun saldo(pacienteId: Int): SaldoPuntos {
        val porDia = sesiones.deUnPaciente(pacienteId).groupBy { it.fechaHoraInicio.take(10) }
        val porSesiones = porDia.values.sumOf { delDia ->
            delDia.sumOf { s ->
                s.ejercicios.map { it.idEjercicio }.distinct().size * POR_EJERCICIO +
                    if (s.porcentajeCumplimiento >= 100) BONO_RUTINA_COMPLETA else 0
            }.coerceAtMost(TOPE_DIARIO)
        }
        val porAsistencia = clinica.citasDelPaciente(pacienteId).count { it.estado == EstadoCita.ATENDIDA } * POR_ASISTENCIA
        val propios = canjes.values.filter { it.pacienteId == pacienteId }
        val gastados = propios.filter { it.estado == EstadoCanje.AUTORIZADO }.sumOf { it.costo }
        val apartados = propios.filter { it.estado == EstadoCanje.PENDIENTE }.sumOf { it.costo }
        val ganados = porSesiones + porAsistencia
        val indice = NIVELES.indexOfLast { ganados >= it.first }
        val siguiente = NIVELES.getOrNull(indice + 1)
        return SaldoPuntos(
            pacienteId = pacienteId,
            ganados = ganados,
            porSesiones = porSesiones,
            porAsistencia = porAsistencia,
            gastados = gastados,
            apartados = apartados,
            disponibles = (ganados - gastados - apartados).coerceAtLeast(0),
            nivel = indice + 1,
            nombreNivel = NIVELES[indice].second,
            faltanParaSiguiente = siguiente?.let { it.first - ganados } ?: 0,
            racha = racha(pacienteId),
        )
    }

    /**
     * Días seguidos con al menos una sesión, contando hacia atrás desde hoy (o ayer, si hoy
     * todavía no entrena). Un día sin sesión por semana no la rompe: es el día de gracia (RF-502).
     */
    fun racha(pacienteId: Int): Int {
        val dias = sesiones.deUnPaciente(pacienteId).map { it.fechaHoraInicio.take(10) }.toSet()
        var dia = hoy()
        if (dia.toString() !in dias) dia = dia.minusDays(1)
        var racha = 0
        var graciaUsadaEn: LocalDate? = null
        while (true) {
            if (dia.toString() in dias) {
                racha++
            } else if (racha > 0 && (graciaUsadaEn == null || graciaUsadaEn.minusDays(7) >= dia) && dia.minusDays(1).toString() in dias) {
                graciaUsadaEn = dia
            } else {
                break
            }
            dia = dia.minusDays(1)
        }
        return racha
    }

    fun panel(pacienteId: Int, paraPaciente: Boolean): PanelRecompensas = PanelRecompensas(
        saldo = saldo(pacienteId),
        recompensas = if (paraPaciente) vigentes() else catalogo(),
        canjes = canjes.values.filter { it.pacienteId == pacienteId }.sortedByDescending { it.creado },
    )

    // ======================================================================= CATÁLOGO (RF-505)

    fun catalogo(): List<Recompensa> = recompensas.values.sortedBy { it.costo }

    fun vigentes(): List<Recompensa> {
        val hoy = hoy().toString()
        return catalogo().filter { it.activa && (it.vigenteHasta == null || it.vigenteHasta >= hoy) }
    }

    fun crear(s: RecompensaSolicitud): Recompensa {
        val r = validar(siguienteRecompensa.getAndIncrement(), s)
        recompensas[r.id] = r
        colRecompensas.guardar(r)
        return r
    }

    fun editar(id: Int, s: RecompensaSolicitud): Recompensa {
        if (!recompensas.containsKey(id)) throw NotFoundException("La recompensa $id no existe.")
        val r = validar(id, s)
        recompensas[id] = r
        colRecompensas.guardar(r)
        return r
    }

    private fun validar(id: Int, s: RecompensaSolicitud): Recompensa {
        val nombre = s.nombre.trim().replace(Regex("\\s+"), " ")
        if (nombre.length !in 3..60) throw DatosNoProcesables("El nombre de la recompensa debe tener de 3 a 60 caracteres.")
        if (s.descripcion.length > 200) throw DatosNoProcesables("La descripción puede tener máximo 200 caracteres.")
        if (s.costo !in 10..10_000) throw DatosNoProcesables("El costo debe ser de 10 a 10,000 puntos.")
        val vigencia = s.vigenteHasta?.trim()?.takeIf { it.isNotEmpty() }?.also {
            runCatching { LocalDate.parse(it) }.getOrElse { throw DatosNoProcesables("La vigencia debe tener el formato 2026-12-31.") }
        }
        return Recompensa(id, nombre, s.descripcion.trim(), s.costo, vigencia, s.activa)
    }

    // ======================================================================= CANJES (RF-506, RF-507)

    fun canjes(estado: EstadoCanje? = null): List<Canje> =
        canjes.values.filter { estado == null || it.estado == estado }.sortedByDescending { it.creado }

    @Synchronized
    fun solicitarCanje(paciente: UsuarioPublico, recompensaId: Int): Canje {
        val pacienteId = paciente.pacienteId ?: throw DatosNoProcesables("Tu cuenta no tiene expediente de paciente.")
        val r = vigentes().firstOrNull { it.id == recompensaId } ?: throw DatosNoProcesables("Esa recompensa ya no está disponible.")
        if (canjes.values.any { it.pacienteId == pacienteId && it.recompensaId == recompensaId && it.estado == EstadoCanje.PENDIENTE }) {
            throw Conflicto("Ya pediste esta recompensa; recepción la está revisando.")
        }
        val saldo = saldo(pacienteId)
        if (saldo.disponibles < r.costo) {
            throw DatosNoProcesables("Te faltan ${r.costo - saldo.disponibles} puntos para esta recompensa.")
        }
        val canje = Canje(siguienteCanje.getAndIncrement(), pacienteId, paciente.nombre, r.id, r.nombre, r.costo, creado = reloj.millis())
        guardar(canje)
        personalDeRecepcion().forEach {
            avisos.aviso(it, TipoAviso.CANJE_SOLICITADO, "${paciente.nombre} pidió un canje", "${r.nombre} por ${r.costo} puntos. Autorízalo cuando se lo entregues.", pacienteId)
        }
        return canje
    }

    @Synchronized
    fun resolver(id: Int, s: ResolverCanje, quien: UsuarioPublico): Canje {
        val actual = canjes[id] ?: throw NotFoundException("El canje $id no existe.")
        if (actual.estado != EstadoCanje.PENDIENTE) throw Conflicto("Ese canje ya se resolvió.")
        val nota = s.nota?.trim()?.takeIf { it.isNotEmpty() }?.take(200)
        if (!s.autorizar && (nota == null || nota.length < 3)) throw DatosNoProcesables("Escribe por qué se rechaza el canje.")
        val resuelto = actual.copy(
            estado = if (s.autorizar) EstadoCanje.AUTORIZADO else EstadoCanje.RECHAZADO,
            resuelto = reloj.millis(),
            resueltoPor = quien.nombre,
            nota = nota,
        )
        guardar(resuelto)
        cuentaDelPaciente(actual.pacienteId)?.let {
            avisos.aviso(
                it, TipoAviso.CANJE_RESUELTO,
                if (s.autorizar) "¡Canje autorizado!" else "No se pudo hacer tu canje",
                if (s.autorizar) "${actual.recompensa}: se descontaron ${actual.costo} puntos. ¡Disfrútala!"
                else "${actual.recompensa}: $nota. Tus puntos siguen disponibles.",
                actual.pacienteId,
            )
        }
        return resuelto
    }

    /** Datos de demostración: canje ya resuelto sin avisos. */
    fun canjeDemo(pacienteId: Int, paciente: String, r: Recompensa, estado: EstadoCanje, diasAtras: Int): Canje {
        val creado = reloj.millis() - diasAtras * 86_400_000L
        return Canje(siguienteCanje.getAndIncrement(), pacienteId, paciente, r.id, r.nombre, r.costo, estado, creado,
            resuelto = if (estado == EstadoCanje.PENDIENTE) null else creado + 3_600_000L,
            resueltoPor = if (estado == EstadoCanje.PENDIENTE) null else "Ana Torres Vega").also(::guardar)
    }

    private fun guardar(c: Canje) {
        canjes[c.id] = c
        colCanjes.guardar(c)
    }

    private fun personalDeRecepcion(): List<Int> =
        cuentas.usuarios().filter { it.activo && (it.rol == Rol.RECEPCIONISTA || it.rol == Rol.ADMINISTRADOR) }.map { it.id }

    private fun cuentaDelPaciente(pacienteId: Int): Int? =
        cuentas.usuarios().firstOrNull { it.rol == Rol.PACIENTE && it.pacienteId == pacienteId }?.id
}
