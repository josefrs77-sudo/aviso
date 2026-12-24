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
 *
 * Lo que sí hace con cuidado: anota qué ventana cambió (solo el paquete, la
 * clase y la hora, nunca el contenido), y solo lee el contenido cuando esa
 * ventana es de la pantalla de llamada, la ventana activa es del mismo paquete
 * y el teléfono dice que está sonando.
 */
class ServicioLlamadas : AccessibilityService() {

    private var telefono: TelephonyManager? = null
    private var oyente: PhoneStateListener? = null
    private var anunciada = false

    /** La última ventana anotada, para no escribir en cada evento repetido. */
    private var ventanaAnotada = ""

    @Suppress("DEPRECATION")
    override fun onServiceConnected() {
        super.onServiceConnected()
        EstadoLlamada.estado = TelephonyManager.CALL_STATE_IDLE

        // Se anota que el servicio está vivo. Si la app dijera que nunca se
        // conectó, el problema no estaría en la pantalla de la llamada.
        AlmacenAjustes(this).guardarServicioConectado()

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

        // Primero lo que no cuesta nada: si la app está apagada, no se mira nada.
        val almacen = AlmacenAjustes(this)
        val ajustes = almacen.leer()
        if (!ajustes.activo) return

        val paquete = e.packageName?.toString() ?: return
        if (paquete == packageName) return
        val clase = e.className?.toString() ?: ""

        // El cambio de ventana se anota ANTES de decidir nada, sea la app que
        // sea, para saber qué muestra el teléfono cuando algo no funciona. Solo
        // van el paquete, la clase y la hora: nunca el contenido.
        val marca = "$paquete/$clase"
        if (marca != ventanaAnotada) {
            ventanaAnotada = marca
            almacen.guardarVentana(paquete, clase, esCandidataDeLlamada(paquete, clase))
        }

        if (!esCandidataDeLlamada(paquete, clase)) return
        if (anunciada) return

        // La ventana activa tiene que ser del mismo paquete que disparó el
        // evento. Si no coincide, no se lee.
        val ventana = rootInActiveWindow
        if (ventana == null || ventana.packageName?.toString() != paquete) {
            almacen.guardarMotivo(MOTIVO_VENTANA_DISTINTA)
            return
        }

        // Y solo mientras el teléfono dice que está sonando. Sin el permiso de
        // teléfono no se puede saber, así que en ese caso solo se acepta una
        // ventana que de verdad sea la de la llamada en curso.
        val tenemosEstado = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED
        if (tenemosEstado) {
            if (EstadoLlamada.estado != TelephonyManager.CALL_STATE_RINGING) {
                almacen.guardarMotivo(MOTIVO_NO_SUENA)
                return
            }
        } else if (!parecePantallaDeLlamadaEnCurso(clase)) {
            almacen.guardarMotivo(MOTIVO_SIN_PERMISO_TELEFONO)
            return
        }

        val textos = textosDeLaVentana(ventana)
        if (textos.isEmpty()) {
            almacen.guardarMotivo(MOTIVO_SIN_TEXTO)
            return
        }

        val numero = textos.firstOrNull { pareceNumero(it) }
        val nombre = textos.firstOrNull {
            it != numero && !pareceNumero(it) && !esEtiquetaDeBoton(it) && it.length in 2..60
        }
        val numeroAgrupado = numero?.let { agruparNumero(it) }

        val queDecir = armarAnuncio(ajustes.queLeer, ajustes.prefijo, nombre, numeroAgrupado)
        anunciada = true

        val hora = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val cabecera = "$hora  $paquete/$clase"
        val resumen = if (queDecir == null) {
            "No se encontró ni nombre ni número."
        } else {
            queDecir
        }
        val crudo = if (ajustes.textoCrudo) {
            "\nTexto en pantalla: " + textos.take(12).joinToString(" · ")
        } else {
            ""
        }
        almacen.guardarDiagnostico("$cabecera\n$resumen$crudo", nombre, numeroAgrupado)

        if (queDecir == null) return

        Voz.iniciar(this)
        Voz.hablar(
            queDecir,
            ajustes.repeticiones,
            ajustes.repeticiones == REPETIR_HASTA_EL_TONO,
            { EstadoLlamada.estado == TelephonyManager.CALL_STATE_RINGING },
            { cuantas -> almacen.guardarRepeticiones(cuantas) }
        )
    }

    /** Junta los textos de la ventana que ya se comprobó que es la llamada. */
    private fun textosDeLaVentana(ventana: AccessibilityNodeInfo): List<String> {
        val salida = LinkedHashSet<String>()
        recorrer(ventana, 0, salida)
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
