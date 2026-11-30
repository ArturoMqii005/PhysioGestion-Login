package com.terapid.physiogestion.plataforma

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.writeToFile

/**
 * iOS: lo guarda en Documents. Con UIFileSharingEnabled y LSSupportsOpeningDocumentsInPlace
 * (Info.plist) esa carpeta aparece en la app Archivos › En mi iPhone › PhysioGestion.
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
actual suspend fun exportarArchivo(nombre: String, contenido: String, tipoMime: String): String {
    val documentos = NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).first() as String
    val ruta = "$documentos/$nombre"
    val ok = NSString.create(string = contenido).writeToFile(ruta, atomically = true, encoding = NSUTF8StringEncoding, error = null)
    return if (ok) "Se guardó en la app Archivos › En mi iPhone › PhysioGestion › $nombre." else "No se pudo guardar el archivo."
}
