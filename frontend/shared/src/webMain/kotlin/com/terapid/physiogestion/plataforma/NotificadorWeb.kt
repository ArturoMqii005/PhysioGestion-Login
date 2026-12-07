@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.terapid.physiogestion.plataforma

import com.terapid.physiogestion.modelo.Aviso
import com.terapid.physiogestion.modelo.Rol
import com.terapid.physiogestion.servicio.RecordatorioCita
import kotlinx.coroutines.delay

/**
 * NOTIFICACIONES EN LA WEB (computadora del fisioterapeuta, recepción…).
 *
 * Mientras la página está abierta (aunque esté en otra pestaña), cada aviso nuevo sale
 * como notificación del navegador. El dolor de 9 o 10 además suena (tres pitidos) y
 * hace parpadear el título de la pestaña hasta que la persona vuelve a la página.
 */
object NotificadorWeb : Notificador {
    override val disponible: Boolean get() = notificacionesSoportadas()

    override fun permitidas(): Boolean = disponible && permisoNotificaciones() == "granted"

    override val revisaEnSegundoPlano: Boolean get() = true

    override suspend fun pedirPermiso(): Boolean {
        if (!disponible) return false
        if (permitidas()) return true
        pedirPermisoNotificaciones()
        // El navegador muestra su pregunta; se espera la respuesta hasta 20 s.
        repeat(66) {
            delay(300)
            when (permisoNotificaciones()) {
                "granted" -> return true
                "denied" -> return false
            }
        }
        return permitidas()
    }

    override fun mostrarAvisos(avisos: List<Aviso>) {
        avisos.take(4).forEach { a ->
            if (permitidas()) notificar(a.titulo, a.mensaje, "aviso-${a.id}", a.urgente)
            if (a.muyUrgente) {
                sonarAlarma()
                parpadearTitulo("¡Dolor muy alto!")
            } else if (a.urgente) {
                parpadearTitulo("Dolor alto")
            }
        }
    }

    override fun mostrarPendientes(cantidad: Int) = Unit
    override fun programarRecordatoriosDeCitas(recordatorios: List<RecordatorioCita>) = Unit
    override fun programarRecordatorioRutina(minutosDelDia: Int?) = Unit
    override fun iniciarRevision(rol: Rol) = Unit
    override fun detenerTodo() = Unit
}

private fun notificacionesSoportadas(): Boolean = js("typeof window !== 'undefined' && 'Notification' in window")

private fun permisoNotificaciones(): String = js("('Notification' in window) ? Notification.permission : 'denied'")

private fun pedirPermisoNotificaciones(): Unit = js("{ try { Notification.requestPermission(); } catch (e) {} }")

/** Notificación del navegador; al tocarla vuelve a la pestaña de la app. */
private fun notificar(titulo: String, texto: String, etiqueta: String, urgente: Boolean): Unit = js(
    """{ try {
        const n = new Notification(titulo, { body: texto, tag: etiqueta, requireInteraction: urgente, icon: 'icono.svg' });
        n.onclick = () => { window.focus(); n.close(); };
    } catch (e) {} }"""
)

/** Tres pitidos con el audio del navegador (sin archivos). */
private fun sonarAlarma(): Unit = js(
    """{ try {
        const ctx = new (window.AudioContext || window.webkitAudioContext)();
        [0, 0.45, 0.9].forEach(t => {
            const o = ctx.createOscillator(); const g = ctx.createGain();
            o.type = 'square'; o.frequency.value = 880;
            g.gain.setValueAtTime(0.0001, ctx.currentTime + t);
            g.gain.exponentialRampToValueAtTime(0.25, ctx.currentTime + t + 0.02);
            g.gain.exponentialRampToValueAtTime(0.0001, ctx.currentTime + t + 0.35);
            o.connect(g); g.connect(ctx.destination);
            o.start(ctx.currentTime + t); o.stop(ctx.currentTime + t + 0.4);
        });
    } catch (e) {} }"""
)

/** El título de la pestaña alterna con [texto] hasta que la persona vuelve a la página. */
private fun parpadearTitulo(texto: String): Unit = js(
    """{ try {
        if (window.__pgParpadeo) clearInterval(window.__pgParpadeo);
        const original = document.title.replace(/^⚠ .* · /, '');
        let on = false;
        window.__pgParpadeo = setInterval(() => {
            on = !on;
            document.title = on ? ('⚠ ' + texto + ' · ' + original) : original;
            if (document.visibilityState === 'visible' && document.hasFocus()) {
                clearInterval(window.__pgParpadeo); window.__pgParpadeo = null; document.title = original;
            }
        }, 900);
    } catch (e) {} }"""
)
