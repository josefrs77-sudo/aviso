package com.joseflores.aviso

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener

/**
 * La voz que dice la llamada.
 *
 * Vive aquí y no en el servicio de accesibilidad porque el motor de voz se abre
 * una sola vez y se queda listo: si se abriera en cada llamada, la primera
 * palabra saldría tarde. Quien la enciende es el servicio en primer plano, que
 * se arranca desde la pantalla de la app.
 */
object Voz {

    private var motor: TextToSpeech? = null
    private var listo = false
    private val manejador = Handler(Looper.getMainLooper())

    private var generacion = 0
    private var texto = ""
    private var faltan = 0
    private var hastaElTono = false
    private var sigueSonando: () -> Boolean = { false }
    private var dichas = 0
    private var pendiente = false
    private var alDecir: (Int) -> Unit = {}

    private val oyente = object : UtteranceProgressListener() {
        override fun onStart(id: String?) = Unit

        override fun onDone(id: String?) {
            val g = id?.substringAfterLast('-')?.toIntOrNull() ?: return
            manejador.post { siguiente(g) }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(id: String?) {
            val g = id?.substringAfterLast('-')?.toIntOrNull() ?: return
            manejador.post { siguiente(g) }
        }
    }

    fun iniciar(contexto: Context) {
        if (motor != null && listo) return
        val app = contexto.applicationContext
        motor = try {
            TextToSpeech(app) { estado ->
                listo = estado == TextToSpeech.SUCCESS
                if (listo) {
                    runCatching { motor?.setOnUtteranceProgressListener(oyente) }
                    // Si el aviso llegó antes de que el motor abriera, se dice
                    // ahora: es lo que pasa en la primera llamada.
                    manejador.post {
                        if (pendiente) {
                            pendiente = false
                            decir(generacion)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    fun estaListo(): Boolean = listo

    /** Dice [texto] [veces] veces, o hasta que [sonando] diga que ya no suena. */
    fun hablar(
        queDecir: String,
        veces: Int,
        hastaTono: Boolean,
        sonando: () -> Boolean,
        alDecirCadaVez: (Int) -> Unit = {}
    ) {
        generacion++
        texto = queDecir
        hastaElTono = hastaTono
        sigueSonando = sonando
        dichas = 0
        alDecir = alDecirCadaVez
        faltan = if (hastaTono) Int.MAX_VALUE else veces.coerceAtLeast(1)
        decir(generacion)
    }

    fun detener() {
        generacion++
        faltan = 0
        pendiente = false
        runCatching { motor?.stop() }
    }

    private fun decir(g: Int) {
        if (g != generacion) return
        if (!listo) {
            // El motor todavía no está listo. No se pierde el aviso: se dice en
            // cuanto abra.
            pendiente = true
            return
        }
        if (faltan <= 0) return
        faltan--
        dichas++
        alDecir(dichas)
        runCatching { motor?.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "aviso-$g") }
    }

    private fun siguiente(g: Int) {
        if (g != generacion) return
        if (hastaElTono) {
            if (!sigueSonando()) {
                detener()
                return
            }
        } else if (faltan <= 0) {
            return
        }
        decir(g)
    }
}
