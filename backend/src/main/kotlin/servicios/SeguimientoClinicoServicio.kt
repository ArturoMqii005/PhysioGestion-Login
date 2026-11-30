package com.terapid.physiogestion.servicios

import com.terapid.physiogestion.datos.AlmacenDocumentos
import com.terapid.physiogestion.datos.AlmacenEnMemoria
import com.terapid.physiogestion.datos.Coleccion
import com.terapid.physiogestion.modelos.Mensaje
import com.terapid.physiogestion.modelos.RegistroDolor
import com.terapid.physiogestion.modelos.RegistroDolorSolicitud
import com.terapid.physiogestion.modelos.Rol
import com.terapid.physiogestion.modelos.TipoAviso
import com.terapid.physiogestion.modelos.UsuarioPublico
import com.terapid.physiogestion.plugins.AccesoDenegado
import com.terapid.physiogestion.plugins.DatosNoProcesables
import kotlinx.serialization.json.Json
import java.time.Clock
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * SEGUIMIENTO CLÍNICO entre consultas:
 *  - Mensajes entre el fisioterapeuta y su paciente (RF-604, RF-605): llegan como aviso y push.
 *  - Registro de dolor fuera de sesión (RF-606): si alcanza el umbral de la rutina, avisa al fisioterapeuta.
 *  - Historial completo del paciente en CSV para Excel (RF-607).
 */
class SeguimientoClinicoServicio(
    private val cuentas: AutenticacionServicio,
    private val clinica: ClinicaServicio,
    private val sesiones: SesionesServicio,
    private val avisos: AvisosServicio,
    private val recompensas: RecompensasServicio,
    private val reloj: Clock = Clock.systemUTC(),
    almacen: AlmacenDocumentos = AlmacenEnMemoria(),
    json: Json = Json { ignoreUnknownKeys = true },
) {
    private val colMensajes = Coleccion(almacen, "mensajes", Mensaje.serializer(), json) { it.id.toString() }
    private val colDolor = Coleccion(almacen, "dolor_fuera_de_sesion", RegistroDolor.serializer(), json) { it.id.toString() }
    private val mensajes = ConcurrentHashMap<Int, Mensaje>().apply { colMensajes.cargar().forEach { put(it.id, it) } }
    private val dolor = ConcurrentHashMap<Int, RegistroDolor>().apply { colDolor.cargar().forEach { put(it.id, it) } }
    private val siguienteMensaje = AtomicInteger((mensajes.keys.maxOrNull() ?: 0) + 1)
    private val siguienteDolor = AtomicInteger((dolor.keys.maxOrNull() ?: 0) + 1)

    private fun ahoraLocal(): LocalDateTime = LocalDateTime.ofInstant(reloj.instant(), ClinicaServicio.ZONA).truncatedTo(ChronoUnit.MINUTES)

    // ======================================================================= MENSAJES

    /** Conversación de un paciente, de la más antigua a la más reciente. */
    fun conversacion(pacienteId: Int): List<Mensaje> = mensajes.values.filter { it.pacienteId == pacienteId }.sortedBy { it.id }

    /** El personal escribe al paciente (fisioterapeuta asignado, recepción o administración). */
    fun escribirAlPaciente(autor: UsuarioPublico, pacienteId: Int, texto: String, avisar: Boolean = true): Mensaje {
        if (autor.rol !in setOf(Rol.FISIOTERAPEUTA, Rol.RECEPCIONISTA, Rol.ADMINISTRADOR) || !clinica.puedeVer(autor, pacienteId)) throw AccesoDenegado()
        val m = guardarMensaje(pacienteId, autor, texto, delPaciente = false)
        if (avisar) {
            cuentaDelPaciente(pacienteId)?.let {
                avisos.aviso(it, TipoAviso.MENSAJE, "Mensaje de ${autor.nombre}", m.texto.take(120), pacienteId)
            }
        }
        return m
    }

    /** El paciente responde: le llega a su fisioterapeuta. */
    fun escribirAlFisioterapeuta(paciente: UsuarioPublico, texto: String, avisar: Boolean = true): Mensaje {
        val pacienteId = paciente.pacienteId ?: throw AccesoDenegado()
        val m = guardarMensaje(pacienteId, paciente, texto, delPaciente = true)
        if (avisar) {
            clinica.asignacionDe(pacienteId)?.fisioterapeutaId?.let {
                avisos.aviso(it, TipoAviso.MENSAJE, "Mensaje de ${paciente.nombre}", m.texto.take(120), pacienteId)
            }
        }
        return m
    }

    /** Marca como leídos los mensajes que le escribieron a [lector] en esa conversación (RF-605). */
    fun marcarLeidos(pacienteId: Int, lectorEsPaciente: Boolean): Int {
        val pendientes = mensajes.values.filter { it.pacienteId == pacienteId && !it.leido && it.delPaciente != lectorEsPaciente }
        pendientes.forEach { guardar(it.copy(leido = true)) }
        return pendientes.size
    }

    private fun guardarMensaje(pacienteId: Int, autor: UsuarioPublico, texto: String, delPaciente: Boolean): Mensaje {
        val limpio = texto.trim()
        if (limpio.length !in 1..500) throw DatosNoProcesables("El mensaje debe tener de 1 a 500 caracteres.")
        return Mensaje(siguienteMensaje.getAndIncrement(), pacienteId, autor.id, autor.nombre, delPaciente, limpio, reloj.millis()).also(::guardar)
    }

    private fun guardar(m: Mensaje) {
        mensajes[m.id] = m
        colMensajes.guardar(m)
    }

    // ======================================================================= DOLOR FUERA DE SESIÓN

    fun dolorDe(pacienteId: Int): List<RegistroDolor> = dolor.values.filter { it.pacienteId == pacienteId }.sortedByDescending { it.fechaHora }

    fun registrarDolor(paciente: UsuarioPublico, s: RegistroDolorSolicitud, avisar: Boolean = true): RegistroDolor {
        val pacienteId = paciente.pacienteId ?: throw AccesoDenegado()
        if (s.nivel !in 0..10) throw DatosNoProcesables("El dolor se registra en una escala de 0 a 10.")
        val zona = s.zona?.trim()?.takeIf { it.isNotEmpty() }
        if (zona != null && zona.length > 40) throw DatosNoProcesables("La zona puede tener máximo 40 caracteres.")
        val nota = s.nota?.trim()?.takeIf { it.isNotEmpty() }
        if (nota != null && nota.length > 200) throw DatosNoProcesables("La nota puede tener máximo 200 caracteres.")
        val cuando = s.fechaHora?.let {
            runCatching { LocalDateTime.parse(it).truncatedTo(ChronoUnit.MINUTES) }.getOrElse { throw DatosNoProcesables("La fecha debe tener el formato 2026-12-01T19:30.") }
        } ?: ahoraLocal()
        if (cuando.isAfter(ahoraLocal().plusMinutes(5))) throw DatosNoProcesables("No se puede registrar dolor en el futuro.")
        val r = RegistroDolor(siguienteDolor.getAndIncrement(), pacienteId, s.nivel, zona, nota, cuando.toString(), reloj.millis())
        dolor[r.id] = r
        colDolor.guardar(r)
        val umbral = clinica.rutinaDe(pacienteId)?.umbralDolor ?: 7
        if (avisar && s.nivel >= umbral) {
            clinica.asignacionDe(pacienteId)?.fisioterapeutaId?.let {
                avisos.aviso(
                    it, TipoAviso.DOLOR_ALTO, "Dolor alto fuera de sesión: ${paciente.nombre}",
                    "Registró ${s.nivel}/10${zona?.let { z -> " en $z" } ?: ""} (su límite es $umbral).${nota?.let { n -> " «$n»" } ?: ""}",
                    pacienteId,
                )
            }
        }
        return r
    }

    // ======================================================================= HISTORIAL (CSV)

    /** Historial completo del paciente para abrir en Excel (UTF-8 con BOM para que respete los acentos). */
    fun historialCsv(pacienteId: Int): String {
        val p = clinica.paciente(pacienteId)
        val rutina = clinica.rutinaDe(pacienteId)
        val nombres = rutina?.ejercicios?.associate { it.id to it.nombre }.orEmpty()
        val saldo = recompensas.saldo(pacienteId)
        val f = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ClinicaServicio.ZONA)
        val b = StringBuilder("﻿")
        fun fila(vararg celdas: Any?) = b.append(celdas.joinToString(",") { csv(it) }).append("\r\n")

        fila("Historial de ${p.nombre}", "Expediente ${p.pacienteId}", "Generado ${f.format(reloj.instant())}")
        rutina?.let { fila("Rutina", it.metaFuncional, "Fisioterapeuta: ${it.fisioterapeuta}", "Límite de dolor ${it.umbralDolor}/10") }
        fila("Puntos", "Ganados ${saldo.ganados}", "Disponibles ${saldo.disponibles}", "Nivel ${saldo.nivel} ${saldo.nombreNivel}", "Racha ${saldo.racha} días")
        b.append("\r\n")

        fila("SESIONES")
        fila("Inicio", "Fin", "Cumplimiento %", "Dolor antes", "Dolor después", "Dificultad", "Semáforo", "Ejercicios", "Observación")
        sesiones.deUnPaciente(pacienteId).forEach { s ->
            val ejercicios = s.ejercicios.joinToString(" | ") { e ->
                "${nombres[e.idEjercicio] ?: "Ejercicio ${e.idEjercicio}"}: ${e.repeticionesRealizadas} rep" +
                    (e.anguloMaximo?.let { " $it°" } ?: "") + if (e.verificado) " (verificado${e.metodo?.let { m -> " con " + m.name.lowercase() } ?: ""})" else " (declarado)"
            }
            fila(s.fechaHoraInicio.replace('T', ' '), s.fechaHoraFin.replace('T', ' '), s.porcentajeCumplimiento, s.dolorAntes, s.dolorDespues,
                s.dificultad.name.lowercase(), s.semaforo.name.lowercase(), ejercicios, s.observacion)
        }
        b.append("\r\n")

        fila("DOLOR FUERA DE SESIÓN")
        fila("Fecha y hora", "Nivel", "Zona", "Nota")
        dolorDe(pacienteId).sortedBy { it.fechaHora }.forEach { fila(it.fechaHora.replace('T', ' '), it.nivel, it.zona, it.nota) }
        b.append("\r\n")

        fila("CITAS")
        fila("Fecha", "Hora", "Fisioterapeuta", "Motivo", "Estado", "Nota")
        clinica.citasDelPaciente(pacienteId).forEach { fila(it.fecha, it.hora, it.fisioterapeuta, it.motivo, it.estado.name.lowercase(), it.nota) }
        b.append("\r\n")

        fila("CANJES")
        fila("Fecha", "Recompensa", "Puntos", "Estado", "Atendió")
        recompensas.panel(pacienteId, paraPaciente = false).canjes.sortedBy { it.creado }
            .forEach { fila(f.format(java.time.Instant.ofEpochMilli(it.creado)), it.recompensa, it.costo, it.estado.name.lowercase(), it.resueltoPor) }
        return b.toString()
    }

    private fun csv(valor: Any?): String {
        val t = valor?.toString() ?: return ""
        // Evita que Excel interprete el texto como fórmula (inyección CSV).
        val seguro = if (t.isNotEmpty() && t[0] in "=+-@" && t.toDoubleOrNull() == null) "'$t" else t
        return if (seguro.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + seguro.replace("\"", "\"\"") + "\"" else seguro
    }

    private fun cuentaDelPaciente(pacienteId: Int): Int? =
        cuentas.usuarios().firstOrNull { it.rol == Rol.PACIENTE && it.pacienteId == pacienteId }?.id
}
