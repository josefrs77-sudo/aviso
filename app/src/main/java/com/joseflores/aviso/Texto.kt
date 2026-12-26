package com.joseflores.aviso

import java.text.Normalizer

/** Que se lee de la llamada entrante. */
const val LEER_NOMBRE = 0
const val LEER_NOMBRE_Y_NUMERO = 1
const val LEER_NUMERO = 2

/** Valor de repeticiones que significa "hasta que termine el tono". */
const val REPETIR_HASTA_EL_TONO = 0

fun etiquetaQueLeer(valor: Int): String = when (valor) {
    LEER_NOMBRE -> "Nombre"
    LEER_NUMERO -> "Solo número"
    else -> "Nombre y número"
}

fun siguienteQueLeer(valor: Int): Int = when (valor) {
    LEER_NOMBRE -> LEER_NOMBRE_Y_NUMERO
    LEER_NOMBRE_Y_NUMERO -> LEER_NUMERO
    else -> LEER_NOMBRE
}

fun etiquetaRepeticiones(valor: Int): String = when {
    valor == REPETIR_HASTA_EL_TONO -> "Hasta que termine el tono"
    valor == 1 -> "1 vez"
    else -> "$valor veces"
}

fun siguienteRepeticiones(valor: Int): Int = when (valor) {
    1 -> 2
    2 -> 3
    3 -> 5
    5 -> REPETIR_HASTA_EL_TONO
    else -> 1
}

/**
 * El número en grupos de dos dígitos, para que la voz no lo lea de corrido.
 * Se queda el signo + y, si el número es más largo que diez dígitos, el resto
 * de adelante se dice junto como código de país.
 */
fun agruparNumero(bruto: String): String {
    val limpio = bruto.trim()
    if (limpio.isEmpty()) return ""
    val conMas = limpio.startsWith("+")
    val digitos = limpio.filter { it.isDigit() }
    if (digitos.isEmpty()) return limpio

    val pais = if (digitos.length > 10) digitos.length - 10 else 0
    val resto = digitos.substring(pais)
    val grupos = ArrayList<String>()
    var i = 0
    // Si el resto tiene un número impar de dígitos, el primero va solo y luego
    // van de dos en dos, para que la voz no lo lea de corrido.
    if (resto.length % 2 == 1) {
        grupos.add(resto.substring(0, 1))
        i = 1
    }
    while (i < resto.length) {
        grupos.add(resto.substring(i, minOf(i + 2, resto.length)))
        i += 2
    }

    val texto = StringBuilder()
    if (conMas) texto.append('+')
    if (pais > 0) {
        texto.append(digitos.substring(0, pais))
        texto.append(' ')
    }
    texto.append(grupos.joinToString(" "))
    return texto.toString()
}

fun pareceNumero(texto: String): Boolean = texto.count { it.isDigit() } >= 6

private val ETIQUETAS = setOf(
    "contestar", "responder", "rechazar", "colgar", "finalizar", "terminar",
    "recordar", "recordarme", "mensaje", "mensajes", "mensaje rapido",
    "videollamada", "videollamada de voz", "silenciar", "altavoz", "teclado",
    "anadir llamada", "en espera", "espera", "desliza", "desliza para contestar",
    "desliza para rechazar", "para contestar", "para rechazar", "llamada entrante",
    "llamada de", "perdida", "contacto", "movil", "telefono", "casa", "trabajo",
    "mas opciones", "opciones", "mas", "menu", "cerrar", "atras",
    "pulse dos veces para abrir", "pulse dos veces", "llamada entrante de"
)

/**
 * Trozos que delatan la descripción de un control y no el nombre de una
 * persona: "Deslice hacia la derecha con dos dedos para responder la llamada",
 * "Pulse dos veces para abrir", y parecidos.
 */
private val TROZOS_DE_CONTROL = listOf(
    "deslice", "desliza", "pulse dos veces", "para abrir", "para responder",
    "para rechazar", "para contestar", "con dos dedos", "mas opciones"
)

private fun normalizar(texto: String): String {
    val sinAcentos = Normalizer.normalize(texto.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
    return sinAcentos.trim().trimEnd('.', ':', '…').trim()
}

/**
 * Textos que son botones o adornos de la pantalla, no el nombre ni el número.
 * Un nombre de contacto nunca es un botón ni una instrucción para deslizar.
 */
fun esEtiquetaDeBoton(texto: String): Boolean {
    val limpio = normalizar(texto)
    if (limpio in ETIQUETAS) return true
    return TROZOS_DE_CONTROL.any { limpio.contains(it) }
}

/** Etiquetas del tipo de teléfono que la pantalla pone junto al nombre. */
private val TIPOS_DE_TELEFONO = setOf(
    "movil", "movil 1", "movil 2", "casa", "trabajo", "telefono", "principal",
    "personal", "celular", "oficina"
)

/**
 * Limpia el nombre que se leyó de la pantalla: quita los separadores que usa
 * Samsung ("· Poncho · Móvil"), junta los espacios y le quita la etiqueta del
 * tipo de teléfono cuando viene pegada al nombre. Sin esto, con el permiso de
 * contactos negado, la voz diría "Poncho Móvil" en vez de "Poncho".
 */
fun limpiarNombre(texto: String): String {
    // La etiqueta del tipo de teléfono solo se quita cuando viene pegada con un
    // separador, que es como la escribe la pantalla. Así un contacto que de
    // verdad se apellide Trabajo no pierde el apellido.
    val conSeparador = texto.any { it == '·' || it == '•' || it == '|' }
    val limpio = texto
        .replace(Regex("[·•|]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .trim(',', '.', '-', ':', ';')
        .trim()
    if (limpio.isEmpty()) return ""
    val partes = limpio.split(" ").toMutableList()
    while (conSeparador && partes.size > 1 && normalizar(partes.last()) in TIPOS_DE_TELEFONO) {
        partes.removeAt(partes.size - 1)
    }
    return partes.joinToString(" ").trim()
}

/** Arma lo que se va a decir, según lo que el usuario eligió leer. */
fun armarAnuncio(queLeer: Int, prefijo: String, nombre: String?, numero: String?): String? {
    val nombreLimpio = nombre?.trim()?.takeIf { it.isNotEmpty() && it != numero }
    val valor = when (queLeer) {
        LEER_NOMBRE -> nombreLimpio ?: numero
        LEER_NUMERO -> numero ?: nombreLimpio
        else -> when {
            nombreLimpio != null && numero != null -> "$nombreLimpio, $numero"
            nombreLimpio != null -> nombreLimpio
            else -> numero
        }
    } ?: return null

    val inicio = prefijo.trim()
    return if (inicio.isEmpty()) valor else "$inicio $valor"
}

/**
 * Paquetes que pueden mostrar la pantalla de una llamada. Es una lista corta a
 * propósito: si un teléfono no está aquí, la app no lee nada en vez de leer de
 * más. La segunda regla cubre marcadores de otras marcas cuyo paquete lleva
 * "dialer" y cuya ventana es la de la llamada.
 */
private val PAQUETES_DE_LLAMADA = setOf(
    "com.samsung.android.dialer",
    "com.samsung.android.incallui",
    "com.samsung.android.callui",
    "com.samsung.android.app.telephonyui",
    "com.android.dialer",
    "com.android.incallui",
    "com.android.telecom",
    "com.google.android.dialer"
)

fun esPaqueteDeLlamada(paquete: String, clase: String): Boolean {
    if (paquete in PAQUETES_DE_LLAMADA) return true
    val p = paquete.lowercase()
    val c = clase.lowercase()
    return p.contains("dialer") && (c.contains("incall") || c.contains("callscreen"))
}

/**
 * Marcas de una pantalla de llamada. Esta prueba es más ancha que la lista de
 * arriba a propósito: sirve para dejar pasar la pantalla de un teléfono que no
 * conocemos y poder anotarla en el diagnóstico. Leer el contenido se decide
 * después, con las comprobaciones del servicio.
 */
private val MARCAS_DE_LLAMADA = listOf("incall", "dialer", "telecom", "telephony", "callui")

fun esCandidataDeLlamada(paquete: String, clase: String): Boolean {
    if (esPaqueteDeLlamada(paquete, clase)) return true
    val p = paquete.lowercase()
    val c = clase.lowercase()
    return MARCAS_DE_LLAMADA.any { p.contains(it) || c.contains(it) }
}

/**
 * Si la ventana parece la de una llamada en curso. Se usa cuando falta el
 * permiso de teléfono y por lo tanto no se puede saber si está sonando.
 */
fun parecePantallaDeLlamadaEnCurso(clase: String): Boolean {
    val c = clase.lowercase()
    return c.contains("incall") || c.contains("callscreen") || c.contains("callactivity")
}

/** Por qué no se anunció la última ventana que parecía de llamada. */
const val MOTIVO_SIN_VENTANA_DE_LLAMADA =
    "no se encontró ninguna ventana abierta del paquete de llamada"
const val MOTIVO_NO_SUENA = "el teléfono no dice que está sonando"
const val MOTIVO_SIN_PERMISO_TELEFONO =
    "falta el permiso de teléfono y la ventana no es la de la llamada en curso"
const val MOTIVO_SIN_TEXTO = "la ventana de la llamada no tenía texto"

/** Una ventana abierta, para el diagnóstico y para elegir la de la llamada. */
data class VentanaVista(
    val paquete: String,
    val clase: String,
    val titulo: String = ""
)

/**
 * De todas las ventanas abiertas, cuál es la de la llamada.
 *
 * En Samsung la pantalla de la llamada entrante no siempre es la ventana
 * activa, así que se busca entre todas: primero la del paquete que disparó el
 * evento, y si no, la primera que parezca de llamada. Nunca se elige una
 * ventana que no sea de llamada.
 */
fun elegirVentanaDeLlamada(
    ventanas: List<VentanaVista>,
    paqueteEvento: String
): VentanaVista? {
    val candidatas = ventanas.filter { esCandidataDeLlamada(it.paquete, it.clase) }
    if (candidatas.isEmpty()) return null
    return candidatas.firstOrNull { it.paquete == paqueteEvento } ?: candidatas.first()
}

/** Todas las ventanas abiertas, en una línea corta para el diagnóstico. */
fun describirVentanas(ventanas: List<VentanaVista>, maximo: Int = 350): String {
    if (ventanas.isEmpty()) return ""
    val texto = ventanas.joinToString("; ") { v ->
        val nombre = if (v.clase.isBlank()) v.paquete else "${v.paquete}/${v.clase}"
        if (v.titulo.isBlank()) nombre else "$nombre (título: ${v.titulo})"
    }
    return if (texto.length <= maximo) texto else texto.take(maximo - 1) + "…"
}

/**
 * Tope del diagnóstico. Con 400 caracteres el volcado de una llamada quedaba
 * cortado justo donde iba el número, y no se podía saber si la app no lo leyó o
 * si se perdió al recortar. Con 900 cabe la cabecera, el resumen, la lista de
 * textos de la pantalla y las lecturas.
 */
const val TOPE_DIAGNOSTICO = 900

/**
 * Recorta el diagnóstico al tope y lo dice al final, para que quien lo lea sepa
 * que falta lo de abajo y no crea que la app no vio nada.
 */
fun recortarDiagnostico(texto: String, maximo: Int = TOPE_DIAGNOSTICO): String {
    if (maximo <= 0) return ""
    if (texto.length <= maximo) return texto
    val marca = "\n[cortado]"
    if (marca.length < maximo) return texto.take(maximo - marca.length) + marca
    // Sin espacio ni para la marca completa: se recorta y se avisa con puntos
    // suspensivos, para no perder el aviso de que falta texto.
    return texto.take((maximo - 1).coerceAtLeast(0)) + "…"
}

/** Marca que una lectura es la que se anunció. */
const val MARCA_ANUNCIADO = " · anunciado"

/**
 * Guarda una lectura de la ventana y recorta la lista a [maximo].
 *
 * Se van las del medio: la primera explica cómo estaba la pantalla al empezar,
 * la última cómo terminó, y la que anunció dice qué se oyó. Las de en medio son
 * las que menos falta hacen cuando hay que leer el diagnóstico.
 */
fun guardarLectura(
    lista: MutableList<String>,
    linea: String,
    maximo: Int = 8
): MutableList<String> {
    lista.add(linea)
    while (lista.size > maximo) {
        val quitar = (1 until lista.size - 1)
            .firstOrNull { !lista[it].contains(MARCA_ANUNCIADO) } ?: 1
        lista.removeAt(quitar)
    }
    return lista
}

/** La línea del diagnóstico con las ventanas que se vieron en ese momento. */
fun lineaDeVentanasAbiertas(texto: String): String =
    if (texto.isBlank()) {
        "Ventanas abiertas: no se pudo ver ninguna."
    } else {
        "Ventanas abiertas: $texto"
    }

/** La línea del diagnóstico que dice cuál fue el último cambio de ventana. */
fun lineaDeVentana(paquete: String, clase: String, hora: String, esCandidata: Boolean): String {
    if (paquete.isBlank()) return "Última ventana: todavía no se vio ninguna."
    val nombre = if (clase.isBlank()) "$paquete, sin clase" else "$paquete, $clase"
    val que = if (esCandidata) "Parece de llamada." else "No parece de llamada."
    return "Última ventana a las $hora: $nombre. $que"
}

/** De dónde salió el nombre que se anunció. */
const val ORIGEN_AGENDA = "agenda"
const val ORIGEN_PANTALLA = "pantalla"
const val ORIGEN_SIN_CONTACTO = "sin contacto"
const val ORIGEN_SIN_DATO = "sin dato"

/** El nombre que se va a decir y de dónde salió. */
data class NombreElegido(val nombre: String?, val origen: String)

/**
 * De dónde sale el nombre que se dice. En orden:
 * 1. De la agenda, si el número está ahí y hay permiso de contactos.
 * 2. De la pantalla, si la pantalla lo trae (Samsung a veces lo escribe).
 * 3. De ningún lado: se anuncia solo el número. Nunca se inventa uno.
 */
fun elegirNombre(
    nombreDeAgenda: String?,
    nombreDePantalla: String?,
    hayPermisoDeContactos: Boolean
): NombreElegido {
    if (nombreDeAgenda != null) return NombreElegido(nombreDeAgenda, ORIGEN_AGENDA)
    if (nombreDePantalla != null) return NombreElegido(nombreDePantalla, ORIGEN_PANTALLA)
    return NombreElegido(
        null,
        if (hayPermisoDeContactos) ORIGEN_SIN_CONTACTO else ORIGEN_SIN_DATO
    )
}

/** La línea del diagnóstico que dice qué pasó con el nombre. */
fun lineaDeNombre(origen: String, nombre: String?, motivo: String = ""): String = when (origen) {
    ORIGEN_AGENDA -> "Nombre: ${nombre ?: "sin nombre"} (de la agenda)."
    ORIGEN_PANTALLA -> if (motivo.isBlank()) {
        "Nombre: ${nombre ?: "sin nombre"} (leído de la pantalla)."
    } else {
        "Nombre: ${nombre ?: "sin nombre"} (leído de la pantalla, $motivo)."
    }
    ORIGEN_SIN_CONTACTO -> "Nombre: sin nombre; el número no está en la agenda."
    ORIGEN_SIN_DATO -> "Nombre: sin dato; falta el permiso de contactos."
    else -> "Nombre: ${nombre ?: "sin nombre"}."
}

/** La línea del diagnóstico que dice si el servicio llegó a conectarse. */
fun lineaDeServicio(hora: String): String =
    if (hora.isBlank()) {
        "Servicio de accesibilidad: todavía no se ha conectado."
    } else {
        "Servicio de accesibilidad: conectado desde las $hora."
    }

/** Por dónde sale la voz. */
const val CANAL_NOTIFICACIONES = 0
const val CANAL_TIMBRE = 1
const val CANAL_MULTIMEDIA = 2
const val CANAL_ALARMA = 3

fun etiquetaCanal(valor: Int): String = when (valor) {
    CANAL_TIMBRE -> "Timbre"
    CANAL_MULTIMEDIA -> "Multimedia"
    CANAL_ALARMA -> "Alarma"
    else -> "Notificaciones"
}

fun siguienteCanal(valor: Int): Int = (valor + 1) % 4

/**
 * Lo que hay que saber del canal elegido, dicho sin adornos. En vibración o
 * silencio, el canal de notificaciones y el de timbre se callan; el de
 * multimedia y el de alarma se oyen. Con el No molestar en silencio total se
 * calla también la alarma.
 */
fun notaDelCanal(valor: Int): String = when (valor) {
    CANAL_TIMBRE ->
        "Volumen: el de timbre. En vibración o en silencio no se oye."
    CANAL_MULTIMEDIA ->
        "Volumen: el de multimedia. Se oye también en vibración y en silencio."
    CANAL_ALARMA ->
        "Volumen: el de alarma. Se oye también en vibración y en silencio, " +
            "menos con el No molestar en silencio total."
    else ->
        "Volumen: el de notificaciones. En vibración o en silencio no se oye."
}

/**
 * Velocidad y tono, en la misma escala que Tictac: de 10 a 100, de diez en diez,
 * con el 50 de centro. El 50 es la voz normal del motor (50 / 50 = 1.0), y así
 * los números significan lo mismo en las dos apps de José.
 */
const val VOZ_MINIMO = 10
const val VOZ_MAXIMO = 100
const val VOZ_PASO = 10
const val VOZ_NORMAL = 50

fun etiquetaVelocidad(valor: Int): String = when (valor) {
    10 -> "10 %, muy lenta"
    20 -> "20 %, lenta"
    30 -> "30 %, bastante lenta"
    40 -> "40 %, un poco lenta"
    50 -> "50 %, normal"
    60 -> "60 %, un poco rápida"
    70 -> "70 %, rápida"
    80 -> "80 %, bastante rápida"
    90 -> "90 %, muy rápida"
    else -> "100 %, rapidísima"
}

fun siguienteVelocidad(valor: Int): Int = siguienteEnLaEscala(valor)

fun etiquetaTono(valor: Int): String = when (valor) {
    10 -> "10 %, muy grave"
    20 -> "20 %, grave"
    30 -> "30 %, bastante grave"
    40 -> "40 %, un poco grave"
    50 -> "50 %, normal"
    60 -> "60 %, un poco agudo"
    70 -> "70 %, agudo"
    80 -> "80 %, bastante agudo"
    90 -> "90 %, muy agudo"
    else -> "100 %, muy agudo"
}

fun siguienteTono(valor: Int): Int = siguienteEnLaEscala(valor)

/** Sube de diez en diez y vuelve al principio después del tope. */
private fun siguienteEnLaEscala(valor: Int): Int =
    if (valor >= VOZ_MAXIMO || valor < VOZ_MINIMO) VOZ_MINIMO else valor + VOZ_PASO

/** Cómo se llama la voz elegida en el renglón: su nombre, o "la del motor". */
fun etiquetaVoz(voz: String): String = if (voz.isBlank()) "La del motor" else voz

/** Un texto de la pantalla de la llamada, y si viene de un control. */
data class TextoDePantalla(val valor: String, val esControl: Boolean)

/** Nombres con los que la pantalla anuncia que hay una llamada esperando. */
private val ANCLAS_DE_ESPERA = listOf("llamada en espera", "segunda llamada", "call waiting")

/** Nombres con los que la pantalla anuncia la llamada que entra. */
private val ANCLAS_DE_ENTRADA = listOf(
    "llamada entrante", "llamada de", "incoming call", "llamada recibida"
)

/** Si el texto es una etiqueta del tipo de teléfono y no un nombre. */
fun esTipoDeTelefono(texto: String): Boolean = normalizar(texto) in TIPOS_DE_TELEFONO

/**
 * Si el texto es un dato de la pantalla y no un nombre: "Última llamada: Ayer",
 * "Llamada perdida: ...". Se reconoce por los dos puntos, que un nombre de
 * persona no lleva, y por cómo empieza.
 */
fun esDatoDePantalla(texto: String): Boolean {
    if (texto.contains(':')) return true
    val limpio = normalizar(texto)
    return limpio.startsWith("ultima llamada") || limpio.startsWith("llamada perdida") ||
        limpio.startsWith("perdida")
}

/** Si el texto sirve como nombre del que llama. */
private fun sirveDeNombre(t: TextoDePantalla): Boolean =
    !t.esControl && !pareceNumero(t.valor) && !esEtiquetaDeBoton(t.valor) &&
        !esDatoDePantalla(t.valor) && !esTipoDeTelefono(t.valor) &&
        t.valor.length in 2..60

private fun mismosDigitos(a: String, b: String): Boolean =
    a.filter { it.isDigit() } == b.filter { it.isDigit() }

private fun esAncla(valor: String, anclas: List<String>): Boolean {
    val limpio = normalizar(valor)
    return anclas.any { limpio.contains(it) }
}

/**
 * El nombre del que llama, leído de la pantalla.
 *
 * No se adivina por descarte: en una llamada real de Samsung, "Última llamada:
 * Ayer" es un texto normal (no un botón) y la regla vieja lo tomó como nombre
 * aunque el de verdad, "Liliana", venía después. Por eso ahora se usa la
 * estructura de la pantalla:
 *
 * 1. Si hay una llamada en espera, el nombre es el primero que sirve después de
 *    esa etiqueta: es la llamada nueva, no la que ya estaba.
 * 2. Si no, el nombre es el primer texto que sirve ANTES del número, porque
 *    Samsung escribe nombre, tipo de teléfono y número, en ese orden.
 * 3. Si no hay número, el primero que sirve después de "Llamada entrante".
 * 4. Y si no hay ni número ni ancla, el primero que sirva, ya con los filtros
 *    nuevos.
 *
 * Si nada pasa los filtros, devuelve null y se anuncia solo el número: es mejor
 * no decir nombre que decir uno equivocado.
 */
/** El nombre leído y por qué camino se encontró, para el diagnóstico. */
data class NombreEnPantalla(val nombre: String?, val motivo: String)

/** Los motivos, cortos, para que quepan en el diagnóstico. */
const val NOMBRE_ANTES_DEL_NUMERO = "antes del número"
const val NOMBRE_TRAS_LA_ESPERA = "tras la llamada en espera"
const val NOMBRE_TRAS_LA_ENTRANTE = "tras la llamada entrante"
const val NOMBRE_SIN_ANCLA = "sin ancla en la pantalla"
const val NOMBRE_NO_ENCONTRADO = "no se encontró"

/** El nombre del que llama; null si ninguno pasa los filtros. */
fun nombreDeLaPantalla(textos: List<TextoDePantalla>, numero: String?): String? =
    leerNombre(textos, numero).nombre

/** El nombre del que llama y por qué camino se encontró. */
fun leerNombre(textos: List<TextoDePantalla>, numero: String?): NombreEnPantalla {
    val limpios = textos.map { TextoDePantalla(limpiarNombre(it.valor), it.esControl) }

    // 1. Llamada en espera: la nueva va después de esa etiqueta.
    val espera = limpios.indexOfFirst { esAncla(it.valor, ANCLAS_DE_ESPERA) }
    if (espera >= 0) {
        for (j in espera + 1 until limpios.size) {
            if (sirveDeNombre(limpios[j])) {
                return NombreEnPantalla(limpios[j].valor, NOMBRE_TRAS_LA_ESPERA)
            }
        }
    }

    // 2. El texto justo antes del número.
    val delNumero = numero?.let { buscado ->
        limpios.indexOfFirst { pareceNumero(it.valor) && mismosDigitos(it.valor, buscado) }
    } ?: -1
    val desde = if (delNumero >= 0) delNumero else limpios.indexOfFirst { pareceNumero(it.valor) }
    if (desde > 0) {
        for (j in desde - 1 downTo 0) {
            if (sirveDeNombre(limpios[j])) {
                return NombreEnPantalla(limpios[j].valor, NOMBRE_ANTES_DEL_NUMERO)
            }
        }
    }

    // 3. Después de "Llamada entrante".
    val entrada = limpios.indexOfFirst { esAncla(it.valor, ANCLAS_DE_ENTRADA) }
    if (entrada >= 0) {
        for (j in entrada + 1 until limpios.size) {
            if (sirveDeNombre(limpios[j])) {
                return NombreEnPantalla(limpios[j].valor, NOMBRE_TRAS_LA_ENTRANTE)
            }
        }
    }

    // 4. Sin número y sin ancla.
    val suelto = limpios.firstOrNull { sirveDeNombre(it) }
    return if (suelto != null) {
        NombreEnPantalla(suelto.valor, NOMBRE_SIN_ANCLA)
    } else {
        NombreEnPantalla(null, NOMBRE_NO_ENCONTRADO)
    }
}

/** Qué hacer cuando el teléfono contesta con un motor distinto del pedido. */
data class DecisionDeMotor(val guardar: Boolean, val avisar: Boolean)

/**
 * En un Samsung, pedir el motor de Samsung contesta Google, porque Samsung solo
 * presta sus voces a sus propias apps. Antes de dar por bueno un motor se le
 * pregunta al teléfono con cuál contestó: si contestó otro, se avisa y el
 * usuario decide. Es el mismo camino que ya usa Tictac.
 */
fun decidirMotor(pedido: String, real: String?): DecisionDeMotor = when {
    // El del sistema siempre sirve: es el que el teléfono tenga puesto.
    pedido.isBlank() -> DecisionDeMotor(guardar = true, avisar = false)
    // No se pudo saber con cuál contestó: se acepta sin avisar de más.
    real == null -> DecisionDeMotor(guardar = true, avisar = false)
    real == pedido -> DecisionDeMotor(guardar = true, avisar = false)
    else -> DecisionDeMotor(guardar = false, avisar = true)
}

/** El aviso, con el hecho y sin adornos: qué pidió, qué contestó y qué pasará. */
fun avisoDeMotor(nombrePedido: String, nombreReal: String): String =
    "El teléfono no deja que otras apps usen las voces de $nombrePedido. " +
        "Si continúa, Aviso usará las de $nombreReal."
