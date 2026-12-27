package com.joseflores.aviso

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El historial: qué se guarda, cuánto dura, cuándo se cae y qué no se guarda
 * nunca.
 */
class HistorialTest {

    private fun aviso(
        hora: Long,
        frase: String = "WhatsApp, Juan: ¿vienes?",
        paquete: String = "com.whatsapp",
        app: String = "WhatsApp"
    ) = AvisoGuardado(hora, paquete, app, frase)

    private val ahora = 1_000_000_000_000L

    @Test
    fun loQueSeGuardaSeVuelveALeerIgual() {
        val texto = agregarAlHistorial("", aviso(ahora - 1000), ahora)
        val leido = leerHistorial(texto)
        assertEquals(1, leido.size)
        assertEquals("WhatsApp", leido[0].app)
        assertEquals("com.whatsapp", leido[0].paquete)
        assertEquals("WhatsApp, Juan: ¿vienes?", leido[0].frase)
        assertEquals(ahora - 1000, leido[0].hora)
    }

    @Test
    fun loNuevoVaPrimero() {
        var texto = agregarAlHistorial("", aviso(ahora - 5000, "viejo"), ahora)
        texto = agregarAlHistorial(texto, aviso(ahora - 1000, "nuevo"), ahora)
        val leido = leerHistorial(texto)
        assertEquals(2, leido.size)
        assertEquals("nuevo", leido[0].frase)
        assertEquals("viejo", leido[1].frase)
    }

    @Test
    fun loQuePasoDeUnDiaSeCaeSolo() {
        var texto = agregarAlHistorial("", aviso(ahora - VENTANA_HISTORIAL_MS - 1, "muy viejo"), ahora)
        texto = agregarAlHistorial(texto, aviso(ahora - 1000, "de hoy"), ahora)
        val leido = leerHistorial(texto)
        assertEquals(1, leido.size)
        assertEquals("de hoy", leido[0].frase)
    }

    @Test
    fun alPasarElTopeSeCaenLasMasViejasUnaPorUna() {
        var texto = ""
        for (i in 1..(TOPE_HISTORIAL + 5)) {
            texto = agregarAlHistorial(texto, aviso(ahora - 100_000L + i, "aviso $i"), ahora)
        }
        val leido = leerHistorial(texto)
        assertEquals(TOPE_HISTORIAL, leido.size)
        // La más nueva se queda y las más viejas se fueron.
        assertEquals("aviso ${TOPE_HISTORIAL + 5}", leido[0].frase)
        assertFalse(leido.any { it.frase == "aviso 1" })
    }

    @Test
    fun unCodigoDeVerificacionNoSeGuarda() {
        val texto = agregarAlHistorial("", aviso(ahora - 1000, "482913"), ahora)
        assertEquals("", texto)
        assertEquals("", agregarAlHistorial("", aviso(ahora - 1000, "Tu código es 482913"), ahora))
        assertEquals("", agregarAlHistorial("", aviso(ahora - 1000, "WhatsApp: 482-913"), ahora))
    }

    @Test
    fun unMensajeNormalConNumerosSiSeGuarda() {
        val frase = "WhatsApp, Juan: nos vemos a las 7 en el 2024"
        val texto = agregarAlHistorial("", aviso(ahora - 1000, frase), ahora)
        assertEquals(1, leerHistorial(texto).size)
    }

    @Test
    fun laFraseSeRecortaAlTope() {
        val larga = "a".repeat(500)
        val texto = agregarAlHistorial("", aviso(ahora - 1000, larga), ahora)
        assertTrue(leerHistorial(texto)[0].frase.length <= TOPE_FRASE_HISTORIAL + 1)
    }

    @Test
    fun seBorraLoDeUnaAppYLoDemasSeQueda() {
        var texto = agregarAlHistorial("", aviso(ahora - 1000, "uno"), ahora)
        texto = agregarAlHistorial(
            texto,
            aviso(ahora - 900, "del banco", paquete = "com.banco", app = "Banco"),
            ahora
        )
        texto = borrarDelHistorial(texto, "com.whatsapp", ahora)
        val leido = leerHistorial(texto)
        assertEquals(1, leido.size)
        assertEquals("Banco", leido[0].app)
    }

    @Test
    fun lasAppsSeCuentanDeLaQueMasTieneALaQueMenos() {
        var texto = agregarAlHistorial("", aviso(ahora - 1000), ahora)
        texto = agregarAlHistorial(texto, aviso(ahora - 900), ahora)
        texto = agregarAlHistorial(
            texto,
            aviso(ahora - 800, paquete = "com.banco", app = "Banco"),
            ahora
        )
        val apps = appsDelHistorial(leerHistorial(texto))
        assertEquals(2, apps.size)
        assertEquals("WhatsApp", apps[0].app)
        assertEquals(2, apps[0].cuantos)
        assertEquals("Banco", apps[1].app)
    }

    @Test
    fun elRenglonLlevaLaHoraDelante() {
        val texto = textoDeUnAviso(aviso(ahora, "WhatsApp, Juan: hola"))
        assertTrue(texto.endsWith("WhatsApp, Juan: hola"))
        assertTrue(texto.contains("."))
    }

    @Test
    fun unHistorialVacioSeLeeVacio() {
        assertTrue(leerHistorial("").isEmpty())
        assertTrue(leerHistorial("   ").isEmpty())
    }
}
