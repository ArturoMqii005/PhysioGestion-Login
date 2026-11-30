package com.terapid.physiogestion.servicios

import com.terapid.physiogestion.modelos.CitaSolicitud
import com.terapid.physiogestion.modelos.CrearSesionSolicitud
import com.terapid.physiogestion.modelos.CuentaDemo
import com.terapid.physiogestion.modelos.Dificultad
import com.terapid.physiogestion.modelos.EjercicioAsignado
import com.terapid.physiogestion.modelos.EjercicioRealizado
import com.terapid.physiogestion.modelos.EstadoCanje
import com.terapid.physiogestion.modelos.MetodoMedicion
import com.terapid.physiogestion.modelos.NuevaSolicitudReagenda
import com.terapid.physiogestion.modelos.PermisoAcompanante
import com.terapid.physiogestion.modelos.RecompensaSolicitud
import com.terapid.physiogestion.modelos.RegistroDolorSolicitud
import com.terapid.physiogestion.modelos.ResultadoDemo
import com.terapid.physiogestion.modelos.Rol
import com.terapid.physiogestion.modelos.Rutina
import com.terapid.physiogestion.modelos.RutinaSolicitud
import com.terapid.physiogestion.modelos.UsuarioPublico
import org.slf4j.LoggerFactory
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * DATOS DE DEMOSTRACIÓN: cinco pacientes con historias distintas (al día, irregular, con dolor
 * alto, sin actividad y recién llegado), sus rutinas, tres semanas de sesiones, citas de la
 * semana, mensajes, dolor fuera de sesión, recompensas, canjes, una solicitud de cambio de cita
 * y una acompañante de Jorge. Así la web y la app se ven como en una clínica real.
 *
 * Se carga desde la web (Usuarios › «Cargar datos de demostración», solo administración) y
 * se puede llamar varias veces: si ya están, no los duplica. Todas las cuentas de
 * demostración usan la contraseña [CONTRASENA].
 */
class DatosDemoServicio(
    private val cuentas: AutenticacionServicio,
    private val clinica: ClinicaServicio,
    private val sesiones: SesionesServicio,
    private val recompensas: RecompensasServicio,
    private val seguimiento: SeguimientoClinicoServicio,
    private val acompanantes: AcompanantesServicio,
) {
    companion object {
        const val CONTRASENA = "Demo2026"

        /** «Movilidad de hombro con bastón»: el ejercicio del catálogo que tiene video tutorial. */
        const val EJERCICIO_CON_VIDEO = 13
    }

    private val log = LoggerFactory.getLogger("DatosDemo")

    private data class PacienteDemo(
        val usuario: String,
        val nombre: String,
        val fisio: String,
        val meta: String,
        val umbral: Int,
        val ejercicios: List<Int>,
        /** Días hacia atrás con sesión (0 = hoy). */
        val dias: List<Int>,
        val cumplimiento: (Int) -> Double,
        val dolor: (Int) -> Pair<Int, Int>,
    )

    @Synchronized
    fun cargar(): ResultadoDemo {
        val hoy = clinica.hoy()
        val carlos = cuenta("fisio") ?: cuentas.usuarios().first { it.rol == Rol.FISIOTERAPEUTA }.aPublico()
        val mariana = cuenta("fisio2") ?: carlos
        val yaEstaban = cuentas.usuarios().any { it.usuario == "lucia.demo" }

        val pacientes = listOf(
            PacienteDemo("lucia.demo", "Lucía Hernández Soto", "fisio", "Volver a correr 5 km después de la cirugía de rodilla", 6,
                listOf(1, 5, 6, 12), dias = (0..20).filter { it % 7 != 3 }, cumplimiento = { 1.0 }, dolor = { d -> (3 + d / 7) to (2 + d / 10) }),
            PacienteDemo("miguel.demo", "Miguel Ángel Ortiz Reyes", "fisio2", "Levantar el brazo sin dolor para trabajar", 6,
                listOf(EJERCICIO_CON_VIDEO, 10, 11), dias = listOf(1, 3, 6, 9, 13, 16), cumplimiento = { d -> if (d % 2 == 0) 0.5 else 1.0 }, dolor = { 4 to 4 }),
            PacienteDemo("rosa.demo", "Rosa María Juárez Peña", "fisio", "Caminar 30 minutos sin dolor de espalda", 6,
                listOf(2, 4, 7), dias = listOf(0, 1, 2, 4, 6, 8, 11), cumplimiento = { 1.0 }, dolor = { d -> if (d <= 2) 6 to 8 else 5 to 5 }),
            PacienteDemo("daniel.demo", "Daniel Castillo Mora", "fisio2", "Bajar escaleras sin miedo tras el esguince", 7,
                listOf(3, 12, 9), dias = listOf(5, 6, 8, 10, 12, 14), cumplimiento = { 1.0 }, dolor = { 3 to 2 }),
            PacienteDemo("patricia.demo", "Patricia Gómez Vargas", "fisio", "Subir y bajar del auto sin dolor de cadera", 6,
                listOf(2, 7, 8), dias = listOf(0, 1, 2), cumplimiento = { 1.0 }, dolor = { 4 to 3 }),
        )

        var nSesiones = 0
        var nCitas = 0
        val creadas = mutableListOf<CuentaDemo>()

        if (!yaEstaban) {
            pacientes.forEachIndexed { i, p ->
                val pacienteId = cuentas.siguientePacienteId(clinica.rutinas().map { it.pacienteId })
                val c = cuentas.crearCuentaDemo(p.usuario, p.nombre, Rol.PACIENTE, "${p.usuario}@physiogestion.test", CONTRASENA, pacienteId)
                val fisio = if (p.fisio == "fisio") carlos else mariana
                clinica.asignar(pacienteId, fisio.id)
                val rutina = clinica.guardarRutina(
                    pacienteId,
                    RutinaSolicitud(p.meta, p.umbral, p.ejercicios.map { EjercicioAsignado(it, 3, 10, 45) }),
                    fisio,
                )
                nSesiones += sesionesDe(pacienteId, rutina, p, hoy)
                nCitas += citas(c.aPublico(), fisio, pacienteId, hoy, 1 + i, if (i % 2 == 0) "16:00" else "10:00")
            }
        }

        // Miguel (hombro) lleva el ejercicio con video tutorial. Si los datos se cargaron con una
        // versión anterior, se le agrega al volver a tocar el botón.
        cuenta("miguel.demo")?.let { m ->
            val pid = m.pacienteId ?: return@let
            val r = clinica.rutinaDe(pid) ?: return@let
            if (r.ejercicios.none { it.id == EJERCICIO_CON_VIDEO }) {
                val ejercicios = listOf(EjercicioAsignado(EJERCICIO_CON_VIDEO, 2, 10, 30)) +
                    r.ejercicios.map { EjercicioAsignado(it.id, it.series, it.repeticiones, it.descansoSegundos, it.anguloObjetivo) }
                runCatching { clinica.guardarRutina(pid, RutinaSolicitud(r.metaFuncional, r.umbralDolor, ejercicios.take(10)), mariana) }
                    .onFailure { log.info("No se agregó el video a la rutina de Miguel: {}", it.message) }
            }
        }

        // Jorge (la cuenta «paciente» de las pruebas): rutina al día y suficientes puntos para canjear.
        val jorge = cuenta("paciente")
        if (jorge != null && !yaEstaban) {
            val pid = jorge.pacienteId!!
            clinica.rutinaDe(pid)?.let { r ->
                nSesiones += sesionesDe(pid, r, PacienteDemo("paciente", jorge.nombre, "fisio", r.metaFuncional, r.umbralDolor,
                    r.ejercicios.map { it.id }, dias = (1..12).toList(), cumplimiento = { 1.0 }, dolor = { d -> (4 + d / 6) to (3 + d / 8) }), hoy)
            }
            nCitas += citas(jorge, carlos, pid, hoy, 2, "17:00")
            seguimiento.registrarDolor(jorge, RegistroDolorSolicitud(3, "Rodilla derecha", "Después de subir escaleras en el trabajo", "${hoy.minusDays(2)}T20:15"), avisar = false)
            seguimiento.escribirAlPaciente(carlos, pid, "¡Muy bien esta semana, Jorge! Esta semana sube a 12 repeticiones la sentadilla con silla si el dolor no pasa de 4.", avisar = false)
            seguimiento.escribirAlFisioterapeuta(jorge, "Gracias. ¿Puedo hacer la rutina en la mañana en lugar de la noche?", avisar = false)
            seguimiento.escribirAlPaciente(carlos, pid, "Claro, lo importante es hacerla todos los días. Calienta 5 minutos antes.", avisar = false)
        }

        // Rosa: dolor alto fuera de sesión y mensaje del fisioterapeuta.
        cuenta("rosa.demo")?.takeIf { !yaEstaban }?.let { rosa ->
            seguimiento.registrarDolor(rosa, RegistroDolorSolicitud(8, "Espalda baja", "Al cargar las bolsas del mandado", "${hoy.minusDays(1)}T13:40"), avisar = false)
            seguimiento.escribirAlPaciente(carlos, rosa.pacienteId!!, "Rosa, vi que tu dolor subió. Mañana haz solo los estiramientos y lo revisamos en tu cita.", avisar = false)
        }

        // Miguel pide cambiar su cita (aparece en Solicitudes).
        cuenta("miguel.demo")?.takeIf { !yaEstaban }?.let { miguel ->
            clinica.proximasDe(miguel.pacienteId!!).firstOrNull()?.let { cita ->
                runCatching {
                    clinica.solicitarReagenda(cita.id, NuevaSolicitudReagenda(mensaje = "Me cambiaron el turno en el trabajo, ¿puede ser en la tarde?"), miguel)
                }.onFailure { log.info("Solicitud de demostración omitida: {}", it.message) }
            }
        }

        // Recompensas, canjes y la acompañante de Jorge.
        if (recompensas.catalogo().isEmpty()) {
            listOf(
                RecompensaSolicitud("Liga de resistencia Terapid", "Para tus ejercicios en casa.", 150),
                RecompensaSolicitud("Botella de agua Terapid", "Mantente hidratado durante tu rutina.", 200),
                RecompensaSolicitud("Playera Terapid", "Talla a elegir en recepción.", 400),
                RecompensaSolicitud("10 % de descuento en tu siguiente sesión", "Válido en la clínica.", 300),
                RecompensaSolicitud("Masaje relajante de 15 minutos", "Agéndalo en recepción.", 500, vigenteHasta = hoy.plusDays(60).toString()),
            ).forEach(recompensas::crear)
        }
        if (!yaEstaban) {
            val catalogo = recompensas.catalogo()
            cuenta("lucia.demo")?.let { recompensas.canjeDemo(it.pacienteId!!, it.nombre, catalogo.first(), EstadoCanje.AUTORIZADO, 3) }
            jorge?.let { recompensas.canjeDemo(it.pacienteId!!, it.nombre, catalogo.first { r -> r.costo == 200 }, EstadoCanje.PENDIENTE, 0) }
            jorge?.let { j ->
                val acompanante = cuentas.crearCuentaDemo("acompanante", "Lucía Ramírez Cruz", Rol.ACOMPANANTE, "acompanante@physiogestion.test", CONTRASENA)
                acompanantes.vinculoDemo(j.pacienteId!!, j.nombre, acompanante, listOf(PermisoAcompanante.CITAS, PermisoAcompanante.PROGRESO))
            }
        }

        pacientes.forEach { p -> cuentas.usuarios().firstOrNull { it.usuario == p.usuario }?.let { creadas += CuentaDemo(it.usuario, it.nombre, it.rol) } }
        cuentas.usuarios().firstOrNull { it.usuario == "acompanante" }?.let { creadas += CuentaDemo(it.usuario, it.nombre, it.rol) }

        return ResultadoDemo(
            mensaje = if (yaEstaban) "Los datos de demostración ya estaban cargados." else "Listo: se cargaron los datos de demostración.",
            contrasena = CONTRASENA,
            cuentas = creadas,
            pacientes = pacientes.size,
            citas = nCitas,
            sesiones = nSesiones,
        )
    }

    private fun cuenta(usuario: String): UsuarioPublico? = cuentas.usuarios().firstOrNull { it.usuario == usuario }?.aPublico()

    private fun sesionesDe(pacienteId: Int, rutina: Rutina, p: PacienteDemo, hoy: LocalDate): Int {
        var n = 0
        p.dias.sortedDescending().forEach { d ->
            val dia = hoy.minusDays(d.toLong())
            val todos = rutina.ejercicios
            val cuantos = (todos.size * p.cumplimiento(d)).toInt().coerceIn(1, todos.size)
            val (antes, despues) = p.dolor(d)
            val solicitud = CrearSesionSolicitud(
                idRutina = rutina.id,
                fechaHoraInicio = "${dia}T${if (d % 3 == 0) "08:10" else "19:05"}:00",
                fechaHoraFin = "${dia}T${if (d % 3 == 0) "08:38" else "19:31"}:00",
                dolorAntes = antes.coerceIn(0, 10),
                dolorDespues = despues.coerceIn(0, 10),
                dificultad = if (despues > antes) Dificultad.ALTA else if (cuantos < todos.size) Dificultad.MEDIA else Dificultad.BAJA,
                observacion = when {
                    despues >= p.umbral -> "Me dolió más que otros días al final."
                    cuantos < todos.size -> "No me dio tiempo de terminar."
                    d % 5 == 0 -> "Me sentí con más fuerza."
                    else -> null
                },
                ejercicios = todos.take(cuantos).mapIndexed { i, e ->
                    val camara = i == 0 && e.anguloObjetivo != null
                    EjercicioRealizado(
                        idEjercicio = e.id,
                        repeticionesRealizadas = e.series * e.repeticiones,
                        anguloMaximo = e.anguloObjetivo?.let { (it - 8 + (d % 9)).coerceAtLeast(10) },
                        verificado = i < 2,
                        metodo = if (i < 2) (if (camara) MetodoMedicion.CAMARA else MetodoMedicion.SENSORES) else null,
                    )
                },
            )
            runCatching { sesiones.crear(pacienteId, solicitud, "demo-$pacienteId-$dia") }
                .onSuccess { if (it.nueva) n++ }
                .onFailure { log.info("Sesión de demostración omitida: {}", it.message) }
        }
        return n
    }

    /** Una cita por semana en los próximos días hábiles (sin domingos). */
    private fun citas(paciente: UsuarioPublico, fisio: UsuarioPublico, pacienteId: Int, hoy: LocalDate, enDias: Int, hora: String): Int {
        var n = 0
        val motivos = listOf("Valoración de avance", "Sesión de rehabilitación", "Ajuste de rutina")
        listOf(enDias.toLong(), enDias + 7L).forEachIndexed { i, mas ->
            var dia = hoy.plusDays(mas)
            if (dia.dayOfWeek == DayOfWeek.SUNDAY) dia = dia.plusDays(1)
            val horas = listOf(hora, "09:00", "11:00", "12:00", "17:00", "18:00")
            for (h in horas) {
                val ok = runCatching {
                    clinica.agendar(CitaSolicitud(paciente.nombre, pacienteId, fisio.id, dia.toString(), h, 50, motivos[(pacienteId + i) % motivos.size]))
                }.isSuccess
                if (ok) {
                    n++
                    break
                }
            }
        }
        return n
    }
}
