package com.joseflores.aviso

import android.content.Context
import android.media.AudioAttributes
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
 *
 * Los ajustes de la voz (motor, voz, velocidad, tono y canal) se aplican al
 * motor cada vez que se va a hablar. Cambiar de motor sí obliga a rehacer el
 * motor de voz; por eso se rehace al abrir la app y nunca en medio de una
 * llamada.
 */
object Voz {

    private var motor: TextToSpeech? = null
    private var listo = false
    private val manejador = Handler(Looper.getMainLooper())

    /** El paquete del motor con el que se abrió la instancia de ahora. */
    private var motorPedido = ""

    /** Los ajustes de la última vez, para aplicarlos al hablar. */
    private var ajustes: Ajustes? = null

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

    /**
     * Abre el motor de voz si hace falta. Si se pide otro motor, se rehace: eso
     * solo debe pasar al abrir la app o al cambiar el ajuste, nunca a media
     * llamada.
     */
    fun iniciar(contexto: Context, ajustes: Ajustes) {
        this.ajustes = ajustes
        val pedido = ajustes.motor
        if (motor != null && pedido == motorPedido) {
            aplicar(ajustes)
            return
        }
        // Nunca se cambia de motor con la voz hablando: se deja para la próxima.
        if (motor != null && faltan > 0) {
            aplicar(ajustes)
            return
        }

        cerrarMotor()
        motorPedido = pedido
        val app = contexto.applicationContext
        motor = try {
            if (pedido.isBlank()) {
                TextToSpeech(app) { estado -> alAbrir(estado) }
            } else {
                TextToSpeech(app, { estado -> alAbrir(estado) }, pedido)
            }
        } catch (e: Exception) {
            null
        }
        if (motor == null) listo = false
    }

    private fun alAbrir(estado: Int) {
        listo = estado == TextToSpeech.SUCCESS
        if (!listo) return
        runCatching { motor?.setOnUtteranceProgressListener(oyente) }
        ajustes?.let { aplicar(it) }
        // Si el aviso llegó antes de que el motor abriera, se dice ahora: es lo
        // que pasa en la primera llamada.
        manejador.post {
            if (pendiente) {
                pendiente = false
                decir(generacion)
            }
        }
    }

    /** Aplica velocidad, tono, voz y canal. Se puede llamar sin miedo. */
    private fun aplicar(a: Ajustes) {
        val m = motor ?: return
        if (!listo) return
        runCatching { m.setSpeechRate(a.velocidad / 50f) }
        runCatching { m.setPitch(a.tono / 50f) }
        if (a.voz.isNotBlank()) {
            val elegida = runCatching { m.voices?.firstOrNull { it.name == a.voz } }.getOrNull()
            // Si la voz elegida ya no está (el motor se actualizó), se queda la
            // del motor y se sigue: nunca se deja de avisar por eso.
            if (elegida != null) runCatching { m.voice = elegida }
        }
        runCatching { m.setAudioAttributes(usoDeCanal(a.canal)) }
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
        ajustes?.let { aplicar(it) }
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

    private fun cerrarMotor() {
        runCatching { motor?.stop() }
        runCatching { motor?.shutdown() }
        motor = null
        listo = false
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

/** El uso de audio que le toca a cada canal. */
fun usoDeCanal(canal: Int): AudioAttributes {
    val uso = when (canal) {
        CANAL_TIMBRE -> AudioAttributes.USAGE_NOTIFICATION_RINGTONE
        CANAL_MULTIMEDIA -> AudioAttributes.USAGE_MEDIA
        CANAL_ALARMA -> AudioAttributes.USAGE_ALARM
        else -> AudioAttributes.USAGE_NOTIFICATION
    }
    return AudioAttributes.Builder()
        .setUsage(uso)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
}
