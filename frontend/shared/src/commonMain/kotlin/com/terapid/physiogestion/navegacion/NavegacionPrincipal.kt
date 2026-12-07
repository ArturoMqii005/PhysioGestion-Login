package com.terapid.physiogestion.navegacion

import com.terapid.physiogestion.viewmodel.SeguimientoPeriodoViewModel
import com.terapid.physiogestion.vista.MisPagosPantalla
import com.terapid.physiogestion.vista.NuevoCobroPantalla
import com.terapid.physiogestion.vista.CajaPantalla
import com.terapid.physiogestion.viewmodel.MisPagosViewModel
import com.terapid.physiogestion.viewmodel.NuevoCobroViewModel
import com.terapid.physiogestion.viewmodel.CajaViewModel
import kotlinx.coroutines.CancellationException
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.currentBackStackEntryAsState
import com.terapid.physiogestion.viewmodel.ProgresoViewModel
import com.terapid.physiogestion.vista.ProgresoPantalla
import com.terapid.physiogestion.vista.componentes.ANCHO_PANTALLA_AMPLIA
import com.terapid.physiogestion.vista.componentes.Centrado
import com.terapid.physiogestion.vista.componentes.LocalPantallaAmplia
import com.terapid.physiogestion.vista.componentes.BarraPestanas
import com.terapid.physiogestion.vista.componentes.RielPestanas
import com.terapid.physiogestion.vista.componentes.Iconos
import com.terapid.physiogestion.vista.componentes.Pestana
import com.terapid.physiogestion.vista.tema.ColoresPhysio
import com.terapid.physiogestion.vista.tema.LocalTransicionCompartida
import com.terapid.physiogestion.vista.tema.TransicionesNavegacion
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.terapid.physiogestion.dependencias.Dependencias
import com.terapid.physiogestion.modelo.Aviso
import com.terapid.physiogestion.modelo.Rol
import com.terapid.physiogestion.modelo.TipoAviso
import com.terapid.physiogestion.servicio.ReglasAvisos
import com.terapid.physiogestion.viewmodel.AvisosViewModel
import com.terapid.physiogestion.viewmodel.ResumenAvisosViewModel
import com.terapid.physiogestion.vista.AvisosPantalla
import com.terapid.physiogestion.modelo.Usuario
import com.terapid.physiogestion.plataforma.ahoraEnMilisegundos
import com.terapid.physiogestion.plataforma.claveDelDia
import com.terapid.physiogestion.viewmodel.AdministradorViewModel
import com.terapid.physiogestion.viewmodel.AgendaViewModel
import com.terapid.physiogestion.viewmodel.AgendarCitaViewModel
import com.terapid.physiogestion.viewmodel.AnunciosViewModel
import com.terapid.physiogestion.viewmodel.SolicitudesViewModel
import com.terapid.physiogestion.viewmodel.EditarRutinaViewModel
import com.terapid.physiogestion.viewmodel.FichaPacienteViewModel
import com.terapid.physiogestion.viewmodel.MisCitasViewModel
import com.terapid.physiogestion.viewmodel.PacientesViewModel
import com.terapid.physiogestion.viewmodel.AvisoPrivacidadViewModel
import com.terapid.physiogestion.viewmodel.CambiarContrasenaViewModel
import com.terapid.physiogestion.viewmodel.InvitacionesViewModel
import com.terapid.physiogestion.viewmodel.RecuperarContrasenaViewModel
import com.terapid.physiogestion.viewmodel.RegistroViewModel
import com.terapid.physiogestion.viewmodel.VerificarCorreoViewModel
import com.terapid.physiogestion.viewmodel.DetalleSesionViewModel
import com.terapid.physiogestion.viewmodel.EjercicioViewModel
import com.terapid.physiogestion.viewmodel.EscalerasViewModel
import com.terapid.physiogestion.viewmodel.HistorialViewModel
import com.terapid.physiogestion.viewmodel.InicioPacienteViewModel
import com.terapid.physiogestion.viewmodel.LoginViewModel
import com.terapid.physiogestion.viewmodel.PerfilViewModel
import com.terapid.physiogestion.viewmodel.RutinaViewModel
import com.terapid.physiogestion.viewmodel.SesionViewModel
import com.terapid.physiogestion.vista.AdministradorPantalla
import com.terapid.physiogestion.vista.AgendarCitaPantalla
import com.terapid.physiogestion.vista.AnunciosPantalla
import com.terapid.physiogestion.vista.SolicitudesPantalla
import com.terapid.physiogestion.vista.EditarRutinaPantalla
import com.terapid.physiogestion.vista.FichaPacientePantalla
import com.terapid.physiogestion.vista.PacientesPantalla
import com.terapid.physiogestion.vista.AvisoPrivacidadPantalla
import com.terapid.physiogestion.vista.CambiarContrasenaPantalla
import com.terapid.physiogestion.vista.RecuperarContrasenaPantalla
import com.terapid.physiogestion.vista.RegistroPantalla
import com.terapid.physiogestion.vista.VerificarCorreoPantalla
import com.terapid.physiogestion.vista.DetalleSesionPantalla
import com.terapid.physiogestion.vista.EjercicioPantalla
import com.terapid.physiogestion.vista.EscalerasPantalla
import com.terapid.physiogestion.vista.FisioterapeutaPantalla
import com.terapid.physiogestion.vista.HistorialPantalla
import com.terapid.physiogestion.vista.InicioPacientePantalla
import com.terapid.physiogestion.vista.LoginPantalla
import com.terapid.physiogestion.vista.PerfilPantalla
import com.terapid.physiogestion.vista.RecepcionPantalla
import com.terapid.physiogestion.vista.RutinaPantalla
import com.terapid.physiogestion.viewmodel.AcompanantesViewModel
import com.terapid.physiogestion.viewmodel.BitacoraViewModel
import com.terapid.physiogestion.viewmodel.CanjesViewModel
import com.terapid.physiogestion.viewmodel.DolorViewModel
import com.terapid.physiogestion.viewmodel.ExportarHistorialViewModel
import com.terapid.physiogestion.viewmodel.HerramientasAdminViewModel
import com.terapid.physiogestion.viewmodel.InicioAcompananteViewModel
import com.terapid.physiogestion.viewmodel.MensajesViewModel
import com.terapid.physiogestion.viewmodel.RecompensasViewModel
import com.terapid.physiogestion.viewmodel.SeguimientoFichaViewModel
import com.terapid.physiogestion.vista.AcompanantesPantalla
import com.terapid.physiogestion.vista.BitacoraPantalla
import com.terapid.physiogestion.vista.CanjesPantalla
import com.terapid.physiogestion.vista.DolorPantalla
import com.terapid.physiogestion.vista.InicioAcompanantePantalla
import com.terapid.physiogestion.vista.MensajesPantalla
import com.terapid.physiogestion.vista.RecompensasPantalla

/**
 * Navegación principal de la app.
 *
 * 1. Arranca en el login (o, si había una sesión guardada, en la vista de su rol).
 * 2. Cuando se abre la sesión, enruta a la vista del rol (rutaInicialPara).
 * 3. Al cerrar la sesión (o si el servidor la invalida) regresa al login.
 * En ambos casos se borra el historial, así el botón "atrás" no regresa
 * a una vista de otro usuario.
 *
 * El paciente tiene además su propio recorrido: Inicio → Rutina → Ejercicio
 * (sensores), Inicio → Historial → Detalle de sesión, e Inicio → Perfil.
 * Cada pantalla recibe funciones (alRegresar, alAbrir…), nunca el
 * controlador: así no depende de la biblioteca de navegación.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun NavegacionPrincipal() {
    val navegador = rememberNavController()
    val sesionVm = viewModel { SesionViewModel(Dependencias.autenticacion) }
    val sesion by sesionVm.sesion.collectAsStateWithLifecycle()

    val entradaActual by navegador.currentBackStackEntryAsState()
    // También se vuelve a revisar cuando el NavHost termina de armar su grafo: en la web, al
    // recargar la página la sesión guardada ya está lista antes que el grafo y se quedaba en el login.
    LaunchedEffect(sesion, entradaActual == null) {
        // Primero lo que falta (aviso de privacidad, contraseña temporal) y después la vista del rol.
        val destino: Any = sesion?.let(::rutaPara) ?: RutaLogin
        val actual = navegador.currentDestination ?: return@LaunchedEffect
        if (actual.hasRoute(destino::class)) return@LaunchedEffect
        navegador.navigate(destino) {
            popUpTo(navegador.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }

    // Notificaciones (NOT-01..04): con la sesión abierta, Android revisa los avisos en
    // segundo plano y programa el recordatorio de la rutina; al cerrarla se cancela todo.
    val usuarioActivo = sesion?.takeIf { !it.requiereConsentimiento && !it.debeCambiarContrasena }?.usuario
    LaunchedEffect(usuarioActivo?.id) {
        val notificador = Dependencias.notificador
        if (usuarioActivo == null) {
            notificador.detenerTodo()
            Dependencias.avisos.limpiar()
            return@LaunchedEffect
        }
        notificador.iniciarRevision(usuarioActivo.rol)
        // Push: el servidor guarda el token de Firebase de este teléfono para esta cuenta.
        try {
            notificador.tokenPush()?.let { Dependencias.avisos.registrarDispositivo(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Sin red: se registra la próxima vez que se abra la app (o cuando Firebase renueve el token).
        }
        val pacienteId = usuarioActivo.pacienteId
        if (usuarioActivo.rol == Rol.PACIENTE && pacienteId != null) {
            notificador.programarRecordatorioRutina(Dependencias.preferencias.recordatorioRutina(pacienteId))
        }
    }

    // ---------------- Pestañas de cada rol y transiciones ----------------
    val rol = sesion?.usuario?.rol
    val resumen by Dependencias.avisos.resumen.collectAsStateWithLifecycle()
    val transiciones = remember(rol) {
        TransicionesNavegacion(
            esPestana = { e -> pestanasDe(rol).any { p -> e.destination.hasRoute(p.ruta::class) } },
            esRaiz = { e -> e.destination.hasRoute(RutaLogin::class) },
        )
    }

    // En pantallas anchas (la web en una computadora, una tableta) las pestañas van en un menú
    // lateral y el contenido se centra con un ancho cómodo de leer; en el teléfono, barra abajo.
    BoxWithConstraints(Modifier.fillMaxSize().background(ColoresPhysio.Fondo)) {
    val ancha = maxWidth >= ANCHO_PANTALLA_AMPLIA
    // En el teléfono caben 5 pestañas; las demás (canjes, bitácora) se abren desde un botón.
    val pestanas = pestanasDe(rol).filter { ancha || !it.soloRiel }
    val indicePestana = pestanas.indexOfFirst { p -> entradaActual?.destination?.hasRoute(p.ruta::class) == true }
    fun esPestana(ruta: Any) = pestanas.any { it.ruta == ruta }
    fun irAPestana(i: Int) {
        val raiz = rol?.let(::rutaInicialPara) ?: return
        val destino = pestanas[i].ruta
        navegador.navigate(destino) {
            popUpTo(raiz) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    /** Abre la pestaña de [ruta] si el rol la tiene; si no, la abre como pantalla interna. */
    fun irA(ruta: Any) {
        val i = pestanas.indexOfFirst { it.ruta == ruta }
        if (i >= 0) irAPestana(i) else navegador.navigate(ruta)
    }

    val pestanasVisibles = pestanas.map { Pestana(it.etiqueta, it.icono, if (it.ruta == RutaAvisos) resumen.sinLeer else 0) }

    Row(Modifier.fillMaxSize()) {
    if (ancha && pestanasVisibles.isNotEmpty()) {
        RielPestanas(pestanasVisibles, indicePestana, ::irAPestana, Modifier.fillMaxHeight())
    }
    SharedTransitionLayout(Modifier.weight(1f).fillMaxHeight()) {
    CompositionLocalProvider(LocalTransicionCompartida provides this, LocalBarraInferior provides !ancha, LocalPantallaAmplia provides ancha) {
    // Todo el ancho junto al menú lateral: cada pantalla acomoda sus tarjetas en columnas
    // (ListaAdaptable) o se centra si es un formulario, el chat o la cámara (Centrado).
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Box(Modifier.fillMaxSize()) {
    NavHost(
        navController = navegador,
        startDestination = RutaLogin,
        enterTransition = transiciones.entrar,
        exitTransition = transiciones.salir,
        popEnterTransition = transiciones.volver,
        popExitTransition = transiciones.cerrar,
    ) {
        composable<RutaLogin> {
            LoginPantalla(
                viewModel { LoginViewModel(Dependencias.autenticacion, Dependencias.preferencias) },
                alCrearCuenta = { navegador.navigate(RutaRegistro) },
                alOlvidarContrasena = { navegador.navigate(RutaRecuperarContrasena) },
                alVerificarCorreo = { correo -> navegador.navigate(RutaVerificarCorreo(correo)) },
            )
        }

        // ---------------- Cuentas (USR-01, USR-10, USR-11, USR-12, USR-20, USR-21) ----------------

        composable<RutaRegistro> {
            RegistroPantalla(
                viewModel = viewModel { RegistroViewModel(Dependencias.cuentas) },
                alRegresar = { navegador.popBackStack() },
                // Al crear la cuenta se reemplaza el registro por la verificación: «atrás» regresa al login.
                alRegistrado = { correo ->
                    navegador.navigate(RutaVerificarCorreo(correo)) { popUpTo<RutaLogin>() }
                },
            )
        }
        composable<RutaVerificarCorreo> { entrada ->
            val ruta = entrada.toRoute<RutaVerificarCorreo>()
            VerificarCorreoPantalla(
                viewModel = viewModel { VerificarCorreoViewModel(ruta.correo, Dependencias.cuentas) },
                alRegresar = { navegador.popBackStack() },
                alTerminar = { navegador.popBackStack(RutaLogin, inclusive = false) },
            )
        }
        composable<RutaRecuperarContrasena> {
            RecuperarContrasenaPantalla(
                viewModel = viewModel { RecuperarContrasenaViewModel(Dependencias.cuentas) },
                alRegresar = { navegador.popBackStack() },
            )
        }
        composable<RutaAvisoPrivacidad> {
            AvisoPrivacidadPantalla(
                viewModel = viewModel { AvisoPrivacidadViewModel(Dependencias.cuentas) },
                alRechazar = sesionVm::cerrarSesion,
            )
        }
        composable<RutaCambiarContrasena> { entrada ->
            val ruta = entrada.toRoute<RutaCambiarContrasena>()
            CambiarContrasenaPantalla(
                viewModel = viewModel { CambiarContrasenaViewModel(ruta.obligatorio, Dependencias.cuentas, sesion?.usuario?.usuario) },
                alRegresar = { navegador.popBackStack() },
                alCerrarSesion = sesionVm::cerrarSesion,
            )
        }
        composable<RutaAdministrador> {
            val usuario = sesion?.usuario ?: return@composable
            val adminVm = viewModel { AdministradorViewModel(Dependencias.clinica, Dependencias.cuentas, usuario.id) }
            ConBarra { AdministradorPantalla(
                usuario = usuario,
                viewModel = adminVm,
                alCerrarSesion = sesionVm::cerrarSesion,
                alCambiarContrasena = { navegador.navigate(RutaCambiarContrasena(obligatorio = false)) },
                avisos = resumenAvisos(),
                alAbrirAvisos = { irA(RutaAvisos) },
                herramientas = viewModel { HerramientasAdminViewModel(Dependencias.extras, adminVm::cargar) },
                alAbrirCanjes = { irA(RutaCanjes) },
                alAbrirBitacora = { irA(RutaBitacora) },
            ) }
        }
        composable<RutaFisioterapeuta> {
            val usuario = sesion?.usuario ?: return@composable
            ConBarra { FisioterapeutaPantalla(
                usuario = usuario,
                viewModel = viewModel { AgendaViewModel(Dependencias.clinica, conSeguimiento = true) },
                alCerrarSesion = sesionVm::cerrarSesion,
                alCambiarContrasena = { navegador.navigate(RutaCambiarContrasena(obligatorio = false)) },
                alAbrirPacientes = { irA(RutaPacientes) },
                avisos = resumenAvisos(),
                alAbrirAvisos = { irA(RutaAvisos) },
            ) }
        }
        composable<RutaRecepcion> {
            val usuario = sesion?.usuario ?: return@composable
            ConBarra { RecepcionPantalla(
                usuario = usuario,
                viewModel = viewModel { AgendaViewModel(Dependencias.clinica) },
                alCerrarSesion = sesionVm::cerrarSesion,
                invitaciones = viewModel { InvitacionesViewModel(Dependencias.cuentas) },
                alCambiarContrasena = { navegador.navigate(RutaCambiarContrasena(obligatorio = false)) },
                alAgendar = { navegador.navigate(RutaAgendarCita) },
                alReprogramar = { cita -> navegador.navigate(cita.aRutaReprogramar()) },
                alAbrirPacientes = { irA(RutaPacientes) },
                avisos = resumenAvisos(),
                alAbrirAvisos = { irA(RutaAvisos) },
                alAbrirCanjes = if (esPestana(RutaCanjes)) null else ({ irA(RutaCanjes) }),
                alCobrar = { citaId -> navegador.navigate(RutaNuevoCobro(citaId ?: 0)) },
                alAbrirAnuncios = if (esPestana(RutaAnuncios)) null else ({ irA(RutaAnuncios) }),
            ) }
        }
        composable<RutaCaja> {
            val usuario = sesion?.usuario ?: return@composable
            val comoPestana = esPestana(RutaCaja)
            val cajaVm = viewModel { CajaViewModel(Dependencias.caja, puedeEditarPrecios = usuario.rol == Rol.ADMINISTRADOR) }
            // Al volver de un cobro, la caja se actualiza sola.
            LaunchedEffect(Unit) { cajaVm.cargar() }
            ConBarra(comoPestana) {
                CajaPantalla(
                    viewModel = cajaVm,
                    alCobrar = { citaId -> navegador.navigate(RutaNuevoCobro(citaId ?: 0)) },
                    alRegresar = if (comoPestana) null else ({ navegador.popBackStack() }),
                )
            }
        }
        composable<RutaNuevoCobro> { entrada ->
            val ruta = entrada.toRoute<RutaNuevoCobro>()
            Centrado(1180.dp) {
                NuevoCobroPantalla(
                    viewModel = viewModel { NuevoCobroViewModel(Dependencias.caja, Dependencias.clinica, ruta.citaId.takeIf { it > 0 }) },
                    alRegresar = { navegador.popBackStack() },
                    alOtroCobro = {
                        navegador.popBackStack()
                        navegador.navigate(RutaNuevoCobro())
                    },
                )
            }
        }
        composable<RutaMisPagos> {
            Centrado(1180.dp) { MisPagosPantalla(viewModel { MisPagosViewModel(Dependencias.caja) }, alRegresar = { navegador.popBackStack() }) }
        }

        // ---------------- Versión 1.7: canjes, bitácora y acompañante ----------------

        composable<RutaCanjes> {
            val comoPestana = esPestana(RutaCanjes)
            ConBarra(comoPestana) {
                CanjesPantalla(viewModel { CanjesViewModel(Dependencias.extras) }, alRegresar = if (comoPestana) null else ({ navegador.popBackStack() }))
            }
        }
        composable<RutaBitacora> {
            val comoPestana = esPestana(RutaBitacora)
            ConBarra(comoPestana) {
                Centrado(1180.dp) { BitacoraPantalla(viewModel { BitacoraViewModel(Dependencias.extras) }, alRegresar = if (comoPestana) null else ({ navegador.popBackStack() })) }
            }
        }
        composable<RutaAcompanante> {
            val usuario = sesion?.usuario ?: return@composable
            ConBarra { InicioAcompanantePantalla(
                usuario = usuario,
                viewModel = viewModel { InicioAcompananteViewModel(Dependencias.extras) },
                alCerrarSesion = sesionVm::cerrarSesion,
                alCambiarContrasena = { navegador.navigate(RutaCambiarContrasena(obligatorio = false)) },
                avisosSinLeer = resumen.sinLeer,
                alAbrirAvisos = { irA(RutaAvisos) },
            ) }
        }
        composable<RutaMensajes> { entrada ->
            val usuario = sesion?.usuario ?: return@composable
            val ruta = entrada.toRoute<RutaMensajes>()
            Centrado(920.dp) { MensajesPantalla(
                viewModel = viewModel { MensajesViewModel(Dependencias.extras, ruta.pacienteId.takeIf { it > 0 }) },
                titulo = ruta.titulo,
                soyPaciente = usuario.rol == Rol.PACIENTE,
                alRegresar = { navegador.popBackStack() },
            ) }
        }
        composable<RutaDolor> {
            DolorPantalla(viewModel { DolorViewModel(Dependencias.extras) }, alRegresar = { navegador.popBackStack() })
        }
        composable<RutaAcompanantes> {
            AcompanantesPantalla(viewModel { AcompanantesViewModel(Dependencias.extras) }, alRegresar = { navegador.popBackStack() })
        }
        composable<RutaRecompensas> {
            ConBarra { RecompensasPantalla(viewModel { RecompensasViewModel(Dependencias.extras) }) }
        }

        // ---------------- Recepción y administración: solicitudes y anuncios ----------------

        composable<RutaSolicitudes> {
            ConBarra { SolicitudesPantalla(
                viewModel = viewModel { SolicitudesViewModel(Dependencias.clinica) },
                alAbrirFicha = { id -> navegador.navigate(RutaFichaPaciente(id)) },
            ) }
        }
        composable<RutaAnuncios> {
            ConBarra { AnunciosPantalla(viewModel = viewModel { AnunciosViewModel(Dependencias.clinica) }) }
        }

        // ---------------- Avisos (NOT-01..04) ----------------

        composable<RutaAvisos> {
            val usuario = sesion?.usuario ?: return@composable
            val esPaciente = usuario.rol == Rol.PACIENTE
            val rolAvisos = usuario.rol
            ConBarra(!esPaciente) { AvisosPantalla(
                viewModel = viewModel { AvisosViewModel(Dependencias.avisos, { Dependencias.notificador }, Dependencias.permisos) },
                motivoNotificaciones = when (usuario.rol) {
                    Rol.FISIOTERAPEUTA -> "Te avisamos en cuanto un paciente termine su sesión con dolor alto, aunque tengas la app cerrada."
                    Rol.PACIENTE -> "Te recordamos tus citas un día y una hora antes, y tu rutina a la hora que elijas en tu perfil."
                    Rol.ACOMPANANTE -> "Te avisamos cuando cambie una cita de la persona que acompañas."
                    else -> "Te avisamos cuando un paciente cancele su cita desde la app."
                },
                textoVacio = when (usuario.rol) {
                    Rol.FISIOTERAPEUTA -> "Sin avisos. Aquí aparecerán las sesiones con dolor alto, los pacientes nuevos y los cambios en tus citas."
                    Rol.PACIENTE -> "Sin avisos. Aquí aparecerán tus citas nuevas o reprogramadas y los cambios en tu rutina."
                    Rol.ACOMPANANTE -> "Sin avisos. Aquí aparecerán las citas nuevas, reprogramadas o canceladas de quien acompañas."
                    else -> "Sin avisos. Aquí aparecerán las citas que cancelen los pacientes desde la app."
                },
                destino = { aviso -> destinoDeAviso(aviso, rolAvisos) },
                alRegresar = { navegador.popBackStack() },
                alAbrirAviso = { aviso ->
                    val pid = aviso.pacienteId
                    when {
                        destinoDeAviso(aviso, rolAvisos) == null -> Unit
                        rolAvisos == Rol.ACOMPANANTE -> irA(RutaAcompanante)
                        aviso.tipo == TipoAviso.CANJE_SOLICITADO -> irA(RutaCanjes)
                        !esPaciente && aviso.tipo == TipoAviso.MENSAJE && pid != null -> navegador.navigate(RutaMensajes(pid, aviso.titulo.removePrefix("Mensaje de ")))
                        !esPaciente -> pid?.let { navegador.navigate(RutaFichaPaciente(it)) }
                        aviso.tipo == TipoAviso.RUTINA_ACTUALIZADA -> navegador.navigate(RutaRutina)
                        aviso.tipo == TipoAviso.MENSAJE -> navegador.navigate(RutaMensajes())
                        aviso.tipo == TipoAviso.CANJE_RESUELTO -> irA(RutaRecompensas)
                        aviso.tipo == TipoAviso.ACOMPANANTE -> navegador.navigate(RutaAcompanantes)
                        else -> navegador.popBackStack() // las citas se ven en el inicio del paciente
                    }
                },
            ) }
        }

        // ---------------- Operación clínica (CIT-05..08, PAC-02..04, RUT-08) ----------------

        composable<RutaAgendarCita> {
            val agenda = agendaDeRecepcion(navegador)
            AgendarCitaPantalla(
                viewModel = viewModel { AgendarCitaViewModel(Dependencias.clinica) },
                alRegresar = { navegador.popBackStack() },
                alGuardar = { cita ->
                    navegador.popBackStack()
                    agenda?.mostrar(cita)
                },
            )
        }
        composable<RutaReprogramarCita> { entrada ->
            val ruta = entrada.toRoute<RutaReprogramarCita>()
            val agenda = agendaDeRecepcion(navegador)
            AgendarCitaPantalla(
                viewModel = viewModel { AgendarCitaViewModel(Dependencias.clinica, reprogramar = ruta.aCita()) },
                alRegresar = { navegador.popBackStack() },
                alGuardar = { cita ->
                    navegador.popBackStack()
                    agenda?.mostrar(cita)
                },
            )
        }
        composable<RutaPacientes> {
            ConBarra { PacientesPantalla(
                viewModel = viewModel { PacientesViewModel(Dependencias.clinica) },
                hoy = claveDelDia(ahoraEnMilisegundos()),
                alRegresar = { navegador.popBackStack() },
                alAbrir = { id -> navegador.navigate(RutaFichaPaciente(id)) },
                fisioterapeutaId = sesion?.usuario?.takeIf { it.rol == Rol.FISIOTERAPEUTA }?.id,
            ) }
        }
        composable<RutaFichaPaciente> { entrada ->
            val usuario = sesion?.usuario ?: return@composable
            val ruta = entrada.toRoute<RutaFichaPaciente>()
            FichaPacientePantalla(
                viewModel = viewModel(entrada) {
                    FichaPacienteViewModel(ruta.pacienteId, Dependencias.clinica, puedeAsignar = usuario.rol != Rol.FISIOTERAPEUTA)
                },
                hoy = claveDelDia(ahoraEnMilisegundos()),
                puedeEditarRutina = usuario.rol == Rol.FISIOTERAPEUTA,
                alRegresar = { navegador.popBackStack() },
                alEditarRutina = { navegador.navigate(RutaEditarRutina(ruta.pacienteId)) },
                seguimiento = viewModel(entrada) {
                    SeguimientoFichaViewModel(ruta.pacienteId, Dependencias.extras, puedeRestablecer = usuario.rol != Rol.FISIOTERAPEUTA)
                },
                alAbrirMensajes = { nombre -> navegador.navigate(RutaMensajes(ruta.pacienteId, nombre)) },
                periodo = if (usuario.rol == Rol.RECEPCIONISTA) null else viewModel(entrada, key = "periodo") {
                    SeguimientoPeriodoViewModel(Dependencias.caja, ruta.pacienteId)
                },
            )
        }
        composable<RutaEditarRutina> { entrada ->
            val ruta = entrada.toRoute<RutaEditarRutina>()
            val ficha = remember(navegador) { runCatching { navegador.previousBackStackEntry }.getOrNull() }
            EditarRutinaPantalla(
                viewModel = viewModel { EditarRutinaViewModel(ruta.pacienteId, Dependencias.clinica) },
                alRegresar = { navegador.popBackStack() },
                alGuardar = {
                    navegador.popBackStack()
                    // La ficha vuelve a cargar para mostrar la rutina nueva.
                    ficha?.let { e -> runCatching { androidx.lifecycle.ViewModelProvider.create(e)[FichaPacienteViewModel::class].cargar() } }
                },
            )
        }

        // ---------------- Recorrido del PACIENTE ----------------

        composable<RutaPaciente> {
            val usuario = sesion?.usuario ?: return@composable
            // Puntos y racha del servidor: también cuentan las sesiones hechas en otro teléfono o en la web.
            val premiosVm = viewModel { RecompensasViewModel(Dependencias.extras) }
            val premios by premiosVm.estado.collectAsStateWithLifecycle()
            LaunchedEffect(Unit) { premiosVm.cargar() }
            InicioPacientePantalla(
                usuario = usuario,
                misCitas = viewModel {
                    MisCitasViewModel(Dependencias.clinica) { citas ->
                        // NOT-02: un recordatorio un día antes y otro una hora antes de cada cita.
                        Dependencias.notificador.programarRecordatoriosDeCitas(
                            ReglasAvisos.recordatoriosDeCitas(citas, claveDelDia(ahoraEnMilisegundos())),
                        )
                    }
                },
                avisos = resumenAvisos(),
                alAbrirAvisos = { navegador.navigate(RutaAvisos) },
                viewModel = viewModel {
                    InicioPacienteViewModel(
                        pacienteId = usuario.pacienteId ?: 0,
                        rutinas = Dependencias.rutinas,
                        sesiones = Dependencias.sesiones,
                        sensores = Dependencias.sensores,
                        preferencias = Dependencias.preferencias,
                        sensorPasos = Dependencias.sensorPasos,
                        permisos = Dependencias.permisos,
                        escaleras = Dependencias.escaleras,
                    )
                },
                alAbrirRutina = { irAPestana(1) },
                alAbrirEscaleras = { navegador.navigate(RutaEscaleras) },
                alAbrirHistorial = { navegador.navigate(RutaHistorial) },
                alAbrirPerfil = { irA(RutaPerfil) },
                alCerrarSesion = sesionVm::cerrarSesion,
                alMedirEjercicio = { id -> navegador.navigate(RutaEjercicio(id)) },
                alAbrirMensajes = { navegador.navigate(RutaMensajes()) },
                alRegistrarDolor = { navegador.navigate(RutaDolor) },
                saldo = premios.saldo,
                alAbrirPremios = { irA(RutaRecompensas) },
            )
        }

        composable<RutaProgreso> {
            val usuario = sesion?.usuario ?: return@composable
            ConBarra {
                ProgresoPantalla(
                    viewModel = viewModel {
                        ProgresoViewModel(usuario.pacienteId ?: 0, Dependencias.rutinas, Dependencias.sesiones, Dependencias.escaleras) {
                            claveDelDia(ahoraEnMilisegundos())
                        }
                    },
                    alAbrirHistorial = { navegador.navigate(RutaHistorial) },
                    alAbrirEscaleras = { navegador.navigate(RutaEscaleras) },
                    periodo = viewModel(key = "periodo") { SeguimientoPeriodoViewModel(Dependencias.caja, null) },
                )
            }
        }

        composable<RutaRutina> { entrada ->
            val usuario = sesion?.usuario ?: return@composable
            val saldoRutina by viewModel(key = "saldo-rutina") { RecompensasViewModel(Dependencias.extras) }.estado.collectAsStateWithLifecycle()
            ConBarra { RutinaPantalla(
                usuario = usuario,
                viewModel = viewModel(entrada) { crearRutinaViewModel(usuario) },
                alRegresar = { irAPestana(0) },
                // El argumento viaja dentro de la ruta tipada: RutaEjercicio(idEjercicio = 3).
                alMedirEjercicio = { id -> navegador.navigate(RutaEjercicio(id)) },
                alVerHistorial = { navegador.navigate(RutaHistorial) },
                saldo = saldoRutina.saldo,
            ) }
        }

        composable<RutaEjercicio> { entrada ->
            val usuario = sesion?.usuario ?: return@composable
            val ruta = entrada.toRoute<RutaEjercicio>()
            // Se comparte el ViewModel de la rutina para marcar el ejercicio al terminar.
            val rutinaVm = rutinaViewModelCompartido(navegador, usuario)
            val ejercicioVm = viewModel {
                EjercicioViewModel(
                    idEjercicio = ruta.idEjercicio,
                    pacienteId = usuario.pacienteId ?: 0,
                    rutinas = Dependencias.rutinas,
                    repositorio = Dependencias.sensores,
                    sensor = Dependencias.nuevoSensorMovimiento(),
                    permisos = Dependencias.permisos,
                )
            }
            Centrado(960.dp) { EjercicioPantalla(
                viewModel = ejercicioVm,
                alRegresar = {
                    // Si sale a medias, la rutina lo recuerda y le avisa antes de empezar otro.
                    val e = ejercicioVm.estado.value
                    rutinaVm?.ejercicioAMedias(ruta.idEjercicio, e.repeticiones, e.objetivo)
                    navegador.popBackStack()
                },
                alTerminar = { completado ->
                    rutinaVm?.medicionRegistrada(ruta.idEjercicio, completado)
                    navegador.popBackStack()
                },
            ) }
        }

        composable<RutaEscaleras> {
            val usuario = sesion?.usuario ?: return@composable
            Centrado(820.dp) { EscalerasPantalla(
                viewModel = viewModel {
                    EscalerasViewModel(
                        pacienteId = usuario.pacienteId ?: 0,
                        rutinas = Dependencias.rutinas,
                        repositorio = Dependencias.escaleras,
                        barometro = Dependencias.nuevoSensorPresion(),
                        sensorPasos = Dependencias.sensorPasos,
                        permisos = Dependencias.permisos,
                    )
                },
                alRegresar = { navegador.popBackStack() },
            ) }
        }

        composable<RutaHistorial> {
            HistorialPantalla(
                viewModel = viewModel { HistorialViewModel(Dependencias.sesiones) },
                alRegresar = { navegador.popBackStack() },
                alAbrirSesion = { id -> navegador.navigate(RutaDetalleSesion(id)) },
            )
        }

        composable<RutaDetalleSesion> { entrada ->
            val usuario = sesion?.usuario ?: return@composable
            val ruta = entrada.toRoute<RutaDetalleSesion>()
            Centrado(820.dp) { DetalleSesionPantalla(
                viewModel = viewModel {
                    DetalleSesionViewModel(ruta.idSesion, Dependencias.sesiones, Dependencias.rutinas, usuario.pacienteId ?: 0)
                },
                alRegresar = { navegador.popBackStack() },
            ) }
        }

        composable<RutaPerfil> {
            val usuario = sesion?.usuario ?: return@composable
            val saldoPerfil by viewModel(key = "saldo-perfil") { RecompensasViewModel(Dependencias.extras) }.estado.collectAsStateWithLifecycle()
            ConBarra { PerfilPantalla(
                usuario = usuario,
                viewModel = viewModel {
                    PerfilViewModel(
                        pacienteId = usuario.pacienteId ?: 0,
                        preferencias = Dependencias.preferencias,
                        almacenamiento = Dependencias.almacenamiento,
                        archivos = Dependencias.archivos,
                        permisos = Dependencias.permisos,
                        notificador = { Dependencias.notificador },
                    )
                },
                alRegresar = { irAPestana(0) },
                alCerrarSesion = sesionVm::cerrarSesion,
                alCambiarContrasena = { navegador.navigate(RutaCambiarContrasena(obligatorio = false)) },
                alAbrirAcompanantes = { navegador.navigate(RutaAcompanantes) },
                exportar = viewModel { ExportarHistorialViewModel(Dependencias.extras, usuario.nombre) },
                alAbrirPagos = { navegador.navigate(RutaMisPagos) },
                saldo = saldoPerfil.saldo,
            ) }
        }
    }

    // La barra de pestañas flota sobre las pantallas de cada rol; al entrar a una
    // pantalla interna (ejercicio, ficha, historial…) se esconde deslizándose hacia abajo.
    // Con el nombre completo: dentro de la fila del menú lateral, Kotlin tomaría la
    // versión de AnimatedVisibility que es para los hijos de una fila (RowScope).
    androidx.compose.animation.AnimatedVisibility(
        visible = indicePestana >= 0 && !ancha,
        modifier = Modifier.align(Alignment.BottomCenter),
        enter = slideInVertically(spring(dampingRatio = 0.85f, stiffness = 420f)) { it } + fadeIn(),
        exit = slideOutVertically(spring(dampingRatio = 1f, stiffness = 700f)) { it } + fadeOut(),
    ) {
        BarraPestanas(
            pestanasVisibles,
            indicePestana,
            ::irAPestana,
            Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
        )
    }
    }
    }
    }
    }
    }
    }
}


/** false cuando las pestañas van en el menú lateral: las pantallas ya no dejan espacio abajo para la barra. */
private val LocalBarraInferior = staticCompositionLocalOf { true }

/** Una pestaña de la barra inferior y la ruta que abre. [soloRiel]: solo en el menú lateral de pantallas anchas. */
private data class PestanaRuta(
    val etiqueta: String,
    val icono: androidx.compose.ui.graphics.vector.ImageVector,
    val ruta: Any,
    val soloRiel: Boolean = false,
)

private fun pestanasDe(rol: Rol?): List<PestanaRuta> = when (rol) {
    Rol.PACIENTE -> listOf(
        PestanaRuta("Inicio", Iconos.Inicio, RutaPaciente),
        PestanaRuta("Rutina", Iconos.Rutina, RutaRutina),
        PestanaRuta("Progreso", Iconos.Progreso, RutaProgreso),
        PestanaRuta("Premios", Iconos.Regalo, RutaRecompensas),
        PestanaRuta("Perfil", Iconos.Perfil, RutaPerfil),
    )
    Rol.FISIOTERAPEUTA -> listOf(
        PestanaRuta("Agenda", Iconos.Agenda, RutaFisioterapeuta),
        PestanaRuta("Pacientes", Iconos.Pacientes, RutaPacientes),
        PestanaRuta("Avisos", Iconos.Campana, RutaAvisos),
    )
    // A recepción le pagan: la caja va junto a la agenda. Anuncios y canjes se abren
    // desde los atajos de la agenda en el teléfono (y como pestaña en la computadora).
    Rol.RECEPCIONISTA -> listOf(
        PestanaRuta("Agenda", Iconos.Agenda, RutaRecepcion),
        PestanaRuta("Caja", Iconos.Dinero, RutaCaja),
        PestanaRuta("Pacientes", Iconos.Pacientes, RutaPacientes),
        PestanaRuta("Solicitudes", Iconos.Solicitudes, RutaSolicitudes),
        PestanaRuta("Avisos", Iconos.Campana, RutaAvisos),
        PestanaRuta("Anuncios", Iconos.Anuncios, RutaAnuncios, soloRiel = true),
        PestanaRuta("Canjes", Iconos.Regalo, RutaCanjes, soloRiel = true),
    )
    // Administración ve todo lo de recepción más las cuentas; sus avisos se abren desde el encabezado.
    Rol.ADMINISTRADOR -> listOf(
        PestanaRuta("Usuarios", Iconos.Usuarios, RutaAdministrador),
        PestanaRuta("Agenda", Iconos.Agenda, RutaRecepcion),
        PestanaRuta("Caja", Iconos.Dinero, RutaCaja),
        PestanaRuta("Pacientes", Iconos.Pacientes, RutaPacientes),
        PestanaRuta("Solicitudes", Iconos.Solicitudes, RutaSolicitudes),
        PestanaRuta("Anuncios", Iconos.Anuncios, RutaAnuncios, soloRiel = true),
        PestanaRuta("Canjes", Iconos.Regalo, RutaCanjes, soloRiel = true),
        PestanaRuta("Bitácora", Iconos.Lista, RutaBitacora, soloRiel = true),
    )
    Rol.ACOMPANANTE -> listOf(
        PestanaRuta("Inicio", Iconos.Inicio, RutaAcompanante),
        PestanaRuta("Avisos", Iconos.Campana, RutaAvisos),
    )
    else -> emptyList()
}

/** Deja libre abajo el espacio de la barra de pestañas flotante. */
@Composable
private fun ConBarra(conBarra: Boolean = true, contenido: @Composable () -> Unit) {
    val abajo = conBarra && LocalBarraInferior.current
    Box(Modifier.fillMaxSize().padding(bottom = if (abajo) 82.dp else 0.dp)) { contenido() }
}

private fun crearRutinaViewModel(usuario: Usuario) = RutinaViewModel(
    repositorio = Dependencias.rutinas,
    servicio = Dependencias.servicio,
    pacienteId = usuario.pacienteId ?: 0,
    sesiones = Dependencias.sesiones,
    sensores = Dependencias.sensores,
    preferencias = Dependencias.preferencias,
)

/** ViewModel de la pantalla de rutina que está debajo en la pila, o null si no está. */
@Composable
private fun rutinaViewModelCompartido(navegador: NavHostController, usuario: Usuario): RutinaViewModel? {
    val entradaRutina = remember(navegador) {
        runCatching { navegador.getBackStackEntry<RutaRutina>() }.getOrNull()
    } ?: return null
    return viewModel(entradaRutina) { crearRutinaViewModel(usuario) }
}

/** Contador de avisos de la vista del rol (uno por pantalla, comparte el repositorio). */
@Composable
private fun resumenAvisos(): ResumenAvisosViewModel =
    viewModel { ResumenAvisosViewModel(Dependencias.avisos, { Dependencias.notificador }, Dependencias.permisos) }

/** Texto del enlace de un aviso, o null si solo se marca como leído. */
private fun destinoDeAviso(aviso: Aviso, rol: Rol): String? = when {
    rol == Rol.ACOMPANANTE -> if (aviso.tipo in AVISOS_DE_CITAS) "Ver citas" else null
    aviso.tipo == TipoAviso.CANJE_SOLICITADO -> "Ver canjes"
    rol != Rol.PACIENTE -> when {
        aviso.pacienteId == null -> null
        aviso.tipo == TipoAviso.MENSAJE -> "Responder"
        else -> "Ver ficha"
    }
    aviso.tipo == TipoAviso.RUTINA_ACTUALIZADA -> "Ver mi rutina"
    aviso.tipo in AVISOS_DE_CITAS -> "Ver mis citas"
    aviso.tipo == TipoAviso.MENSAJE -> "Responder"
    aviso.tipo == TipoAviso.CANJE_RESUELTO -> "Ver mis premios"
    aviso.tipo == TipoAviso.ACOMPANANTE -> "Ver acompañantes"
    else -> null
}

private val AVISOS_DE_CITAS = setOf(TipoAviso.CITA_NUEVA, TipoAviso.CITA_REPROGRAMADA, TipoAviso.CITA_CANCELADA, TipoAviso.SOLICITUD_RESUELTA)

/** AgendaViewModel de la pantalla de recepción que está debajo en la pila (para recargarla al volver). */
@Composable
private fun agendaDeRecepcion(navegador: NavHostController): AgendaViewModel? {
    val entrada = remember(navegador) {
        runCatching { navegador.getBackStackEntry<RutaRecepcion>() }.getOrNull()
    } ?: return null
    return viewModel(entrada) { AgendaViewModel(Dependencias.clinica) }
}
