package com.terapid.physiogestion.servicios

import com.terapid.physiogestion.modelos.EntradaBitacora
import com.terapid.physiogestion.modelos.Rol

/**
 * BITÁCORA EN PALABRAS DE CUALQUIER PERSONA.
 *
 * La bitácora guarda cada cambio como lo ve el servidor («PATCH /pacientes/7/fisioterapeuta
 * → 200»). Al consultarla, esta clase lo traduce a una frase («Cambió el fisioterapeuta de
 * Rosa María Juárez Peña»), dice si se hizo, si no se permitió o si falló y por qué. El
 * método, la ruta y el código siguen en la respuesta para el «detalle técnico».
 *
 * Los nombres se buscan al consultar (con [nombres]); si algo ya no existe, la frase
 * queda sin el nombre («Cambió el fisioterapeuta de un paciente»).
 */
class DescriptorBitacora(private val nombres: Nombres) {

    /** Cómo encontrar los nombres de lo que aparece en la ruta. Todo puede devolver null. */
    interface Nombres {
        fun paciente(id: Int): String?
        fun usuario(id: Int): String?
        fun rolDe(id: Int): Rol?
        fun citaDe(id: Int): String?
        fun recompensa(id: Int): String?
        fun canje(id: Int): String?
        fun solicitud(id: Int): String?
        fun pago(id: Int): String?
        fun servicio(id: Int): String?
        /** El cobro que registró [usuarioId] en ese momento (la ruta POST /caja/pagos no lleva id). */
        fun pagoRegistrado(usuarioId: Int?, momento: Long): String? = null
    }

    /** Frase en pasado (se hizo) y en infinitivo (para «Intentó …» / «No se pudo …»). */
    private data class Accion(val categoria: String, val hecho: String, val intento: String)

    fun describir(e: EntradaBitacora): EntradaBitacora {
        val segmentos = e.ruta.removePrefix("/api/v1").trim('/').split('/').filter { it.isNotEmpty() }
        val accion = accion(e.metodo.uppercase(), segmentos, e)
        val resultado = when (e.estado) {
            in 200..399 -> "OK"
            in 400..499 -> "RECHAZADO"
            else -> "ERROR"
        }
        val descripcion = when {
            resultado == "OK" -> accion.hecho
            // Inicio de sesión fallido: no hay cuenta, así que «alguien».
            e.usuarioId == null && segmentos == listOf("auth", "login") -> "Alguien intentó entrar con un usuario o contraseña incorrectos"
            resultado == "RECHAZADO" -> "Intentó ${accion.intento}"
            else -> "No se pudo ${accion.intento}"
        }
        return e.copy(
            ruta = ocultarRuta(e.ruta),
            nombre = e.nombre ?: e.usuarioId?.let(nombres::usuario),
            rol = e.rol ?: e.usuarioId?.let(nombres::rolDe),
            descripcion = descripcion,
            categoria = accion.categoria,
            resultado = resultado,
            explicacion = explicacion(e.estado),
        )
    }

    private fun accion(metodo: String, s: List<String>, e: EntradaBitacora): Accion {
        fun id(i: Int): Int? = s.getOrNull(i)?.toIntOrNull()
        fun de(nombre: String?, generico: String) = nombre ?: generico
        val paciente = { i: Int -> de(id(i)?.let(nombres::paciente), "un paciente") }
        val ruta = s.joinToString("/")

        return when {
            // ---------------------------------------------------------------- Cuentas
            ruta == "auth/login" -> Accion("CUENTAS", "Inició sesión", "iniciar sesión")
            ruta == "auth/logout" -> Accion("CUENTAS", "Cerró sesión", "cerrar sesión")
            ruta == "auth/registro" -> Accion("CUENTAS", "Creó su cuenta con un código de invitación", "crear una cuenta con un código de invitación")
            ruta == "auth/verificar-correo" -> Accion("CUENTAS", "Confirmó su correo", "confirmar su correo")
            ruta == "auth/reenviar-verificacion" -> Accion("CUENTAS", "Pidió otro código para confirmar su correo", "pedir otro código para confirmar su correo")
            ruta == "auth/recuperacion" -> Accion("CUENTAS", "Pidió recuperar su contraseña", "recuperar su contraseña")
            ruta == "auth/restablecer" -> Accion("CUENTAS", "Puso una contraseña nueva con su código de recuperación", "poner una contraseña nueva")
            ruta == "usuarios/yo/contrasena" -> Accion("CUENTAS", "Cambió su contraseña", "cambiar su contraseña")
            ruta == "usuarios/yo/consentimiento" -> Accion("CUENTAS", "Aceptó el aviso de privacidad", "aceptar el aviso de privacidad")
            ruta == "usuarios" && metodo == "POST" -> Accion("CUENTAS", "Dio de alta una cuenta del personal", "dar de alta una cuenta del personal")
            s.size == 2 && s[0] == "usuarios" && metodo == "PATCH" -> {
                val quien = de(id(1)?.let(nombres::usuario), "un usuario")
                Accion("CUENTAS", "Editó la cuenta de $quien", "editar la cuenta de $quien")
            }
            s.size == 3 && s[0] == "usuarios" && s[2] == "restablecer-contrasena" -> {
                val quien = de(id(1)?.let(nombres::usuario), "un usuario")
                Accion("CUENTAS", "Le dio una contraseña temporal a $quien", "darle una contraseña temporal a $quien")
            }
            s.size == 3 && s[0] == "pacientes" && s[2] == "restablecer-contrasena" ->
                Accion("CUENTAS", "Le dio una contraseña temporal a ${paciente(1)}", "darle una contraseña temporal a ${paciente(1)}")
            s.firstOrNull() == "invitaciones" && metodo == "POST" ->
                Accion("CUENTAS", "Creó un código de invitación para un paciente nuevo", "crear un código de invitación")
            s.firstOrNull() == "invitaciones" && metodo == "DELETE" ->
                Accion("CUENTAS", "Canceló un código de invitación", "cancelar un código de invitación")

            // ---------------------------------------------------------------- Citas
            ruta == "citas" && metodo == "POST" -> Accion("CITAS", "Agendó una cita", "agendar una cita")
            s.size == 2 && s[0] == "citas" && metodo == "PATCH" -> {
                val c = de(id(1)?.let(nombres::citaDe), "una cita")
                Accion("CITAS", "Cambió el horario o el fisioterapeuta de $c", "cambiar $c")
            }
            s.size == 3 && s[0] == "citas" && s[2] == "estado" -> {
                val c = de(id(1)?.let(nombres::citaDe), "una cita")
                Accion("CITAS", "Actualizó $c (confirmada, atendida, cancelada o no asistió)", "actualizar $c")
            }
            s.size == 3 && s[0] == "citas" && s[2] == "reagendar" ->
                Accion("CITAS", "Movió su cita a otro horario", "mover su cita a otro horario")
            s.size == 3 && s[0] == "citas" && s[2] == "solicitudes" ->
                Accion("CITAS", "Pidió a recepción cambiar su cita", "pedir un cambio de cita")
            s.size == 3 && s[0] == "solicitudes-reagenda" && s[2] == "resolver" -> {
                val quien = de(id(1)?.let(nombres::solicitud), "un paciente")
                Accion("CITAS", "Respondió la solicitud de cambio de cita de $quien", "responder la solicitud de cambio de cita de $quien")
            }

            // ---------------------------------------------------------------- Pacientes y rutinas
            s.size == 3 && s[0] == "pacientes" && s[2] == "fisioterapeuta" ->
                Accion("PACIENTES", "Cambió el fisioterapeuta de ${paciente(1)}", "cambiar el fisioterapeuta de ${paciente(1)}")
            s.size == 3 && s[0] == "pacientes" && s[2] == "rutina" ->
                Accion("RUTINAS", "Actualizó la rutina de ${paciente(1)}", "actualizar la rutina de ${paciente(1)}")
            s.size == 3 && s[0] == "pacientes" && s[2] == "mensajes" ->
                Accion("MENSAJES", "Le escribió un mensaje a ${paciente(1)}", "escribirle a ${paciente(1)}")
            ruta == "mensajes" -> Accion("MENSAJES", "Le escribió a su fisioterapeuta", "escribirle a su fisioterapeuta")
            ruta == "dolor" -> Accion("SESIONES", "Registró cómo está su dolor fuera de la sesión", "registrar su dolor")

            // ---------------------------------------------------------------- Sesiones del paciente
            ruta == "sesiones" -> Accion("SESIONES", "Terminó y guardó su rutina del día", "guardar su rutina del día")
            s.size == 2 && s[0] == "sesiones" && metodo == "DELETE" -> Accion("SESIONES", "Borró una sesión de su rutina", "borrar una sesión de su rutina")
            s.size == 2 && s[0] == "sesiones" -> Accion("SESIONES", "Corrigió los datos de una sesión de su rutina", "corregir una sesión de su rutina")
            ruta == "resultados-ejercicio" -> Accion("SESIONES", "Guardó la medición de un ejercicio (sensores o cámara)", "guardar la medición de un ejercicio")
            ruta == "pruebas-escaleras" -> Accion("SESIONES", "Hizo una prueba de escaleras", "guardar una prueba de escaleras")

            // ---------------------------------------------------------------- Avisos y notificaciones
            ruta == "avisos/leidos" -> Accion("AVISOS", "Marcó sus avisos como leídos", "marcar sus avisos como leídos")
            ruta == "dispositivos" -> Accion("AVISOS", "Activó las notificaciones en su ${dispositivo(e.cliente)}", "activar las notificaciones")
            s.firstOrNull() == "dispositivos" && metodo == "DELETE" ->
                Accion("AVISOS", "Apagó las notificaciones de su ${dispositivo(e.cliente)} al cerrar sesión", "apagar las notificaciones al cerrar sesión")
            ruta == "anuncios" -> Accion("AVISOS", "Publicó un anuncio para la clínica", "publicar un anuncio")

            // ---------------------------------------------------------------- Premios
            ruta == "recompensas" -> Accion("PREMIOS", "Agregó un premio nuevo", "agregar un premio")
            s.size == 2 && s[0] == "recompensas" -> {
                val r = id(1)?.let(nombres::recompensa)?.let { "«$it»" } ?: "un premio"
                Accion("PREMIOS", "Editó el premio $r", "editar el premio $r")
            }
            ruta == "canjes" -> Accion("PREMIOS", "Pidió cambiar sus puntos por un premio", "cambiar sus puntos por un premio")
            s.size == 3 && s[0] == "canjes" && s[2] == "resolver" -> {
                val c = de(id(1)?.let(nombres::canje), "un canje de puntos")
                Accion("PREMIOS", "Respondió $c", "responder $c")
            }

            // ---------------------------------------------------------------- Acompañantes
            ruta == "acompanantes" -> Accion("CUENTAS", "Invitó a un familiar o acompañante", "invitar a un acompañante")
            s.size == 2 && s[0] == "acompanantes" -> Accion("CUENTAS", "Le quitó el acceso a un acompañante", "quitarle el acceso a un acompañante")

            // ---------------------------------------------------------------- Caja
            ruta == "caja/pagos" -> {
                val p = nombres.pagoRegistrado(e.usuarioId, e.fecha)
                Accion("PAGOS", p?.let { "Registró $it" } ?: "Registró un cobro", "registrar un cobro")
            }
            s.size == 4 && s[0] == "caja" && s[1] == "pagos" && s[3] == "cancelar" -> {
                val p = de(id(2)?.let(nombres::pago), "un cobro")
                Accion("PAGOS", "Canceló $p", "cancelar $p")
            }
            ruta == "caja/servicios" -> Accion("PAGOS", "Agregó un servicio a la lista de precios", "agregar un servicio a la lista de precios")
            s.size == 3 && s[0] == "caja" && s[1] == "servicios" -> {
                val sv = id(2)?.let(nombres::servicio)?.let { "«$it»" } ?: "un servicio"
                Accion("PAGOS", "Cambió el precio o los datos de $sv", "cambiar $sv")
            }

            // ---------------------------------------------------------------- Sistema
            ruta == "admin/datos-demo" -> Accion("SISTEMA", "Cargó los datos de demostración", "cargar los datos de demostración")
            ruta == "tareas/revision-diaria" -> Accion("SISTEMA", "Revisión automática de pacientes sin actividad", "hacer la revisión automática de pacientes")
            else -> Accion("SISTEMA", "Hizo un cambio en el sistema", "hacer un cambio en el sistema")
        }
    }

    private fun dispositivo(cliente: String) = when (cliente) {
        "web" -> "navegador"
        "app" -> "teléfono"
        else -> "dispositivo"
    }

    companion object {
        /**
         * Oculta lo largo de la ruta (el token de notificaciones del teléfono, códigos):
         * «/dispositivos/fCVSeAdd…Fv6NUUk» -> «/dispositivos/…Fv6NUUk».
         */
        fun ocultarRuta(ruta: String): String =
            ruta.split('/').joinToString("/") { if (it.length > 32) "…" + it.takeLast(6) else it }

        /** Por qué no se completó, para quien no sabe de códigos HTTP. null si salió bien. */
        fun explicacion(estado: Int): String? = when (estado) {
            in 200..399 -> null
            400 -> "La información que se mandó no tenía el formato correcto."
            401 -> "La sesión había vencido o el usuario o la contraseña no eran correctos."
            403 -> "Esa cuenta no tiene permiso para hacerlo."
            404 -> "Lo que se quiso cambiar ya no existe."
            409 -> "Chocaba con otro registro (por ejemplo, otra cita a la misma hora)."
            422 -> "Algún dato no cumplía las reglas (por ejemplo, un campo vacío o un número fuera de rango)."
            429 -> "Hubo demasiados intentos seguidos; hay que esperar un momento."
            in 400..499 -> "La app no lo permitió."
            else -> "El servidor tuvo una falla y no se completó. Si se repite, avisa a soporte."
        }
    }
}
