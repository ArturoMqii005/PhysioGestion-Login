// js(...) es la interoperabilidad de Kotlin/Wasm con JavaScript; Kotlin pide marcarla
// porque su API todavía puede cambiar entre versiones.
@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.terapid.physiogestion.plataforma

/*
 * Puente con las funciones de JavaScript del navegador (interoperabilidad de
 * Kotlin/Wasm): cada función ejecuta la expresión de js(...) y Kotlin recibe el
 * resultado ya convertido (String, Int, Double...). Es el único archivo de la app
 * que escribe JavaScript; el resto de webMain usa estas funciones.
 */

// ---------------------------------------------------------------- Página

/** Dominio de la página, por ejemplo "localhost" o "physiogestion-login-production.up.railway.app". */
internal fun dominioDeLaPagina(): String = js("window.location.hostname")

/** Puerto de la página («8081» con el servidor de desarrollo; vacío con el puerto normal de https). */
internal fun puertoDeLaPagina(): String = js("window.location.port")

/** Protocolo, dominio y puerto de la página, por ejemplo "http://localhost:8080". */
internal fun origenDeLaPagina(): String = js("window.location.origin")

/** Navegador y sistema, por ejemplo "Mozilla/5.0 (Windows NT 10.0; ...) Chrome/142.0 ...". */
internal fun agenteDelNavegador(): String = js("navigator.userAgent")

// ---------------------------------------------------------------- Fecha y hora (hora local del navegador)

internal fun ahoraJs(): Double = js("Date.now()")

internal fun anioDe(millis: Double): Int = js("new Date(millis).getFullYear()")

/** Mes de 1 a 12 (JavaScript cuenta de 0 a 11). */
internal fun mesDe(millis: Double): Int = js("new Date(millis).getMonth() + 1")

internal fun diaDe(millis: Double): Int = js("new Date(millis).getDate()")

internal fun horaDe(millis: Double): Int = js("new Date(millis).getHours()")

internal fun minutoDe(millis: Double): Int = js("new Date(millis).getMinutes()")

internal fun segundoDe(millis: Double): Int = js("new Date(millis).getSeconds()")

// ---------------------------------------------------------------- localStorage (se conserva al cerrar el navegador)

internal fun leerLocal(clave: String): String? = js("window.localStorage.getItem(clave)")

internal fun guardarLocal(clave: String, valor: String): Unit = js("window.localStorage.setItem(clave, valor)")

internal fun borrarLocal(clave: String): Unit = js("window.localStorage.removeItem(clave)")

// ---------------------------------------------------------------- sessionStorage (se borra al cerrar la pestaña)

internal fun leerDeSesion(clave: String): String? = js("window.sessionStorage.getItem(clave)")

internal fun guardarEnSesion(clave: String, valor: String): Unit = js("window.sessionStorage.setItem(clave, valor)")

internal fun borrarDeSesion(clave: String): Unit = js("window.sessionStorage.removeItem(clave)")

// ---------------------------------------------------------------- Descargas

/** Crea el archivo en memoria (Blob) y lo descarga con un enlace temporal. */
internal fun descargarArchivo(nombre: String, contenido: String, tipo: String): Unit = js(
    """{
    const archivo = new Blob([contenido], { type: tipo + ';charset=utf-8' });
    const enlace = document.createElement('a');
    enlace.href = URL.createObjectURL(archivo);
    enlace.download = nombre;
    document.body.appendChild(enlace);
    enlace.click();
    enlace.remove();
    setTimeout(() => URL.revokeObjectURL(enlace.href), 4000);
}"""
)

// ---------------------------------------------------------------- Video tutorial

/**
 * Muestra el video encima de la app (la app de Compose se dibuja en un canvas, así que el
 * reproductor es una capa HTML). Se cierra con el botón, con Esc o tocando fuera del video.
 */
internal fun mostrarVideo(url: String, portada: String, titulo: String, credito: String, alCerrar: () -> Unit): Unit = js(
    """{
    const anterior = document.getElementById('pg-video');
    if (anterior) anterior.remove();
    const capa = document.createElement('div');
    capa.id = 'pg-video';
    capa.style.cssText = 'position:fixed;inset:0;z-index:9999;background:rgba(8,6,20,.97);backdrop-filter:blur(8px);display:flex;flex-direction:column;align-items:center;justify-content:center;gap:14px;padding:16px;font-family:Inter,system-ui,sans-serif;';
    const barra = document.createElement('div');
    barra.style.cssText = 'display:flex;align-items:center;gap:16px;width:min(92vw,480px);';
    const nombre = document.createElement('div');
    nombre.textContent = titulo;
    nombre.style.cssText = 'flex:1;color:#fff;font-weight:700;font-size:18px;';
    const boton = document.createElement('button');
    boton.textContent = 'Cerrar';
    boton.style.cssText = 'background:#7c5cff;color:#fff;border:0;border-radius:999px;padding:10px 22px;font-size:15px;font-weight:700;cursor:pointer;';
    barra.appendChild(nombre);
    barra.appendChild(boton);
    const video = document.createElement('video');
    video.src = url;
    if (portada) video.poster = portada;
    video.controls = true;
    video.autoplay = true;
    video.playsInline = true;
    video.style.cssText = 'max-height:78vh;max-width:92vw;border-radius:18px;background:#000;box-shadow:0 18px 50px rgba(0,0,0,.55);';
    const pie = document.createElement('div');
    pie.textContent = credito;
    pie.style.cssText = 'color:#b9b3d6;font-size:13px;';
    capa.appendChild(barra);
    capa.appendChild(video);
    if (credito) capa.appendChild(pie);
    let cerrado = false;
    const tecla = (e) => { if (e.key === 'Escape') cerrar(); };
    const cerrar = () => {
        if (cerrado) return;
        cerrado = true;
        video.pause();
        capa.remove();
        document.removeEventListener('keydown', tecla);
        alCerrar();
    };
    boton.onclick = cerrar;
    capa.onclick = (e) => { if (e.target === capa) cerrar(); };
    document.addEventListener('keydown', tecla);
    document.body.appendChild(capa);
}"""
)

/** Quita el video si la pantalla se cierra mientras se reproduce. */
internal fun quitarVideo(): Unit = js(
    """{
    const capa = document.getElementById('pg-video');
    if (capa) { const v = capa.querySelector('video'); if (v) v.pause(); capa.remove(); }
}"""
)
