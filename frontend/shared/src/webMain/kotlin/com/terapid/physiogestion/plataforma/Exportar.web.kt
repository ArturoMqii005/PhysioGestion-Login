package com.terapid.physiogestion.plataforma

/** Web: el navegador lo descarga como cualquier archivo (va a la carpeta Descargas). */
actual suspend fun exportarArchivo(nombre: String, contenido: String, tipoMime: String): String {
    descargarArchivo(nombre, contenido, tipoMime)
    return "Se descargó $nombre. Ábrelo con Excel o Google Sheets."
}
