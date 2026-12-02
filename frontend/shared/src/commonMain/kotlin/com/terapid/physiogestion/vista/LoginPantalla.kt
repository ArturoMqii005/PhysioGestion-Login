package com.terapid.physiogestion.vista

import com.terapid.physiogestion.vista.componentes.LogoXochi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.terapid.physiogestion.plataforma.Entorno
import com.terapid.physiogestion.plataforma.Plataforma
import com.terapid.physiogestion.viewmodel.LoginViewModel
import com.terapid.physiogestion.vista.componentes.BotonEnlace
import com.terapid.physiogestion.vista.componentes.PortadaEscaleras
import com.terapid.physiogestion.vista.componentes.mezcla
import com.terapid.physiogestion.vista.componentes.TarjetaPhysio
import com.terapid.physiogestion.vista.tema.ColoresPhysio

/**
 * VISTA: inicio de sesión. Solo dibuja el estado del LoginViewModel y le
 * pasa lo que escribe el usuario. Las credenciales las valida el backend.
 */
@Composable
fun LoginPantalla(
    viewModel: LoginViewModel,
    alCrearCuenta: () -> Unit = {},
    alOlvidarContrasena: () -> Unit = {},
    alVerificarCorreo: (correo: String) -> Unit = {},
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    LaunchedEffect(estado.correoPorVerificar) {
        estado.correoPorVerificar?.let {
            viewModel.verificacionAbierta()
            alVerificarCorreo(it)
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        // La misma portada de escaleras del paciente, detrás de la marca.
        Box(Modifier.fillMaxSize()) { PortadaEscaleras(mezcla(ColoresPhysio.Violeta, ColoresPhysio.Fondo, 0.45f), Modifier.fillMaxWidth().height(300.dp), conPaciente = false) }
        Box(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier.widthIn(max = 420.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Marca: la cara de Xochi, el ajolote de PhysioGestion.
                LogoXochi(tamano = 88.dp, animado = true)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("PhysioGestion", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Clínica Terapid By Farmacias",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Luis Arturo Jiménez Morales",
                        style = MaterialTheme.typography.bodySmall,
                        color = ColoresPhysio.Lila,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }

                TarjetaPhysio {
                    Text("Inicia sesión", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    OutlinedTextField(
                        value = estado.usuario,
                        onValueChange = viewModel::cambiarUsuario,
                        label = { Text("Usuario o correo") },
                        singleLine = true,
                        enabled = !estado.cargando,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = estado.contrasena,
                        onValueChange = viewModel::cambiarContrasena,
                        label = { Text("Contraseña") },
                        singleLine = true,
                        enabled = !estado.cargando,
                        visualTransformation = if (estado.mostrarContrasena) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { viewModel.iniciarSesion() }),
                        trailingIcon = {
                            TextButton(onClick = viewModel::alternarMostrarContrasena) {
                                Text(if (estado.mostrarContrasena) "Ocultar" else "Mostrar")
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    estado.error?.let { Text(it, color = ColoresPhysio.Alerta, style = MaterialTheme.typography.bodyMedium) }
                    Button(
                        onClick = viewModel::iniciarSesion,
                        enabled = !estado.cargando,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ColoresPhysio.Violeta),
                    ) {
                        if (estado.cargando) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Iniciar sesión", fontWeight = FontWeight.Bold)
                        }
                    }
                    BotonEnlace(
                        "¿Olvidaste tu contraseña?",
                        { viewModel.aplicarServidor(); alOlvidarContrasena() },
                        habilitado = !estado.cargando,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )

                        Text(
                            "Johan Dereck Cabañas Salazar",
                            style = MaterialTheme.typography.bodySmall,
                            color = ColoresPhysio.Lila,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            "Sebastián Banda Pasquel",
                            style = MaterialTheme.typography.bodySmall,
                            color = ColoresPhysio.Lila,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                }

                // Registro del paciente nuevo con el código de invitación (USR-01).
                TarjetaPhysio {
                    Text("¿Eres paciente nuevo?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Crea tu cuenta con el código de invitación que te dieron en la recepción.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = { viewModel.aplicarServidor(); alCrearCuenta() },
                        enabled = !estado.cargando,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("Crear mi cuenta") }
                }

                // Servidor (etapa local): permite apuntar a la IP de la computadora desde un celular físico.
                if (estado.editandoServidor) {
                    OutlinedTextField(
                        value = estado.urlServidor,
                        onValueChange = viewModel::cambiarServidor,
                        label = { Text("Dirección del servidor") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                TextButton(onClick = viewModel::alternarEdicionServidor, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(
                        if (estado.editandoServidor) "Listo" else "Servidor: ${estado.urlServidor} · Cambiar",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                }

                // Dato de las variables de entorno: solo aparece fuera de producción.
                if (Entorno.registroActivo) {
                    Text(
                        "${Entorno.actual} · ${Plataforma.nombre} · v${Plataforma.versionApp}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
