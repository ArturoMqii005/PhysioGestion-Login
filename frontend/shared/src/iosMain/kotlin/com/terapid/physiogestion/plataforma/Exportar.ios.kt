package com.terapid.physiogestion.plataforma

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fputs

/**
 * iOS: lo guarda en Documents. Con UIFileSharingEnabled y LSSupportsOpeningDocumentsInPlace
 * (Info.plist) esa carpeta aparece en la app Archivos › En mi iPhone › PhysioGestion.
 * Se escribe con las funciones de C (el texto viaja en UTF-8).
 */
@OptIn(ExperimentalForeignApi::class)
actual suspend fun exportarArchivo(nombre: String, contenido: String, tipoMime: String): String {
    val documentos = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).first() as String
    val archivo = fopen("$documentos/$nombre", "w") ?: return "No se pudo guardar el archivo."
    try {
        fputs(contenido, archivo)
    } finally {
        fclose(archivo)
    }
    return "Se guardó en la app Archivos › En mi iPhone › PhysioGestion › $nombre."
}
