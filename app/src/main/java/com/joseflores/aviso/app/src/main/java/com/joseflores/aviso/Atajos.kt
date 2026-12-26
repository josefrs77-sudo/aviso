package com.joseflores.aviso

/**
 * Atajo para quedarse con los últimos elementos de un conjunto.
 *
 * La librería de Kotlin trae `takeLast` para listas y para texto, pero no para
 * conjuntos, y la memoria de lo último dicho se guarda en un mapa, cuyas
 * entradas son un conjunto. Esto lo resuelve sin tocar el resto del código.
 */
fun <T> Set<T>.takeLast(cuantos: Int): List<T> = toList().takeLast(cuantos)
