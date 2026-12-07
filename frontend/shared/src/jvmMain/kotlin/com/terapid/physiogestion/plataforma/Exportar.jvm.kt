package com.terapid.physiogestion.plataforma

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Escritorio: lo guarda en la carpeta Descargas del usuario (o en su carpeta personal si no existe). */
actual suspend fun exportarArchivo(nombre: String, contenido: String, tipoMime: String): String = withContext(Dispatchers.IO) {
    val casa = File(System.getProperty("user.home"))
    val carpeta = listOf("Downloads", "Descargas").map { File(casa, it) }.firstOrNull { it.isDirectory } ?: casa
    val archivo = File(carpeta, nombre)
    archivo.writeText(contenido, Charsets.UTF_8)
    "Se guardó en ${archivo.absolutePath}"
}
