package com.terapid.physiogestion.datos.local

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.terapid.physiogestion.modelo.Dificultad
import com.terapid.physiogestion.modelo.MedicionEjercicio
import com.terapid.physiogestion.modelo.PruebaEscaleras
import com.terapid.physiogestion.modelo.RegistroSesion
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Dos pacientes usan el mismo teléfono o la misma computadora (por ejemplo, las cuentas
 * de demostración): cada uno ve solo SU historial, sus puntos y sus mediciones, y la
 * cola de envío de uno nunca se manda con la cuenta del otro.
 */
class HistorialPorPacienteTest {
    private val archivo = File.createTempFile("physiogestion-pacientes", ".db")
    private val bd = BaseDatosLocal(archivo.absolutePath)
    private val almacen = AlmacenamientoLocal(bd)

    @AfterTest
    fun borrar() = runBlocking {
        bd.cerrar()
        archivo.delete()
        Unit
    }

    private fun sesion(paciente: Int, inicio: Long, puntos: Int, dolor: Int, dia: String = "2026-11-30") = RegistroSesion(
        pacienteId = paciente, rutinaId = 100 + paciente, inicioMillis = inicio, finMillis = inicio + 1_000, claveDia = dia,
        ejerciciosRealizados = listOf(1), ejerciciosAsignados = 2, cumplimiento = 50, dolorAntes = dolor, dolorDespues = dolor,
        dificultad = Dificultad.MEDIA, observacion = "Paciente $paciente", puntos = puntos, alertaDolor = false,
    )

    private fun medicion(paciente: Int, ejercicio: Int) = MedicionEjercicio(
        pacienteId = paciente, idEjercicio = ejercicio, claveDia = "2026-11-30", medidoEn = 10L * ejercicio,
        repeticiones = 10, repeticionesObjetivo = 10, anguloMaximo = 90, anguloObjetivo = 80, duracionSegundos = 40,
    )

    private fun escaleras(paciente: Int, pisos: Int) = PruebaEscaleras(
        pacienteId = paciente, claveDia = "2026-11-30", medidoEn = 100L * pisos, alturaSubidaCm = 300 * pisos,
        pisos = pisos, escalones = 18 * pisos, pasos = null, duracionSegundos = 60 * pisos,
    )

    @Test
    fun cadaPacienteVeSoloSusSesionesYSusPuntos() = runBlocking {
        almacen.insertarSesion(sesion(paciente = 1, inicio = 1_000, puntos = 10, dolor = 2))
        almacen.insertarSesion(sesion(paciente = 2, inicio = 2_000, puntos = 30, dolor = 7))
        almacen.insertarSesion(sesion(paciente = 2, inicio = 3_000, puntos = 20, dolor = 6))

        assertEquals(listOf("Paciente 1"), almacen.listarSesiones(1).map { it.observacion })
        assertEquals(listOf("Paciente 2", "Paciente 2"), almacen.listarSesiones(2).map { it.observacion })
        assertTrue(almacen.listarSesiones(3).isEmpty())

        assertEquals(1, almacen.contarSesiones(1))
        assertEquals(2, almacen.contarSesiones(2))
        assertEquals(10, almacen.puntosTotales(1))
        assertEquals(50, almacen.puntosTotales(2))
        assertEquals(10, almacen.puntosDelDia(1, "2026-11-30"))
        assertEquals(50, almacen.puntosDelDia(2, "2026-11-30"))
        assertEquals(2, almacen.ultimoDolorRegistrado(1))
        assertEquals(6, almacen.ultimoDolorRegistrado(2))
        assertNull(almacen.ultimoDolorRegistrado(3))
    }

    @Test
    fun laColaDeEnvioEsDeCadaPaciente() = runBlocking {
        val delUno = almacen.insertarSesion(sesion(paciente = 1, inicio = 1_000, puntos = 10, dolor = 2))
        almacen.insertarSesion(sesion(paciente = 2, inicio = 2_000, puntos = 30, dolor = 7))

        assertEquals(listOf(1), almacen.sesionesPendientes(1).map { it.pacienteId })
        assertEquals(listOf(2), almacen.sesionesPendientes(2).map { it.pacienteId })
        assertEquals(1, almacen.sesionesPendientesDeEnvio(1))

        almacen.marcarSesionEnviada(delUno, servidorId = 77)
        assertEquals(0, almacen.sesionesPendientesDeEnvio(1))
        assertEquals(1, almacen.sesionesPendientesDeEnvio(2)) // la del otro sigue esperando a su dueño
    }

    @Test
    fun medicionesYPruebasDeEscalerasSeparadasPorPaciente() = runBlocking {
        almacen.insertarMedicion(medicion(paciente = 1, ejercicio = 1))
        almacen.insertarMedicion(medicion(paciente = 2, ejercicio = 2))
        almacen.insertarMedicion(medicion(paciente = 2, ejercicio = 3))
        almacen.insertarPruebaEscaleras(escaleras(paciente = 1, pisos = 1))
        almacen.insertarPruebaEscaleras(escaleras(paciente = 2, pisos = 3))

        assertEquals(listOf(1), almacen.medicionesDelDia(1, "2026-11-30").map { it.idEjercicio })
        assertEquals(setOf(2, 3), almacen.medicionesDelDia(2, "2026-11-30").map { it.idEjercicio }.toSet())
        assertEquals(1, almacen.medicionesPendientes(1).size)
        assertEquals(2, almacen.contarMediciones(2))
        assertTrue(almacen.medicionesPendientes(1).all { it.pacienteId == 1 })

        assertEquals(listOf(1), almacen.pruebasEscaleras(1).map { it.pisos })
        assertEquals(listOf(3), almacen.pruebasEscaleras(2).map { it.pisos })
        assertEquals(listOf(2), almacen.pruebasEscalerasPendientes(2).map { it.pacienteId })
    }

    @Test
    fun laBaseAnteriorRecibeLaColumnaDelPacienteSinPerderFilas() = runBlocking {
        bd.cerrar()
        archivo.delete()
        // Base de la versión 1.7 (esquema 4): las tablas aún no tienen paciente_id.
        BundledSQLiteDriver().open(archivo.absolutePath).use { c ->
            c.execSQL(
                """
                CREATE TABLE sesion (
                    id INTEGER PRIMARY KEY AUTOINCREMENT, rutina_id INTEGER NOT NULL, inicio INTEGER NOT NULL,
                    fin INTEGER NOT NULL, clave_dia TEXT NOT NULL, ejercicios TEXT NOT NULL, asignados INTEGER NOT NULL,
                    cumplimiento INTEGER NOT NULL, dolor_antes INTEGER NOT NULL, dolor_despues INTEGER NOT NULL,
                    dificultad TEXT NOT NULL, observacion TEXT NOT NULL, puntos INTEGER NOT NULL,
                    alerta_dolor INTEGER NOT NULL, pendiente_envio INTEGER NOT NULL DEFAULT 1
                )
                """.trimIndent()
            )
            c.execSQL(
                "INSERT INTO sesion (rutina_id, inicio, fin, clave_dia, ejercicios, asignados, cumplimiento, dolor_antes, " +
                    "dolor_despues, dificultad, observacion, puntos, alerta_dolor) VALUES (101, 1, 2, '2026-11-01', '1', 2, 50, 3, 3, 'MEDIA', 'De antes', 20, 0)"
            )
        }
        val migrada = BaseDatosLocal(archivo.absolutePath)
        try {
            val almacenMigrado = AlmacenamientoLocal(migrada)
            // La fila vieja no se sabe de quién es: se conserva, pero no se le muestra a nadie.
            assertEquals("De antes", almacenMigrado.listarSesiones(0).single().observacion)
            assertTrue(almacenMigrado.listarSesiones(1).isEmpty())

            almacenMigrado.insertarSesion(sesion(paciente = 1, inicio = 5_000, puntos = 10, dolor = 1))
            assertEquals(1, almacenMigrado.contarSesiones(1))
            assertEquals(1, almacenMigrado.contarSesiones(0))
        } finally {
            migrada.cerrar()
        }
    }
}
