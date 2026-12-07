package com.terapid.physiogestion.modelos

import kotlinx.serialization.Serializable

// =========================================================================== RECOMPENSAS (RF-505 a RF-508)

/** Recompensa que la clínica ofrece a cambio de puntos. */
@Serializable
data class Recompensa(
    val id: Int,
    val nombre: String,
    val descripcion: String = "",
    val costo: Int,
    /** Último día en que se puede canjear (ISO «2026-12-31»); null si no vence. */
    val vigenteHasta: String? = null,
    val activa: Boolean = true,
)

/** POST /recompensas y PUT /recompensas/{id} (ADMINISTRADOR, RECEPCIONISTA). */
@Serializable
data class RecompensaSolicitud(
    val nombre: String,
    val descripcion: String = "",
    val costo: Int,
    val vigenteHasta: String? = null,
    val activa: Boolean = true,
)

@Serializable
enum class EstadoCanje { PENDIENTE, AUTORIZADO, RECHAZADO }

/** El paciente pide canjear; los puntos se apartan y se descuentan solo cuando recepción autoriza (RF-506, RF-507). */
@Serializable
data class Canje(
    val id: Int,
    val pacienteId: Int,
    val paciente: String,
    val recompensaId: Int,
    val recompensa: String,
    val costo: Int,
    val estado: EstadoCanje = EstadoCanje.PENDIENTE,
    /** Milisegundos desde 1970. */
    val creado: Long,
    val resuelto: Long? = null,
    val resueltoPor: String? = null,
    val nota: String? = null,
)

@Serializable
data class CanjeSolicitud(val recompensaId: Int)

@Serializable
data class ResolverCanje(val autorizar: Boolean, val nota: String? = null)

/** Puntos del paciente calculados en el servidor con sus sesiones y asistencias (RF-503, RF-504, RF-508). */
@Serializable
data class SaldoPuntos(
    val pacienteId: Int,
    val ganados: Int,
    val porSesiones: Int,
    val porAsistencia: Int,
    /** Canjes autorizados. */
    val gastados: Int,
    /** Canjes pendientes: apartados hasta que recepción decida. */
    val apartados: Int,
    val disponibles: Int,
    val nivel: Int,
    val nombreNivel: String,
    /** Puntos que faltan para el siguiente nivel; 0 en el nivel más alto. */
    val faltanParaSiguiente: Int,
    /** Días seguidos con sesión (con un día de gracia por semana, RF-502). */
    val racha: Int,
)

/** GET /puntos (paciente) o /pacientes/{id}/puntos (personal). */
@Serializable
data class PanelRecompensas(
    val saldo: SaldoPuntos,
    val recompensas: List<Recompensa>,
    val canjes: List<Canje>,
)

// =========================================================================== MENSAJES (RF-604, RF-605)

/** Mensaje entre el fisioterapeuta (o la clínica) y el paciente. */
@Serializable
data class Mensaje(
    val id: Int,
    val pacienteId: Int,
    val autorId: Int,
    val autor: String,
    /** true si lo escribió el paciente. */
    val delPaciente: Boolean,
    val texto: String,
    val creado: Long,
    val leido: Boolean = false,
)

@Serializable
data class MensajeSolicitud(val texto: String)

// =========================================================================== DOLOR FUERA DE SESIÓN (RF-606)

@Serializable
data class RegistroDolor(
    val id: Int,
    val pacienteId: Int,
    val nivel: Int,
    val zona: String? = null,
    val nota: String? = null,
    /** Fecha y hora local del paciente, «2026-12-01T19:30». */
    val fechaHora: String,
    val creado: Long,
)

@Serializable
data class RegistroDolorSolicitud(
    val nivel: Int,
    val zona: String? = null,
    val nota: String? = null,
    /** Si no viene, la hora del servidor (Ciudad de México). */
    val fechaHora: String? = null,
)

// =========================================================================== BITÁCORA (RF-1002)

/** Cada operación de escritura: quién, cuándo, qué y desde dónde. Nunca guarda el cuerpo (contraseñas, salud). */
@Serializable
data class EntradaBitacora(
    val id: Long,
    val fecha: Long,
    val usuarioId: Int? = null,
    val usuario: String? = null,
    val metodo: String,
    val ruta: String,
    val estado: Int,
    val origen: String,
    /** «app», «web» u «otro», según el navegador o cliente. */
    val cliente: String = "otro",
    /** Nombre y rol de quien lo hizo, guardados al momento (las entradas viejas no los tienen). */
    val nombre: String? = null,
    val rol: Rol? = null,
    // ---- Solo en la respuesta de GET /bitacora (se calculan al consultar) ----
    /** Qué pasó, en palabras de cualquier persona: «Cambió el fisioterapeuta de Rosa María Juárez Peña». */
    val descripcion: String? = null,
    /** CUENTAS, CITAS, PACIENTES, RUTINAS, SESIONES, MENSAJES, PREMIOS, PAGOS, AVISOS o SISTEMA. */
    val categoria: String? = null,
    /** OK, RECHAZADO (la app no lo permitió) o ERROR (falla del servidor). */
    val resultado: String? = null,
    /** Por qué no se completó, cuando no fue OK. */
    val explicacion: String? = null,
)

// =========================================================================== ACOMPAÑANTE (RF-901, RF-902)

@Serializable
enum class PermisoAcompanante {
    /** Próximas citas y sus cambios (recibe los recordatorios). */
    CITAS,

    /** Si hizo su rutina, racha y semáforo (sin notas clínicas). */
    PROGRESO,
}

@Serializable
data class Vinculo(
    val id: Int,
    val pacienteId: Int,
    val paciente: String,
    val acompanante: String,
    /** null mientras el acompañante no crea su cuenta con el código. */
    val acompananteId: Int? = null,
    val usuarioAcompanante: String? = null,
    val permisos: List<PermisoAcompanante>,
    /** Código de invitación mientras está pendiente. */
    val codigo: String? = null,
    val venceEn: String? = null,
    val creado: Long,
    val activo: Boolean = true,
)

@Serializable
data class VinculoSolicitud(val nombre: String, val permisos: List<PermisoAcompanante>)

/** Lo que ve el acompañante de cada paciente vinculado, según los permisos. */
@Serializable
data class ResumenAcompanado(
    val vinculoId: Int,
    val pacienteId: Int,
    val paciente: String,
    val permisos: List<PermisoAcompanante>,
    val proximasCitas: List<Cita> = emptyList(),
    val ultimaSesion: String? = null,
    val sesionesUltimos7Dias: Int? = null,
    val hizoRutinaHoy: Boolean? = null,
    val semaforo: Semaforo? = null,
    val racha: Int? = null,
)

// =========================================================================== RECUPERACIÓN EN RECEPCIÓN

/** La contraseña temporal se muestra una sola vez; al entrar hay que cambiarla. */
@Serializable
data class RestablecerRespuesta(val usuario: String, val contrasenaTemporal: String)

// =========================================================================== DATOS DE DEMOSTRACIÓN

@Serializable
data class CuentaDemo(val usuario: String, val nombre: String, val rol: Rol)

@Serializable
data class ResultadoDemo(
    val mensaje: String,
    val contrasena: String,
    val cuentas: List<CuentaDemo>,
    val pacientes: Int,
    val citas: Int,
    val sesiones: Int,
)

// =========================================================================== SEGUIMIENTO POR PERIODO

/** Cómo se quiere ver el seguimiento: un día, una semana, un mes o un año. */
@Serializable
enum class PeriodoSeguimiento { DIA, SEMANA, MES, ANIO }

/** Una barra de la gráfica: una sesión (día), un día (semana y mes) o un mes (año). */
@Serializable
data class BarraSeguimiento(
    val etiqueta: String,
    val clave: String,
    val sesiones: Int,
    val cumplimiento: Int? = null,
    val dolorAntes: Double? = null,
    val dolorDespues: Double? = null,
)

/** GET /pacientes/{id}/seguimiento y GET /seguimiento (el paciente) con ?periodo=MES&fecha=2026-11-30. */
@Serializable
data class SeguimientoPeriodo(
    val periodo: PeriodoSeguimiento,
    val fecha: String,
    val desde: String,
    val hasta: String,
    /** «Noviembre de 2026», «Del 24 al 30 de noviembre de 2026»… */
    val titulo: String,
    /** Fecha para ver el periodo anterior y el siguiente (null si el siguiente es futuro). */
    val anterior: String,
    val siguiente: String? = null,
    val sesiones: Int,
    val diasActivos: Int,
    /** Días del periodo hasta hoy. */
    val diasDelPeriodo: Int,
    val cumplimiento: Int? = null,
    val dolorAntes: Double? = null,
    val dolorDespues: Double? = null,
    val ejerciciosRealizados: Int = 0,
    val ejerciciosVerificados: Int = 0,
    val sesionesEnRojo: Int = 0,
    val reportesDolor: Int = 0,
    val dolorMaximo: Int? = null,
    /** El periodo en una o dos frases. */
    val resumen: String,
    val barras: List<BarraSeguimiento>,
    /** Sesiones del día o de la semana (en mes y año va vacío). */
    val sesionesDelPeriodo: List<SesionTerapia> = emptyList(),
)
