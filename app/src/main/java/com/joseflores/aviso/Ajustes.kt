package com.joseflores.aviso

import android.content.Context

/** Todo lo que el usuario puede cambiar, en un solo objeto inmutable. */
data class Ajustes(
    val activo: Boolean = false,
    val prefijo: String = "Llamada entrante de",
    val queLeer: Int = LEER_NOMBRE_Y_NUMERO,
    val repeticiones: Int = 2,
    val diagnostico: String = "",
    val diagnosticoHora: Long = 0L,
    val ultimoNombre: String = "",
    val ultimoNumero: String = "",
    val ultimasRepeticiones: Int = 0,
    // Encendido a propósito en esta version: es lo que hace util la prueba en el
    // telefono, porque sin el texto crudo no se sabe que muestra la pantalla de
    // llamada cuando algo falla.
    // PENDIENTE PARA CUANDO SE COMPARTA CON OTROS USUARIOS CIEGOS: dejarlo en
    // false, y que cada quien lo encienda si lo necesita.
    val textoCrudo: Boolean = true,
    // La voz: con qué motor, con qué voz, y a qué velocidad y tono. El 50 es la
    // voz normal del motor, como en Tictac.
    val motor: String = "",
    val voz: String = "",
    val velocidad: Int = 50,
    val tono: Int = 50,
    // Por dónde sale la voz: notificaciones, timbre, multimedia o alarma.
    val canal: Int = CANAL_NOTIFICACIONES,
    // Lo último que se vio, para el diagnóstico: solo paquete, clase y hora.
    val ventanaPaquete: String = "",
    val ventanaClase: String = "",
    val ventanaHora: Long = 0L,
    val ventanaEsCandidata: Boolean = false,
    val origenNombre: String = "",
    val motivoNombre: String = "",
    val estadoLlamada: String = "",
    val ventanasAbiertas: String = "",
    val motivoDescarte: String = "",
    // Las lecturas de la última llamada, con su hora y lo que se eligió en cada
    // una, y los últimos cambios de estado de llamada.
    val lecturas: String = "",
    val transiciones: String = "",
    val servicioConectado: Long = 0L,
    // Las notificaciones: el interruptor propio, cuándo hablar, las apps que
    // alguna vez avisaron, las que él desmarcó, y lo último que se dijo.
    val avisosActivos: Boolean = false,
    val cuandoHablar: Int = CUANDO_PANTALLA_APAGADA_SIN_LLAMADA,
    val appsVistas: String = "",
    val appsSinAviso: String = "",
    val memoriaAvisos: String = "",
    // El historial: las últimas notificaciones que la app alcanzó a decir, para
    // poder consultarlas. Viene APAGADO de fábrica, como el historial del propio
    // Android: el usuario lo enciende si lo quiere. Dura un día, tiene tope, y se
    // borra desde su propia pantalla.
    val historialActivo: Boolean = false,
    val historial: String = "",
    val motivoNotificacion: String = "",
    // La voz de las notificaciones: por defecto es la misma de Llamadas. Si se
    // elige una propia, estos cuatro valores mandan solo en los avisos.
    val vozPropia: Boolean = false,
    val motorAvisos: String = "",
    val vozAvisos: String = "",
    val velocidadAvisos: Int = 50,
    val tonoAvisos: Int = 50,
    // Desde cuándo está conectado el servicio de notificaciones, para el
    // diagnóstico. Se separa del de accesibilidad: son dos cosas distintas.
    val servicioNotificaciones: Long = 0L
)

/** Guarda y lee los ajustes en el teléfono. */
class AlmacenAjustes(context: Context) {

    private val preferencias =
        context.applicationContext.getSharedPreferences("aviso", Context.MODE_PRIVATE)

    fun leer(): Ajustes = Ajustes(
        activo = preferencias.getBoolean("activo", false),
        prefijo = preferencias.getString("prefijo", "Llamada entrante de") ?: "Llamada entrante de",
        queLeer = preferencias.getInt("queLeer", LEER_NOMBRE_Y_NUMERO),
        repeticiones = preferencias.getInt("repeticiones", 2),
        diagnostico = preferencias.getString("diagnostico", "") ?: "",
        diagnosticoHora = preferencias.getLong("diagnosticoHora", 0L),
        ultimoNombre = preferencias.getString("ultimoNombre", "") ?: "",
        ultimoNumero = preferencias.getString("ultimoNumero", "") ?: "",
        ultimasRepeticiones = preferencias.getInt("ultimasRepeticiones", 0),
        // Mismo pendiente que arriba: al compartir la app, el defecto pasa a false.
        textoCrudo = preferencias.getBoolean("textoCrudo", true),
        motor = preferencias.getString("motor", "") ?: "",
        voz = preferencias.getString("voz", "") ?: "",
        velocidad = preferencias.getInt("velocidad", 50),
        tono = preferencias.getInt("tono", 50),
        canal = preferencias.getInt("canal", CANAL_NOTIFICACIONES),
        ventanaPaquete = preferencias.getString("ventanaPaquete", "") ?: "",
        ventanaClase = preferencias.getString("ventanaClase", "") ?: "",
        ventanaHora = preferencias.getLong("ventanaHora", 0L),
        ventanaEsCandidata = preferencias.getBoolean("ventanaEsCandidata", false),
        origenNombre = preferencias.getString("origenNombre", "") ?: "",
        motivoNombre = preferencias.getString("motivoNombre", "") ?: "",
        estadoLlamada = preferencias.getString("estadoLlamada", "") ?: "",
        ventanasAbiertas = preferencias.getString("ventanasAbiertas", "") ?: "",
        motivoDescarte = preferencias.getString("motivoDescarte", "") ?: "",
        lecturas = preferencias.getString("lecturas", "") ?: "",
        transiciones = preferencias.getString("transiciones", "") ?: "",
        servicioConectado = preferencias.getLong("servicioConectado", 0L),
        avisosActivos = preferencias.getBoolean("avisosActivos", false),
        cuandoHablar = preferencias.getInt(
            "cuandoHablar",
            CUANDO_PANTALLA_APAGADA_SIN_LLAMADA
        ),
        appsVistas = preferencias.getString("appsVistas", "") ?: "",
        appsSinAviso = preferencias.getString("appsSinAviso", "") ?: "",
        memoriaAvisos = preferencias.getString("memoriaAvisos", "") ?: "",
        historialActivo = preferencias.getBoolean("historialActivo", false),
        historial = preferencias.getString("historial", "") ?: "",
        motivoNotificacion = preferencias.getString("motivoNotificacion", "") ?: "",
        vozPropia = preferencias.getBoolean("vozPropia", false),
        motorAvisos = preferencias.getString("motorAvisos", "") ?: "",
        vozAvisos = preferencias.getString("vozAvisos", "") ?: "",
        velocidadAvisos = preferencias.getInt("velocidadAvisos", 50),
        tonoAvisos = preferencias.getInt("tonoAvisos", 50),
        servicioNotificaciones = preferencias.getLong("servicioNotificaciones", 0L)
    )

    /**
     * Cada ajuste se guarda por separado, no el objeto entero: así un toque en
     * la pantalla no pisa lo que el servicio escribió mientras tanto (el
     * diagnóstico, por ejemplo).
     */
    fun guardarActivo(valor: Boolean) {
        preferencias.edit().putBoolean("activo", valor).apply()
    }

    fun guardarPrefijo(valor: String) {
        preferencias.edit().putString("prefijo", valor).apply()
    }

    fun guardarQueLeer(valor: Int) {
        preferencias.edit().putInt("queLeer", valor).apply()
    }

    fun guardarVeces(valor: Int) {
        preferencias.edit().putInt("repeticiones", valor).apply()
    }

    fun guardarTextoCrudo(valor: Boolean) {
        preferencias.edit().putBoolean("textoCrudo", valor).apply()
    }

    fun guardarMotor(valor: String) {
        preferencias.edit().putString("motor", valor).apply()
    }

    fun guardarVoz(valor: String) {
        preferencias.edit().putString("voz", valor).apply()
    }

    fun guardarVelocidad(valor: Int) {
        preferencias.edit().putInt("velocidad", valor).apply()
    }

    fun guardarTono(valor: Int) {
        preferencias.edit().putInt("tono", valor).apply()
    }

    fun guardarCanal(valor: Int) {
        preferencias.edit().putInt("canal", valor).apply()
    }

    /** Vuelve la voz a la del teléfono, sin tocar nada más. */
    fun restablecerVoz() {
        preferencias.edit()
            .putString("motor", "")
            .putString("voz", "")
            .putInt("velocidad", 50)
            .putInt("tono", 50)
            .apply()
    }

    /** Lo último que la app alcanzó a leer de la pantalla de la llamada. */
    fun guardarDiagnostico(
        texto: String,
        nombre: String? = null,
        numero: String? = null,
        origen: String = "",
        motivo: String = ""
    ) {
        preferencias.edit()
            .putString("diagnostico", recortarDiagnostico(texto))
            .putLong("diagnosticoHora", System.currentTimeMillis())
            .putString("ultimoNombre", nombre ?: "")
            .putString("ultimoNumero", numero ?: "")
            .putString("origenNombre", origen)
            .putString("motivoNombre", motivo)
            .putInt("ultimasRepeticiones", 0)
            .putString("motivoDescarte", "")
            .apply()
    }

    /** El último cambio de ventana visto. Solo paquete, clase y hora. */
    fun guardarVentana(paquete: String, clase: String, esCandidata: Boolean) {
        preferencias.edit()
            .putString("ventanaPaquete", paquete)
            .putString("ventanaClase", clase)
            .putLong("ventanaHora", System.currentTimeMillis())
            .putBoolean("ventanaEsCandidata", esCandidata)
            .apply()
    }

    /** Las ventanas que estaban abiertas cuando se buscó la de la llamada. */
    fun guardarVentanas(texto: String) {
        preferencias.edit()
            .putString("ventanasAbiertas", texto.take(600))
            .apply()
    }

    /** Por qué no se anunció la última ventana que parecía de llamada. */
    fun guardarMotivo(motivo: String) {
        val hora = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date())
        preferencias.edit()
            .putString("motivoDescarte", "$hora $motivo")
            .apply()
    }

    /**
     * El estado de llamada que reportó el teléfono, con su hora. Se guardan los
     * últimos tres cambios: el de ahora y los dos anteriores, para saber si la
     * llamada sonó, se contestó o se perdió, y en qué orden.
     */
    fun guardarEstadoLlamada(estado: String) {
        val hora = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date())
        val ultima = preferencias.getString("estadoLlamada", "") ?: ""
        // El teléfono repite el mismo estado varias veces; se guarda una sola.
        if (ultima.endsWith(estado)) return
        val antes = preferencias.getString("transiciones", "") ?: ""
        val lineas = ArrayList(antes.split("\n").filter { it.isNotBlank() })
        lineas.add("$hora $estado")
        while (lineas.size > 3) lineas.removeAt(0)
        preferencias.edit()
            .putString("estadoLlamada", "$hora $estado")
            .putString("transiciones", lineas.joinToString("\n"))
            .apply()
    }

    /** Las lecturas de la última llamada, cada una con su hora. */
    fun guardarLecturas(texto: String) {
        preferencias.edit()
            .putString("lecturas", recortarDiagnostico(texto, 600))
            .apply()
    }

    /** Que el servicio de accesibilidad está vivo desde esta hora. */
    fun guardarServicioConectado() {
        preferencias.edit()
            .putLong("servicioConectado", System.currentTimeMillis())
            .apply()
    }

    /** Borra todo lo que se guardó de la última llamada. */
    fun borrarDiagnostico() {
        preferencias.edit()
            .putString("diagnostico", "")
            .putLong("diagnosticoHora", 0L)
            .putString("ultimoNombre", "")
            .putString("ultimoNumero", "")
            .putInt("ultimasRepeticiones", 0)
            .putString("ventanaPaquete", "")
            .putString("ventanaClase", "")
            .putLong("ventanaHora", 0L)
            .putBoolean("ventanaEsCandidata", false)
            .putString("origenNombre", "")
            .putString("motivoNombre", "")
            .putString("estadoLlamada", "")
            .putString("ventanasAbiertas", "")
            .putString("motivoDescarte", "")
            .putString("lecturas", "")
            .putString("transiciones", "")
            .apply()
    }

    /** Cuántas veces se dijo el aviso en la última llamada. */
    fun guardarRepeticiones(cuantas: Int) {
        preferencias.edit()
            .putInt("ultimasRepeticiones", cuantas)
            .apply()
    }

    // ------------------------------------------------------- notificaciones ---

    fun guardarAvisosActivos(valor: Boolean) {
        preferencias.edit().putBoolean("avisosActivos", valor).apply()
    }

    fun guardarCuandoHablar(valor: Int) {
        preferencias.edit().putInt("cuandoHablar", valor).apply()
    }

    fun guardarAppsVistas(valor: String) {
        preferencias.edit().putString("appsVistas", valor).apply()
    }

    /**
     * Apunta que [paquete] avisó a esta hora. Se guarda aunque la app esté
     * desmarcada: el renglón tiene que seguir ahí para poder volver a marcarlo.
     */
    fun guardarAppVista(paquete: String, hora: Long) {
        if (paquete.isBlank()) return
        val vistas = leerAppsVistas(preferencias.getString("appsVistas", "") ?: "").toMutableMap()
        vistas[paquete] = hora
        preferencias.edit().putString("appsVistas", escribirAppsVistas(vistas)).apply()
    }

    fun guardarAppsSinAviso(valor: String) {
        preferencias.edit().putString("appsSinAviso", valor).apply()
    }

    /** Marca o desmarca una app. Desmarcada quiere decir que no se avisa de ella. */
    fun guardarSinAviso(paquete: String, sinAviso: Boolean) {
        if (paquete.isBlank()) return
        val cuales = leerSilenciadas(preferencias.getString("appsSinAviso", "") ?: "").toMutableSet()
        if (sinAviso) cuales.add(paquete) else cuales.remove(paquete)
        preferencias.edit().putString("appsSinAviso", escribirSilenciadas(cuales)).apply()
    }

    fun guardarMemoriaAvisos(valor: String) {
        preferencias.edit().putString("memoriaAvisos", valor).apply()
    }

    /** El historial completo, ya podado por quien lo escribe. */
    fun guardarHistorial(valor: String) {
        preferencias.edit().putString("historial", valor).apply()
    }

    fun guardarHistorialActivo(valor: Boolean) {
        preferencias.edit().putBoolean("historialActivo", valor).apply()
    }

    /** Por qué no se dijo la última notificación. Nunca guarda su contenido. */
    fun guardarMotivoNotificacion(motivo: String) {
        val hora = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date())
        preferencias.edit()
            .putString("motivoNotificacion", "$hora $motivo")
            .apply()
    }

    // ------------------------------------------------- voz de los avisos ---

    fun guardarVozPropia(valor: Boolean) {
        preferencias.edit().putBoolean("vozPropia", valor).apply()
    }

    fun guardarMotorAvisos(valor: String) {
        preferencias.edit().putString("motorAvisos", valor).apply()
    }

    fun guardarVozAvisos(valor: String) {
        preferencias.edit().putString("vozAvisos", valor).apply()
    }

    fun guardarVelocidadAvisos(valor: Int) {
        preferencias.edit().putInt("velocidadAvisos", valor).apply()
    }

    fun guardarTonoAvisos(valor: Int) {
        preferencias.edit().putInt("tonoAvisos", valor).apply()
    }

    fun guardarServicioNotificaciones() {
        preferencias.edit()
            .putLong("servicioNotificaciones", System.currentTimeMillis())
            .apply()
    }

    fun borrarServicioNotificaciones() {
        preferencias.edit().putLong("servicioNotificaciones", 0L).apply()
    }

    /** Borra lo que se recuerda de cada notificación y el último motivo. */
    fun borrarNotificaciones() {
        preferencias.edit()
            .putString("historial", "")
            .putString("memoriaAvisos", "")
            .putString("motivoNotificacion", "")
            .apply()
    }
}
