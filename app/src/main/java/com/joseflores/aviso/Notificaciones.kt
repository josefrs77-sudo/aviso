package com.joseflores.aviso

/**
 * Lo que decide si una notificación se dice y qué se dice.
 *
 * Aquí no hay nada de Android a propósito: son cuentas y comparaciones, y así se
 * pueden probar en el ordenador sin teléfono. Quien habla con el sistema es
 * [ServicioNotificaciones].
 *
 * Las reglas salen de lo que José decidió el 26 de diciembre:
 * - Se avisa de todas las apps menos de las que él desmarque.
 * - Por defecto solo con la pantalla apagada.
 * - Se dice app, persona y mensaje. Nunca la conversación completa.
 */

/** Cuándo hablar. La lista tiene los tres; el que se guarda por defecto es el tercero. */
const val CUANDO_SIEMPRE = 0
const val CUANDO_PANTALLA_APAGADA = 1
const val CUANDO_PANTALLA_APAGADA_SIN_LLAMADA = 2

fun etiquetaCuandoHablar(valor: Int): String = when (valor) {
    CUANDO_SIEMPRE -> "Siempre"
    CUANDO_PANTALLA_APAGADA -> "Solo con la pantalla apagada"
    else -> "Solo con la pantalla apagada y sin llamada"
}

fun notaDeCuandoHablar(valor: Int): String = when (valor) {
    CUANDO_SIEMPRE ->
        "Habla aunque esté usando el teléfono. Es lo que más estorba al lector de pantalla."
    CUANDO_PANTALLA_APAGADA ->
        "Habla cuando el teléfono está guardado o la pantalla apagada, que es cuando el " +
            "lector de pantalla no está en uso."
    else -> "Habla con la pantalla apagada, y se calla mientras hay una llamada en curso. Es " +
        "lo que viene marcado."
}

/** Un mensaje de una notificación de conversación, ya separado del sistema. */
data class MensajeDeNotificacion(val remitente: String, val texto: String, val hora: Long)

/** Una notificación, ya leída, con lo que hace falta para decidir. */
data class EntradaDeNotificacion(
    val paquete: String,
    val clave: String,
    val app: String,
    val titulo: String,
    val texto: String,
    val textoLargo: String,
    val esResumenDeGrupo: Boolean = false,
    val estaEnCurso: Boolean = false,
    val mensajes: List<MensajeDeNotificacion> = emptyList()
)

/**
 * Lo que ya se dijo de una notificación, para no repetirlo.
 *
 * [cuando] es cuándo se guardó (para que caduque), [cuantos] cuántos mensajes
 * había y [huella] la identidad del último mensaje dicho. No se guarda ninguna
 * hora de mensaje a propósito: las apps las renuevan al republicar, y por eso
 * comparar horas anunciaba lo mismo una y otra vez.
 */
data class Recuerdo(val cuando: Long, val cuantos: Int, val huella: String)

/** El estado del teléfono y de los ajustes en el momento de decidir. */
data class ContextoAviso(
    val avisosActivos: Boolean,
    val cuando: Int,
    val silenciadas: Set<String>,
    val pantallaEncendida: Boolean,
    val enLlamada: Boolean,
    val paquetePropio: String
)

/** La decisión: si se dice, qué se dice, por qué no, y qué hay que recordar. */
data class DecisionDeNotificacion(
    val avisar: Boolean,
    val texto: String,
    val motivo: String,
    val recuerdo: Recuerdo
)

const val MOTIVO_RESUMEN_DE_GRUPO = "es el resumen de un grupo"
const val MOTIVO_EN_CURSO = "está en curso"
const val MOTIVO_PROPIA = "es de esta misma app"
const val MOTIVO_SILENCIADA = "la app está desmarcada"
const val MOTIVO_APAGADO = "los avisos están apagados"
const val MOTIVO_PANTALLA = "la pantalla está encendida"
const val MOTIVO_LLAMADA = "hay una llamada en curso"
const val MOTIVO_NADA_QUE_DECIR = "no trae nada que decir"
const val MOTIVO_YA_DICHA = "ya se había dicho"
const val MOTIVO_DICHA = "dicha"

/** Lo que se dice como mucho en un aviso, para no leer un testamento. */
const val TOPE_AVISO = 280

/**
 * Decide qué hacer con una notificación.
 *
 * El recuerdo se devuelve siempre, se diga o no: así, cuando los avisos vuelven
 * a estar activos o la pantalla se apaga, no se sueltan de golpe los mensajes
 * viejos que llegaron mientras estaba callado.
 */
fun decidirAviso(
    entrada: EntradaDeNotificacion,
    contexto: ContextoAviso,
    antes: Recuerdo?,
    ahora: Long
): DecisionDeNotificacion {
    val recuerdo = recuerdoDe(entrada, antes, ahora)

    fun no(motivo: String) = DecisionDeNotificacion(false, "", motivo, recuerdo)

    if (entrada.paquete == contexto.paquetePropio) return no(MOTIVO_PROPIA)
    if (entrada.esResumenDeGrupo) return no(MOTIVO_RESUMEN_DE_GRUPO)
    if (entrada.estaEnCurso) return no(MOTIVO_EN_CURSO)
    if (entrada.paquete in contexto.silenciadas) return no(MOTIVO_SILENCIADA)
    if (!contexto.avisosActivos) return no(MOTIVO_APAGADO)

    when (contexto.cuando) {
        CUANDO_SIEMPRE -> Unit
        CUANDO_PANTALLA_APAGADA_SIN_LLAMADA -> {
            if (contexto.pantallaEncendida) return no(MOTIVO_PANTALLA)
            if (contexto.enLlamada) return no(MOTIVO_LLAMADA)
        }
        else -> if (contexto.pantallaEncendida) return no(MOTIVO_PANTALLA)
    }

    val texto = if (entrada.mensajes.isNotEmpty()) {
        val nuevos = mensajesNuevos(entrada.mensajes, antes)
        if (nuevos.isEmpty()) return no(MOTIVO_YA_DICHA)
        textoDeConversacion(entrada.app, entrada.titulo, nuevos)
    } else {
        if (antes != null && antes.huella == huellaDe(entrada)) return no(MOTIVO_YA_DICHA)
        textoDeAviso(entrada)
    }

    if (texto.isBlank()) return no(MOTIVO_NADA_QUE_DECIR)
    return DecisionDeNotificacion(true, texto, MOTIVO_DICHA, recuerdo)
}

/**
 * La identidad de un mensaje: quién y qué dijo. La hora no entra a propósito.
 */
fun huellaDeMensaje(m: MensajeDeNotificacion): String =
    huellaDeTexto(m.remitente + "\u0001" + m.texto)

/**
 * Los mensajes que no se habían dicho, comparando por contenido.
 *
 * Antes se comparaba por la hora del mensaje, y eso anunciaba la misma
 * conversación una y otra vez: WhatsApp republica la notificación con las horas
 * renovadas, así que todos los mensajes parecían nuevos. Ahora se busca el
 * último mensaje que ya se dijo dentro de la lista: lo que va después es lo
 * nuevo, y si el último es el mismo, no hay nada que decir.
 */
fun mensajesNuevos(
    mensajes: List<MensajeDeNotificacion>,
    antes: Recuerdo?
): List<MensajeDeNotificacion> {
    if (antes == null) return mensajes
    val ultimo = mensajes.lastOrNull() ?: return emptyList()
    if (huellaDeMensaje(ultimo) == antes.huella) return emptyList()
    val donde = mensajes.indexOfLast { huellaDeMensaje(it) == antes.huella }
    if (donde >= 0) return mensajes.drop(donde + 1)
    // La lista se recortó y el anterior ya no está: se dice el último, que es
    // nuevo porque su huella cambió.
    return listOf(ultimo)
}

/**
 * "WhatsApp, Juan: ¿vienes?" y, en un grupo, "WhatsApp, grupo Familia, Carlos:
 * ¿vienes?".
 *
 * El título de la notificación es lo que distingue un grupo de un chat de uno a
 * uno: en WhatsApp, en un grupo el título es el nombre del grupo y quién escribe
 * viene en cada mensaje. Si el título no aporta nada (vacío, igual al nombre de
 * la app o igual al remitente) se calla, para no decir dos veces lo mismo.
 *
 * Si llegaron varios de un tirón no se leen todos: se dice cuántos y el último,
 * que es lo útil sin volver a contar la conversación.
 */
fun textoDeConversacion(
    app: String,
    titulo: String,
    nuevos: List<MensajeDeNotificacion>
): String {
    if (nuevos.isEmpty()) return ""
    val remitente = nuevos.lastOrNull()?.remitente?.trim().orEmpty()
    val quien = quienHabla(remitente)
    val grupo = limpiarTexto(titulo)
    // Solo se puede saber que es un grupo cuando hay remitente y el título no es
    // el mismo nombre: en un chat de uno a uno, WhatsApp pone el nombre del
    // contacto en el título y también como remitente. Si el remitente no viene,
    // no se adivina: se dice como antes, solo la app.
    val esGrupo = grupo.isNotBlank() &&
        remitente.isNotBlank() &&
        !grupo.equals(app, ignoreCase = true) &&
        !grupo.equals(remitente, ignoreCase = true) &&
        !grupo.equals(quien, ignoreCase = true)
    val cabeza = when {
        !esGrupo -> if (quien.isBlank()) app else "$app, $quien"
        else -> "$app, grupo $grupo, $quien"
    }
    if (nuevos.size == 1) {
        val cuerpo = recortarAviso(limpiarTexto(nuevos[0].texto))
        if (cuerpo.isBlank()) return cabeza
        return "$cabeza: $cuerpo"
    }
    val cuerpo = recortarAviso(limpiarTexto(nuevos.last().texto))
    val cuantos = if (nuevos.size == 2) "2 mensajes" else "${nuevos.size} mensajes"
    // En un grupo el remitente no va en la cabeza cuando hay varios: se dice al
    // final, para no repetir el nombre dos veces en la misma frase.
    val cabezaVarios = if (esGrupo) "$app, grupo $grupo" else cabeza
    val ultimo = if (esGrupo && quien.isNotBlank()) "el último de $quien" else "el último"
    if (cuerpo.isBlank()) return "$cabezaVarios: $cuantos"
    return "$cabezaVarios: $cuantos, $ultimo: $cuerpo"
}

/**
 * El remitente tal como se dice. Si es un número (alguien que no está en la
 * agenda), va en grupos de dos dígitos, igual que en las llamadas.
 */
fun quienHabla(remitente: String): String =
    if (pareceNumero(remitente)) agruparNumero(remitente) else remitente

/** "WhatsApp, Juan: ¿vienes?" para las notificaciones que no son de conversación. */
fun textoDeAviso(entrada: EntradaDeNotificacion): String {
    val app = entrada.app.trim().ifBlank { entrada.paquete }
    val cuerpo = recortarAviso(
        limpiarTexto(entrada.textoLargo.ifBlank { entrada.texto })
    )
    val titulo = limpiarTexto(entrada.titulo)
    val cabeza = when {
        titulo.isBlank() -> app
        // Si el título es el mismo nombre de la app, no se dice dos veces.
        titulo.equals(app, ignoreCase = true) -> app
        else -> "$app, $titulo"
    }
    if (cuerpo.isBlank()) {
        // Sin cuerpo, el título solo vale si dice algo más que la app.
        return if (titulo.isBlank() || titulo.equals(app, ignoreCase = true)) "" else cabeza
    }
    return "$cabeza: $cuerpo"
}

/** Lo que hay que recordar de esta notificación para la próxima vez. */
fun recuerdoDe(entrada: EntradaDeNotificacion, antes: Recuerdo?, ahora: Long): Recuerdo {
    if (entrada.mensajes.isNotEmpty()) {
        val ultimo = entrada.mensajes.lastOrNull()
        val huella = ultimo?.let { huellaDeMensaje(it) } ?: ""
        return Recuerdo(ahora, entrada.mensajes.size, huella)
    }
    return Recuerdo(ahora, 0, huellaDe(entrada))
}

/**
 * La clave de la conversación, para reconocerla aunque la app cambie la clave
 * interna de la notificación al republicar: app más el título de la notificación.
 */
fun claveDeConversacion(entrada: EntradaDeNotificacion): String {
    val titulo = limpiarTexto(entrada.titulo)
    if (titulo.isBlank()) return ""
    // El título va como huella, no tal cual: sirve igual para reconocer la
    // conversación y así no queda escrito el nombre del contacto ni del grupo.
    return "conv|" + entrada.paquete + "|" + huellaDeTexto(titulo)
}

private fun huellaDe(entrada: EntradaDeNotificacion): String =
    huellaDeTexto(
        entrada.titulo + "\u0001" + entrada.texto + "\u0001" + entrada.textoLargo
    )

private fun huellaDeTexto(texto: String): String = texto.hashCode().toString()

/** Junta los espacios y quita los saltos de línea: la voz no necesita el formato. */
fun limpiarTexto(texto: String): String =
    texto.replace('\n', ' ').replace('\r', ' ').replace(Regex("\\s+"), " ").trim()

/**
 * Corta el aviso en [maximo] caracteres sin partir una palabra por la mitad. El
 * corte se nota porque termina en puntos suspensivos, que la voz no lee.
 */
fun recortarAviso(texto: String, maximo: Int = TOPE_AVISO): String {
    if (texto.length <= maximo) return texto
    val corte = texto.substring(0, maximo)
    val espacio = corte.lastIndexOf(' ')
    val limpio = if (espacio > maximo / 2) corte.substring(0, espacio) else corte
    return limpio.trimEnd().trimEnd(',', '.', ';', ':') + "…"
}

// ---------------------------------------------------------------- guardado ---
// Todo se guarda como texto plano, una cosa por línea, para que el mismo código
// que escribe sea el que lee y se pueda probar sin Android.

/** Las apps que alguna vez avisaron: paquete y hora de la última vez. */
fun leerAppsVistas(texto: String): Map<String, Long> {
    if (texto.isBlank()) return emptyMap()
    val salida = LinkedHashMap<String, Long>()
    for (linea in texto.split("\n")) {
        if (linea.isBlank()) continue
        val partes = linea.split("\t")
        if (partes.size < 2) continue
        val hora = partes[1].toLongOrNull() ?: continue
        salida[partes[0]] = hora
    }
    return salida
}

fun escribirAppsVistas(mapa: Map<String, Long>): String =
    mapa.entries.joinToString("\n") { "${it.key}\t${it.value}" }

/** Las apps desmarcadas. Se guardan las excepciones, no la lista entera. */
fun leerSilenciadas(texto: String): Set<String> =
    texto.split("\n").map { it.trim() }.filter { it.isNotBlank() }.toSet()

fun escribirSilenciadas(paquetes: Set<String>): String = paquetes.joinToString("\n")

/** Lo último que se dijo de cada notificación, por su clave. */
fun leerMemoria(texto: String): Map<String, Recuerdo> {
    if (texto.isBlank()) return emptyMap()
    val salida = LinkedHashMap<String, Recuerdo>()
    for (linea in texto.split("\n")) {
        if (linea.isBlank()) continue
        val partes = linea.split("\t")
        if (partes.size < 4) continue
        val hora = partes[1].toLongOrNull() ?: continue
        val cuantos = partes[2].toIntOrNull() ?: continue
        salida[partes[0]] = Recuerdo(hora, cuantos, partes[3])
    }
    return salida
}

/** Cuántas claves se recuerdan. Las viejas se van solas. */
const val TOPE_MEMORIA = 80

/** Cuánto dura un recuerdo. Pasado ese tiempo, la misma notificación es nueva. */
const val CADUCIDAD_MEMORIA_MS = 30L * 60L * 1000L

fun escribirMemoria(mapa: Map<String, Recuerdo>, ahora: Long): String {
    val lineas = ArrayList<String>()
    val vivas = mapa.entries.filter { ahora - it.value.cuando < CADUCIDAD_MEMORIA_MS }
    for (par in vivas.toList().takeLast(TOPE_MEMORIA)) {
        val recuerdo = par.value
        lineas.add(par.key + "\t" + recuerdo.cuando + "\t" + recuerdo.cuantos +
            "\t" + recuerdo.huella)
    }
    return lineas.joinToString("\n")
}

/**
 * El orden de la lista de apps: la que avisó más recientemente arriba. Las que
 * nunca avisaron no están aquí; para esas está "Ver todas las aplicaciones".
 */
fun appsPorUltimaVez(vistas: Map<String, Long>): List<String> =
    vistas.entries.sortedByDescending { it.value }.map { it.key }

/**
 * Quita de la lista las apps que ya no están instaladas, para que no queden
 * renglones fantasma. [existe] lo contesta el teléfono.
 */
fun limpiarFantasmas(vistas: Map<String, Long>, existe: (String) -> Boolean): Map<String, Long> =
    vistas.filterKeys { existe(it) }

fun limpiarSilenciadas(silenciadas: Set<String>, existe: (String) -> Boolean): Set<String> =
    silenciadas.filter { existe(it) }.toSet()

// ------------------------------------------------------- la voz del aviso ---

/** Con qué motor, voz, velocidad y tono se dice una cosa. */
data class VozElegida(val motor: String, val voz: String, val velocidad: Int, val tono: Int)

/** La voz compartida: la que se elige en el apartado Voz y usan las dos cosas. */
fun vozCompartida(a: Ajustes): VozElegida =
    VozElegida(a.motor, a.voz, a.velocidad, a.tono)

/**
 * La voz de las notificaciones: la propia si José eligió una, y si no la misma
 * de las llamadas. Heredar es el valor por defecto a propósito: quien no
 * configure nada no tiene dos lugares que mantener.
 */
fun vozDeAvisos(a: Ajustes): VozElegida =
    if (a.vozPropia) {
        VozElegida(a.motorAvisos, a.vozAvisos, a.velocidadAvisos, a.tonoAvisos)
    } else {
        vozCompartida(a)
    }

/**
 * La voz que de verdad se usa en los avisos. Si eligió una propia pero ese motor
 * ya no está en el teléfono, se cae a la de llamadas en vez de quedarse mudo.
 */
fun vozDeAvisosQueSirve(a: Ajustes, motorDisponible: Boolean): VozElegida =
    if (a.vozPropia && motorDisponible) vozDeAvisos(a) else vozCompartida(a)

/** Lo que dice el renglón de la voz en el apartado de Notificaciones. */
fun etiquetaVozDeAvisos(a: Ajustes, nombreMotor: String, motorDisponible: Boolean): String = when {
    !a.vozPropia -> "la misma que en el apartado Voz"
    !motorDisponible -> "la del apartado Voz, porque la elegida ya no está en el teléfono"
    else -> {
        val motor = nombreMotor.ifBlank { a.motorAvisos.ifBlank { "el del sistema" } }
        "$motor, ${etiquetaVoz(a.vozAvisos)}"
    }
}
