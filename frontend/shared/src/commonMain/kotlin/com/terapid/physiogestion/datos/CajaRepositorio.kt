package com.terapid.physiogestion.datos

import com.terapid.physiogestion.datos.remoto.CajaApi
import com.terapid.physiogestion.datos.remoto.SesionVencida
import com.terapid.physiogestion.modelo.CitaPorCobrar
import com.terapid.physiogestion.modelo.CobroSolicitud
import com.terapid.physiogestion.modelo.CorteCaja
import com.terapid.physiogestion.modelo.Pago
import com.terapid.physiogestion.modelo.PeriodoSeguimiento
import com.terapid.physiogestion.modelo.SeguimientoPeriodo
import com.terapid.physiogestion.modelo.ServicioClinica
import com.terapid.physiogestion.modelo.ServicioSolicitud

/** Caja, «Mis pagos» y seguimiento por periodo, con el token de la sesión abierta. */
class CajaRepositorio(
    private val api: CajaApi,
    private val gestor: GestorSesion,
) {
    suspend fun servicios(todos: Boolean = false): List<ServicioClinica> = conSesion { api.servicios(it, todos) }
    suspend fun guardarServicio(id: Int?, s: ServicioSolicitud): ServicioClinica =
        conSesion { if (id == null) api.crearServicio(it, s) else api.editarServicio(it, id, s) }

    suspend fun cobrar(s: CobroSolicitud): Pago = conSesion { api.cobrar(it, s) }
    suspend fun pagosDelDia(fecha: String? = null): List<Pago> = conSesion { api.pagos(it, fecha, null, null) }
    suspend fun buscarPagos(texto: String): List<Pago> = conSesion { api.pagos(it, null, null, texto.trim()) }
    suspend fun pagosDe(pacienteId: Int): List<Pago> = conSesion { api.pagos(it, null, pacienteId, null) }
    suspend fun cancelar(id: Int, motivo: String): Pago = conSesion { api.cancelar(it, id, motivo.trim()) }
    suspend fun corte(fecha: String? = null): CorteCaja = conSesion { api.corte(it, fecha) }
    suspend fun porCobrar(fecha: String? = null): List<CitaPorCobrar> = conSesion { api.porCobrar(it, fecha) }
    suspend fun recibo(id: Int, propio: Boolean): String = conSesion { api.recibo(it, id, propio) }
    suspend fun misPagos(): List<Pago> = conSesion { api.misPagos(it) }

    suspend fun seguimiento(pacienteId: Int?, periodo: PeriodoSeguimiento, fecha: String?): SeguimientoPeriodo =
        conSesion { api.seguimiento(it, pacienteId, periodo, fecha) }

    private suspend fun <T> conSesion(llamada: suspend (String) -> T): T =
        try {
            llamada(gestor.token())
        } catch (e: SesionVencida) {
            gestor.cerrar(e.message)
            throw e
        }
}
