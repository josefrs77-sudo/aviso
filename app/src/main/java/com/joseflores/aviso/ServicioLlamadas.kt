package com.joseflores.aviso

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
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
 *
 * La ventana se lee VARIAS VECES mientras suena, no una sola: Samsung escribe
 * el número y el nombre un momento después de que empieza el tono, así que la
 * primera lectura suele llegar vacía. Se anuncia en cuanto hay algo que decir y
 * se sigue leyendo hasta tener número y nombre, hasta que se contesta, o hasta
 * que termina el tono.
 */
class ServicioLlamadas : AccessibilityService() {

    private var telefono: TelephonyManager? = null
    private var oyente: PhoneStateListener? = null
    private var escuchaNueva: TelephonyCallback? = null

    private val manejador = Handler(Looper.getMainLooper())

    /** Hay una lectura en curso de una llamada entrante. */
    private var leyendo = false

    /**
     * Esta llamada ya se leyó. Sirve para no volver a empezar con cada evento
     * del sistema que llega mientras sigue sonando, que haría repetir el aviso
     * una y otra vez. Se limpia cuando la llamada termina.
     */
    private var llamadaAtendida = false

    /** Cuántas veces se ha leído la ventana en esta llamada. */
    private var intentos = 0

    /** Si ya se anunció algo en esta llamada. */
    private var anunciado = false

    /** Si ya se volvió a anunciar con el nombre que llegó tarde. */
    private var mejorado = false

    /** Lo último que se dijo, para no repetirlo idéntico. */
    private var textoAnunciado = ""

    /** Si las ventanas de esta llamada ya se guardaron para el diagnóstico. */
    private var ventanasGuardadas = false

    /** Las lecturas de esta llamada, con su hora y lo que se eligió en cada una. */
    private val lecturas = ArrayList<String>()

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

    private val siguienteIntento = Runnable { intentoDeLectura() }

    companion object {
        /** Cada cuánto se vuelve a leer la ventana mientras suena. */
        private const val ESPERA_ENTRE_INTENTOS_MS = 500L

        /** Tope de lecturas por llamada: unos veinte segundos. */
        private const val MAXIMO_INTENTOS = 40

        /**
         * Lecturas que se guardan: la primera y las últimas. Antes eran tres y
         * se perdía la segunda: en una llamada con cuatro intentos quedaban 1,
         * 3 y 4, y parecía que se había saltado una lectura.
         */
        private const val MAXIMO_LECTURAS = 8

        /**
         * Intentos que se esperan antes de anunciar aunque falte el nombre: con
         * tres ya pasó un segundo y medio, y el tono no espera.
         */
        private const val INTENTOS_ANTES_DE_ANUNCIAR = 3
    }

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
        val anterior = EstadoLlamada.estado
        EstadoLlamada.estado = estado
        // Llamada nueva: se vuelve a permitir una lectura.
        if (estado == TelephonyManager.CALL_STATE_RINGING &&
            anterior != TelephonyManager.CALL_STATE_RINGING
        ) {
            llamadaAtendida = false
        }
        val nombre = when (estado) {
            TelephonyManager.CALL_STATE_RINGING -> "sonando"
            TelephonyManager.CALL_STATE_OFFHOOK -> "en llamada"
            else -> "en reposo"
        }
        AlmacenAjustes(this).guardarEstadoLlamada(nombre)

        when (estado) {
            TelephonyManager.CALL_STATE_RINGING -> empezarLectura()
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                terminarLectura("la llamada se contestó")
                Voz.detener()
            }
            else -> {
                terminarLectura("terminó el tono")
                llamadaAtendida = false
                Voz.detener()
            }
        }
    }

    override fun onDestroy() {
        terminarLectura("el servicio se apagó")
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

        if (leyendo) return

        val tenemosEstado = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED
        val sonando = tenemosEstado && EstadoLlamada.estado == TelephonyManager.CALL_STATE_RINGING

        // Se empieza a leer si el evento viene de algo que parece de llamada, o
        // si viene del sistema mientras el teléfono suena: en Samsung la llamada
        // puede anunciarse desde el sistema y no desde el marcador.
        val deLlamada = esCandidataDeLlamada(paquete, clase)
        val deSistema = paquete.contains("systemui") || paquete == "android"
        if (sonando && (deLlamada || deSistema)) {
            empezarLectura()
        } else if (!tenemosEstado && deLlamada && parecePantallaDeLlamadaEnCurso(clase)) {
            // Sin el permiso de teléfono no hay aviso de que suena; se intenta
            // con la ventana que de verdad es la de la llamada en curso.
            empezarLectura()
        }
    }

    /** Arranca la lectura repetida de la llamada que está sonando. */
    private fun empezarLectura() {
        if (leyendo || llamadaAtendida) return
        val ajustes = AlmacenAjustes(this).leer()
        if (!ajustes.activo) return
        leyendo = true
        intentos = 0
        anunciado = false
        mejorado = false
        textoAnunciado = ""
        ventanasGuardadas = false
        lecturas.clear()
        // Las ventanas de la llamada anterior no sirven para esta.
        AlmacenAjustes(this).guardarVentanas("")
        manejador.removeCallbacks(siguienteIntento)
        manejador.post(siguienteIntento)
    }

    /** Cierra la lectura en curso y deja anotado por qué se cerró. */
    private fun terminarLectura(motivo: String) {
        if (!leyendo) return
        leyendo = false
        llamadaAtendida = true
        manejador.removeCallbacks(siguienteIntento)
        val almacen = AlmacenAjustes(this)
        if (!anunciado && intentos > 0) {
            almacen.guardarMotivo("$motivo; intentos: $intentos")
        }
        almacen.guardarLecturas(lecturas.joinToString("\n"))
    }

    private fun programarSiguienteIntento() {
        if (!leyendo) return
        if (intentos >= MAXIMO_INTENTOS) {
            terminarLectura("se acabaron los intentos")
            return
        }
        manejador.removeCallbacks(siguienteIntento)
        manejador.postDelayed(siguienteIntento, ESPERA_ENTRE_INTENTOS_MS)
    }

    /**
     * Una lectura de la ventana de la llamada. Se repite cada medio segundo
     * mientras suena, porque Samsung escribe el número y el nombre un momento
     * después de que empieza el tono.
     */
    private fun intentoDeLectura() {
        if (!leyendo) return

        val almacen = AlmacenAjustes(this)
        val ajustes = almacen.leer()
        if (!ajustes.activo) {
            terminarLectura("la app está apagada")
            return
        }

        val tenemosEstado = checkSelfPermission(Manifest.permission.READ_PHONE_STATE) ==
            PackageManager.PERMISSION_GRANTED
        if (tenemosEstado && EstadoLlamada.estado != TelephonyManager.CALL_STATE_RINGING) {
            terminarLectura("dejó de sonar")
            return
        }

        intentos++
        val hora = horaDeAhora()

        // Todas las ventanas abiertas, con su paquete y su clase. De ninguna se
        // lee el contenido.
        val abiertas = ventanasAbiertas()

        // La llamada se busca entre todas las ventanas, no solo en la activa.
        val elegida = elegirVentana(abiertas)
        if (elegida == null) {
            anotarLectura("$hora · intento $intentos · sin ventana de llamada")
            // Las ventanas se guardan solo si todavía no hay ninguna anotada de
            // esta llamada: así no pisa lo que sí se vio cuando la llamada estaba
            // en pantalla.
            if (!ventanasGuardadas) {
                almacen.guardarVentanas(describirVentanas(abiertas.map { it.vista() }))
                ventanasGuardadas = true
            }
            programarSiguienteIntento()
            return
        }

        val textos = textosDeLaVentana(elegida.raiz)
        if (textos.isEmpty()) {
            anotarLectura("$hora · intento $intentos · ventana ${elegida.clase} sin texto")
            if (!ventanasGuardadas) {
                almacen.guardarVentanas(describirVentanas(abiertas.map { it.vista() }))
                ventanasGuardadas = true
            }
            programarSiguienteIntento()
            return
        }

        // El número: un número es un dato, no una etiqueta, así que se toma de
        // cualquier texto, sea o no de un control.
        val numero = textos.firstOrNull { pareceNumero(it.valor) }?.valor

        // El nombre de la pantalla, solo si no es un botón ni una instrucción.
        // Se limpia antes de compararlo: Samsung lo escribe con separadores y a
        // veces con el tipo de teléfono pegado.
        val nombreEnPantalla = textos.firstOrNull {
            !it.esControl && it.valor != numero && !pareceNumero(it.valor) &&
                !esEtiquetaDeBoton(it.valor) && limpiarNombre(it.valor).length in 2..60
        }?.let { limpiarNombre(it.valor) }

        // La pantalla de Samsung no siempre escribe el nombre del contacto: se
        // busca en la agenda con el número. Si el número no está, se anuncia
        // solo el número, nunca el texto de un botón.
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

        val quiereNombre = ajustes.queLeer != LEER_NUMERO
        val completo = numero != null &&
            (!quiereNombre || nombre != null || !tienePermisoDeContactos(this))

        anotarLectura(
            "$hora · intento $intentos · ventana ${elegida.clase} · " +
                "número ${if (numero == null) "no" else "sí"} · " +
                "nombre ${if (nombre == null) "no" else "sí"}"
        )

        // Las ventanas de ESTA lectura son las que se guardan, porque son las de
        // la ventana de la llamada que sí se encontró.
        almacen.guardarVentanas(describirVentanas(abiertas.map { it.vista() }))
        ventanasGuardadas = true

        val hayAlgo = queDecir != null
        val tocaAnunciar = hayAlgo && !anunciado &&
            (completo || intentos >= INTENTOS_ANTES_DE_ANUNCIAR)

        if (tocaAnunciar && queDecir != null) {
            anunciado = true
            textoAnunciado = queDecir
            marcarAnuncio()
            guardarDiagnostico(
                almacen, ajustes, hora, elegida, intentos, queDecir,
                nombre, numeroAgrupado, origen, textos
            )
            Voz.iniciar(this, ajustes)
            Voz.hablar(
                queDecir,
                ajustes.repeticiones,
                ajustes.repeticiones == REPETIR_HASTA_EL_TONO,
                { EstadoLlamada.estado == TelephonyManager.CALL_STATE_RINGING },
                { cuantas -> almacen.guardarRepeticiones(cuantas) }
            )
        } else if (anunciado && !mejorado && hayAlgo && queDecir != null &&
            queDecir != textoAnunciado && numero != null && nombre != null
        ) {
            // El nombre llegó después del primer anuncio: se dice otra vez, ya
            // completo, y el diagnóstico se queda con lo que de verdad se oyó.
            mejorado = true
            textoAnunciado = queDecir
            marcarAnuncio()
            guardarDiagnostico(
                almacen, ajustes, hora, elegida, intentos, queDecir,
                nombre, numeroAgrupado, origen, textos
            )
            Voz.iniciar(this, ajustes)
            Voz.hablar(
                queDecir,
                ajustes.repeticiones,
                ajustes.repeticiones == REPETIR_HASTA_EL_TONO,
                { EstadoLlamada.estado == TelephonyManager.CALL_STATE_RINGING },
                { cuantas -> almacen.guardarRepeticiones(cuantas) }
            )
        } else if (!anunciado && !hayAlgo && intentos >= MAXIMO_INTENTOS) {
            // Se leyó la ventana muchas veces y nunca hubo ni nombre ni número.
            guardarDiagnostico(
                almacen, ajustes, hora, elegida, intentos,
                "No se encontró ni nombre ni número.", nombre, numeroAgrupado, origen, textos
            )
        }

        if (completo) {
            terminarLectura("se leyó completo")
            return
        }
        programarSiguienteIntento()
    }

    /** Guarda el diagnóstico de esta llamada, con la lectura que lo produjo. */
    private fun guardarDiagnostico(
        almacen: AlmacenAjustes,
        ajustes: Ajustes,
        hora: String,
        ventana: Ventana,
        numeroDeIntento: Int,
        resumen: String,
        nombre: String?,
        numero: String?,
        origen: String,
        textos: List<Texto>
    ) {
        val cabecera = "$hora  intento $numeroDeIntento  ${ventana.paquete}/${ventana.clase}"
        val crudo = if (ajustes.textoCrudo) {
            "\nTexto en pantalla: " + textos.take(14).joinToString(" · ") {
                if (it.esControl) "(botón) ${it.valor}" else it.valor
            }
        } else {
            ""
        }
        // Las lecturas van aparte, en su propio campo: así el texto de la
        // pantalla no se come el espacio del tope del diagnóstico.
        almacen.guardarDiagnostico("$cabecera\n$resumen$crudo", nombre, numero, origen)
        almacen.guardarLecturas(lecturas.joinToString("\n"))
    }

    /** Marca en la lista la lectura con la que se anunció. */
    private fun marcarAnuncio() {
        val i = lecturas.size - 1
        if (i < 0) return
        val linea = lecturas[i]
        if (!linea.contains(MARCA_ANUNCIADO)) lecturas[i] = linea + MARCA_ANUNCIADO
    }

    /** Anota una lectura en la lista, quedándose con la primera y las últimas. */
    private fun anotarLectura(linea: String) {
        guardarLectura(lecturas, linea, MAXIMO_LECTURAS)
    }

    private fun horaDeAhora(): String =
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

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
    private fun elegirVentana(abiertas: List<Ventana>): Ventana? {
        val elegida = elegirVentanaDeLlamada(abiertas.map { it.vista() }, "")
            ?: return null
        return abiertas.firstOrNull {
            it.paquete == elegida.paquete && it.clase == elegida.clase
        }
    }

    private fun Ventana.vista(): VentanaVista = VentanaVista(paquete, clase, titulo)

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
