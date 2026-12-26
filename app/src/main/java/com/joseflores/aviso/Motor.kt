package com.joseflores.aviso

import android.content.Context
import android.content.Intent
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

    /** Un motor para la lista: su paquete y su nombre visible. */
    data class OpcionDeMotor(val paquete: String, val etiqueta: String)

    /** El paquete del motor de Google: el que responde en los Samsung. */
    const val MOTOR_DE_GOOGLE = "com.google.android.tts"

    /**
     * Los motores de voz instalados, con "El del sistema" primero.
     *
     * Es el mismo camino que usa Tictac: preguntarle al teléfono qué servicios
     * de voz hay, en vez de suponer. El del sistema es el que el teléfono tenga
     * puesto, que es el que usa el lector de pantalla.
     */
    fun motores(contexto: Context): List<OpcionDeMotor> {
        val salida = ArrayList<OpcionDeMotor>()
        salida.add(OpcionDeMotor("", "El del sistema"))
        val gestor = contexto.packageManager
        val intencion = Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE)
        val servicios = runCatching { gestor.queryIntentServices(intencion, 0) }
            .getOrDefault(emptyList())
        val instalados = servicios.mapNotNull { servicio ->
            val paquete = servicio.serviceInfo?.packageName ?: return@mapNotNull null
            val nombre = runCatching { servicio.loadLabel(gestor).toString() }
                .getOrDefault(paquete)
            OpcionDeMotor(paquete, nombre)
        }.distinctBy { it.paquete }.sortedBy { it.etiqueta.lowercase() }
        salida.addAll(instalados)
        return salida
    }

    /** El nombre visible de un motor por su paquete, o el paquete si no está. */
    fun nombreDeMotor(contexto: Context, paquete: String): String {
        if (paquete.isBlank()) return "el del sistema"
        return motores(contexto).firstOrNull { it.paquete == paquete }?.etiqueta ?: paquete
    }

    /**
     * Con qué motor contesta de verdad el teléfono cuando se le pide [motor].
     *
     * Devuelve el paquete del motor que responde, o null si no se pudo saber.
     * En un Samsung, pedir el motor de Samsung contesta Google, porque Samsung
     * solo presta sus voces a sus propias apps.
     */
    fun motorQueResponde(contexto: Context, motor: String, al: (String?) -> Unit) {
        abrir(contexto, motor) { instancia ->
            val real = instancia?.let { paqueteQueResponde(it) }
            if (real != null) {
                al(real)
            } else {
                val aqui = runCatching { instancia?.voices.orEmpty().map { it.name }.toSet() }
                    .getOrDefault(emptySet())
                compararConGoogle(contexto, aqui, al)
            }
        }
    }

    /** Respaldo: si contesta el mismo juego de voces que Google, es Google. */
    private fun compararConGoogle(contexto: Context, aqui: Set<String>, al: (String?) -> Unit) {
        if (aqui.isEmpty()) {
            al(null)
            return
        }
        abrir(contexto, MOTOR_DE_GOOGLE) { instancia ->
            val alla = runCatching { instancia?.voices.orEmpty().map { it.name }.toSet() }
                .getOrDefault(emptySet())
            al(if (alla.isNotEmpty() && alla == aqui) MOTOR_DE_GOOGLE else null)
        }
    }

    /** El nombre del motor que de verdad responde, para el renglón. */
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
