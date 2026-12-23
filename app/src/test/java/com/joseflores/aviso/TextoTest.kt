package com.joseflores.aviso

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextoTest {

    @Test
    fun elNumeroSeLeeEnGruposDeDos() {
        assertEquals("87 12 34 56 78", agruparNumero("8712345678"))
    }

    @Test
    fun elNumeroConLadaSeQuedaConElMasYElPaisJuntos() {
        assertEquals("+52 87 12 34 56 78", agruparNumero("+52 871 234 5678"))
    }

    @Test
    fun unNumeroCortoNoSeRompe() {
        assertEquals("9 11", agruparNumero("911"))
    }

    @Test
    fun lasEtiquetasDeBotonesNoSonNombres() {
        assertTrue(esEtiquetaDeBoton("Contestar"))
        assertTrue(esEtiquetaDeBoton("RECHAZAR"))
        assertTrue(esEtiquetaDeBoton("Recordar"))
    }

    @Test
    fun unNombreCualquieraNoEsEtiqueta() {
        assertEquals(false, esEtiquetaDeBoton("Juan Pérez"))
    }

    @Test
    fun nombreYNumeroVanJuntosCuandoSePidenLosDos() {
        assertEquals(
            "Llamada entrante de Juan, 87 12 34 56 78",
            armarAnuncio(LEER_NOMBRE_Y_NUMERO, "Llamada entrante de", "Juan", "87 12 34 56 78")
        )
    }

    @Test
    fun sinNombreCaeAlNumero() {
        assertEquals(
            "Llamada entrante de 87 12 34 56 78",
            armarAnuncio(LEER_NOMBRE, "Llamada entrante de", null, "87 12 34 56 78")
        )
    }

    @Test
    fun conSoloNumeroSeIgnoraElNombre() {
        assertEquals(
            "87 12 34 56 78",
            armarAnuncio(LEER_NUMERO, "", "Juan", "87 12 34 56 78")
        )
    }

    @Test
    fun sinNadaQueDecirDevuelveNada() {
        assertNull(armarAnuncio(LEER_NOMBRE_Y_NUMERO, "Llamada entrante de", null, null))
    }

    @Test
    fun lasRepeticionesDanLaVuelta() {
        assertEquals(2, siguienteRepeticiones(1))
        assertEquals(3, siguienteRepeticiones(2))
        assertEquals(5, siguienteRepeticiones(3))
        assertEquals(REPETIR_HASTA_EL_TONO, siguienteRepeticiones(5))
        assertEquals(1, siguienteRepeticiones(REPETIR_HASTA_EL_TONO))
    }
}
