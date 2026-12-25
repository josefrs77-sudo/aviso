package com.joseflores.aviso

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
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
 * En Samsung la pantalla de la llamada entrante no siempre es la ventana
 * activa: muchas veces la activa es la del sistema. Por eso, cuando algo
 * parece una llamada, se buscan TODAS las ventanas abiertas y se lee la que sea
 * del paquete de llamada. Del resto solo se anotan el paquete y la clase, para
 * el diagnóstico; nunca su contenido.
 */
class ServicioLlamadas : AccessibilityService() {

    private var telefono: TelephonyManager? = null
    private var oyente: PhoneStateListener? = null
    private var escuchaNueva: TelephonyCallback? = null
    private var anunciada = false

    /** La última ventana anotada, para no escribir en cada evento repetido. */
    private var ventanaAnotada = ""

    /** Una ventana abierta: su paquete, su clase, su título y su raíz. */
    private data class Ventana(
        val paquete: String,
        val clase: String,
        val titulo: String,
        val raiz: AccessibilityNodeInfo
    )

    /** Un texto de la pantalla, y si viene de un control y no de un dato. */
    private data class Texto(val valor: String, val esControl: Boolean)

    @Suppress("DEPRECATION")
    override fun onServiceConnected() {
        super.onServiceConnected()
        EstadoLlamada.estado = TelephonyManager.CALL_STATE_IDLE

        // Se anota que el servicio está vivo. Si la app dijera que nunca se
        // conectó, el problema no estaría en la pantalla de la llamada.
        AlmacenAjustes(this).guardarServicioConectado()

        val gestor = getSystemService(TelephonyManager::class.java)
        telefono = gestor

        // Android 12 o más: TelephonyCallback, que es lo que recomienda la
        // referencia. En versiones anteriores queda el escucha viejo.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val nueva = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(estado: Int) {
                    alCambiarEstado(estado)
                }
            }
            escuchaNueva = nueva
            runCatching {
                gestor?.registerTelephonyCallback(
                    androidx.core.content.ContextCompat.getMainExecutor(this),
                    nueva
                )
            }
        } else {
            @Suppress("DEPRECATION")
            val escucha = object : PhoneStateListener() {
                override fun onCallStateChanged(estado: Int, numero: String?) {
                    alCambiarEstado(estado)
                }
            }
            oyente = escucha
            runCatching {
                @Suppress("DEPRECATION")
                gestor?.listen(escucha, PhoneStateListener.LISTEN_CALL_STATE)
            }
        }
    }

    /** Lo que se hace cada vez que el teléfono cambia de estado de llamada. */
    private fun alCambiarEstado(estado: Int) {
        EstadoLlamada.estado = estado
        val nombre = when (estado) {
            TelephonyManager.CALL_STATE_RINGING -> "sonando"
            TelephonyManager.CALL_STATE_OFFHOOK -> "en llamada"
            else -> "en reposo"
        }
        AlmacenAjustes(this).guardarEstadoLlamada(nombre)
        if (estado != TelephonyManager.CALL_STATE_RINGING) {
            anunciada = false
            Voz.detener()
        }
    }

    override fun onDestroy() {
        @Suppress("DEPRECATION")
        runCatching {
            oyente?.let { telefono?.listen(it, PhoneStateListener.LISTEN_NONE) }
        }
        runCatching {
            escuchaNueva?.let { telefono?.unregisterTelephonyCallback(it) }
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

        if (anunciada) return

        val tenemosEstado = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED
        val sonando = tenemosEstado && EstadoLlamada.estado == TelephonyManager.CALL_STATE_RINGING

        // Se sigue adelante si el evento viene de algo que parece de llamada, o
        // si viene del sistema mientras el teléfono suena: en Samsung la llamada
        // puede anunciarse desde el sistema y no desde el marcador.
        val deLlamada = esCandidataDeLlamada(paquete, clase)
        val deSistema = paquete.contains("systemui") || paquete == "android"
        if (!deLlamada && !(deSistema && sonando)) return

        // Todas las ventanas abiertas, con su paquete y su clase, para el
        // diagnóstico. De ninguna se lee el contenido.
        val abiertas = ventanasAbiertas()
        almacen.guardarVentanas(describirVentanas(abiertas.map { it.vista() }))

        // La llamada se busca entre todas las ventanas, no solo en la activa.
        val elegida = elegirVentana(abiertas, paquete)
        if (elegida == null) {
            almacen.guardarMotivo(MOTIVO_SIN_VENTANA_DE_LLAMADA)
            return
        }

        // Y solo se lee mientras el teléfono dice que está sonando. Sin el
        // permiso de teléfono no se puede saber, así que en ese caso solo se
        // acepta una ventana que de verdad sea la de la llamada en curso.
        if (tenemosEstado) {
            if (!sonando) {
                almacen.guardarMotivo(conVentana(MOTIVO_NO_SUENA, elegida))
                return
            }
        } else if (!parecePantallaDeLlamadaEnCurso(elegida.clase)) {
            almacen.guardarMotivo(conVentana(MOTIVO_SIN_PERMISO_TELEFONO, elegida))
            return
        }

        val textos = textosDeLaVentana(elegida.raiz)
        if (textos.isEmpty()) {
            almacen.guardarMotivo(conVentana(MOTIVO_SIN_TEXTO, elegida))
            return
        }

        // El número: un número es un dato, no una etiqueta, así que se toma de
        // cualquier texto, sea o no de un control.
        val numero = textos.firstOrNull { pareceNumero(it.valor) }?.valor

        // El nombre de la pantalla, solo si no es un botón ni una instrucción.
        val nombreEnPantalla = textos.firstOrNull {
            !it.esControl && it.valor != numero && !pareceNumero(it.valor) &&
                !esEtiquetaDeBoton(it.valor) && it.valor.length in 2..60
        }?.valor

        // La pantalla de Samsung no escribe el nombre del contacto: se busca en
        // la agenda con el número. Si el número no está, se anuncia solo el
        // número, nunca el texto de un botón.
        val nombreDeAgenda = numero?.let { nombreEnAgenda(this, it) }
        val nombre = nombreDeAgenda ?: nombreEnPantalla
        val origen = when {
            nombreDeAgenda != null -> ORIGEN_AGENDA
            nombreEnPantalla != null -> ORIGEN_PANTALLA
            !tienePermisoDeContactos(this) -> ORIGEN_SIN_DATO
            else -> ORIGEN_SIN_CONTACTO
        }

        val numeroAgrupado = numero?.let { agruparNumero(it) }

        val queDecir = armarAnuncio(ajustes.queLeer, ajustes.prefijo, nombre, numeroAgrupado)
        anunciada = true

        val hora = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val cabecera = "$hora  ${elegida.paquete}/${elegida.clase}"
        val resumen = if (queDecir == null) {
            "No se encontró ni nombre ni número."
        } else {
            queDecir
        }
        val crudo = if (ajustes.textoCrudo) {
            "\nTexto en pantalla: " + textos.take(14).joinToString(" · ") {
                if (it.esControl) "(botón) ${it.valor}" else it.valor
            }
        } else {
            ""
        }
        almacen.guardarDiagnostico("$cabecera\n$resumen$crudo", nombre, numeroAgrupado, origen)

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

    /** Todas las ventanas abiertas de otras apps, con su raíz. */
    private fun ventanasAbiertas(): List<Ventana> {
        val salida = ArrayList<Ventana>()
        val lista = runCatching { windows }.getOrNull() ?: return salida
        for (ventana in lista) {
            val raiz = runCatching { ventana.root }.getOrNull() ?: continue
            val paquete = raiz.packageName?.toString() ?: continue
            if (paquete == packageName) continue
            val clase = raiz.className?.toString() ?: ""
            val titulo = runCatching { ventana.title?.toString() ?: "" }.getOrDefault("")
            if (salida.none { it.paquete == paquete && it.clase == clase }) {
                salida.add(Ventana(paquete, clase, titulo, raiz))
            }
        }
        return salida
    }

    /** La ventana de la llamada, elegida entre todas las abiertas. */
    private fun elegirVentana(abiertas: List<Ventana>, paqueteEvento: String): Ventana? {
        val elegida = elegirVentanaDeLlamada(abiertas.map { it.vista() }, paqueteEvento)
            ?: return null
        return abiertas.firstOrNull {
            it.paquete == elegida.paquete && it.clase == elegida.clase
        }
    }

    private fun Ventana.vista(): VentanaVista = VentanaVista(paquete, clase, titulo)

    /** El motivo del descarte, diciendo cuál ventana se usó. */
    private fun conVentana(motivo: String, ventana: Ventana): String =
        "$motivo; ventana usada: ${ventana.paquete}/${ventana.clase}"

    /** Junta los textos de la ventana de la llamada, marcando los de controles. */
    private fun textosDeLaVentana(ventana: AccessibilityNodeInfo): List<Texto> {
        val salida = LinkedHashMap<String, Boolean>()
        recorrer(ventana, 0, salida)
        return salida.map { Texto(it.key, it.value) }
    }

    private fun recorrer(
        nodo: AccessibilityNodeInfo?,
        nivel: Int,
        salida: MutableMap<String, Boolean>
    ) {
        if (nodo == null || nivel > 15) return
        val control = esControl(nodo)
        nodo.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let {
            salida[it] = (salida[it] ?: false) || control
        }
        nodo.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let {
            salida[it] = (salida[it] ?: false) || control
        }
        for (i in 0 until nodo.childCount) {
            recorrer(nodo.getChild(i), nivel + 1, salida)
        }
    }

    /** Si el nodo es un control con el que se puede interactuar. */
    private fun esControl(nodo: AccessibilityNodeInfo): Boolean {
        if (nodo.isClickable) return true
        if (nodo.actionList.any { it.id == AccessibilityNodeInfo.ACTION_CLICK }) return true
        val clase = nodo.className?.toString()?.lowercase() ?: ""
        return clase.contains("button") || clase.contains("switch") || clase.contains("checkbox")
    }
}
