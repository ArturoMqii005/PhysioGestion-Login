package com.terapid.physiogestion

import com.terapid.physiogestion.datos.AlmacenDocumentos
import com.terapid.physiogestion.datos.AlmacenEnMemoria
import com.terapid.physiogestion.modelos.AsignacionSolicitud
import com.terapid.physiogestion.modelos.BandejaAvisos
import com.terapid.physiogestion.modelos.CancelarPagoSolicitud
import com.terapid.physiogestion.modelos.Cita
import com.terapid.physiogestion.modelos.CitaPorCobrar
import com.terapid.physiogestion.modelos.CitaSolicitud
import com.terapid.physiogestion.modelos.CobroSolicitud
import com.terapid.physiogestion.modelos.ConceptoSolicitud
import com.terapid.physiogestion.modelos.CorteCaja
import com.terapid.physiogestion.modelos.CrearSesionSolicitud
import com.terapid.physiogestion.modelos.Dificultad
import com.terapid.physiogestion.modelos.DispositivoSolicitud
import com.terapid.physiogestion.modelos.EjercicioRealizado
import com.terapid.physiogestion.modelos.EntradaBitacora
import com.terapid.physiogestion.modelos.ErrorRespuesta
import com.terapid.physiogestion.modelos.EstadoPago
import com.terapid.physiogestion.modelos.LoginRespuesta
import com.terapid.physiogestion.modelos.LoginSolicitud
import com.terapid.physiogestion.modelos.MetodoPago
import com.terapid.physiogestion.modelos.PacienteResumen
import com.terapid.physiogestion.modelos.Pago
import com.terapid.physiogestion.modelos.PartePago
import com.terapid.physiogestion.modelos.PeriodoSeguimiento
import com.terapid.physiogestion.modelos.SeguimientoPeriodo
import com.terapid.physiogestion.modelos.ServicioClinica
import com.terapid.physiogestion.modelos.TipoAviso
import com.terapid.physiogestion.servicios.PushEnRegistro
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.patch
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
import kotlin.test.assertNotEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Versión 1.8: caja de recepción, bitácora en palabras, alertas de dolor muy alto,
 * pacientes con cita visibles para su fisioterapeuta, seguimiento por periodo y el
 * cierre de sesión con tokens de notificación largos.
 */
class Version18Test {
    // Miércoles 4 de noviembre de 2026, 9:00 en la clínica.
    private val reloj = RelojPrueba(Instant.parse("2026-11-04T15:00:00Z"))

    /** Como PostgreSQL: el id del documento admite máximo 120 caracteres. */
    private class AlmacenComoPostgres : AlmacenDocumentos {
        private val dentro = AlmacenEnMemoria()
        override val tipo = "postgres-simulado"
        override fun leerTodos(coleccion: String) = dentro.leerTodos(coleccion)
        override fun guardar(coleccion: String, id: String, json: String) {
            require(id.length <= 120) { "value too long for type character varying(120)" }
            dentro.guardar(coleccion, id, json)
        }
        override fun borrar(coleccion: String, id: String) = dentro.borrar(coleccion, id)
    }

    private fun ApplicationTestBuilder.arrancar(almacen: AlmacenDocumentos = AlmacenEnMemoria()): HttpClient {
        environment { config = MapApplicationConfig() }
        application {
            modulo(reloj = reloj, almacenDocumentos = almacen, limitePorMinuto = 1_000, enviadorPush = PushEnRegistro(), ejecutorPush = { it.run() })
        }
        return createClient { install(ContentNegotiation) { json() } }
    }

    private suspend fun HttpClient.token(usuario: String, contrasena: String) = post("/api/v1/auth/login") {
        contentType(ContentType.Application.Json)
        setBody(LoginSolicitud(usuario, contrasena))
    }.body<LoginRespuesta>().token

    private suspend fun HttpClient.enviar(ruta: String, cuerpo: Any?, token: String): HttpResponse = post("/api/v1$ruta") {
        bearerAuth(token)
        if (cuerpo != null) {
            contentType(ContentType.Application.Json)
            setBody(cuerpo)
        }
    }

    private suspend inline fun <reified T> HttpClient.leer(ruta: String, token: String): T = get("/api/v1$ruta") { bearerAuth(token) }.body()

    private fun sesion(inicio: String, antes: Int, despues: Int) = CrearSesionSolicitud(
        idRutina = 101, fechaHoraInicio = "2026-11-04T$inicio:00", fechaHoraFin = "2026-11-04T$inicio:30",
        dolorAntes = antes, dolorDespues = despues, dificultad = Dificultad.MEDIA, observacion = null,
        ejercicios = (1..4).map { EjercicioRealizado(it, 10) },
    )

    // =========================================================================== NOTIFICACIONES

    @Test
    fun `el token real de FCM se guarda y al cerrar sesion se quita sin error 500`() = testApplication {
        val c = arrancar(AlmacenComoPostgres())
        val fisio = c.token("fisio", "Fisio2026")
        // Así mide un token real de Firebase (más de 120 caracteres, con «:»).
        val token = "fCVSeAddTvWg6vAU2zLO1L:APA91bHox7jz_x8etyfF_M_02ZSxmvoO-EkowohmfWRv-3vleNGbc_EfJFycvWF5B-wt1EFjDTZ1LYLfVvPuKMxPo0gapQgz7JGeHadBLAhNYNQ_Fv6NUUk"
        assertTrue(token.length > 120)
        assertEquals(HttpStatusCode.OK, c.enviar("/dispositivos", DispositivoSolicitud(token, "ANDROID"), fisio).status)
        assertEquals(HttpStatusCode.NoContent, c.delete("/api/v1/dispositivos/$token") { bearerAuth(fisio) }.status)
        // Un token que ya no existe tampoco es error.
        assertEquals(HttpStatusCode.NoContent, c.delete("/api/v1/dispositivos/otro-token-que-no-existe-123") { bearerAuth(fisio) }.status)

        // En la bitácora el token largo no se muestra completo y la frase es entendible.
        val bitacora = c.leer<List<EntradaBitacora>>("/bitacora", c.token("admin", "Admin2026"))
        val baja = bitacora.first { it.metodo == "DELETE" && it.ruta.endsWith("v6NUUk") }
        assertEquals("/api/v1/dispositivos/…v6NUUk", baja.ruta)
        assertEquals("OK", baja.resultado)
        assertTrue(baja.descripcion!!.startsWith("Apagó las notificaciones"), baja.descripcion)
    }

    @Test
    fun `el dolor muy alto es muy urgente y solo le llega a su fisioterapeuta`() = testApplication {
        val c = arrancar()
        val paciente = c.token("paciente", "Paciente2026")
        val fisio = c.token("fisio", "Fisio2026")
        val fisio2 = c.token("fisio2", "Fisio2026")

        c.enviar("/sesiones", sesion("07:00", 5, 8), paciente)
        c.enviar("/sesiones", sesion("08:00", 3, 9), paciente)
        val avisos = c.leer<BandejaAvisos>("/avisos", fisio).avisos.filter { it.tipo == TipoAviso.DOLOR_ALTO }
        assertEquals(2, avisos.size)
        val muy = avisos.first { it.prioridad == 2 }
        assertTrue(muy.titulo.startsWith("MUY URGENTE · Dolor 9/10"), muy.titulo)
        assertEquals(1, avisos.first { it.prioridad != 2 }.prioridad)
        assertTrue(c.leer<BandejaAvisos>("/avisos", fisio2).avisos.none { it.tipo == TipoAviso.DOLOR_ALTO })
    }

    // =========================================================================== PACIENTES DEL FISIOTERAPEUTA

    @Test
    fun `el fisioterapeuta encuentra al paciente con el que tiene cita aunque lo lleve otro`() = testApplication {
        val c = arrancar()
        val recepcion = c.token("recepcion", "Recepcion2026")
        val mariana = c.token("fisio2", "Fisio2026")
        assertTrue(c.leer<List<PacienteResumen>>("/pacientes", mariana).none { it.pacienteId == 1 })

        // Recepción le agenda a Jorge (de Carlos) una cita con Mariana.
        val cita = c.enviar("/citas", CitaSolicitud("Jorge Ramírez Cruz", 1, 3, "2026-11-05", "10:00", 50, "Sesión de rehabilitación"), recepcion)
        assertEquals(HttpStatusCode.Created, cita.status)
        val lista = c.leer<List<PacienteResumen>>("/pacientes", mariana)
        val jorge = lista.first { it.pacienteId == 1 }
        assertEquals(2, jorge.fisioterapeutaId) // su seguimiento lo sigue llevando Carlos
        assertEquals(HttpStatusCode.OK, c.get("/api/v1/pacientes/1") { bearerAuth(mariana) }.status)

        // Si se cancela la cita, deja de aparecer.
        c.enviar("/citas/${cita.body<Cita>().id}/estado", com.terapid.physiogestion.modelos.EstadoCitaSolicitud(com.terapid.physiogestion.modelos.EstadoCita.CANCELADA, "El paciente avisó"), recepcion)
        assertTrue(c.leer<List<PacienteResumen>>("/pacientes", mariana).none { it.pacienteId == 1 })
    }

    // =========================================================================== CAJA

    private fun efectivo(monto: Long, recibido: Long? = null) = PartePago(MetodoPago.EFECTIVO, monto, recibido = recibido)

    @Test
    fun `recepcion cobra con efectivo y tarjeta, calcula el cambio y saca el corte`() = testApplication {
        val c = arrancar()
        val recepcion = c.token("recepcion", "Recepcion2026")
        val paciente = c.token("paciente", "Paciente2026")
        val servicios = c.leer<List<ServicioClinica>>("/caja/servicios", recepcion)
        val sesion = servicios.first { it.nombre == "Sesión de fisioterapia" }

        val cobro = CobroSolicitud(
            pacienteId = 1,
            conceptos = listOf(ConceptoSolicitud(sesion.id), ConceptoSolicitud(descripcion = "Vendaje", precioUnitario = 20_000)),
            descuento = 5_000, motivoDescuento = "Paciente frecuente",
            partes = listOf(efectivo(30_000, recibido = 50_000), PartePago(MetodoPago.TARJETA_CREDITO, 40_000, ultimos4 = "4242", autorizacion = "a1b2c3", meses = 3, terminal = "Clip")),
        )
        val r = c.enviar("/caja/pagos", cobro, recepcion)
        assertEquals(HttpStatusCode.Created, r.status, r.bodyAsText())
        val pago = r.body<Pago>()
        assertEquals("F-000001", pago.folio)
        assertEquals(75_000, pago.subtotal)
        assertEquals(70_000, pago.total)
        assertEquals(20_000, pago.cambio)
        assertEquals("A1B2C3", pago.partes[1].autorizacion)
        assertEquals("Jorge Ramírez Cruz", pago.paciente)

        // Al paciente le llega el aviso y ve su pago y su recibo.
        assertTrue(c.leer<BandejaAvisos>("/avisos", paciente).avisos.any { it.tipo == TipoAviso.PAGO && "F-000001" in it.mensaje })
        assertEquals(listOf(pago.id), c.leer<List<Pago>>("/mis-pagos", paciente).map { it.id })
        val recibo = c.get("/api/v1/mis-pagos/${pago.id}/recibo") { bearerAuth(paciente) }
        assertTrue(recibo.headers[HttpHeaders.ContentDisposition]!!.contains("recibo-F-000001.txt"))
        val texto = recibo.bodyAsText()
        assertTrue("TOTAL" in texto && "$700.00" in texto && "•••• 4242" in texto && "3 MSI" in texto && "cambio $200.00" in texto, texto)

        // En la bitácora se lee qué se cobró y a quién.
        val registro = c.leer<List<EntradaBitacora>>("/bitacora", c.token("admin", "Admin2026")).first { it.ruta == "/api/v1/caja/pagos" }
        assertEquals("Registró el cobro F-000001 de Jorge Ramírez Cruz ($700.00)", registro.descripcion)

        val corte = c.leer<CorteCaja>("/caja/corte?fecha=2026-11-04", recepcion)
        assertEquals(1, corte.operaciones)
        assertEquals(70_000, corte.total)
        assertEquals(30_000, corte.efectivoEsperado)
        assertEquals(40_000, corte.tarjetas)

        // Recepción cancela el mismo día con motivo; el corte ya no lo cuenta.
        assertEquals(HttpStatusCode.UnprocessableEntity, c.enviar("/caja/pagos/${pago.id}/cancelar", CancelarPagoSolicitud("x"), recepcion).status)
        val cancelado = c.enviar("/caja/pagos/${pago.id}/cancelar", CancelarPagoSolicitud("Se cobró dos veces"), recepcion).body<Pago>()
        assertEquals(EstadoPago.CANCELADO, cancelado.estado)
        val despues = c.leer<CorteCaja>("/caja/corte?fecha=2026-11-04", recepcion)
        assertEquals(0, despues.total)
        assertEquals(1, despues.cancelados)
    }

    @Test
    fun `la caja rechaza cobros mal hechos y nunca guarda un numero de tarjeta completo`() = testApplication {
        val c = arrancar()
        val recepcion = c.token("recepcion", "Recepcion2026")
        suspend fun intentar(partes: List<PartePago>, conceptos: List<ConceptoSolicitud> = listOf(ConceptoSolicitud(2))): ErrorRespuesta {
            val r = c.enviar("/caja/pagos", CobroSolicitud(pacienteId = 1, conceptos = conceptos, partes = partes), recepcion)
            assertEquals(HttpStatusCode.UnprocessableEntity, r.status, r.bodyAsText())
            return r.body()
        }
        assertTrue("Faltan $50.00" in intentar(listOf(efectivo(50_000))).mensaje)
        assertTrue("menos de lo que se cobra" in intentar(listOf(efectivo(55_000, recibido = 50_000))).mensaje)
        assertTrue("últimos 4" in intentar(listOf(PartePago(MetodoPago.TARJETA_DEBITO, 55_000, ultimos4 = "42", autorizacion = "123456"))).mensaje)
        assertTrue("solo aplican con tarjeta de crédito" in intentar(listOf(PartePago(MetodoPago.TARJETA_DEBITO, 55_000, ultimos4 = "4242", autorizacion = "123456", meses = 6))).mensaje)
        // Un número de tarjeta real (pasa la verificación de Luhn) escrito en la referencia.
        assertTrue("número completo" in intentar(listOf(PartePago(MetodoPago.TRANSFERENCIA, 55_000, referencia = "4242 4242 4242 4242"))).mensaje)
        assertTrue("clave de rastreo" in intentar(listOf(PartePago(MetodoPago.TRANSFERENCIA, 55_000))).mensaje)
        assertTrue("motivo de la cortesía" in intentar(listOf(PartePago(MetodoPago.CORTESIA, 55_000))).mensaje)
        // Pacientes no cobran ni ven la caja.
        assertEquals(HttpStatusCode.Forbidden, c.enviar("/caja/pagos", CobroSolicitud(pacienteId = 1, conceptos = listOf(ConceptoSolicitud(2)), partes = listOf(efectivo(55_000))), c.token("paciente", "Paciente2026")).status)
        assertEquals(HttpStatusCode.Forbidden, c.get("/api/v1/caja/corte") { bearerAuth(c.token("fisio", "Fisio2026")) }.status)
    }

    @Test
    fun `la cita cobrada sale de por cobrar y no se puede cobrar dos veces`() = testApplication {
        val c = arrancar()
        val recepcion = c.token("recepcion", "Recepcion2026")
        val cita = c.enviar("/citas", CitaSolicitud("Jorge Ramírez Cruz", 1, 2, "2026-11-05", "12:00", 50, "Valoración de avance"), recepcion).body<Cita>()
        val pendientes = c.leer<List<CitaPorCobrar>>("/caja/por-cobrar?fecha=2026-11-05", recepcion)
        val esta = pendientes.first { it.cita.id == cita.id }
        assertEquals("Valoración de avance", esta.servicio)
        assertEquals(45_000, esta.sugerido)

        val cobro = CobroSolicitud(citaId = cita.id, conceptos = listOf(ConceptoSolicitud(esta.servicioId)), partes = listOf(PartePago(MetodoPago.PAGO_QR, 45_000, referencia = "CODI-123", institucion = "CoDi")))
        val pago = c.enviar("/caja/pagos", cobro, recepcion).body<Pago>()
        assertEquals(1, pago.pacienteId)
        assertTrue(c.leer<List<CitaPorCobrar>>("/caja/por-cobrar?fecha=2026-11-05", recepcion).none { it.cita.id == cita.id })
        assertEquals(HttpStatusCode.Conflict, c.enviar("/caja/pagos", cobro, recepcion).status)
    }

    // =========================================================================== SEGUIMIENTO POR PERIODO

    @Test
    fun `seguimiento por dia, mes y anio para el fisioterapeuta y para el paciente`() = testApplication {
        val c = arrancar()
        val paciente = c.token("paciente", "Paciente2026")
        val fisio = c.token("fisio", "Fisio2026")
        c.enviar("/sesiones", sesion("07:00", 4, 3), paciente)
        c.enviar("/sesiones", sesion("08:00", 4, 2), paciente)

        val mes = c.leer<SeguimientoPeriodo>("/pacientes/1/seguimiento?periodo=MES&fecha=2026-11-04", fisio)
        assertEquals("Noviembre de 2026", mes.titulo)
        assertEquals(30, mes.barras.size)
        assertTrue(mes.sesiones >= 2)
        assertNull(mes.siguiente) // diciembre todavía no llega
        assertEquals("2026-10-01", mes.anterior)
        assertTrue(mes.resumen.startsWith("Este mes hizo su rutina"), mes.resumen)
        val octubre = c.leer<SeguimientoPeriodo>("/pacientes/1/seguimiento?periodo=MES&fecha=2026-10-15", fisio)
        assertTrue(octubre.resumen.startsWith("En octubre"), octubre.resumen)
        assertEquals("2026-11-01", octubre.siguiente)

        val dia = c.leer<SeguimientoPeriodo>("/seguimiento?periodo=DIA&fecha=2026-11-04", paciente)
        assertEquals(2, dia.sesiones)
        assertEquals(listOf("07:00", "08:00"), dia.barras.map { it.etiqueta })
        assertTrue(dia.resumen.contains("hiciste"), dia.resumen)
        assertEquals(2, dia.sesionesDelPeriodo.size)

        val anio = c.leer<SeguimientoPeriodo>("/pacientes/1/seguimiento?periodo=ANIO&fecha=2026-11-04", fisio)
        assertEquals(12, anio.barras.size)
        assertEquals(PeriodoSeguimiento.ANIO, anio.periodo)

        // Recepción no ve datos de salud; otra fisioterapeuta tampoco a un paciente que no atiende.
        assertEquals(HttpStatusCode.Forbidden, c.get("/api/v1/pacientes/1/seguimiento") { bearerAuth(c.token("recepcion", "Recepcion2026")) }.status)
        assertEquals(HttpStatusCode.Forbidden, c.get("/api/v1/pacientes/1/seguimiento") { bearerAuth(c.token("fisio2", "Fisio2026")) }.status)
    }

    // =========================================================================== BITÁCORA EN PALABRAS

    @Test
    fun `la bitacora explica cada cambio en palabras y dice por que algo no se hizo`() = testApplication {
        val c = arrancar()
        val admin = c.token("admin", "Admin2026")
        val recepcion = c.token("recepcion", "Recepcion2026")
        c.patch("/api/v1/pacientes/1/fisioterapeuta") {
            bearerAuth(recepcion)
            contentType(ContentType.Application.Json)
            setBody(AsignacionSolicitud(3))
        }
        c.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginSolicitud("recepcion", "mala"))
        }
        // Algo que recepción no puede hacer.
        c.enviar("/admin/datos-demo", null, recepcion)

        val bitacora = c.leer<List<EntradaBitacora>>("/bitacora", admin)
        val cambio = bitacora.first { it.ruta == "/api/v1/pacientes/1/fisioterapeuta" }
        assertEquals("Cambió el fisioterapeuta de Jorge Ramírez Cruz", cambio.descripcion)
        assertEquals("PACIENTES", cambio.categoria)
        assertEquals("OK", cambio.resultado)
        assertNotNull(cambio.nombre)
        assertNull(cambio.explicacion)

        val fallido = bitacora.first { it.ruta == "/api/v1/auth/login" && it.estado == 401 }
        assertEquals("Alguien intentó entrar con un usuario o contraseña incorrectos", fallido.descripcion)
        assertEquals("RECHAZADO", fallido.resultado)

        val prohibido = bitacora.first { it.ruta == "/api/v1/admin/datos-demo" }
        assertEquals("Intentó cargar los datos de demostración", prohibido.descripcion)
        assertEquals("Esa cuenta no tiene permiso para hacerlo.", prohibido.explicacion)
    }

    @Test
    fun `los datos de demostracion llenan la caja`() = testApplication {
        val c = arrancar()
        val admin = c.token("admin", "Admin2026")
        c.enviar("/admin/datos-demo", null, admin)
        val recepcion = c.token("recepcion", "Recepcion2026")
        val porCobrar = c.leer<List<CitaPorCobrar>>("/caja/por-cobrar", recepcion)
        assertTrue(porCobrar.size >= 3, porCobrar.toString())
        val corte = c.leer<CorteCaja>("/caja/corte", recepcion)
        assertEquals(1, corte.operaciones) // la de Lucía de hoy
        val lucia = c.token("lucia.demo", "Demo2026")
        assertEquals(2, c.leer<List<Pago>>("/mis-pagos", lucia).size)
        // Volver a cargar no duplica.
        c.enviar("/admin/datos-demo", null, admin)
        assertEquals(1, c.leer<CorteCaja>("/caja/corte", recepcion).operaciones)
        assertFalse(c.leer<List<Pago>>("/caja/pagos?q=lucia", recepcion).isEmpty())
    }

    @Test
    fun `la proxima cita no muestra una de hoy que ya termino`() = testApplication {
        val c = arrancar()
        val recepcion = c.token("recepcion", "Recepcion2026")
        c.enviar("/citas", CitaSolicitud("Jorge Ramírez Cruz", 1, 2, "2026-11-04", "16:00", 50, "Revisión"), recepcion)
        suspend fun proxima() = c.leer<List<PacienteResumen>>("/pacientes", recepcion).first { it.pacienteId == 1 }.proximaCita
        assertEquals("2026-11-04T16:00", proxima())
        reloj.adelantar(java.time.Duration.ofHours(2))
        assertNotEquals("2026-11-04T16:00", proxima())
    }

    @Test
    fun `al volver a cargar la demostracion otro dia la caja tiene citas de ese dia`() = testApplication {
        val c = arrancar()
        c.enviar("/admin/datos-demo", null, c.token("admin", "Admin2026"))
        reloj.adelantar(java.time.Duration.ofDays(1))
        c.enviar("/admin/datos-demo", null, c.token("admin", "Admin2026"))
        val recepcion = c.token("recepcion", "Recepcion2026")
        val deHoy = c.leer<List<CitaPorCobrar>>("/caja/por-cobrar", recepcion).filter { it.cita.fecha == "2026-11-05" }
        assertTrue(deHoy.size >= 2, deHoy.toString())
        // Las citas de demostración de un mismo fisioterapeuta no se enciman.
        val carlos = c.leer<List<Cita>>("/citas?fecha=2026-11-05", recepcion).filter { it.fisioterapeutaId == 2 && it.estado.name != "CANCELADA" }
        val rangos = carlos.map { java.time.LocalTime.parse(it.hora).let { h -> h to h.plusMinutes(it.duracionMinutos.toLong()) } }.sortedBy { it.first }
        rangos.zipWithNext().forEach { (a, b) -> assertFalse(b.first.isBefore(a.second), "Se enciman: $carlos") }
        // Volver a tocar el botón el mismo día no repite cobros.
        val operaciones = c.leer<CorteCaja>("/caja/corte", recepcion).operaciones
        c.enviar("/admin/datos-demo", null, c.token("admin", "Admin2026"))
        assertEquals(operaciones, c.leer<CorteCaja>("/caja/corte", recepcion).operaciones)
    }
}
