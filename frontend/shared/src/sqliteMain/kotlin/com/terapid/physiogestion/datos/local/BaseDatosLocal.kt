package com.terapid.physiogestion.datos.local

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * ALMACENAMIENTO LOCAL · BASE DE DATOS SQLite dentro del teléfono (RI-06).
 *
 * Las preferencias guardan valores sueltos; el historial no: son muchos
 * registros que se consultan por fecha, se suman y se filtran. Por eso vive
 * en una base de datos relacional.
 *
 * Usa el mismo SQLite en Android, iOS y escritorio (BundledSQLiteDriver),
 * así que las tablas y consultas se escriben una sola vez en código común.
 * La conexión se abre la primera vez que se usa y todas las operaciones
 * pasan por un candado (Mutex) en un hilo de entrada/salida.
 */
class BaseDatosLocal(
    private val ruta: String,
    private val driver: SQLiteDriver = BundledSQLiteDriver(),
) {
    private val candado = Mutex()
    private var conexion: SQLiteConnection? = null

    suspend fun <T> usar(bloque: (SQLiteConnection) -> T): T =
        withContext(Dispatchers.IO) {
            candado.withLock {
                val actual = conexion ?: driver.open(ruta).also {
                    prepararEsquema(it)
                    conexion = it
                }
                bloque(actual)
            }
        }

    suspend fun cerrar() = candado.withLock {
        conexion?.close()
        conexion = null
    }

    /** Crea las tablas que falten y migra una base creada por una versión anterior de la app. */
    private fun prepararEsquema(c: SQLiteConnection) {
        crearTablas(c)
        val version = c.prepare("PRAGMA user_version").use { it.step(); it.getLong(0).toInt() }
        if (version < 2) {
            // Versión 1 (examen del login): la tabla sesion no tenía estas columnas.
            val columnas = c.prepare("PRAGMA table_info(sesion)").use { st ->
                buildList { while (st.step()) add(st.getText(1)) }
            }
            if ("servidor_id" !in columnas) c.execSQL("ALTER TABLE sesion ADD COLUMN servidor_id INTEGER")
            if ("detalle_ejercicios" !in columnas) {
                c.execSQL("ALTER TABLE sesion ADD COLUMN detalle_ejercicios TEXT NOT NULL DEFAULT '[]'")
            }
        }
        if (version < 3) {
            // Versión 3 (verificación con cámara): cada medición guarda cómo se midió.
            val columnas = c.prepare("PRAGMA table_info(medicion_ejercicio)").use { st ->
                buildList { while (st.step()) add(st.getText(1)) }
            }
            if ("metodo" !in columnas) {
                c.execSQL("ALTER TABLE medicion_ejercicio ADD COLUMN metodo TEXT NOT NULL DEFAULT 'SENSORES'")
            }
        }
        // Versión 4 (prueba de escaleras): solo agrega la tabla prueba_escaleras, que crearTablas ya creó.
        if (version < 5) {
            // Versión 5: cada registro guarda de qué paciente es. Lo que se guardó antes queda con
            // paciente_id = 0: no se muestra ni se envía con ninguna cuenta (no se sabe de quién era).
            for (tabla in listOf("sesion", "medicion_ejercicio", "prueba_escaleras")) {
                val columnas = c.prepare("PRAGMA table_info($tabla)").use { st -> buildList { while (st.step()) add(st.getText(1)) } }
                if ("paciente_id" !in columnas) c.execSQL("ALTER TABLE $tabla ADD COLUMN paciente_id INTEGER NOT NULL DEFAULT 0")
            }
        }
        c.execSQL("PRAGMA user_version = $VERSION_ESQUEMA")
        // Índices: el historial se ordena por fecha y la cola de envío se busca por pendiente_envio.
        c.execSQL("CREATE INDEX IF NOT EXISTS idx_sesion_fin ON sesion (fin DESC)")
        c.execSQL("CREATE INDEX IF NOT EXISTS idx_sesion_pendientes ON sesion (pendiente_envio)")
        c.execSQL("CREATE INDEX IF NOT EXISTS idx_medicion_dia ON medicion_ejercicio (clave_dia, ejercicio_id)")
        c.execSQL("CREATE INDEX IF NOT EXISTS idx_escaleras_fecha ON prueba_escaleras (medido_en DESC)")
        c.execSQL("CREATE INDEX IF NOT EXISTS idx_sesion_paciente ON sesion (paciente_id, fin DESC)")
        c.execSQL("CREATE INDEX IF NOT EXISTS idx_medicion_paciente ON medicion_ejercicio (paciente_id, clave_dia)")
        c.execSQL("CREATE INDEX IF NOT EXISTS idx_escaleras_paciente ON prueba_escaleras (paciente_id, medido_en DESC)")
    }

    private fun crearTablas(c: SQLiteConnection) {
        // Copia de la última rutina descargada, para usarla sin conexión (RFN-21).
        c.execSQL(
            """
            CREATE TABLE IF NOT EXISTS rutina_descargada (
                paciente_id    INTEGER PRIMARY KEY,
                contenido_json TEXT    NOT NULL,
                descargada_en  INTEGER NOT NULL
            )
            """.trimIndent()
        )
        // Sesiones realizadas; pendiente_envio = 1 forma la cola de envío (RFX-03).
        c.execSQL(
            """
            CREATE TABLE IF NOT EXISTS sesion (
                id                 INTEGER PRIMARY KEY AUTOINCREMENT,
                rutina_id          INTEGER NOT NULL,
                inicio             INTEGER NOT NULL,
                fin                INTEGER NOT NULL,
                clave_dia          TEXT    NOT NULL,
                ejercicios         TEXT    NOT NULL,
                asignados          INTEGER NOT NULL,
                cumplimiento       INTEGER NOT NULL,
                dolor_antes        INTEGER NOT NULL CHECK (dolor_antes BETWEEN 0 AND 10),
                dolor_despues      INTEGER NOT NULL CHECK (dolor_despues BETWEEN 0 AND 10),
                dificultad         TEXT    NOT NULL,
                observacion        TEXT    NOT NULL,
                puntos             INTEGER NOT NULL,
                alerta_dolor       INTEGER NOT NULL,
                pendiente_envio    INTEGER NOT NULL DEFAULT 1,
                servidor_id        INTEGER,
                detalle_ejercicios TEXT    NOT NULL DEFAULT '[]',
                paciente_id        INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        // Resumen de cada ejercicio medido con sensores (nunca las lecturas crudas).
        c.execSQL(
            """
            CREATE TABLE IF NOT EXISTS medicion_ejercicio (
                id                    INTEGER PRIMARY KEY AUTOINCREMENT,
                ejercicio_id          INTEGER NOT NULL,
                clave_dia             TEXT    NOT NULL,
                medido_en             INTEGER NOT NULL,
                repeticiones          INTEGER NOT NULL,
                repeticiones_objetivo INTEGER NOT NULL,
                angulo_maximo         INTEGER NOT NULL,
                angulo_objetivo       INTEGER,
                duracion_segundos     INTEGER NOT NULL,
                enviado               INTEGER NOT NULL DEFAULT 0,
                metodo                TEXT    NOT NULL DEFAULT 'SENSORES',
                paciente_id           INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        // Pruebas de escaleras medidas con el barómetro (resumen, nunca las lecturas).
        c.execSQL(
            """
            CREATE TABLE IF NOT EXISTS prueba_escaleras (
                id                INTEGER PRIMARY KEY AUTOINCREMENT,
                clave_dia         TEXT    NOT NULL,
                medido_en         INTEGER NOT NULL,
                altura_subida_cm  INTEGER NOT NULL CHECK (altura_subida_cm >= 0),
                pisos             INTEGER NOT NULL,
                escalones         INTEGER NOT NULL,
                pasos             INTEGER,
                duracion_segundos INTEGER NOT NULL,
                enviado           INTEGER NOT NULL DEFAULT 0,
                paciente_id       INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }
}
