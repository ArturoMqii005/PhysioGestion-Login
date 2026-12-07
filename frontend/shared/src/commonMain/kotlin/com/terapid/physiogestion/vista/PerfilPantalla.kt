package com.terapid.physiogestion.vista

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.terapid.physiogestion.vista.componentes.Interruptor
import com.terapid.physiogestion.vista.componentes.BotonContorno
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.terapid.physiogestion.servicio.ReglasAvisos
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.terapid.physiogestion.datos.local.LIMITE_CACHE_VIDEOS_MB
import com.terapid.physiogestion.datos.local.formatearTamano
import com.terapid.physiogestion.modelo.Usuario
import com.terapid.physiogestion.plataforma.formatearFechaHora
import com.terapid.physiogestion.viewmodel.PerfilViewModel
import com.terapid.physiogestion.vista.componentes.DosColumnas
import com.terapid.physiogestion.vista.componentes.EncabezadoSecundario
import com.terapid.physiogestion.vista.componentes.anchoCentrado
import com.terapid.physiogestion.vista.componentes.Etiqueta
import com.terapid.physiogestion.vista.componentes.TarjetaPhysio
import com.terapid.physiogestion.vista.componentes.color
import com.terapid.physiogestion.vista.componentes.etiqueta
import com.terapid.physiogestion.vista.tema.ColoresPhysio

/** VISTA del perfil: cuenta, variables de entorno, almacenamiento local y permisos. */
@Composable
fun PerfilPantalla(
    usuario: Usuario,
    viewModel: PerfilViewModel,
    alRegresar: () -> Unit,
    alCerrarSesion: () -> Unit,
    alCambiarContrasena: () -> Unit = {},
    alAbrirAcompanantes: (() -> Unit)? = null,
    exportar: com.terapid.physiogestion.viewmodel.ExportarHistorialViewModel? = null,
    alAbrirPagos: (() -> Unit)? = null,
    /** Puntos y racha del servidor (los mismos que se ven en Inicio y Premios). */
    saldo: com.terapid.physiogestion.modelo.SaldoPuntos? = null,
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    var verTecnico by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val exportacion = exportar?.estado?.collectAsStateWithLifecycle()?.value
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp).anchoCentrado(1200.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EncabezadoSecundario("Mi perfil", alRegresar)

            DosColumnas(izquierda = {
            TarjetaPhysio {
                Text(usuario.nombre, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("@${usuario.usuario}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                usuario.correo?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Etiqueta(usuario.rol.etiqueta, usuario.rol.color)
                if (usuario.pacienteId != null) {
                    val racha = maxOf(saldo?.racha ?: 0, estado.racha)
                    Text(
                        "Racha actual: $racha " + (if (racha == 1) "día seguido" else "días seguidos") +
                            (saldo?.let { " · ${it.disponibles} puntos" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            if (alAbrirAcompanantes != null || exportar != null) {
                Seccion("Mi información") {
                    if (alAbrirPagos != null) {
                        Text("Mis pagos")
                        Text(
                            "Lo que has pagado en la clínica y tus recibos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        BotonContorno(onClick = alAbrirPagos, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Ver mis pagos y recibos") }
                    }
                    if (alAbrirAcompanantes != null) {
                        Text("Acompañantes")
                        Text(
                            "Un familiar o cuidador puede ver tus citas y si hiciste tu rutina.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        BotonContorno(onClick = alAbrirAcompanantes, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Ver mis acompañantes") }
                    }
                    if (exportar != null) {
                        Text("Mi historial completo")
                        Text(
                            "Tus sesiones, dolor, citas y canjes en un archivo que abre Excel o Google Sheets.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        BotonContorno(
                            onClick = exportar::exportar,
                            enabled = exportacion?.exportando != true,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text(if (exportacion?.exportando == true) "Preparando archivo…" else "Descargar mi historial") }
                        exportacion?.aviso?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = ColoresPhysio.Lila) }
                    }
                }
            }

            Seccion("Recordatorios") {
                if (!estado.notificacionesDisponibles) {
                    Text(
                        "Los recordatorios llegan como notificación en la app de Android.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Recordarme hacer mi rutina")
                            Text(
                                "Una notificación al día. Si ya registraste tu sesión ese día, no te molesta.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Interruptor(estado.recordatorioActivo, viewModel::cambiarRecordatorio)
                    }
                    Text("Hora del recordatorio", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // Tres partes del mismo ancho: los botones nunca se parten ni se aplastan en el teléfono.
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BotonContorno("−30 min", { viewModel.moverHora(-1) }, Modifier.weight(1f))
                        Text(
                            ReglasAvisos.horaLegible(estado.horaRecordatorio),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (estado.recordatorioActivo) ColoresPhysio.Lila else ColoresPhysio.Texto,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                        BotonContorno("+30 min", { viewModel.moverHora(1) }, Modifier.weight(1f))
                    }
                    Text(
                        "Tus citas se recuerdan solas: un día antes y una hora antes." +
                            if (estado.notificacionesPermitidas) "" else " Para recibirlas, permite las notificaciones de la app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (estado.notificacionesPermitidas) MaterialTheme.colorScheme.onSurfaceVariant else ColoresPhysio.Pendiente,
                    )
                }
            }

            }, derecha = {
            Seccion("Permisos") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Verificación con cámara")
                        Text(
                            "Los ejercicios marcados como verificables podrán revisarse con la cámara. " +
                                "Por ahora solo se concede el permiso; las imágenes nunca salen del teléfono.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Interruptor(estado.camaraActiva, viewModel::cambiarVerificacionCamara)
                }
            }

            // Datos técnicos (base de datos local, servidor, versión): guardados detrás de un botón
            // para que el perfil sea sencillo; siguen ahí para soporte y para la evaluación.
            BotonContorno(
                if (verTecnico) "Ocultar datos técnicos" else "Ver datos técnicos (soporte)",
                { verTecnico = !verTecnico },
                Modifier.fillMaxWidth(),
            )
            if (verTecnico) {
            Seccion(if (estado.plataforma.startsWith("Web")) "Guardado en este navegador" else "Guardado en este teléfono") {
                Dato(
                    "Base de datos (SQLite, versión ${estado.versionEsquema})",
                    plural(estado.sesionesGuardadas, "sesión", "sesiones") + " · " +
                        plural(estado.mediciones, "medición", "mediciones"),
                )
                Dato("Pendientes de enviar", "${estado.pendientesEnvio}")
                Dato(
                    "Última sincronización",
                    estado.ultimaSincronizacion?.let(::formatearFechaHora) ?: "todavía no",
                )
                Dato(
                    "Caché de videos",
                    "${formatearTamano(estado.cacheBytes)} de $LIMITE_CACHE_VIDEOS_MB MB · " + plural(estado.cacheVideos, "archivo", "archivos"),
                )
                Text(estado.carpetaCache, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                BotonContorno(onClick = viewModel::limpiarCache, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Vaciar caché de videos")
                }
                Text(
                    "Preferencias: racha, servidor y permisos. En Android, el token de acceso se guarda cifrado con el Android Keystore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Seccion("Variables de entorno") {
                Dato("Ambiente", estado.ambiente)
                Dato("Servidor", estado.servidor)
                Dato("Plataforma", estado.plataforma)
                Dato("Versión de la app", estado.version)
            }
            }

            estado.aviso?.let { Text(it, color = ColoresPhysio.Lila) }

            BotonContorno("Cambiar contraseña", alCambiarContrasena, Modifier.fillMaxWidth())
            BotonContorno("Cerrar sesión", alCerrarSesion, Modifier.fillMaxWidth())
            })
        }
    }
}

@Composable
private fun Seccion(titulo: String, contenido: @Composable () -> Unit) {
    TarjetaPhysio {
        Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        contenido()
    }
}

@Composable
private fun Dato(nombre: String, valor: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(nombre, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valor, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

/** 1 -> "1 sesión", 3 -> "3 sesiones" */
private fun plural(n: Int, singular: String, plural: String) = "$n " + if (n == 1) singular else plural
