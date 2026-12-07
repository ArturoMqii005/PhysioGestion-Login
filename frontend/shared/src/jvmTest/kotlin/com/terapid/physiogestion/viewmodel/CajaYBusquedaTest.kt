package com.terapid.physiogestion.viewmodel

import com.terapid.physiogestion.modelo.EntradaBitacora
import com.terapid.physiogestion.modelo.MetodoPago
import com.terapid.physiogestion.modelo.PacienteResumen
import com.terapid.physiogestion.modelo.centavosDe
import com.terapid.physiogestion.modelo.pesos
import com.terapid.physiogestion.modelo.textoDeCentavos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Reglas de la caja (lo que recepción ve antes de mandar el cobro), la búsqueda de pacientes y la bitácora. */
class CajaYBusquedaTest {

    @Test
    fun `cantidades en pesos y centavos`() {
        assertEquals("$650.00", pesos(65_000))
        assertEquals("$1,250.50", pesos(125_050))
        assertEquals(65_000, centavosDe("650"))
        assertEquals(65_050, centavosDe("$650.5"))
        assertEquals(125_000, centavosDe("1,250"))
        assertNull(centavosDe("seiscientos"))
        assertNull(centavosDe(""))
        assertEquals("650.00", textoDeCentavos(65_000))
    }

    private val sesion = RenglonCobro(1, 2, "Sesión de fisioterapia", 1, 55_000)

    @Test
    fun `el cobro dice en palabras que falta antes de mandarlo`() {
        var e = NuevoCobroUiState(cargando = false)
        assertEquals("Elige al paciente o escribe el nombre de quien paga.", e.problema)
        e = e.copy(pacienteId = 1, nombre = "Jorge Ramírez Cruz")
        assertEquals("Agrega al menos un servicio.", e.problema)
        e = e.copy(renglones = listOf(sesion), partes = listOf(ParteEditable(0, MetodoPago.EFECTIVO, "550.00", recibido = "600")))
        assertNull(e.problema)
        assertEquals(5_000, e.cambio)
        assertEquals(55_000, e.total)

        // Dividido: falta dinero y la tarjeta pide sus datos.
        e = e.copy(partes = listOf(ParteEditable(0, MetodoPago.EFECTIVO, "300"), ParteEditable(1, MetodoPago.TARJETA_DEBITO, "200")))
        assertEquals("Faltan $50.00 por cubrir con las formas de pago.", e.problema)
        e = e.copy(partes = listOf(ParteEditable(0, MetodoPago.EFECTIVO, "300"), ParteEditable(1, MetodoPago.TARJETA_DEBITO, "250")))
        assertEquals("Débito: escribe los últimos 4 dígitos de la tarjeta.", e.problema)
        e = e.copy(partes = listOf(ParteEditable(0, MetodoPago.EFECTIVO, "300"), ParteEditable(1, MetodoPago.TARJETA_DEBITO, "250", ultimos4 = "4242", autorizacion = "A1B2C3")))
        assertNull(e.problema)

        // Descuento sin motivo.
        e = e.copy(conDescuento = true, descuento = "50")
        assertEquals("Escribe el motivo del descuento.", e.problema)
    }

    @Test
    fun `la parte de pago solo manda los datos de su metodo`() {
        val tarjeta = ParteEditable(0, MetodoPago.TARJETA_CREDITO, "500", recibido = "1000", ultimos4 = "4242", autorizacion = "XYZ123", meses = 6, referencia = "no va")
        val p = tarjeta.aParte()
        assertEquals(50_000, p.monto)
        assertNull(p.recibido)
        assertNull(p.referencia)
        assertEquals(6, p.meses)
        val efectivo = ParteEditable(0, MetodoPago.EFECTIVO, "500", ultimos4 = "4242").aParte()
        assertEquals(50_000, efectivo.recibido)
        assertNull(efectivo.ultimos4)
    }

    private fun paciente(id: Int, nombre: String) = PacienteResumen(id, nombre)

    @Test
    fun `la busqueda de pacientes no distingue acentos ni el orden de las palabras`() {
        val e = PacientesUiState(
            cargando = false,
            pacientes = listOf(paciente(1, "Lucía Hernández Soto"), paciente(2, "Rosa María Juárez Peña"), paciente(3, "Jorge Ramírez Cruz")),
        )
        assertEquals(listOf(1), e.copy(filtro = "lucia").visibles.map { it.pacienteId })
        assertEquals(listOf(1), e.copy(filtro = "soto lucía").visibles.map { it.pacienteId })
        assertEquals(listOf(2), e.copy(filtro = "JUAREZ").visibles.map { it.pacienteId })
        assertEquals(3, e.copy(filtro = "  ").visibles.size)
        assertTrue(e.copy(filtro = "pedro").visibles.isEmpty())
    }

    private fun entrada(id: Long, estado: Int, categoria: String, descripcion: String) =
        EntradaBitacora(id, 0, metodo = "POST", ruta = "/api/v1/x", estado = estado, origen = "1.1.1.1", descripcion = descripcion, categoria = categoria, nombre = "Ana López")

    @Test
    fun `la bitacora filtra por categoria, por problemas y por texto`() {
        val e = BitacoraUiState(
            cargando = false,
            entradas = listOf(
                entrada(1, 200, "PAGOS", "Registró un cobro"),
                entrada(2, 403, "SISTEMA", "Intentó cargar los datos de demostración"),
                entrada(3, 200, "PACIENTES", "Cambió el fisioterapeuta de Rosa María Juárez Peña"),
            ),
        )
        assertEquals(1, e.problemas)
        assertEquals(listOf(2L), e.copy(filtro = BitacoraUiState.FILTRO_PROBLEMAS).visibles.map { it.id })
        assertEquals(listOf(1L), e.copy(filtro = "PAGOS").visibles.map { it.id })
        assertEquals(listOf(3L), e.copy(busqueda = "rosa juarez").visibles.map { it.id })
        assertEquals(3, e.copy(busqueda = "ana").visibles.size) // por quién lo hizo
    }
}
