package com.terapid.physiogestion.viewmodel

import com.terapid.physiogestion.datos.GestorSesion
import com.terapid.physiogestion.datos.RutinaRepositorio
import com.terapid.physiogestion.datos.clienteSimulado
import com.terapid.physiogestion.datos.jsonPrueba
import com.terapid.physiogestion.datos.local.AlmacenamientoLocal
import com.terapid.physiogestion.datos.local.BaseDatosLocal
import com.terapid.physiogestion.datos.remoto.RutinaApi
import com.terapid.physiogestion.modelo.Dificultad
import com.terapid.physiogestion.modelo.Ejercicio
import com.terapid.physiogestion.modelo.RegistroSesion
import com.terapid.physiogestion.modelo.Rol
import com.terapid.physiogestion.modelo.Rutina
import com.terapid.physiogestion.modelo.Sesion
import com.terapid.physiogestion.modelo.Usuario
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Lo que pidió la maestra: un ejercicio hecho hoy queda bloqueado (se repite solo si el
 * paciente quiere), la app sabe cuáles faltan y lo hecho por otro paciente en el mismo
 * equipo no cuenta.
 */
class RutinaDelDiaTest {
    private fun ejercicio(id: Int, nombre: String) = Ejercicio(id, nombre, "", 2, 10, 30, "Rodilla")
    private val rutina = Rutina(101, 1, "Jorge", "Ft. Carlos", "Subir escaleras", 7, "2026-11-01",
        listOf(ejercicio(1, "Sentadilla"), ejercicio(2, "Puente"), ejercicio(3, "Plancha")))

    @Test
    fun `lo hecho hoy se bloquea y se sabe que falta`() {
        val e = RutinaUiState(cargando = false, rutina = rutina, hechosHoy = setOf(1), completados = setOf(2))
        assertTrue(e.bloqueado(1))
        assertFalse(e.bloqueado(2))
        assertEquals(listOf("Plancha"), e.pendientesHoy.map { it.nombre })
        assertFalse(e.rutinaCompletaHoy)
        // Si decide repetirlo, se desbloquea solo ese.
        assertFalse(e.copy(repetir = setOf(1)).bloqueado(1))
        assertTrue(e.copy(hechosHoy = setOf(1, 2, 3)).rutinaCompletaHoy)
        assertEquals("Puente", e.nombre(2))
    }

    private val archivo = File.createTempFile("physiogestion-dia", ".db")
    private val bd = BaseDatosLocal(archivo.absolutePath)

    @AfterTest
    fun borrar() = runBlocking {
        bd.cerrar()
        archivo.delete()
        Unit
    }

    private fun sesion(paciente: Int, dia: String, hechos: List<Int>) = RegistroSesion(
        pacienteId = paciente, rutinaId = 101, inicioMillis = 1, finMillis = 2, claveDia = dia, ejerciciosRealizados = hechos,
        ejerciciosAsignados = 3, cumplimiento = 50, dolorAntes = 2, dolorDespues = 2, dificultad = Dificultad.MEDIA,
        observacion = "", puntos = 10, alertaDolor = false,
    )

    @Test
    fun `los ejercicios hechos hoy salen solo de las sesiones de hoy de la cuenta abierta`() = runBlocking {
        val almacen = AlmacenamientoLocal(bd)
        val gestor = GestorSesion().apply { abrir(Sesion("t", Usuario(5, "paciente", "Jorge", Rol.PACIENTE, pacienteId = 1))) }
        val repo = RutinaRepositorio(RutinaApi(clienteSimulado { respondError(HttpStatusCode.ServiceUnavailable) }, jsonPrueba), almacen, gestor)
        almacen.insertarSesion(sesion(1, "2026-11-30", listOf(1)))
        almacen.insertarSesion(sesion(1, "2026-11-30", listOf(2)))
        almacen.insertarSesion(sesion(1, "2026-11-29", listOf(3)))
        almacen.insertarSesion(sesion(2, "2026-11-30", listOf(3))) // otra cuenta en el mismo equipo
        assertEquals(setOf(1, 2), repo.hechosDelDia("2026-11-30"))
        assertEquals(emptySet(), repo.hechosDelDia("2026-12-01"))
    }
}
