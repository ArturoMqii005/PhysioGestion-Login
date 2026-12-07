package com.terapid.physiogestion.dependencias

import com.terapid.physiogestion.datos.AutenticacionRepositorio
import com.terapid.physiogestion.datos.AvisosRepositorio
import com.terapid.physiogestion.datos.RevisorSegundoPlano
import com.terapid.physiogestion.datos.ClinicaRepositorio
import com.terapid.physiogestion.datos.CuentaRepositorio
import com.terapid.physiogestion.datos.EscalerasRepositorio
import com.terapid.physiogestion.datos.ExtrasRepositorio
import com.terapid.physiogestion.datos.GestorSesion
import com.terapid.physiogestion.datos.PreferenciasRepositorio
import com.terapid.physiogestion.datos.RutinaRepositorio
import com.terapid.physiogestion.datos.SensorRepositorio
import com.terapid.physiogestion.datos.SesionesRepositorio
import com.terapid.physiogestion.datos.local.AlmacenArchivos
import com.terapid.physiogestion.datos.local.AlmacenPreferencias
import com.terapid.physiogestion.datos.local.AlmacenSeguro
import com.terapid.physiogestion.datos.local.AlmacenamientoLocal
import com.terapid.physiogestion.datos.local.PersistenciaSesion
import com.terapid.physiogestion.datos.local.crearAlmacenamientoLocal
import com.terapid.physiogestion.datos.remoto.AutenticacionApi
import com.terapid.physiogestion.datos.remoto.AvisosApi
import com.terapid.physiogestion.datos.remoto.ClinicaApi
import com.terapid.physiogestion.datos.remoto.ConfiguracionApi
import com.terapid.physiogestion.datos.remoto.CuentaApi
import com.terapid.physiogestion.datos.remoto.EjercicioApi
import com.terapid.physiogestion.datos.remoto.EscalerasApi
import com.terapid.physiogestion.datos.remoto.ExtrasApi
import com.terapid.physiogestion.datos.remoto.RutinaApi
import com.terapid.physiogestion.datos.remoto.SesionApi
import com.terapid.physiogestion.datos.remoto.crearClienteHttp
import com.terapid.physiogestion.datos.sensores.SensorMovimiento
import com.terapid.physiogestion.datos.sensores.SensorPasos
import com.terapid.physiogestion.datos.sensores.SensorPresion
import com.terapid.physiogestion.plataforma.permisos.GestorPermisos
import com.terapid.physiogestion.plataforma.Notificador
import com.terapid.physiogestion.plataforma.SinNotificaciones
import com.terapid.physiogestion.plataforma.ahoraEnMilisegundos
import com.terapid.physiogestion.plataforma.claveDelDia
import com.terapid.physiogestion.servicio.AvisosLocales
import com.terapid.physiogestion.servicio.SeguimientoServicio
import kotlinx.serialization.json.Json

/**
 * Punto único donde se crean y conectan las piezas de la app
 * (inyección de dependencias manual). Cada objeto se crea una sola vez.
 */
object Dependencias {
    /** Configuración del serializador, compartida por el cliente HTTP y la copia local. */
    private val json = Json {
        ignoreUnknownKeys = true
        // Un valor de enum que esta versión no conoce (un tipo de aviso nuevo) toma el valor por defecto.
        coerceInputValues = true
    }

    private val clienteHttp by lazy { crearClienteHttp(json) }

    // ---- Almacenamiento local: base de datos, preferencias, archivos y almacén cifrado ----
    // (SQLite en Android, iOS y escritorio; memoria en el navegador)
    val almacenamiento: AlmacenamientoLocal by lazy { crearAlmacenamientoLocal(json) }
    private val almacenPreferencias by lazy { AlmacenPreferencias() }
    val archivos: AlmacenArchivos by lazy { AlmacenArchivos() }

    val servicio: SeguimientoServicio by lazy { SeguimientoServicio() }

    val preferencias: PreferenciasRepositorio by lazy { PreferenciasRepositorio(almacenPreferencias, servicio) }

    private val gestorSesion by lazy {
        // Si ya se inició sesión antes, se usa el mismo servidor de esa vez (antes de restaurar la sesión).
        preferencias.urlServidorGuardada()?.let { ConfiguracionApi.urlServidor = it }
        GestorSesion(PersistenciaSesion(almacenPreferencias, AlmacenSeguro(), json))
    }

    // ---- Repositorios ----
    val autenticacion: AutenticacionRepositorio by lazy {
        AutenticacionRepositorio(AutenticacionApi(clienteHttp), gestorSesion) { tokenSesion ->
            notificador.tokenPush()?.let { avisosApi.quitarDispositivo(tokenSesion, it) }
        }
    }

    val clinica: ClinicaRepositorio by lazy { ClinicaRepositorio(ClinicaApi(clienteHttp), gestorSesion) }

    val cuentas: CuentaRepositorio by lazy { CuentaRepositorio(CuentaApi(clienteHttp), gestorSesion) }

    /** Recompensas, mensajes, dolor, historial, acompañante, bitácora y recuperación en recepción (v1.7). */
    val extras: ExtrasRepositorio by lazy { ExtrasRepositorio(ExtrasApi(clienteHttp), gestorSesion) }
    val caja: com.terapid.physiogestion.datos.CajaRepositorio by lazy {
        com.terapid.physiogestion.datos.CajaRepositorio(com.terapid.physiogestion.datos.remoto.CajaApi(clienteHttp), gestorSesion)
    }

    val rutinas: RutinaRepositorio by lazy {
        RutinaRepositorio(RutinaApi(clienteHttp, json), almacenamiento, gestorSesion)
    }

    val sesiones: SesionesRepositorio by lazy { SesionesRepositorio(SesionApi(clienteHttp), almacenamiento, gestorSesion) }

    val sensores: SensorRepositorio by lazy { SensorRepositorio(EjercicioApi(clienteHttp), almacenamiento, gestorSesion) }

    val escaleras: EscalerasRepositorio by lazy { EscalerasRepositorio(EscalerasApi(clienteHttp), almacenamiento, gestorSesion) }

    private val avisosApi by lazy { AvisosApi(clienteHttp) }

    val avisos: AvisosRepositorio by lazy { AvisosRepositorio(avisosApi, gestorSesion, preferencias) }

    // ---- Notificaciones (NOT-01..04) ----

    /**
     * Lo reemplaza la plataforma al arrancar (en Android, PhysioGestionApp con
     * NotificadorAndroid). Mientras tanto, y en escritorio e iOS, no hace nada.
     */
    var notificador: Notificador = SinNotificaciones

    /** Avisos locales (agenda, racha, resumen semanal, escaleras): el texto se arma en código común. */
    val locales: AvisosLocales by lazy {
        AvisosLocales(gestorSesion, clinica, sesiones, preferencias, { claveDelDia(ahoraEnMilisegundos()) }, rutinas)
    }

    /** Lo que corre en segundo plano: avisos nuevos, sesiones sin enviar y recordatorios de cita. */
    val revisor: RevisorSegundoPlano by lazy {
        RevisorSegundoPlano(avisos, clinica, sesiones, gestorSesion, preferencias, { notificador }, { claveDelDia(ahoraEnMilisegundos()) })
    }

    // ---- Plataforma: permisos y sensores ----
    val permisos: GestorPermisos by lazy { GestorPermisos() }

    val sensorPasos: SensorPasos by lazy { SensorPasos() }

    /** Un sensor por pantalla de medición: se apaga cuando esa pantalla se cierra. */
    fun nuevoSensorMovimiento(): SensorMovimiento = SensorMovimiento()

    /** Barómetro para la prueba de escaleras (uno por pantalla, igual que el de movimiento). */
    fun nuevoSensorPresion(): SensorPresion = SensorPresion()
}
