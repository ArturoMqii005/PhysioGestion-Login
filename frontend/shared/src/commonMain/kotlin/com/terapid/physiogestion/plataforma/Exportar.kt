package com.terapid.physiogestion.plataforma

/**
 * Guarda o comparte un archivo de texto que generó la app (el historial en CSV).
 * Cada plataforma lo hace a su manera y devuelve qué pasó, para mostrarlo tal cual:
 *  - Android: abre «Compartir» para guardarlo en Drive o Archivos, o mandarlo por correo o WhatsApp.
 *  - Web: el navegador lo descarga (carpeta Descargas).
 *  - Escritorio: lo guarda en la carpeta Descargas del usuario.
 *  - iOS: lo guarda en la app Archivos › En mi iPhone › PhysioGestion.
 */
expect suspend fun exportarArchivo(nombre: String, contenido: String, tipoMime: String): String

/** Excel solo respeta los acentos de un CSV en UTF-8 si empieza con la marca BOM. */
fun conMarcaUtf8(texto: String): String = if (texto.startsWith('﻿')) texto else "﻿$texto"
