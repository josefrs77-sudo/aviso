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
    val ultimasRepeticiones: Int = 0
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
        ultimasRepeticiones = preferencias.getInt("ultimasRepeticiones", 0)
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
            .apply()
    }

    /** Lo último que la app alcanzó a leer de la pantalla de la llamada. */
    fun guardarDiagnostico(
        texto: String,
        nombre: String? = null,
        numero: String? = null
    ) {
        preferencias.edit()
            .putString("diagnostico", texto.take(400))
            .putLong("diagnosticoHora", System.currentTimeMillis())
            .putString("ultimoNombre", nombre ?: "")
            .putString("ultimoNumero", numero ?: "")
            .putInt("ultimasRepeticiones", 0)
            .apply()
    }

    /** Cuántas veces se dijo el aviso en la última llamada. */
    fun guardarRepeticiones(cuantas: Int) {
        preferencias.edit()
            .putInt("ultimasRepeticiones", cuantas)
            .apply()
    }
}
