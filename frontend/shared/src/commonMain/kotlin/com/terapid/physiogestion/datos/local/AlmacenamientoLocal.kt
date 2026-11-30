package com.terapid.physiogestion.datos.local

import com.terapid.physiogestion.modelo.MedicionEjercicio
import com.terapid.physiogestion.modelo.PruebaEscaleras
import com.terapid.physiogestion.modelo.RegistroSesion
import kotlinx.serialization.json.Json

/** Versión del esquema de la base SQLite. Se incrementa cada vez que cambia alguna tabla. */
const val VERSION_ESQUEMA = 5

/** Rutina guardada en el dispositivo y el momento en que se descargó. */
class RutinaGuardada(val json: String, val descargadaEn: Long)

/**
 * ALMACENAMIENTO LOCAL · HISTORIAL (rutina descargada, sesiones, mediciones y
 * pruebas de escaleras).
 *
 * Todo se guarda y se consulta POR PACIENTE: en un mismo teléfono (o pestaña) pueden
 * entrar varias cuentas, y las sesiones de una nunca deben verse ni enviarse con otra.
 *
 * El código común solo conoce estas operaciones; cada plataforma decide dónde
 * se guardan:
 *  - Android, iOS y escritorio: base de datos SQLite (AlmacenamientoSqlite, en sqliteMain).
 *  - Navegador: en memoria mientras la pestaña está abierta (AlmacenamientoEnMemoria,
 *    en webMain). La web la usa el personal; el paciente registra sus sesiones en la app.
 */
interface AlmacenamientoLocal {

    // ------------------------------------------------------------ Rutina

    suspend fun guardarRutina(pacienteId: Int, json: String, descargadaEn: Long)

    suspend fun leerRutina(pacienteId: Int): RutinaGuardada?

    // ------------------------------------------------------------ Sesiones

    /** Guarda la sesión (con su pacienteId) y devuelve su id local. */
    suspend fun insertarSesion(s: RegistroSesion): Long

    /** Las sesiones más recientes primero. */
    suspend fun listarSesiones(pacienteId: Int, limite: Int = 20): List<RegistroSesion>

    /** Cola de envío: sesiones guardadas que el servidor todavía no tiene (RFX-03). */
    suspend fun sesionesPendientes(pacienteId: Int): List<RegistroSesion>

    /** El servidor aceptó la sesión: sale de la cola y se recuerda el id que le asignó. */
    suspend fun marcarSesionEnviada(idLocal: Long, servidorId: Int?)

    /** Se eliminó en el servidor (DELETE): también se quita la copia local. */
    suspend fun eliminarSesionDelServidor(servidorId: Int)

    /** Último nivel de dolor registrado (dolor después de la sesión más reciente). */
    suspend fun ultimoDolorRegistrado(pacienteId: Int): Int?

    suspend fun puntosDelDia(pacienteId: Int, claveDia: String): Int

    suspend fun puntosTotales(pacienteId: Int): Int

    suspend fun contarSesiones(pacienteId: Int): Int

    suspend fun sesionesPendientesDeEnvio(pacienteId: Int): Int

    // ------------------------------------------------------------ Mediciones con sensores

    suspend fun insertarMedicion(m: MedicionEjercicio): Long

    /** Mediciones de un día; si un ejercicio se midió varias veces, la más reciente va primero. */
    suspend fun medicionesDelDia(pacienteId: Int, claveDia: String): List<MedicionEjercicio>

    suspend fun medicionesPendientes(pacienteId: Int): List<MedicionEjercicio>

    suspend fun marcarMedicionEnviada(id: Long)

    suspend fun contarMediciones(pacienteId: Int): Int

    // ------------------------------------------------------------ Pruebas de escaleras (barómetro)

    suspend fun insertarPruebaEscaleras(p: PruebaEscaleras): Long

    /** Las pruebas más recientes primero. */
    suspend fun pruebasEscaleras(pacienteId: Int, limite: Int = 10): List<PruebaEscaleras>

    suspend fun pruebasEscalerasPendientes(pacienteId: Int): List<PruebaEscaleras>

    suspend fun marcarPruebaEscalerasEnviada(id: Long)
}

/** Crea el almacenamiento local de esta plataforma (SQLite o, en el navegador, memoria). */
expect fun crearAlmacenamientoLocal(json: Json): AlmacenamientoLocal
