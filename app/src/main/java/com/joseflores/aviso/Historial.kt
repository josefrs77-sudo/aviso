package com.joseflores.aviso

/**
 * Una notificación guardada: exactamente la frase que la app dijo, con su hora.
 *
 * Se guarda la frase entera y no los pedazos porque el historial tiene que decir
 * lo mismo que se oyó: si en pantalla dijera otra cosa, no serviría para
 * recordar qué sonó.
 */
data class AvisoGuardado(
    val hora: Long,
    val paquete: String,
    val app: String,
    val frase: String
)

/** Cuántas notificaciones se guardan como mucho. */
const val TOPE_HISTORIAL = 100

/** Cuánto dura cada una: pasado un día, se cae sola. */
const val VENTANA_HISTORIAL_MS = 24L * 60L * 60L * 1000L

/** Cuánto texto se guarda de cada frase. */
const val TOPE_FRASE_HISTORIAL = 200

/**
 * Si el texto parece un código de verificación. Esos no se guardan nunca, ni en
 * el historial ni en ningún otro lado, y tampoco se muestran.
 *
 * Dos señales, las dos de la vida real: un número de 4 a 8 dígitos él solo (que
 * es como llegan casi todos), o la palabra código junto a dígitos.
 */
fun esCodigoDeVerificacion(texto: String): Boolean {
    val limpio = texto.trim()
    if (limpio.isEmpty()) return false

    fun esNumeroCorto(t: String): Boolean {
        val sinAdornos = t.filter { !it.isWhitespace() && it != '-' && it != '.' }
        return sinAdornos.length in 4..8 && sinAdornos.all { it.isDigit() }
    }

    if (esNumeroCorto(limpio)) return true
    // El cuerpo del mensaje cuenta igual: "WhatsApp, 528721202357: 482913" es un
    // código aunque delante vaya el nombre de la app y el número.
    val cuerpo = limpio.substringAfterLast(": ", "")
    if (cuerpo.isNotBlank() && esNumeroCorto(cuerpo)) return true

    val minusculas = limpio.lowercase()
    val hablaDeCodigo = listOf(
        "codigo", "código", "code", "verificacion", "verificación", "otp"
    ).any { minusculas.contains(it) }
    return hablaDeCodigo && limpio.count { it.isDigit() } >= 4
}

/** El historial guardado, de la más nueva a la más vieja. */
fun leerHistorial(texto: String): List<AvisoGuardado> {
    if (texto.isBlank()) return emptyList()
    val lista = ArrayList<AvisoGuardado>()
    for (linea in texto.split("\n")) {
        if (linea.isBlank()) continue
        val partes = linea.split("\t")
        if (partes.size < 4) continue
        val hora = partes[0].toLongOrNull() ?: continue
        lista.add(
            AvisoGuardado(
                hora = hora,
                paquete = partes[1],
                app = partes[2],
                frase = partes.drop(3).joinToString("\t")
            )
        )
    }
    return lista
}

/**
 * Escribe el historial ya podado: se cae lo que pasó de un día y, si hay más de
 * [TOPE_HISTORIAL], se caen las más viejas una por una. Nunca se borra todo.
 */
fun escribirHistorial(lista: List<AvisoGuardado>, ahora: Long): String {
    val vivas = lista
        .filter { ahora - it.hora < VENTANA_HISTORIAL_MS }
        .sortedByDescending { it.hora }
        .take(TOPE_HISTORIAL)
    return vivas.joinToString("\n") { a ->
        a.hora.toString() + "\t" + a.paquete + "\t" + a.app + "\t" + a.frase
    }
}

/**
 * Agrega un aviso al principio del historial. Devuelve el historial ya escrito, o
 * el mismo de antes si ese aviso no se debe guardar.
 */
fun agregarAlHistorial(
    textoActual: String,
    aviso: AvisoGuardado,
    ahora: Long
): String {
    val frase = recortarAviso(limpiarTexto(aviso.frase), TOPE_FRASE_HISTORIAL)
    if (frase.isBlank()) return textoActual
    if (esCodigoDeVerificacion(frase)) return textoActual
    val lista = ArrayList<AvisoGuardado>()
    lista.add(aviso.copy(frase = frase))
    lista.addAll(leerHistorial(textoActual))
    return escribirHistorial(lista, ahora)
}

/** "14:08. WhatsApp, grupo Familia, Carlos: ya voy" */
fun textoDeUnAviso(a: AvisoGuardado): String {
    val hora = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
        .format(java.util.Date(a.hora))
    return "$hora. ${a.frase}"
}

/** Una app con algo guardado, para poder borrar solo lo suyo. */
data class AppDelHistorial(val paquete: String, val app: String, val cuantos: Int)

/** Las apps que tienen algo guardado, la que más tiene primero. */
fun appsDelHistorial(lista: List<AvisoGuardado>): List<AppDelHistorial> =
    lista.groupBy { it.paquete }
        .map { (paquete, avisos) ->
            AppDelHistorial(paquete, avisos.first().app, avisos.size)
        }
        .sortedByDescending { it.cuantos }

/** Borra las de una app y deja las demás. */
fun borrarDelHistorial(textoActual: String, paquete: String, ahora: Long): String =
    escribirHistorial(leerHistorial(textoActual).filter { it.paquete != paquete }, ahora)
