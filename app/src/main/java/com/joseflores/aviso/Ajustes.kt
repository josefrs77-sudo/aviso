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
    // Lo último que se vio, para el diagnóstico: solo paquete, clase y hora.
    val ventanaPaquete: String = "",
    val ventanaClase: String = "",
    val ventanaHora: Long = 0L,
    val ventanaEsCandidata: Boolean = false,
    val origenNombre: String = "",
    val estadoLlamada: String = "",
    val ventanasAbiertas: String = "",
    val motivoDescarte: String = "",
    val servicioConectado: Long = 0L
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
        ventanaPaquete = preferencias.getString("ventanaPaquete", "") ?: "",
        ventanaClase = preferencias.getString("ventanaClase", "") ?: "",
        ventanaHora = preferencias.getLong("ventanaHora", 0L),
        ventanaEsCandidata = preferencias.getBoolean("ventanaEsCandidata", false),
        origenNombre = preferencias.getString("origenNombre", "") ?: "",
        estadoLlamada = preferencias.getString("estadoLlamada", "") ?: "",
        ventanasAbiertas = preferencias.getString("ventanasAbiertas", "") ?: "",
        motivoDescarte = preferencias.getString("motivoDescarte", "") ?: "",
        servicioConectado = preferencias.getLong("servicioConectado", 0L)
    )

    fun guardar(a: Ajustes) {
        preferencias.edit()
            .putBoolean("activo", a.activo)
            .putString("prefijo", a.prefijo)
            .putInt("queLeer", a.queLeer)
            .putInt("repeticiones", a.repeticiones)
            .putString("diagnostico", a.diagnostico)
            .putLong("diagnosticoHora", a.diagnosticoHora)
            .putString("ultimoNombre", a.ultimoNombre)
            .putString("ultimoNumero", a.ultimoNumero)
            .putInt("ultimasRepeticiones", a.ultimasRepeticiones)
            .putBoolean("textoCrudo", a.textoCrudo)
            .putString("ventanaPaquete", a.ventanaPaquete)
            .putString("ventanaClase", a.ventanaClase)
            .putLong("ventanaHora", a.ventanaHora)
            .putBoolean("ventanaEsCandidata", a.ventanaEsCandidata)
            .putString("origenNombre", a.origenNombre)
            .putString("estadoLlamada", a.estadoLlamada)
            .putString("ventanasAbiertas", a.ventanasAbiertas)
            .putString("motivoDescarte", a.motivoDescarte)
            .putLong("servicioConectado", a.servicioConectado)
            .apply()
    }

    /** Lo último que la app alcanzó a leer de la pantalla de la llamada. */
    fun guardarDiagnostico(
        texto: String,
        nombre: String? = null,
        numero: String? = null,
        origen: String = ""
    ) {
        preferencias.edit()
            .putString("diagnostico", texto.take(400))
            .putLong("diagnosticoHora", System.currentTimeMillis())
            .putString("ultimoNombre", nombre ?: "")
            .putString("ultimoNumero", numero ?: "")
            .putString("origenNombre", origen)
            .putInt("ultimasRepeticiones", 0)
            .putString("ventanasAbiertas", "")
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
            .putString("ventanasAbiertas", texto.take(400))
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

    /** El último estado de llamada que reportó el teléfono, con su hora. */
    fun guardarEstadoLlamada(estado: String) {
        val hora = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date())
        preferencias.edit()
            .putString("estadoLlamada", "$hora $estado")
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
            .putString("estadoLlamada", "")
            .putString("ventanasAbiertas", "")
            .putString("motivoDescarte", "")
            .apply()
    }

    /** Cuántas veces se dijo el aviso en la última llamada. */
    fun guardarRepeticiones(cuantas: Int) {
        preferencias.edit()
            .putInt("ultimasRepeticiones", cuantas)
            .apply()
    }
}
