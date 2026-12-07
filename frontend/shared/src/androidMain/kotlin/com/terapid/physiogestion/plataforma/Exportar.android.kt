package com.terapid.physiogestion.plataforma

import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Android: escribe el archivo en la caché de la app y abre «Compartir». El archivo
 * se entrega con un permiso de lectura temporal (FileProvider), sin pedir acceso al
 * almacenamiento. El proveedor está declarado en el AndroidManifest de androidApp.
 */
actual suspend fun exportarArchivo(nombre: String, contenido: String, tipoMime: String): String {
    val contexto = ContextoAndroid.aplicacion
    val archivo = withContext(Dispatchers.IO) {
        val carpeta = File(contexto.cacheDir, "compartidos").apply { mkdirs() }
        File(carpeta, nombre).apply { writeText(contenido, Charsets.UTF_8) }
    }
    val uri = FileProvider.getUriForFile(contexto, contexto.packageName + ".archivos", archivo)
    val envio = Intent(Intent.ACTION_SEND)
        .setType(tipoMime)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .putExtra(Intent.EXTRA_SUBJECT, nombre)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    val selector = Intent.createChooser(envio, "Guardar o enviar el historial").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    withContext(Dispatchers.Main) { contexto.startActivity(selector) }
    return "Elige dónde guardarlo (Drive, Archivos) o a quién enviarlo."
}
