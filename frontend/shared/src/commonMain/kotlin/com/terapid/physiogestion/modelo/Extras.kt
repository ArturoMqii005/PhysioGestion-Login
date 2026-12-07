package com.terapid.physiogestion.modelo

import kotlinx.serialization.Serializable

/*
 * DTOs de las funciones de la versión 1.7: recompensas y canjes, mensajes,
 * dolor fuera de sesión, acompañante, bitácora, recuperación en recepción y
 * datos de demostración. Copia de backend/src/main/kotlin/modelos/Extras.kt.
 */

// ------------------------------------------------------------------ Recompensas (RF-505 a RF-508)

@Serializable
data class Recompensa(
    val id: Int,
    val nombre: String,
    val descripcion: String = "",
    val costo: Int,
    /** Último día en que se puede canjear («2026-12-31»); null si no vence. */
    val vigenteHasta: String? = null,
    val activa: Boolean = true,
)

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

@Serializable
data class Canje(
    val id: Int,
    val pacienteId: Int,
    val paciente: String,
    val recompensaId: Int,
    val recompensa: String,
    val costo: Int,
    val estado: EstadoCanje = EstadoCanje.PENDIENTE,
    val creado: Long,
    val resuelto: Long? = null,
    val resueltoPor: String? = null,
    val nota: String? = null,
)

@Serializable
data class CanjeSolicitud(val recompensaId: Int)

@Serializable
data class ResolverCanje(val autorizar: Boolean, val nota: String? = null)

/** Puntos calculados en el servidor con las sesiones y las asistencias. */
@Serializable
data class SaldoPuntos(
    val pacienteId: Int,
    val ganados: Int = 0,
    val porSesiones: Int = 0,
    val porAsistencia: Int = 0,
    val gastados: Int = 0,
    /** Canjes pendientes: apartados hasta que recepción decida. */
    val apartados: Int = 0,
    val disponibles: Int = 0,
    val nivel: Int = 1,
    val nombreNivel: String = "Brote",
    val faltanParaSiguiente: Int = 0,
    val racha: Int = 0,
)

@Serializable
data class PanelRecompensas(
    val saldo: SaldoPuntos,
    val recompensas: List<Recompensa> = emptyList(),
    val canjes: List<Canje> = emptyList(),
)

// ------------------------------------------------------------------ Mensajes (RF-604, RF-605)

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

// ------------------------------------------------------------------ Dolor fuera de sesión (RF-606)

@Serializable
data class RegistroDolor(
    val id: Int,
    val pacienteId: Int,
    val nivel: Int,
    val zona: String? = null,
    val nota: String? = null,
    /** «2026-12-01T19:30». */
    val fechaHora: String,
    val creado: Long,
)

@Serializable
data class RegistroDolorSolicitud(
    val nivel: Int,
    val zona: String? = null,
    val nota: String? = null,
    val fechaHora: String? = null,
)

// ------------------------------------------------------------------ Bitácora (RF-1002)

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
    val cliente: String = "otro",
    val nombre: String? = null,
    val rol: Rol? = null,
    /** Lo que pasó, en palabras de cualquier persona (lo escribe el servidor). */
    val descripcion: String? = null,
    /** CUENTAS, CITAS, PACIENTES, RUTINAS, SESIONES, MENSAJES, PREMIOS, PAGOS, AVISOS o SISTEMA. */
    val categoria: String? = null,
    /** OK, RECHAZADO o ERROR. */
    val resultado: String? = null,
    val explicacion: String? = null,
)

// ------------------------------------------------------------------ Acompañante (RF-901, RF-902)

@Serializable
enum class PermisoAcompanante {
    /** Próximas citas y sus cambios. */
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
    val permisos: List<PermisoAcompanante> = emptyList(),
    val codigo: String? = null,
    val venceEn: String? = null,
    val creado: Long = 0,
    val activo: Boolean = true,
)

@Serializable
data class VinculoSolicitud(val nombre: String, val permisos: List<PermisoAcompanante>)

@Serializable
data class ResumenAcompanado(
    val vinculoId: Int,
    val pacienteId: Int,
    val paciente: String,
    val permisos: List<PermisoAcompanante> = emptyList(),
    val proximasCitas: List<Cita> = emptyList(),
    val ultimaSesion: String? = null,
    val sesionesUltimos7Dias: Int? = null,
    val hizoRutinaHoy: Boolean? = null,
    val semaforo: Semaforo? = null,
    val racha: Int? = null,
)

// ------------------------------------------------------------------ Recuperación en recepción y demostración

/** La contraseña temporal se muestra una sola vez. */
@Serializable
data class RestablecerRespuesta(val usuario: String, val contrasenaTemporal: String)

@Serializable
data class CuentaDemo(val usuario: String, val nombre: String, val rol: Rol)

@Serializable
data class ResultadoDemo(
    val mensaje: String,
    val contrasena: String,
    val cuentas: List<CuentaDemo> = emptyList(),
    val pacientes: Int = 0,
    val citas: Int = 0,
    val sesiones: Int = 0,
)

// ------------------------------------------------------------------ Seguimiento por periodo

@Serializable
enum class PeriodoSeguimiento(val nombre: String) { DIA("Día"), SEMANA("Semana"), MES("Mes"), ANIO("Año") }

@Serializable
data class BarraSeguimiento(
    val etiqueta: String,
    val clave: String,
    val sesiones: Int,
    val cumplimiento: Int? = null,
    val dolorAntes: Double? = null,
    val dolorDespues: Double? = null,
)

@Serializable
data class SeguimientoPeriodo(
    val periodo: PeriodoSeguimiento,
    val fecha: String,
    val desde: String,
    val hasta: String,
    val titulo: String,
    val anterior: String,
    val siguiente: String? = null,
    val sesiones: Int,
    val diasActivos: Int,
    val diasDelPeriodo: Int,
    val cumplimiento: Int? = null,
    val dolorAntes: Double? = null,
    val dolorDespues: Double? = null,
    val ejerciciosRealizados: Int = 0,
    val ejerciciosVerificados: Int = 0,
    val sesionesEnRojo: Int = 0,
    val reportesDolor: Int = 0,
    val dolorMaximo: Int? = null,
    val resumen: String,
    val barras: List<BarraSeguimiento> = emptyList(),
    val sesionesDelPeriodo: List<SesionTerapia> = emptyList(),
)
