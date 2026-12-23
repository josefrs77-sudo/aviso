package com.joseflores.aviso

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.pm.PackageManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** El estado de la llamada, para saber cuándo deja de sonar. */
object EstadoLlamada {
    @Volatile
    var estado: Int = TelephonyManager.CALL_STATE_IDLE
}

/**
 * Lee la pantalla de la llamada entrante.
 *
 * No pide el papel de identificador de llamadas ni permisos de registro de
 * llamadas: el nombre y el número ya están escritos en la pantalla que Samsung
 * muestra al sonar, y un servicio de accesibilidad los puede leer como lee
 * cualquier otra pantalla.
 */
class ServicioLlamadas : AccessibilityService() {

    private var telefono: TelephonyManager? = null
    private var oyente: PhoneStateListener? = null
    private var anunciada = false

    @Suppress("DEPRECATION")
    override fun onServiceConnected() {
        super.onServiceConnected()
        EstadoLlamada.estado = TelephonyManager.CALL_STATE_IDLE
        val gestor = getSystemService(TelephonyManager::class.java)
        telefono = gestor
        val escucha = object : PhoneStateListener() {
            override fun onCallStateChanged(estado: Int, numero: String?) {
                EstadoLlamada.estado = estado
                if (estado != TelephonyManager.CALL_STATE_RINGING) {
                    anunciada = false
                    Voz.detener()
                }
            }
        }
        oyente = escucha
        runCatching {
            gestor?.listen(escucha, PhoneStateListener.LISTEN_CALL_STATE)
        }
    }

    override fun onDestroy() {
        @Suppress("DEPRECATION")
        runCatching {
            oyente?.let { telefono?.listen(it, PhoneStateListener.LISTEN_NONE) }
        }
        super.onDestroy()
    }

    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(evento: AccessibilityEvent?) {
        val e = evento ?: return
        val paquete = e.packageName?.toString() ?: return
        if (paquete == packageName) return

        val clase = e.className?.toString() ?: ""
        if (!parecePantallaDeLlamada(paquete, clase)) return

        // Si sabemos que el teléfono no está sonando, no hay nada que anunciar.
        val tenemosEstado = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED
        if (tenemosEstado && EstadoLlamada.estado != TelephonyManager.CALL_STATE_RINGING) return
        if (anunciada) return

        val textos = textosDeLaPantalla(e)
        val almacen = AlmacenAjustes(this)
        val ajustes = almacen.leer()

        val numero = textos.firstOrNull { pareceNumero(it) }
        val nombre = textos.firstOrNull {
            it != numero && !pareceNumero(it) && !esEtiquetaDeBoton(it) && it.length in 2..60
        }
        val numeroAgrupado = numero?.let { agruparNumero(it) }

        val hora = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val leido = if (textos.isEmpty()) {
            "sin texto"
        } else {
            textos.take(12).joinToString(" · ")
        }
        almacen.guardarDiagnostico(
            "$hora  $paquete/$clase\n$leido",
            nombre,
            numeroAgrupado
        )

        if (!ajustes.activo) return

        val queDecir = armarAnuncio(ajustes.queLeer, ajustes.prefijo, nombre, numeroAgrupado)
        if (queDecir == null) {
            almacen.guardarDiagnostico(
                "$hora  $paquete/$clase\nNo se encontró ni nombre ni número.\n$leido",
                nombre,
                numeroAgrupado
            )
            return
        }

        anunciada = true
        Voz.iniciar(this)
        Voz.hablar(
            queDecir,
            ajustes.repeticiones,
            ajustes.repeticiones == REPETIR_HASTA_EL_TONO,
            { EstadoLlamada.estado == TelephonyManager.CALL_STATE_RINGING },
            { cuantas -> almacen.guardarRepeticiones(cuantas) }
        )
    }

    /** Junta los textos de la ventana de la llamada y los del propio evento. */
    private fun textosDeLaPantalla(evento: AccessibilityEvent): List<String> {
        val salida = LinkedHashSet<String>()
        for (t in evento.text) {
            t?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { salida.add(it) }
        }
        val raiz = rootInActiveWindow
        if (raiz != null) {
            recorrer(raiz, 0, salida)
        }
        return salida.toList()
    }

    private fun recorrer(nodo: AccessibilityNodeInfo?, nivel: Int, salida: MutableSet<String>) {
        if (nodo == null || nivel > 15) return
        nodo.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { salida.add(it) }
        nodo.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { salida.add(it) }
        for (i in 0 until nodo.childCount) {
            recorrer(nodo.getChild(i), nivel + 1, salida)
        }
    }
}

/** Si el paquete o la clase de la ventana son de una pantalla de llamada. */
fun parecePantallaDeLlamada(paquete: String, clase: String): Boolean {
    val texto = "$paquete $clase".lowercase()
    return texto.contains("incall") ||
        texto.contains("dialer") ||
        texto.contains("telecom") ||
        texto.contains("phone") ||
        texto.contains("call")
}
