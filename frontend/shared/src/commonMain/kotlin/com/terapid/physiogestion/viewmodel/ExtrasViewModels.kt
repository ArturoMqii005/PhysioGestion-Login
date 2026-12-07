package com.terapid.physiogestion.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.terapid.physiogestion.datos.ExtrasRepositorio
import com.terapid.physiogestion.modelo.Canje
import com.terapid.physiogestion.modelo.EntradaBitacora
import com.terapid.physiogestion.modelo.EstadoCanje
import com.terapid.physiogestion.modelo.Mensaje
import com.terapid.physiogestion.modelo.PanelRecompensas
import com.terapid.physiogestion.modelo.PermisoAcompanante
import com.terapid.physiogestion.modelo.Recompensa
import com.terapid.physiogestion.modelo.RecompensaSolicitud
import com.terapid.physiogestion.modelo.RegistroDolor
import com.terapid.physiogestion.modelo.RestablecerRespuesta
import com.terapid.physiogestion.modelo.ResultadoDemo
import com.terapid.physiogestion.modelo.ResumenAcompanado
import com.terapid.physiogestion.modelo.SaldoPuntos
import com.terapid.physiogestion.modelo.Usuario
import com.terapid.physiogestion.modelo.Vinculo
import com.terapid.physiogestion.plataforma.conMarcaUtf8
import com.terapid.physiogestion.plataforma.exportarArchivo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/*
 * VIEWMODELS de la versión 1.7: recompensas y canjes (paciente y recepción),
 * mensajes, dolor fuera de sesión, acompañantes, vista del acompañante,
 * bitácora, seguimiento en la ficha y herramientas de administración.
 */

/** Ejecuta [bloque] en el ViewModel; si falla, entrega el mensaje para el usuario (nunca una excepción técnica). */
private fun ViewModel.intentar(alFallar: (String) -> Unit, bloque: suspend () -> Unit): Job =
    viewModelScope.launch {
        try {
            bloque()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            alFallar(mensajeDe(e))
        }
    }

/** Nombre del archivo del historial: «historial-jorge-ramirez-cruz.csv». */
internal fun nombreHistorial(paciente: String): String {
    val limpio = paciente.lowercase()
        .replace('á', 'a').replace('é', 'e').replace('í', 'i').replace('ó', 'o').replace('ú', 'u').replace('ñ', 'n').replace('ü', 'u')
        .replace(Regex("[^a-z0-9]+"), "-").trim('-')
    return "historial-${limpio.ifEmpty { "paciente" }}.csv"
}

/** Descarga el historial en CSV y lo guarda o comparte según la plataforma. Devuelve qué pasó. */
internal suspend fun exportarHistorial(extras: ExtrasRepositorio, pacienteId: Int?, paciente: String): String {
    val csv = extras.historialCsv(pacienteId)
    return exportarArchivo(nombreHistorial(paciente), conMarcaUtf8(csv), "text/csv")
}

// =========================================================================== RECOMPENSAS DEL PACIENTE

data class RecompensasUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val panel: PanelRecompensas? = null,
    /** Recompensa que el paciente está por pedir (diálogo de confirmación). */
    val confirmando: Recompensa? = null,
    val pidiendo: Boolean = false,
    val aviso: String? = null,
    val errorCanje: String? = null,
) {
    val saldo: SaldoPuntos? get() = panel?.saldo

    /** Recompensas que ya pidió y siguen en revisión (no se puede pedir otra igual). */
    val pendientes: Set<Int> get() = panel?.canjes.orEmpty().filter { it.estado == EstadoCanje.PENDIENTE }.map { it.recompensaId }.toSet()
}

class RecompensasViewModel(private val extras: ExtrasRepositorio) : ViewModel() {
    private val _estado = MutableStateFlow(RecompensasUiState())
    val estado: StateFlow<RecompensasUiState> = _estado.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        _estado.update { it.copy(cargando = it.panel == null, error = null) }
        intentar({ m -> _estado.update { it.copy(cargando = false, error = m) } }) {
            val panel = extras.misPuntos()
            _estado.update { it.copy(cargando = false, panel = panel) }
        }
    }

    fun confirmar(r: Recompensa) = _estado.update { it.copy(confirmando = r, errorCanje = null, aviso = null) }

    fun cancelar() {
        if (!_estado.value.pidiendo) _estado.update { it.copy(confirmando = null, errorCanje = null) }
    }

    fun pedir() {
        val r = _estado.value.confirmando ?: return
        if (_estado.value.pidiendo) return
        _estado.update { it.copy(pidiendo = true, errorCanje = null) }
        intentar({ m -> _estado.update { it.copy(pidiendo = false, errorCanje = m) } }) {
            extras.pedirCanje(r.id)
            val panel = extras.misPuntos()
            _estado.update {
                it.copy(
                    pidiendo = false, confirmando = null, panel = panel,
                    aviso = "¡Listo! Pediste «${r.nombre}». Tus ${r.costo} puntos quedan apartados hasta que recepción te la entregue.",
                )
            }
        }
    }
}

// =========================================================================== MENSAJES

data class MensajesUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val mensajes: List<Mensaje> = emptyList(),
    val texto: String = "",
    val enviando: Boolean = false,
    val errorEnvio: String? = null,
)

/**
 * Conversación entre el paciente y su fisioterapeuta. [pacienteId] null = la del
 * propio paciente; con un id, la abre el personal desde la ficha. Mientras la
 * pantalla está abierta se actualiza cada 15 segundos (los mensajes también llegan como aviso).
 */
class MensajesViewModel(
    private val extras: ExtrasRepositorio,
    private val pacienteId: Int?,
    private val cadaCuanto: Long = 15_000,
) : ViewModel() {
    private val _estado = MutableStateFlow(MensajesUiState())
    val estado: StateFlow<MensajesUiState> = _estado.asStateFlow()

    init {
        cargar()
        viewModelScope.launch {
            while (isActive) {
                delay(cadaCuanto)
                try {
                    val lista = extras.mensajes(pacienteId)
                    _estado.update { it.copy(mensajes = lista, error = null) }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Sin red: se vuelve a intentar en la siguiente vuelta.
                }
            }
        }
    }

    fun cargar() {
        _estado.update { it.copy(cargando = it.mensajes.isEmpty(), error = null) }
        intentar({ m -> _estado.update { it.copy(cargando = false, error = m) } }) {
            val lista = extras.mensajes(pacienteId)
            _estado.update { it.copy(cargando = false, mensajes = lista) }
        }
    }

    fun escribir(t: String) = _estado.update { it.copy(texto = t.take(MAXIMO_MENSAJE), errorEnvio = null) }

    fun enviar() {
        val s = _estado.value
        if (s.enviando || s.texto.isBlank()) return
        _estado.update { it.copy(enviando = true, errorEnvio = null) }
        intentar({ m -> _estado.update { it.copy(enviando = false, errorEnvio = m) } }) {
            val nuevo = extras.escribir(pacienteId, s.texto)
            _estado.update { it.copy(enviando = false, texto = "", mensajes = it.mensajes.filterNot { m -> m.id == nuevo.id } + nuevo) }
        }
    }
}

const val MAXIMO_MENSAJE = 500

// =========================================================================== DOLOR FUERA DE SESIÓN

/** Zonas que se ofrecen con un toque (también se puede escribir otra). */
val ZONAS_DOLOR = listOf("Rodilla", "Espalda baja", "Hombro", "Cadera", "Tobillo", "Cuello")

data class DolorUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val registros: List<RegistroDolor> = emptyList(),
    val nivel: Int? = null,
    val zona: String = "",
    val nota: String = "",
    val guardando: Boolean = false,
    val errorFormulario: String? = null,
    val aviso: String? = null,
)

class DolorViewModel(private val extras: ExtrasRepositorio) : ViewModel() {
    private val _estado = MutableStateFlow(DolorUiState())
    val estado: StateFlow<DolorUiState> = _estado.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        _estado.update { it.copy(cargando = it.registros.isEmpty(), error = null) }
        intentar({ m -> _estado.update { it.copy(cargando = false, error = m) } }) {
            val lista = extras.dolor(null)
            _estado.update { it.copy(cargando = false, registros = lista) }
        }
    }

    fun elegirNivel(n: Int) = _estado.update { it.copy(nivel = n, errorFormulario = null, aviso = null) }
    fun escribirZona(z: String) = _estado.update { it.copy(zona = z.take(40), errorFormulario = null) }
    fun escribirNota(n: String) = _estado.update { it.copy(nota = n.take(200), errorFormulario = null) }

    fun guardar() {
        val s = _estado.value
        if (s.guardando) return
        val nivel = s.nivel ?: run {
            _estado.update { it.copy(errorFormulario = "Elige qué tanto te duele, de 0 a 10.") }
            return
        }
        _estado.update { it.copy(guardando = true, errorFormulario = null) }
        intentar({ m -> _estado.update { it.copy(guardando = false, errorFormulario = m) } }) {
            val nuevo = extras.registrarDolor(nivel, s.zona, s.nota)
            _estado.update {
                it.copy(
                    guardando = false, nivel = null, zona = "", nota = "",
                    registros = listOf(nuevo) + it.registros.filterNot { r -> r.id == nuevo.id },
                    aviso = if (nivel >= 7) "Lo anotamos y le avisamos a tu fisioterapeuta. Si el dolor no baja, llama a la clínica."
                    else "Lo anotamos. Tu fisioterapeuta lo verá en tu ficha.",
                )
            }
        }
    }
}

// =========================================================================== ACOMPAÑANTES (paciente)

data class AcompanantesUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val vinculos: List<Vinculo> = emptyList(),
    val formularioAbierto: Boolean = false,
    val nombre: String = "",
    val permisos: Set<PermisoAcompanante> = setOf(PermisoAcompanante.CITAS, PermisoAcompanante.PROGRESO),
    val invitando: Boolean = false,
    val errorFormulario: String? = null,
    /** Invitación recién creada: se muestra el código para compartirlo. */
    val nuevo: Vinculo? = null,
    val porQuitar: Vinculo? = null,
    val quitando: Boolean = false,
    val aviso: String? = null,
)

class AcompanantesViewModel(private val extras: ExtrasRepositorio) : ViewModel() {
    private val _estado = MutableStateFlow(AcompanantesUiState())
    val estado: StateFlow<AcompanantesUiState> = _estado.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        _estado.update { it.copy(cargando = it.vinculos.isEmpty(), error = null) }
        intentar({ m -> _estado.update { it.copy(cargando = false, error = m) } }) {
            val lista = extras.acompanantes()
            _estado.update { it.copy(cargando = false, vinculos = lista) }
        }
    }

    fun abrirFormulario() = _estado.update {
        it.copy(formularioAbierto = true, nombre = "", permisos = setOf(PermisoAcompanante.CITAS, PermisoAcompanante.PROGRESO), errorFormulario = null, nuevo = null, aviso = null)
    }

    fun cerrarFormulario() {
        if (!_estado.value.invitando) _estado.update { it.copy(formularioAbierto = false, nuevo = null) }
    }

    fun escribirNombre(n: String) = _estado.update { it.copy(nombre = n.take(80), errorFormulario = null) }

    fun alternarPermiso(p: PermisoAcompanante) = _estado.update {
        it.copy(permisos = if (p in it.permisos) it.permisos - p else it.permisos + p, errorFormulario = null)
    }

    fun invitar() {
        val s = _estado.value
        if (s.invitando) return
        val problema = when {
            s.nombre.trim().length < 3 -> "Escribe el nombre de tu acompañante."
            s.permisos.isEmpty() -> "Elige al menos qué podrá ver."
            else -> null
        }
        if (problema != null) {
            _estado.update { it.copy(errorFormulario = problema) }
            return
        }
        _estado.update { it.copy(invitando = true, errorFormulario = null) }
        intentar({ m -> _estado.update { it.copy(invitando = false, errorFormulario = m) } }) {
            val v = extras.invitarAcompanante(s.nombre, PermisoAcompanante.entries.filter { it in s.permisos })
            _estado.update { it.copy(invitando = false, nuevo = v, vinculos = it.vinculos + v) }
        }
    }

    fun pedirQuitar(v: Vinculo) = _estado.update { it.copy(porQuitar = v, aviso = null) }

    fun cancelarQuitar() {
        if (!_estado.value.quitando) _estado.update { it.copy(porQuitar = null) }
    }

    fun quitar() {
        val v = _estado.value.porQuitar ?: return
        _estado.update { it.copy(quitando = true) }
        intentar({ m -> _estado.update { it.copy(quitando = false, porQuitar = null, aviso = m) } }) {
            extras.quitarAcompanante(v.id)
            _estado.update {
                it.copy(
                    quitando = false, porQuitar = null, vinculos = it.vinculos.filterNot { x -> x.id == v.id },
                    aviso = "${v.acompanante} ya no puede ver tu información.",
                )
            }
        }
    }
}

// =========================================================================== VISTA DEL ACOMPAÑANTE

data class AcompananteUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val pacientes: List<ResumenAcompanado> = emptyList(),
)

class InicioAcompananteViewModel(private val extras: ExtrasRepositorio) : ViewModel() {
    private val _estado = MutableStateFlow(AcompananteUiState())
    val estado: StateFlow<AcompananteUiState> = _estado.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        _estado.update { it.copy(cargando = it.pacientes.isEmpty(), error = null) }
        intentar({ m -> _estado.update { it.copy(cargando = false, error = m) } }) {
            val lista = extras.comoAcompanante()
            _estado.update { it.copy(cargando = false, pacientes = lista) }
        }
    }
}

// =========================================================================== CANJES Y CATÁLOGO (recepción y administración)

enum class PestanaCanjes(val etiqueta: String) { PENDIENTES("Por autorizar"), HISTORIAL("Resueltos"), CATALOGO("Catálogo") }

/** Formulario de una recompensa: [id] null = nueva. */
data class FormularioRecompensa(
    val id: Int? = null,
    val nombre: String = "",
    val descripcion: String = "",
    val costo: String = "",
    val vigenteHasta: String = "",
    val activa: Boolean = true,
    val guardando: Boolean = false,
    val error: String? = null,
)

/** Diálogo para autorizar o rechazar un canje. */
data class ResolucionCanje(val canje: Canje, val autorizar: Boolean, val nota: String = "", val enviando: Boolean = false, val error: String? = null)

data class CanjesUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val pestana: PestanaCanjes = PestanaCanjes.PENDIENTES,
    val canjes: List<Canje> = emptyList(),
    val catalogo: List<Recompensa> = emptyList(),
    val resolviendo: ResolucionCanje? = null,
    val formulario: FormularioRecompensa? = null,
    val aviso: String? = null,
) {
    val pendientes: List<Canje> get() = canjes.filter { it.estado == EstadoCanje.PENDIENTE }.sortedBy { it.creado }
    val resueltos: List<Canje> get() = canjes.filter { it.estado != EstadoCanje.PENDIENTE }.sortedByDescending { it.resuelto ?: it.creado }
}

class CanjesViewModel(private val extras: ExtrasRepositorio) : ViewModel() {
    private val _estado = MutableStateFlow(CanjesUiState())
    val estado: StateFlow<CanjesUiState> = _estado.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        _estado.update { it.copy(cargando = it.canjes.isEmpty() && it.catalogo.isEmpty(), error = null) }
        intentar({ m -> _estado.update { it.copy(cargando = false, error = m) } }) {
            val canjes = extras.canjes()
            val catalogo = extras.recompensas()
            _estado.update { it.copy(cargando = false, canjes = canjes, catalogo = catalogo) }
        }
    }

    fun elegirPestana(p: PestanaCanjes) = _estado.update { it.copy(pestana = p, aviso = null) }

    fun abrirResolucion(c: Canje, autorizar: Boolean) = _estado.update { it.copy(resolviendo = ResolucionCanje(c, autorizar), aviso = null) }
    fun escribirNota(n: String) = _estado.update { it.copy(resolviendo = it.resolviendo?.copy(nota = n.take(200), error = null)) }
    fun cerrarResolucion() {
        if (_estado.value.resolviendo?.enviando != true) _estado.update { it.copy(resolviendo = null) }
    }

    fun resolver() {
        val r = _estado.value.resolviendo ?: return
        if (r.enviando) return
        if (!r.autorizar && r.nota.trim().length < 3) {
            _estado.update { it.copy(resolviendo = r.copy(error = "Escribe por qué no se puede entregar.")) }
            return
        }
        _estado.update { it.copy(resolviendo = r.copy(enviando = true, error = null)) }
        intentar({ m -> _estado.update { it.copy(resolviendo = it.resolviendo?.copy(enviando = false, error = m)) } }) {
            val hecho = extras.resolverCanje(r.canje.id, r.autorizar, r.nota)
            _estado.update {
                it.copy(
                    resolviendo = null,
                    canjes = it.canjes.map { c -> if (c.id == hecho.id) hecho else c },
                    aviso = if (r.autorizar) "Autorizado: se descontaron ${hecho.costo} puntos a ${hecho.paciente}."
                    else "Rechazado. Los puntos de ${hecho.paciente} siguen disponibles.",
                )
            }
        }
    }

    fun nuevaRecompensa() = _estado.update { it.copy(formulario = FormularioRecompensa(), aviso = null) }

    fun editarRecompensa(r: Recompensa) = _estado.update {
        it.copy(formulario = FormularioRecompensa(r.id, r.nombre, r.descripcion, r.costo.toString(), r.vigenteHasta.orEmpty(), r.activa), aviso = null)
    }

    fun cambiarFormulario(cambio: (FormularioRecompensa) -> FormularioRecompensa) =
        _estado.update { it.copy(formulario = it.formulario?.let { f -> cambio(f).copy(error = null) }) }

    fun cerrarFormulario() {
        if (_estado.value.formulario?.guardando != true) _estado.update { it.copy(formulario = null) }
    }

    fun guardarRecompensa() {
        val f = _estado.value.formulario ?: return
        if (f.guardando) return
        val costo = f.costo.trim().toIntOrNull()
        val vigencia = f.vigenteHasta.trim()
        val problema = when {
            f.nombre.trim().length < 3 -> "El nombre debe tener al menos 3 caracteres."
            costo == null || costo !in 10..10_000 -> "El costo debe ser de 10 a 10,000 puntos."
            vigencia.isNotEmpty() && !Regex("""\d{4}-\d{2}-\d{2}""").matches(vigencia) -> "La vigencia va como 2026-12-31 (o vacía si no vence)."
            else -> null
        }
        if (problema != null || costo == null) {
            _estado.update { it.copy(formulario = f.copy(error = problema)) }
            return
        }
        _estado.update { it.copy(formulario = f.copy(guardando = true, error = null)) }
        intentar({ m -> _estado.update { it.copy(formulario = it.formulario?.copy(guardando = false, error = m)) } }) {
            val r = extras.guardarRecompensa(f.id, RecompensaSolicitud(f.nombre.trim(), f.descripcion.trim(), costo, vigencia.ifEmpty { null }, f.activa))
            _estado.update {
                it.copy(
                    formulario = null,
                    catalogo = (it.catalogo.filterNot { x -> x.id == r.id } + r).sortedBy { x -> x.costo },
                    aviso = if (f.id == null) "Recompensa «${r.nombre}» agregada." else "Recompensa «${r.nombre}» actualizada.",
                )
            }
        }
    }
}

// =========================================================================== BITÁCORA (administración)

data class BitacoraUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val entradas: List<EntradaBitacora> = emptyList(),
    /** null = todo; «PROBLEMAS» = lo que no se completó; o una categoría (CITAS, PAGOS…). */
    val filtro: String? = null,
    val busqueda: String = "",
    /** Entradas con el detalle técnico abierto. */
    val abiertas: Set<Long> = emptySet(),
) {
    val soloFallidas: Boolean get() = filtro == FILTRO_PROBLEMAS

    val visibles: List<EntradaBitacora>
        get() {
            val q = sinAcentos(busqueda)
            return entradas.filter { e ->
                val pasaFiltro = when (filtro) {
                    null -> true
                    FILTRO_PROBLEMAS -> e.estado >= 400
                    else -> e.categoria == filtro
                }
                pasaFiltro && (q.isEmpty() || q.split(' ').filter { it.isNotBlank() }.all { palabra ->
                    sinAcentos("${e.descripcion.orEmpty()} ${e.nombre.orEmpty()} ${e.usuario.orEmpty()}").contains(palabra)
                })
            }
        }

    /** Cuántas no se completaron (para el chip «Con problemas»). */
    val problemas: Int get() = entradas.count { it.estado >= 400 }

    companion object {
        const val FILTRO_PROBLEMAS = "PROBLEMAS"
    }
}

class BitacoraViewModel(private val extras: ExtrasRepositorio) : ViewModel() {
    private val _estado = MutableStateFlow(BitacoraUiState())
    val estado: StateFlow<BitacoraUiState> = _estado.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        _estado.update { it.copy(cargando = it.entradas.isEmpty(), error = null) }
        intentar({ m -> _estado.update { it.copy(cargando = false, error = m) } }) {
            val lista = extras.bitacora(limite = 300)
            _estado.update { it.copy(cargando = false, entradas = lista) }
        }
    }

    fun filtrar(filtro: String?) = _estado.update { it.copy(filtro = filtro) }

    fun buscar(texto: String) = _estado.update { it.copy(busqueda = texto.take(40)) }

    fun alternarDetalle(id: Long) = _estado.update { it.copy(abiertas = if (id in it.abiertas) it.abiertas - id else it.abiertas + id) }

    fun alternarFallidas() = filtrar(if (_estado.value.soloFallidas) null else BitacoraUiState.FILTRO_PROBLEMAS)
}

/** «Rosa María» -> «rosa maria»: para buscar sin importar acentos ni mayúsculas. */
fun sinAcentos(texto: String): String = texto.lowercase()
    .replace('á', 'a').replace('é', 'e').replace('í', 'i').replace('ó', 'o').replace('ú', 'u').replace('ü', 'u').replace('ñ', 'n')
    .replace(Regex("\\s+"), " ").trim()

// =========================================================================== SEGUIMIENTO EN LA FICHA (personal)

data class SeguimientoFichaUiState(
    val cargando: Boolean = true,
    val error: String? = null,
    val dolor: List<RegistroDolor> = emptyList(),
    val saldo: SaldoPuntos? = null,
    val canjes: List<Canje> = emptyList(),
    val exportando: Boolean = false,
    val confirmarRestablecer: Boolean = false,
    val restableciendo: Boolean = false,
    val temporal: RestablecerRespuesta? = null,
    val aviso: String? = null,
)

/**
 * Lo nuevo en la ficha del paciente: dolor fuera de sesión, puntos, exportar el
 * historial y, para recepción y administración, restablecer la contraseña
 * cuando el paciente la olvidó (la clínica todavía no envía correos).
 */
class SeguimientoFichaViewModel(
    private val pacienteId: Int,
    private val extras: ExtrasRepositorio,
    val puedeRestablecer: Boolean,
) : ViewModel() {
    private val _estado = MutableStateFlow(SeguimientoFichaUiState())
    val estado: StateFlow<SeguimientoFichaUiState> = _estado.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        _estado.update { it.copy(cargando = true, error = null) }
        intentar({ m -> _estado.update { it.copy(cargando = false, error = m) } }) {
            val dolor = extras.dolor(pacienteId)
            val panel = extras.puntosDe(pacienteId)
            _estado.update { it.copy(cargando = false, dolor = dolor, saldo = panel.saldo, canjes = panel.canjes) }
        }
    }

    fun exportar(nombrePaciente: String) {
        if (_estado.value.exportando) return
        _estado.update { it.copy(exportando = true, aviso = null) }
        intentar({ m -> _estado.update { it.copy(exportando = false, aviso = m) } }) {
            val r = exportarHistorial(extras, pacienteId, nombrePaciente)
            _estado.update { it.copy(exportando = false, aviso = r) }
        }
    }

    fun pedirRestablecer() = _estado.update { it.copy(confirmarRestablecer = true, temporal = null, aviso = null) }

    fun cerrarRestablecer() {
        if (!_estado.value.restableciendo) _estado.update { it.copy(confirmarRestablecer = false, temporal = null) }
    }

    fun restablecer() {
        if (_estado.value.restableciendo) return
        _estado.update { it.copy(restableciendo = true) }
        intentar({ m -> _estado.update { it.copy(restableciendo = false, confirmarRestablecer = false, aviso = m) } }) {
            val r = extras.restablecerPaciente(pacienteId)
            _estado.update { it.copy(restableciendo = false, temporal = r) }
        }
    }
}

// =========================================================================== EXPORTAR MI HISTORIAL (paciente)

data class ExportarUiState(val exportando: Boolean = false, val aviso: String? = null)

class ExportarHistorialViewModel(private val extras: ExtrasRepositorio, private val nombre: String) : ViewModel() {
    private val _estado = MutableStateFlow(ExportarUiState())
    val estado: StateFlow<ExportarUiState> = _estado.asStateFlow()

    fun exportar() {
        if (_estado.value.exportando) return
        _estado.update { it.copy(exportando = true, aviso = null) }
        intentar({ m -> _estado.update { it.copy(exportando = false, aviso = m) } }) {
            val r = exportarHistorial(extras, null, nombre)
            _estado.update { it.copy(exportando = false, aviso = r) }
        }
    }
}

// =========================================================================== HERRAMIENTAS DE ADMINISTRACIÓN

data class HerramientasAdminUiState(
    val cargandoDemo: Boolean = false,
    val confirmarDemo: Boolean = false,
    val demo: ResultadoDemo? = null,
    val errorDemo: String? = null,
    /** Cuenta a la que se le va a dar una contraseña temporal. */
    val porRestablecer: Usuario? = null,
    val restableciendo: Boolean = false,
    val temporal: RestablecerRespuesta? = null,
    val errorRestablecer: String? = null,
)

class HerramientasAdminViewModel(
    private val extras: ExtrasRepositorio,
    /** Se llama cuando se cargaron los datos de demostración, para recargar la lista de usuarios. */
    private val alCargarDemo: () -> Unit = {},
) : ViewModel() {
    private val _estado = MutableStateFlow(HerramientasAdminUiState())
    val estado: StateFlow<HerramientasAdminUiState> = _estado.asStateFlow()

    fun pedirDemo() = _estado.update { it.copy(confirmarDemo = true, demo = null, errorDemo = null) }

    fun cerrarDemo() {
        if (!_estado.value.cargandoDemo) _estado.update { it.copy(confirmarDemo = false, demo = null, errorDemo = null) }
    }

    fun cargarDemo() {
        if (_estado.value.cargandoDemo) return
        _estado.update { it.copy(cargandoDemo = true, errorDemo = null) }
        intentar({ m -> _estado.update { it.copy(cargandoDemo = false, errorDemo = m) } }) {
            val r = extras.cargarDemo()
            _estado.update { it.copy(cargandoDemo = false, demo = r) }
            alCargarDemo()
        }
    }

    fun pedirRestablecer(u: Usuario) = _estado.update { it.copy(porRestablecer = u, temporal = null, errorRestablecer = null) }

    fun cerrarRestablecer() {
        if (!_estado.value.restableciendo) _estado.update { it.copy(porRestablecer = null, temporal = null, errorRestablecer = null) }
    }

    fun restablecer() {
        val u = _estado.value.porRestablecer ?: return
        if (_estado.value.restableciendo) return
        _estado.update { it.copy(restableciendo = true, errorRestablecer = null) }
        intentar({ m -> _estado.update { it.copy(restableciendo = false, errorRestablecer = m) } }) {
            val r = extras.restablecerUsuario(u.id)
            _estado.update { it.copy(restableciendo = false, temporal = r) }
        }
    }
}
