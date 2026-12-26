package com.joseflores.aviso

import android.content.Context
import android.media.AudioAttributes
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener

/**
 * La voz de la app.
 *
 * Hay dos canales: el de las llamadas y el de las notificaciones. Son dos
 * motores de voz separados porque José puede querer voces distintas para cada
 * cosa, y cambiar de motor en medio de un aviso dejaría al otro esperando. Si no
 * elige una voz propia para los avisos, los avisos usan el canal de llamadas tal
 * cual: un solo motor y un solo ajuste, como antes.
 *
 * Vive aquí y no en los servicios porque el motor de voz se abre una sola vez y
 * se queda listo: si se abriera en cada llamada, la primera palabra saldría
 * tarde. Quien lo enciende es el servicio en primer plano, que se arranca desde
 * la pantalla de la app.
 *
 * Los ajustes de la voz (motor, voz, velocidad, tono y canal) se aplican al motor
 * cada vez que se va a hablar. Cambiar de motor sí obliga a rehacer el motor de
 * voz; por eso se rehace al abrir la app y nunca en medio de una llamada.
 */
object Voz {

    private val llamadas = CanalDeVoz("llamadas")
    private val avisos = CanalDeVoz("avisos")

    /** Abre el motor de las llamadas, o lo rehace si cambió el motor elegido. */
    fun iniciar(contexto: Context, ajustes: Ajustes) {
        llamadas.iniciar(contexto, vozCompartida(ajustes), ajustes.canal)
    }

    /**
     * Abre el motor propio de los avisos, si hay uno. Si la voz de los avisos es
     * la de llamadas, no se abre nada: se usa el mismo motor.
     */
    fun iniciarAvisos(contexto: Context, ajustes: Ajustes) {
        if (!ajustes.vozPropia) return
        avisos.iniciar(
            contexto,
            vozDeAvisosQueSirve(ajustes, motorEstaEnElTelefono(contexto, ajustes)),
            ajustes.canal
        )
    }

    fun estaListo(): Boolean = llamadas.estaListo()

    /** Dice [texto] [veces] veces, o hasta que [sonando] diga que ya no suena. */
    fun hablar(
        queDecir: String,
        veces: Int,
        hastaTono: Boolean,
        sonando: () -> Boolean,
        alDecirCadaVez: (Int) -> Unit = {}
    ) {
        llamadas.hablar(queDecir, veces, hastaTono, sonando, alDecirCadaVez)
    }

    /**
     * Dice una notificación. Si José eligió una voz propia para los avisos se usa
     * esa; si no, la misma de las llamadas.
     */
    fun hablarAviso(contexto: Context, ajustes: Ajustes, texto: String) {
        // Solo se pregunta por el motor si de verdad hay una voz propia: en el
        // caso normal (heredar) no hace falta preguntarle nada al teléfono.
        val propia = ajustes.vozPropia && motorEstaEnElTelefono(contexto, ajustes)
        if (propia) {
            avisos.iniciar(contexto, vozDeAvisos(ajustes), ajustes.canal)
            avisos.hablar(texto, 1, false, { false })
        } else {
            // Hereda, o la voz elegida ya no está: la de llamadas, para no
            // quedarse mudo.
            llamadas.iniciar(contexto, vozCompartida(ajustes), ajustes.canal)
            llamadas.hablar(texto, 1, false, { false })
        }
    }

    fun detener() {
        llamadas.detener()
        avisos.detener()
    }

    /** Detiene solo los avisos, sin tocar la voz de las llamadas. */
    fun detenerAvisos() {
        avisos.detener()
    }

    /** Suelta el motor propio de los avisos cuando vuelve a heredar el de llamadas. */
    fun cerrarAvisos() {
        avisos.cerrar()
    }

    /** Si el motor elegido para los avisos está todavía en el teléfono. */
    fun motorEstaEnElTelefono(contexto: Context, ajustes: Ajustes): Boolean {
        val pedido = ajustes.motorAvisos
        if (pedido.isBlank()) return true
        return Motor.motores(contexto).any { it.paquete == pedido }
    }
}

/** Un motor de voz con su cola de avisos. */
private class CanalDeVoz(private val nombre: String) {

    private var motor: TextToSpeech? = null
    private var listo = false
    private val manejador = Handler(Looper.getMainLooper())

    /** El paquete del motor con el que se abrió la instancia de ahora. */
    private var motorPedido = ""

    /** Los ajustes de la última vez, para aplicarlos al hablar. */
    private var elegida: VozElegida? = null

    /** El canal de audio que eligió José: es el mismo para llamadas y avisos. */
    private var canalElegido: Int = CANAL_NOTIFICACIONES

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
    fun iniciar(contexto: Context, cual: VozElegida, canal: Int = CANAL_NOTIFICACIONES) {
        elegida = cual
        canalElegido = canal
        val pedido = cual.motor
        if (motor != null && pedido == motorPedido) {
            aplicar(cual)
            return
        }
        // Nunca se cambia de motor con la voz hablando: se deja para la próxima.
        if (motor != null && faltan > 0) {
            aplicar(cual)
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
        elegida?.let { aplicar(it) }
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
    private fun aplicar(a: VozElegida) {
        val canal = canalElegido
        val m = motor ?: return
        if (!listo) return
        runCatching { m.setSpeechRate(a.velocidad / 50f) }
        runCatching { m.setPitch(a.tono / 50f) }
        if (a.voz.isNotBlank()) {
            val elegidaVoz = runCatching { m.voices?.firstOrNull { it.name == a.voz } }.getOrNull()
            // Si la voz elegida ya no está (el motor se actualizó), se queda la
            // del motor y se sigue: nunca se deja de avisar por eso.
            if (elegidaVoz != null) runCatching { m.voice = elegidaVoz }
        }
        runCatching { m.setAudioAttributes(usoDeCanal(canal)) }
    }

    fun estaListo(): Boolean = listo

    fun hablar(
        queDecir: String,
        veces: Int,
        hastaTono: Boolean,
        sonando: () -> Boolean,
        alDecirCadaVez: (Int) -> Unit = {}
    ) {
        elegida?.let { aplicar(it) }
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

    fun cerrar() {
        detener()
        cerrarMotor()
        motorPedido = ""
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
        runCatching { motor?.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "aviso-$nombre-$g") }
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
