package com.joseflores.aviso

import java.text.Normalizer

/** Que se lee de la llamada entrante. */
const val LEER_NOMBRE = 0
const val LEER_NOMBRE_Y_NUMERO = 1
const val LEER_NUMERO = 2

/** Valor de repeticiones que significa "hasta que termine el tono". */
const val REPETIR_HASTA_EL_TONO = 0

fun etiquetaQueLeer(valor: Int): String = when (valor) {
    LEER_NOMBRE -> "Nombre"
    LEER_NUMERO -> "Solo número"
    else -> "Nombre y número"
}

fun siguienteQueLeer(valor: Int): Int = when (valor) {
    LEER_NOMBRE -> LEER_NOMBRE_Y_NUMERO
    LEER_NOMBRE_Y_NUMERO -> LEER_NUMERO
    else -> LEER_NOMBRE
}

fun etiquetaRepeticiones(valor: Int): String = when {
    valor == REPETIR_HASTA_EL_TONO -> "Hasta que termine el tono"
    valor == 1 -> "1 vez"
    else -> "$valor veces"
}

fun siguienteRepeticiones(valor: Int): Int = when (valor) {
    1 -> 2
    2 -> 3
    3 -> 5
    5 -> REPETIR_HASTA_EL_TONO
    else -> 1
}

/**
 * El número en grupos de dos dígitos, para que la voz no lo lea de corrido.
 * Se queda el signo + y, si el número es más largo que diez dígitos, el resto
 * de adelante se dice junto como código de país.
 */
fun agruparNumero(bruto: String): String {
    val limpio = bruto.trim()
    if (limpio.isEmpty()) return ""
    val conMas = limpio.startsWith("+")
    val digitos = limpio.filter { it.isDigit() }
    if (digitos.isEmpty()) return limpio

    val pais = if (digitos.length > 10) digitos.length - 10 else 0
    val resto = digitos.substring(pais)
    val grupos = ArrayList<String>()
    var i = 0
    // Si el resto tiene un número impar de dígitos, el primero va solo y luego
    // van de dos en dos, para que la voz no lo lea de corrido.
    if (resto.length % 2 == 1) {
        grupos.add(resto.substring(0, 1))
        i = 1
    }
    while (i < resto.length) {
        grupos.add(resto.substring(i, minOf(i + 2, resto.length)))
        i += 2
    }

    val texto = StringBuilder()
    if (conMas) texto.append('+')
    if (pais > 0) {
        texto.append(digitos.substring(0, pais))
        texto.append(' ')
    }
    texto.append(grupos.joinToString(" "))
    return texto.toString()
}

fun pareceNumero(texto: String): Boolean = texto.count { it.isDigit() } >= 6

private val ETIQUETAS = setOf(
    "contestar", "responder", "rechazar", "colgar", "finalizar", "terminar",
    "recordar", "recordarme", "mensaje", "mensajes", "mensaje rapido",
    "videollamada", "videollamada de voz", "silenciar", "altavoz", "teclado",
    "anadir llamada", "en espera", "espera", "desliza", "desliza para contestar",
    "desliza para rechazar", "para contestar", "para rechazar", "llamada entrante",
    "llamada de", "perdida", "contacto", "movil", "telefono", "casa", "trabajo"
)

private fun normalizar(texto: String): String {
    val sinAcentos = Normalizer.normalize(texto.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
    return sinAcentos.trim().trimEnd('.', ':', '…').trim()
}

/** Textos que son botones o adornos de la pantalla, no el nombre ni el número. */
fun esEtiquetaDeBoton(texto: String): Boolean = normalizar(texto) in ETIQUETAS

/** Arma lo que se va a decir, según lo que el usuario eligió leer. */
fun armarAnuncio(queLeer: Int, prefijo: String, nombre: String?, numero: String?): String? {
    val nombreLimpio = nombre?.trim()?.takeIf { it.isNotEmpty() && it != numero }
    val valor = when (queLeer) {
        LEER_NOMBRE -> nombreLimpio ?: numero
        LEER_NUMERO -> numero ?: nombreLimpio
        else -> when {
            nombreLimpio != null && numero != null -> "$nombreLimpio, $numero"
            nombreLimpio != null -> nombreLimpio
            else -> numero
        }
    } ?: return null

    val inicio = prefijo.trim()
    return if (inicio.isEmpty()) valor else "$inicio $valor"
}
