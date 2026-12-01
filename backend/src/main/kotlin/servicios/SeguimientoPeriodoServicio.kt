package com.terapid.physiogestion.servicios

import com.terapid.physiogestion.modelos.BarraSeguimiento
import com.terapid.physiogestion.modelos.PeriodoSeguimiento
import com.terapid.physiogestion.modelos.Semaforo
import com.terapid.physiogestion.modelos.SeguimientoPeriodo
import com.terapid.physiogestion.modelos.SesionTerapia
import com.terapid.physiogestion.plugins.DatosNoProcesables
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

/**
 * SEGUIMIENTO POR PERIODO: el avance del paciente en un día, una semana, un mes o un año,
 * según lo pida el fisioterapeuta o el propio paciente. Junta las sesiones de la rutina y
 * el dolor registrado fuera de ellas, y lo resume en una frase y en barras.
 */
class SeguimientoPeriodoServicio(
    private val clinica: ClinicaServicio,
    private val sesiones: SesionesServicio,
    private val seguimiento: SeguimientoClinicoServicio,
) {
    companion object {
        private val ES: Locale = Locale.forLanguageTag("es-MX")
        private val DIA_LARGO = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", ES)
        private val MES_ANIO = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", ES)
    }

    fun calcular(pacienteId: Int, periodo: PeriodoSeguimiento, fecha: LocalDate?, paraPaciente: Boolean): SeguimientoPeriodo {
        val hoy = clinica.hoy()
        val base = fecha ?: hoy
        if (base.isAfter(hoy.plusDays(1))) throw DatosNoProcesables("No hay seguimiento de fechas futuras.")
        val (desde, hasta) = rango(periodo, base)
        val hastaReal = minOf(hasta, hoy)
        val todas = sesiones.deUnPaciente(pacienteId)
        val delPeriodo = todas.filter { fechaDe(it)?.let { d -> !d.isBefore(desde) && !d.isAfter(hasta) } == true }
        val dolorExtra = seguimiento.dolorDe(pacienteId).filter {
            runCatching { LocalDateTime.parse(it.fechaHora).toLocalDate() }.getOrNull()?.let { d -> !d.isBefore(desde) && !d.isAfter(hasta) } == true
        }

        val diasActivos = delPeriodo.mapNotNull { fechaDe(it) }.distinct().size
        val diasDelPeriodo = if (hastaReal.isBefore(desde)) 0 else (hastaReal.toEpochDay() - desde.toEpochDay() + 1).toInt()
        val cumplimiento = delPeriodo.takeIf { it.isNotEmpty() }?.map { it.porcentajeCumplimiento }?.average()?.roundToInt()
        val antes = delPeriodo.takeIf { it.isNotEmpty() }?.map { it.dolorAntes }?.average()?.redondear()
        val despues = delPeriodo.takeIf { it.isNotEmpty() }?.map { it.dolorDespues }?.average()?.redondear()
        val ejercicios = delPeriodo.flatMap { it.ejercicios }
        val enRojo = delPeriodo.count { it.semaforo == Semaforo.ROJO }
        val dolorMaximo = (delPeriodo.map { it.dolorDespues } + dolorExtra.map { it.nivel }).maxOrNull()

        val anterior = mover(periodo, desde, -1)
        val siguiente = mover(periodo, desde, 1).takeIf { !it.isAfter(hoy) }

        return SeguimientoPeriodo(
            periodo = periodo,
            fecha = base.toString(),
            desde = desde.toString(),
            hasta = hasta.toString(),
            titulo = titulo(periodo, desde, hasta),
            anterior = anterior.toString(),
            siguiente = siguiente?.toString(),
            sesiones = delPeriodo.size,
            diasActivos = diasActivos,
            diasDelPeriodo = diasDelPeriodo,
            cumplimiento = cumplimiento,
            dolorAntes = antes,
            dolorDespues = despues,
            ejerciciosRealizados = ejercicios.size,
            ejerciciosVerificados = ejercicios.count { it.verificado },
            sesionesEnRojo = enRojo,
            reportesDolor = dolorExtra.size,
            dolorMaximo = dolorMaximo,
            resumen = resumen(periodo, desde, !hoy.isBefore(desde) && !hoy.isAfter(hasta), delPeriodo.size, diasActivos, diasDelPeriodo, cumplimiento, antes, despues, enRojo, dolorExtra.size, paraPaciente),
            barras = barras(periodo, desde, hasta, delPeriodo),
            sesionesDelPeriodo = if (periodo == PeriodoSeguimiento.DIA || periodo == PeriodoSeguimiento.SEMANA) delPeriodo.sortedByDescending { it.fechaHoraInicio }.take(20) else emptyList(),
        )
    }

    private fun rango(p: PeriodoSeguimiento, d: LocalDate): Pair<LocalDate, LocalDate> = when (p) {
        PeriodoSeguimiento.DIA -> d to d
        PeriodoSeguimiento.SEMANA -> d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).let { it to it.plusDays(6) }
        PeriodoSeguimiento.MES -> d.withDayOfMonth(1) to d.with(TemporalAdjusters.lastDayOfMonth())
        PeriodoSeguimiento.ANIO -> d.withDayOfYear(1) to d.with(TemporalAdjusters.lastDayOfYear())
    }

    private fun mover(p: PeriodoSeguimiento, desde: LocalDate, n: Long): LocalDate = when (p) {
        PeriodoSeguimiento.DIA -> desde.plusDays(n)
        PeriodoSeguimiento.SEMANA -> desde.plusWeeks(n)
        PeriodoSeguimiento.MES -> desde.plusMonths(n)
        PeriodoSeguimiento.ANIO -> desde.plusYears(n)
    }

    private fun titulo(p: PeriodoSeguimiento, desde: LocalDate, hasta: LocalDate): String = when (p) {
        PeriodoSeguimiento.DIA -> desde.format(DIA_LARGO).replaceFirstChar { it.uppercase() }
        PeriodoSeguimiento.SEMANA -> if (desde.month == hasta.month) {
            "Del ${desde.dayOfMonth} al ${hasta.dayOfMonth} de ${hasta.format(MES_ANIO)}"
        } else {
            "Del ${desde.dayOfMonth} de ${mes(desde)} al ${hasta.dayOfMonth} de ${hasta.format(MES_ANIO)}"
        }
        PeriodoSeguimiento.MES -> desde.format(MES_ANIO).replaceFirstChar { it.uppercase() }
        PeriodoSeguimiento.ANIO -> "Año ${desde.year}"
    }

    private fun barras(p: PeriodoSeguimiento, desde: LocalDate, hasta: LocalDate, lista: List<SesionTerapia>): List<BarraSeguimiento> {
        fun barra(etiqueta: String, clave: String, grupo: List<SesionTerapia>) = BarraSeguimiento(
            etiqueta = etiqueta,
            clave = clave,
            sesiones = grupo.size,
            cumplimiento = grupo.takeIf { it.isNotEmpty() }?.map { it.porcentajeCumplimiento }?.average()?.roundToInt(),
            dolorAntes = grupo.takeIf { it.isNotEmpty() }?.map { it.dolorAntes }?.average()?.redondear(),
            dolorDespues = grupo.takeIf { it.isNotEmpty() }?.map { it.dolorDespues }?.average()?.redondear(),
        )
        return when (p) {
            PeriodoSeguimiento.DIA -> lista.sortedBy { it.fechaHoraInicio }.map { s ->
                barra(s.fechaHoraInicio.substringAfter('T').take(5), s.fechaHoraInicio, listOf(s))
            }
            PeriodoSeguimiento.SEMANA, PeriodoSeguimiento.MES -> generateSequence(desde) { it.plusDays(1) }.takeWhile { !it.isAfter(hasta) }.map { d ->
                val etiqueta = if (p == PeriodoSeguimiento.SEMANA) "${d.dayOfWeek.getDisplayName(TextStyle.SHORT, ES).trimEnd('.')} ${d.dayOfMonth}" else "${d.dayOfMonth}"
                barra(etiqueta, d.toString(), lista.filter { fechaDe(it) == d })
            }.toList()
            PeriodoSeguimiento.ANIO -> (1..12).map { m ->
                val inicio = desde.withMonth(m)
                barra(inicio.month.getDisplayName(TextStyle.SHORT, ES).trimEnd('.'), inicio.toString().take(7), lista.filter { fechaDe(it)?.let { d -> d.monthValue == m } == true })
            }
        }
    }

    private fun resumen(
        p: PeriodoSeguimiento, desde: LocalDate, actual: Boolean, n: Int, dias: Int, diasPeriodo: Int,
        cumplimiento: Int?, antes: Double?, despues: Double?, enRojo: Int, reportes: Int, paraPaciente: Boolean,
    ): String {
        // «Hoy», «Esta semana»… si el periodo es el actual; si no, «Ese día», «En octubre»…
        val cuando = when (p) {
            PeriodoSeguimiento.DIA -> if (actual) "Hoy" else "Ese día"
            PeriodoSeguimiento.SEMANA -> if (actual) "Esta semana" else "Esa semana"
            PeriodoSeguimiento.MES -> if (actual) "Este mes" else "En ${mes(desde)}"
            PeriodoSeguimiento.ANIO -> if (actual) "Este año" else "En ${desde.year}"
        }
        val hizo = if (paraPaciente) "hiciste" else "hizo"
        if (n == 0) {
            val sin = if (paraPaciente) "no registraste sesiones de tu rutina" else "no registró sesiones de su rutina"
            return "$cuando $sin." + (if (reportes > 0) " Hubo $reportes ${if (reportes == 1) "registro" else "registros"} de dolor fuera de la sesión." else "")
        }
        return buildString {
            if (p == PeriodoSeguimiento.DIA) {
                append("$cuando $hizo ${if (n == 1) "1 sesión" else "$n sesiones"} de ${if (paraPaciente) "tu" else "su"} rutina")
            } else {
                val pct = if (diasPeriodo > 0) " (${(dias * 100.0 / diasPeriodo).roundToInt()} %)" else ""
                append("$cuando $hizo ${if (paraPaciente) "tu" else "su"} rutina $dias de $diasPeriodo días$pct")
            }
            cumplimiento?.let { append(", con $it % de los ejercicios en promedio") }
            append(".")
            if (antes != null && despues != null) {
                val dolor = if (paraPaciente) "Tu dolor" else "Su dolor"
                append(
                    when {
                        despues <= antes - 0.5 -> " $dolor bajó al entrenar: de ${uno(antes)} a ${uno(despues)} en promedio."
                        despues >= antes + 0.5 -> " $dolor subió al entrenar: de ${uno(antes)} a ${uno(despues)} en promedio."
                        else -> " $dolor se mantuvo en ${uno(despues)} en promedio."
                    }
                )
            }
            if (enRojo > 0) append(" ${if (enRojo == 1) "1 sesión terminó" else "$enRojo sesiones terminaron"} con dolor alto.")
            if (reportes > 0) append(" ${if (reportes == 1) "1 registro" else "$reportes registros"} de dolor fuera de la sesión.")
        }
    }

    private fun fechaDe(s: SesionTerapia): LocalDate? = runCatching { LocalDate.parse(s.fechaHoraInicio.take(10)) }.getOrNull()
    private fun mes(d: LocalDate) = d.month.getDisplayName(TextStyle.FULL, ES)
    private fun Double.redondear(): Double = (this * 10).roundToInt() / 10.0
    private fun uno(v: Double): String = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()
}
