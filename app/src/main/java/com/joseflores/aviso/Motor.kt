package com.joseflores.aviso

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice

/**
 * El motor de voz del teléfono y sus voces.
 *
 * No se elige motor: se usa el del teléfono, igual que TalkBack. En un Samsung
 * eso quiere decir que responde el motor de Google, porque el de Samsung es
 * privado y no deja que otras apps lo usen. Aquí se averigua con qué motor quedó
 * conectada la instancia, en vez de suponerlo, y se le enseña al usuario lo que
 * de verdad responde.
 *
 * Las voces se filtran como las filtra TalkBack: fuera las que no están
 * descargadas y las que piden internet, para que todo funcione sin datos.
 */
object Motor {

    /** Una voz para la lista: su identificador y cómo se lee. */
    data class OpcionDeVoz(val id: String, val etiqueta: String)

    /** El nombre del motor que de verdad responde, para el renglón informativo. */
    fun nombreDelMotor(contexto: Context, motor: String, al: (String) -> Unit) {
        abrir(contexto, motor) { instancia ->
            val paquete = instancia?.let { paqueteQueResponde(it) } ?: motor
            val nombre = instancia?.let { nombreBonito(it, paquete) } ?: paquete
            al(nombre.ifBlank { "el del teléfono" })
        }
    }

    /** Las voces del motor, en español primero y las de más calidad arriba. */
    fun voces(contexto: Context, motor: String, al: (List<OpcionDeVoz>) -> Unit) {
        abrir(contexto, motor) { instancia ->
            val todas = runCatching { instancia?.voices.orEmpty().toList() }
                .getOrDefault(emptyList<Voice>())
            val utiles = todas.filter { voz ->
                val caracteristicas = runCatching { voz.features }.getOrNull().orEmpty()
                val instalada =
                    !caracteristicas.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
                val sinRed = !runCatching { voz.isNetworkConnectionRequired }.getOrDefault(false)
                instalada && sinRed
            }
            val enEspanol = utiles.filter { it.locale.language == "es" }
            val cuales = if (enEspanol.isNotEmpty()) enEspanol else utiles
            val lista = cuales
                .sortedWith(compareByDescending<Voice> { it.quality }.thenBy { it.name })
                .map {
                    OpcionDeVoz(
                        it.name,
                        "${it.locale.displayName}, ${calidadDe(it.quality)}, ${it.name}"
                    )
                }
            al(lista)
        }
    }

    /**
     * Abre un motor de voz solo para preguntarle cosas, y lo cierra al terminar.
     * Si no contesta en ocho segundos, se sigue sin él: la app nunca se queda
     * esperando a la voz.
     */
    private fun abrir(contexto: Context, motor: String, al: (TextToSpeech?) -> Unit) {
        val app = contexto.applicationContext
        val manejador = Handler(Looper.getMainLooper())
        var entregado = false
        var instancia: TextToSpeech? = null

        fun entregar(cual: TextToSpeech?) {
            if (entregado) return
            entregado = true
            al(cual)
            runCatching { cual?.shutdown() }
        }

        val oyente = TextToSpeech.OnInitListener { estado ->
            if (estado == TextToSpeech.SUCCESS) entregar(instancia) else entregar(null)
        }

        instancia = try {
            if (motor.isBlank()) {
                TextToSpeech(app, oyente)
            } else {
                TextToSpeech(app, oyente, motor)
            }
        } catch (e: Exception) {
            null
        }
        if (instancia == null) entregar(null)
        manejador.postDelayed({ entregar(null) }, 8000)
    }

    /**
     * El motor con el que de verdad quedó conectada la instancia. Es el mismo
     * camino que usa TalkBack: preguntarle a la plataforma en vez de suponer.
     */
    private fun paqueteQueResponde(instancia: TextToSpeech): String? = runCatching {
        val metodo = TextToSpeech::class.java.getMethod("getCurrentEngine")
        metodo.invoke(instancia) as? String
    }.getOrNull()

    /**
     * El nombre que el teléfono le da al motor, o su paquete si no lo tiene.
     * La lista de motores se pide a una instancia (así es la API), no a la clase.
     */
    private fun nombreBonito(instancia: TextToSpeech, paquete: String): String {
        if (paquete.isBlank()) return "el del teléfono"
        val motores = runCatching { instancia.engines }.getOrNull().orEmpty()
        val encontrado = motores.firstOrNull { it.name == paquete }
        return encontrado?.label?.takeIf { it.isNotBlank() } ?: paquete
    }

    private fun calidadDe(calidad: Int): String = when {
        calidad >= Voice.QUALITY_VERY_HIGH -> "calidad muy alta"
        calidad >= Voice.QUALITY_HIGH -> "calidad alta"
        calidad >= Voice.QUALITY_NORMAL -> "calidad normal"
        calidad >= Voice.QUALITY_LOW -> "calidad baja"
        else -> "calidad muy baja"
    }
}
