package com.terapid.physiogestion.plugins

import com.terapid.physiogestion.modelos.UsuarioPublico
import com.terapid.physiogestion.servicios.BitacoraServicio
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.server.application.Application
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.hooks.ResponseSent
import io.ktor.server.application.install
import io.ktor.server.auth.principal
import io.ktor.server.plugins.origin
import io.ktor.server.request.header
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.util.AttributeKey

/**
 * Cuenta que entró en una ruta sin token (el inicio de sesión): la ruta la deja aquí
 * para que la bitácora diga quién entró y no «sin sesión».
 */
val CuentaDeLaBitacora = AttributeKey<UsuarioPublico>("cuentaDeLaBitacora")

class ConfigBitacora {
    lateinit var servicio: BitacoraServicio
}

/** RF-1002: anota cada operación de escritura de la API cuando ya se respondió (con su código). */
val PluginBitacora = createApplicationPlugin("Bitacora", ::ConfigBitacora) {
    val servicio = pluginConfig.servicio
    on(ResponseSent) { call ->
        val metodo = call.request.httpMethod
        if (metodo == HttpMethod.Get || metodo == HttpMethod.Head || metodo == HttpMethod.Options) return@on
        val ruta = call.request.path()
        if (!ruta.startsWith("/api/")) return@on
        val origen = call.request.header("X-Forwarded-For")?.substringBefore(',')?.trim() ?: call.request.origin.remoteHost
        servicio.registrar(
            usuario = call.principal<UsuarioPublico>() ?: call.attributes.getOrNull(CuentaDeLaBitacora),
            metodo = metodo.value,
            ruta = ruta,
            estado = call.response.status()?.value ?: 0,
            origen = origen,
            agente = call.request.header(HttpHeaders.UserAgent),
        )
    }
}

fun Application.configureBitacora(servicio: BitacoraServicio) {
    install(PluginBitacora) { this.servicio = servicio }
}
