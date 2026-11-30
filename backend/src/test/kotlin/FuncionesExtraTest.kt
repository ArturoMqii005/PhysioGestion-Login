package com.terapid.physiogestion

import com.terapid.physiogestion.datos.AlmacenEnMemoria
import com.terapid.physiogestion.modelos.BandejaAvisos
import com.terapid.physiogestion.modelos.Canje
import com.terapid.physiogestion.modelos.CanjeSolicitud
import com.terapid.physiogestion.modelos.CorreoSolicitud
import com.terapid.physiogestion.modelos.EntradaBitacora
import com.terapid.physiogestion.modelos.ErrorRespuesta
import com.terapid.physiogestion.modelos.EstadoCanje
import com.terapid.physiogestion.modelos.LoginRespuesta
import com.terapid.physiogestion.modelos.LoginSolicitud
import com.terapid.physiogestion.modelos.Mensaje
import com.terapid.physiogestion.modelos.MensajeSolicitud
import com.terapid.physiogestion.modelos.PanelRecompensas
import com.terapid.physiogestion.modelos.PermisoAcompanante
import com.terapid.physiogestion.modelos.Recompensa
import com.terapid.physiogestion.modelos.RegistroDolor
import com.terapid.physiogestion.modelos.RegistroDolorSolicitud
import com.terapid.physiogestion.modelos.ResolverCanje
import com.terapid.physiogestion.modelos.RestablecerRespuesta
import com.terapid.physiogestion.modelos.ResultadoDemo
import com.terapid.physiogestion.modelos.ResumenAcompanado
import com.terapid.physiogestion.modelos.TipoAviso
import com.terapid.physiogestion.modelos.Vinculo
import com.terapid.physiogestion.modelos.VinculoSolicitud
import com.terapid.physiogestion.servicios.CorreoEnRegistro
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Funciones del ERS de la versión 1.7: recompensas, mensajes, dolor, historial, acompañante, bitácora y demo. */
class FuncionesExtraTest {
    private val reloj = RelojPrueba(Instant.parse("2026-11-04T15:00:00Z"))

    private fun ApplicationTestBuilder.arrancar(sinCorreo: Boolean = false): HttpClient {
        environment { config = MapApplicationConfig() }
        application {
            modulo(
                correo = if (sinCorreo) CorreoEnRegistro() else BuzonPrueba(), reloj = reloj,
                almacenDocumentos = AlmacenEnMemoria(), limitePorMinuto = 1_000, ejecutorPush = { it.run() },
            )
        }
        return createClient { install(ContentNegotiation) { json() } }
    }

    private suspend fun HttpClient.entrar(usuario: String, contrasena: String) = post("/api/v1/auth/login") {
        contentType(ContentType.Application.Json)
        setBody(LoginSolicitud(usuario, contrasena))
    }

    private suspend fun HttpClient.token(usuario: String, contrasena: String) = entrar(usuario, contrasena).body<LoginRespuesta>().token

    private suspend fun HttpClient.enviar(ruta: String, cuerpo: Any?, token: String): HttpResponse = post("/api/v1$ruta") {
        bearerAuth(token)
        if (cuerpo != null) {
            contentType(ContentType.Application.Json)
            setBody(cuerpo)
        }
    }

    private suspend inline fun <reified T> HttpClient.leer(ruta: String, token: String): T = get("/api/v1$ruta") { bearerAuth(token) }.body()

    private suspend fun HttpClient.avisos(token: String) = leer<BandejaAvisos>("/avisos", token).avisos

    @Test
    fun `los datos de demostracion se cargan una sola vez y sus cuentas entran`() = testApplication {
        val c = arrancar()
        val admin = c.token("admin", "Admin2026")
        assertEquals(HttpStatusCode.Forbidden, c.enviar("/admin/datos-demo", null, c.token("recepcion", "Recepcion2026")).status)
        val r = c.enviar("/admin/datos-demo", null, admin).body<ResultadoDemo>()
        assertTrue(r.sesiones > 40, "sesiones: ${r.sesiones}")
        assertTrue(r.citas >= 8, "citas: ${r.citas}")
        assertEquals(6, r.cuentas.size)
        assertEquals("Los datos de demostración ya estaban cargados.", c.enviar("/admin/datos-demo", null, admin).body<ResultadoDemo>().mensaje)

        // Lucía entra con la contraseña de demostración y ya tiene puntos y su canje autorizado.
        val lucia = c.leer<PanelRecompensas>("/puntos", c.token("lucia.demo", "Demo2026"))
        assertTrue(lucia.saldo.ganados > 300)
        assertTrue(lucia.saldo.racha >= 2)
        assertEquals(EstadoCanje.AUTORIZADO, lucia.canjes.single().estado)
        assertEquals(5, lucia.recompensas.size)
    }

    @Test
    fun `el canje aparta los puntos y solo se descuenta al autorizarlo`() = testApplication {
        val c = arrancar()
        c.enviar("/admin/datos-demo", null, c.token("admin", "Admin2026"))
        val paciente = c.token("paciente", "Paciente2026")
        val antes = c.leer<PanelRecompensas>("/puntos", paciente)
        assertEquals(200, antes.saldo.apartados) // la botella pendiente de la demostración

        val liga = antes.recompensas.first { it.costo == 150 }
        val canje = c.enviar("/canjes", CanjeSolicitud(liga.id), paciente).body<Canje>()
        assertEquals(EstadoCanje.PENDIENTE, canje.estado)
        assertEquals(HttpStatusCode.Conflict, c.enviar("/canjes", CanjeSolicitud(liga.id), paciente).status)
        val apartado = c.leer<PanelRecompensas>("/puntos", paciente).saldo
        assertEquals(antes.saldo.disponibles - 150, apartado.disponibles)
        assertEquals(0, apartado.gastados)

        val recepcion = c.token("recepcion", "Recepcion2026")
        assertTrue(c.avisos(recepcion).any { it.tipo == TipoAviso.CANJE_SOLICITADO })
        assertEquals(HttpStatusCode.UnprocessableEntity, c.enviar("/canjes/${canje.id}/resolver", ResolverCanje(false), recepcion).status)
        c.enviar("/canjes/${canje.id}/resolver", ResolverCanje(true), recepcion)
        val despues = c.leer<PanelRecompensas>("/puntos", paciente).saldo
        assertEquals(150, despues.gastados)
        assertEquals(apartado.disponibles, despues.disponibles)
        assertTrue(c.avisos(paciente).any { it.tipo == TipoAviso.CANJE_RESUELTO && it.titulo == "¡Canje autorizado!" })

        // El paciente no edita el catálogo.
        assertEquals(HttpStatusCode.Forbidden, c.enviar("/recompensas", Recompensa(0, "Gorra", "", 100), paciente).status)
    }

    @Test
    fun `mensajes, dolor fuera de sesion e historial en CSV`() = testApplication {
        val c = arrancar()
        val fisio = c.token("fisio", "Fisio2026")
        val paciente = c.token("paciente", "Paciente2026")

        assertEquals(HttpStatusCode.Created, c.enviar("/pacientes/1/mensajes", MensajeSolicitud("Recuerda calentar antes de la rutina."), fisio).status)
        assertTrue(c.avisos(paciente).any { it.tipo == TipoAviso.MENSAJE })
        c.enviar("/mensajes", MensajeSolicitud("¡Gracias!"), paciente)
        val conversacion = c.leer<List<Mensaje>>("/pacientes/1/mensajes", fisio)
        assertEquals(listOf(false, true), conversacion.map { it.delPaciente })
        assertTrue(c.leer<List<Mensaje>>("/mensajes", paciente).first().leido)

        // Dolor 9 (su límite es 7): le llega al fisioterapeuta.
        assertEquals(HttpStatusCode.Created, c.enviar("/dolor", RegistroDolorSolicitud(9, "Rodilla", "Al bajar escaleras"), paciente).status)
        assertEquals(HttpStatusCode.UnprocessableEntity, c.enviar("/dolor", RegistroDolorSolicitud(11), paciente).status)
        assertTrue(c.avisos(fisio).any { it.tipo == TipoAviso.DOLOR_ALTO && it.titulo.contains("fuera de sesión") })
        assertEquals(9, c.leer<List<RegistroDolor>>("/pacientes/1/dolor", fisio).single().nivel)

        val csv = c.get("/api/v1/pacientes/1/historial.csv") { bearerAuth(fisio) }
        assertEquals(HttpStatusCode.OK, csv.status)
        assertTrue(csv.headers["Content-Disposition"]!!.contains("historial-jorge-ramirez-cruz.csv"))
        val texto = csv.bodyAsText()
        assertTrue(texto.startsWith("﻿"))
        listOf("SESIONES", "DOLOR FUERA DE SESIÓN", "CITAS", "CANJES", "Al bajar escaleras").forEach { assertTrue(it in texto, it) }
        // El paciente descarga el suyo; Mariana no atiende a Jorge.
        assertTrue(c.get("/api/v1/historial.csv") { bearerAuth(paciente) }.bodyAsText().contains("Al bajar escaleras"))
        assertEquals(HttpStatusCode.Forbidden, c.get("/api/v1/pacientes/1/historial.csv") { bearerAuth(c.token("fisio2", "Fisio2026")) }.status)
    }

    @Test
    fun `el acompanante ve solo lo autorizado y pierde el acceso al revocarlo`() = testApplication {
        val c = arrancar()
        c.enviar("/admin/datos-demo", null, c.token("admin", "Admin2026"))
        val acompanante = c.token("acompanante", "Demo2026")
        val resumen = c.leer<List<ResumenAcompanado>>("/acompanante", acompanante).single()
        assertEquals("Jorge Ramírez Cruz", resumen.paciente)
        assertTrue(resumen.proximasCitas.isNotEmpty())
        assertTrue((resumen.sesionesUltimos7Dias ?: 0) > 0)
        // No puede abrir el expediente.
        assertEquals(HttpStatusCode.Forbidden, c.get("/api/v1/pacientes/1/dolor") { bearerAuth(acompanante) }.status)

        // Le llegan los avisos de citas de Jorge.
        val recepcion = c.token("recepcion", "Recepcion2026")
        c.enviar("/citas", com.terapid.physiogestion.modelos.CitaSolicitud("", 1, 2, "2026-11-20", "12:00", 50, "Revisión"), recepcion)
        assertTrue(c.avisos(acompanante).any { it.tipo == TipoAviso.CITA_NUEVA && it.titulo.startsWith("Jorge") })

        // El paciente invita a otro y luego quita a la primera.
        val paciente = c.token("paciente", "Paciente2026")
        val nuevo = c.enviar("/acompanantes", VinculoSolicitud("Pedro Ramírez Luna", listOf(PermisoAcompanante.CITAS)), paciente).body<Vinculo>()
        assertTrue(nuevo.codigo!!.isNotBlank())
        val lista = c.leer<List<Vinculo>>("/acompanantes", paciente)
        assertEquals(2, lista.size)
        c.delete("/api/v1/acompanantes/${lista.first { it.acompananteId != null }.id}") { bearerAuth(paciente) }
        assertTrue(c.leer<List<ResumenAcompanado>>("/acompanante", acompanante).isEmpty())
    }

    @Test
    fun `recuperacion en recepcion y sin correo configurado`() = testApplication {
        val c = arrancar(sinCorreo = true)
        val sinCorreo = c.post("/api/v1/auth/recuperacion") {
            contentType(ContentType.Application.Json)
            setBody(CorreoSolicitud("jorge@example.com"))
        }
        assertEquals("CORREO_NO_CONFIGURADO", sinCorreo.body<ErrorRespuesta>().codigo)

        val recepcion = c.token("recepcion", "Recepcion2026")
        val r = c.enviar("/pacientes/1/restablecer-contrasena", null, recepcion).body<RestablecerRespuesta>()
        assertEquals("paciente", r.usuario)
        assertEquals(HttpStatusCode.Unauthorized, c.entrar("paciente", "Paciente2026").status)
        assertTrue(c.entrar("paciente", r.contrasenaTemporal).status == HttpStatusCode.OK)
        // Recepción no restablece al personal.
        assertEquals(HttpStatusCode.Forbidden, c.enviar("/usuarios/2/restablecer-contrasena", null, recepcion).status)

        // La bitácora anotó quién lo hizo, sin guardar la contraseña.
        val bitacora = c.leer<List<EntradaBitacora>>("/bitacora", c.token("admin", "Admin2026"))
        val entrada = bitacora.first { it.ruta == "/api/v1/pacientes/1/restablecer-contrasena" }
        assertEquals("recepcion", entrada.usuario)
        assertEquals(200, entrada.estado)
        assertTrue(bitacora.none { r.contrasenaTemporal in it.ruta })
    }

    @Test
    fun `el video tutorial se sirve por partes y llega en la rutina de Miguel`() = testApplication {
        val c = arrancar()
        val parte = c.get("/videos/movilidad-hombro-baston.mp4") { header(HttpHeaders.Range, "bytes=0-99") }
        assertEquals(HttpStatusCode.PartialContent, parte.status)
        assertEquals("video/mp4", parte.headers[HttpHeaders.ContentType]?.substringBefore(';'))
        assertEquals(100, parte.body<ByteArray>().size)

        c.enviar("/admin/datos-demo", null, c.token("admin", "Admin2026"))
        val miguel = c.entrar("miguel.demo", "Demo2026").body<LoginRespuesta>()
        val rutina = c.get("/api/v1/pacientes/${miguel.usuario.pacienteId}/rutina") { bearerAuth(miguel.token) }.bodyAsText()
        assertTrue("/videos/movilidad-hombro-baston.mp4" in rutina, rutina.take(400))
        assertTrue("usado con su permiso" in rutina)
    }
}
