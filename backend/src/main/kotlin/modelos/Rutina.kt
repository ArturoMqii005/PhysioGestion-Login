package com.terapid.physiogestion.modelos

import kotlinx.serialization.Serializable

/** Ejercicio de una rutina. Mismos campos que el modelo Ejercicio de la app. */
@Serializable
data class Ejercicio(
    val id: Int,
    val nombre: String,
    val indicaciones: String,
    val series: Int,
    val repeticiones: Int,
    val descansoSegundos: Int,
    val zonaCorporal: String,
    /** Ángulo que el fisioterapeuta espera en cada repetición; null si no aplica. */
    val anguloObjetivo: Int? = null,
    /** true si el ejercicio se puede medir con el acelerómetro y el giroscopio (RFN-26). */
    val medibleConSensores: Boolean = false,
    /** true si el ejercicio admite verificación visual con la cámara (RFN-27). */
    val admiteVerificacionPorCamara: Boolean = false,
    /** Video tutorial (ruta en este servidor, «/videos/...mp4»); null si el ejercicio no tiene. */
    val video: String? = null,
    /** Imagen de portada del video (se ve antes de reproducirlo). */
    val portadaVideo: String? = null,
    /** Quién hizo el video y con qué permiso; se muestra junto al video. */
    val creditoVideo: String? = null,
    val duracionVideoSegundos: Int? = null,
)

/** Rutina vigente de un paciente (resources/datos/rutinas.json). */
@Serializable
data class Rutina(
    val id: Int,
    val pacienteId: Int,
    val paciente: String,
    val fisioterapeuta: String,
    val metaFuncional: String,
    val umbralDolor: Int,
    val vigenteDesde: String,
    val ejercicios: List<Ejercicio>,
)
