package com.joseflores.aviso

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val VERSION = "0.1.14"
const val REPOSITORIO = "https://github.com/josefrs77-sudo/aviso"

class MainActivity : ComponentActivity() {

    private lateinit var almacen: AlmacenAjustes
    private val estado = mutableStateOf(Ajustes())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        almacen = AlmacenAjustes(this)
        estado.value = almacen.leer()
        if (estado.value.activo || estado.value.avisosActivos) {
            arrancarServicioVoz(this)
        }
        setContent {
            TemaAviso {
                AppAviso(estado, almacen)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        estado.value = almacen.leer()
    }
}

@Composable
fun TemaAviso(contenido: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF7FD1C1),
            onPrimary = Color(0xFF0E1414),
            background = Color(0xFF0E1414),
            onBackground = Color(0xFFF2F5F4),
            surface = Color(0xFF161D1D),
            onSurface = Color(0xFFF2F5F4)
        ),
        content = contenido
    )
}

sealed interface Pantalla {
    data object Inicio : Pantalla
    data object Llamadas : Pantalla
    data object Voz : Pantalla
    data object Notificaciones : Pantalla
    data object TodasLasApps : Pantalla
    data object VozAvisos : Pantalla
    data object Menu : Pantalla
    data object Voces : Pantalla
    data object Motores : Pantalla
    data object Acerca : Pantalla
    data object Historial : Pantalla
    data object HistorialPorApp : Pantalla
}

@Composable
fun AppAviso(estado: MutableState<Ajustes>, almacen: AlmacenAjustes) {
    val contexto = LocalContext.current
    var pantalla by remember { mutableStateOf<Pantalla>(Pantalla.Inicio) }
    // El motor y la voz se abren desde Llamadas y desde Notificaciones, así que
    // la pantalla tiene que volver a donde se abrió y saber para cuál de las dos
    // se está eligiendo.
    var volverDeVoz by remember { mutableStateOf<Pantalla>(Pantalla.Llamadas) }
    var vozParaAvisos by remember { mutableStateOf(false) }
    val abrirVoz: (Pantalla, Pantalla, Boolean) -> Unit = { destino, volver, paraAvisos ->
        volverDeVoz = volver
        vozParaAvisos = paraAvisos
        pantalla = destino
    }

    BackHandler(enabled = pantalla != Pantalla.Inicio) { pantalla = Pantalla.Inicio }

    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            when (pantalla) {
                Pantalla.Inicio -> Inicio(estado, almacen, contexto) { pantalla = it }
                Pantalla.Llamadas ->
                    PantallaLlamadas(estado, almacen, contexto) { pantalla = it }
                Pantalla.Voz -> PantallaVoz(estado, almacen, contexto, abrirVoz)
                Pantalla.Notificaciones ->
                    PantallaNotificaciones(estado, almacen, contexto) { pantalla = it }
                Pantalla.TodasLasApps ->
                    PantallaTodasLasApps(estado, almacen, contexto) { pantalla = it }
                Pantalla.Menu -> PantallaMenu(estado, almacen, contexto) { pantalla = it }
                Pantalla.Voces ->
                    PantallaVoces(estado, almacen, contexto, volverDeVoz, vozParaAvisos) {
                        pantalla = it
                    }
                Pantalla.Motores ->
                    PantallaMotores(estado, almacen, contexto, volverDeVoz, vozParaAvisos) {
                        pantalla = it
                    }
                Pantalla.VozAvisos ->
                    PantallaVozAvisos(estado, almacen, contexto, abrirVoz) { pantalla = it }
                Pantalla.Acerca -> PantallaAcerca()
                Pantalla.Historial ->
                    PantallaHistorial(estado, almacen) { pantalla = it }
                Pantalla.HistorialPorApp ->
                    PantallaHistorialPorApp(estado, almacen) { pantalla = it }
            }
        }
    }
}

@Composable
fun Inicio(
    estado: MutableState<Ajustes>,
    almacen: AlmacenAjustes,
    contexto: Context,
    ir: (Pantalla) -> Unit
) {
    val ajustes = estado.value

    Text(
        text = "Aviso",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = "Dice en voz alta quién llama mientras suena el teléfono.",
        style = MaterialTheme.typography.bodyLarge
    )
    Spacer(Modifier.height(16.dp))

    // El interruptor vive en el menú, como pidió José: se toca poco y en la
    // pantalla principal robaría un deslizamiento. Aquí solo se dice cómo está,
    // para que nunca se quede sin saber por qué no anunció nada.
    Text(
        text = if (ajustes.activo) {
            "Aviso activado."
        } else {
            "Aviso desactivado. Ábrelo en Menú y actívalo."
        },
        style = MaterialTheme.typography.bodyLarge,
        color = if (ajustes.activo) {
            MaterialTheme.colorScheme.onBackground
        } else {
            MaterialTheme.colorScheme.primary
        }
    )
    Spacer(Modifier.height(8.dp))

    if (ajustes.activo && !accesibilidadActiva(contexto)) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Falta encender el permiso de accesibilidad. Está en Llamadas.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }

    if (ajustes.activo &&
        ContextCompat.checkSelfPermission(contexto, Manifest.permission.READ_PHONE_STATE) !=
        PackageManager.PERMISSION_GRANTED
    ) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Falta el permiso de teléfono. Está en Llamadas.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }

    if (ajustes.activo && !tienePermisoDeContactos(contexto)) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Permiso de contactos sin dar. No hace falta: el nombre sale si la " +
                "pantalla de la llamada lo trae escrito, y si no, se dice el número. Se puede " +
                "dar después, en Llamadas.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }

    Fila("Llamadas") { ir(Pantalla.Llamadas) }
    Fila("Notificaciones") { ir(Pantalla.Notificaciones) }
    Fila("Voz") { ir(Pantalla.Voz) }
    Fila("Menú") { ir(Pantalla.Menu) }
}

@Composable
fun PantallaMenu(
    estado: MutableState<Ajustes>,
    almacen: AlmacenAjustes,
    contexto: Context,
    ir: (Pantalla) -> Unit
) {
    val ajustes = estado.value
    val lanzadorPermiso = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    Text(
        text = "Menú",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))

    FilaConValor("Aviso", if (ajustes.activo) "Activado" else "Desactivado") {
        val nuevo = !ajustes.activo
        if (nuevo) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(contexto, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                lanzadorPermiso.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            arrancarServicioVoz(contexto)
        } else if (!ajustes.avisosActivos) {
            // Si los avisos de notificaciones siguen prendidos, el servicio se
            // queda: es el que mantiene la voz disponible en segundo plano.
            contexto.stopService(Intent(contexto, ServicioVoz::class.java))
            Voz.detener()
        }
        almacen.guardarActivo(nuevo)
        estado.value = almacen.leer()
        if (nuevo) "Activado" else "Desactivado"
    }
    Fila("Notificaciones") { ir(Pantalla.Notificaciones) }
    Text(
        text = "Los avisos de notificaciones se prenden y se apagan en su propio " +
            "apartado, no con este interruptor.",
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(Modifier.height(8.dp))

    Fila("Acerca de") { ir(Pantalla.Acerca) }
}

@Composable
fun PantallaLlamadas(
    estado: MutableState<Ajustes>,
    almacen: AlmacenAjustes,
    contexto: Context,
    ir: (Pantalla) -> Unit
) {
    val ajustes = estado.value
    val foco = LocalFocusManager.current

    Text(
        text = "Llamadas",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))

    OutlinedTextField(
        value = ajustes.prefijo,
        onValueChange = { nuevo ->
            almacen.guardarPrefijo(nuevo)
            estado.value = almacen.leer()
        },
        label = { Text("Texto antes del nombre") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { foco.clearFocus() }),
        modifier = Modifier.fillMaxWidth()
    )
    Text(
        text = "Se puede dejar vacío. Ejemplo: Llamada entrante de Juan.",
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(Modifier.height(8.dp))

    FilaConValor("Qué leer", etiquetaQueLeer(ajustes.queLeer)) {
        val nuevo = siguienteQueLeer(ajustes.queLeer)
        almacen.guardarQueLeer(nuevo)
        estado.value = almacen.leer()
        etiquetaQueLeer(nuevo)
    }

    FilaConValor("Repeticiones", etiquetaRepeticiones(ajustes.repeticiones)) {
        val nuevo = siguienteRepeticiones(ajustes.repeticiones)
        almacen.guardarVeces(nuevo)
        estado.value = almacen.leer()
        etiquetaRepeticiones(nuevo)
    }

    Fila("La voz se elige en el apartado Voz") { ir(Pantalla.Voz) }
    Text(
        text = "Ahí están el motor, la voz, la velocidad, el tono y el canal de audio. Son " +
            "los mismos para las llamadas y para las notificaciones.",
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(Modifier.height(16.dp))

    FilaConValor(
        "Permiso de accesibilidad",
        if (accesibilidadActiva(contexto)) "Activado" else "Desactivado"
    ) {
        contexto.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        ""
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Text(
            text = "Si el interruptor de accesibilidad sale gris, primero hay que abrir " +
                "Ajustes, Aplicaciones, Aviso, el menú de tres puntos arriba a la derecha, " +
                "y elegir Permitir ajustes restringidos.",
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(8.dp))
    }

    var telefonoConcedido by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(contexto, Manifest.permission.READ_PHONE_STATE) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val lanzadorTelefono = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido -> telefonoConcedido = concedido }

    FilaConValor("Permiso de teléfono", if (telefonoConcedido) "Concedido" else "Negado") {
        if (telefonoConcedido) {
            contexto.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(
                    android.net.Uri.parse("package:${contexto.packageName}")
                )
            )
        } else {
            lanzadorTelefono.launch(Manifest.permission.READ_PHONE_STATE)
        }
        ""
    }
    Text(
        text = "Sirve para saber cuándo suena el teléfono: así la app no lee la pantalla " +
            "cuando no hay llamada, y puede repetir el aviso hasta que termine el tono.",
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(Modifier.height(8.dp))

    var contactosConcedidos by remember { mutableStateOf(tienePermisoDeContactos(contexto)) }
    val lanzadorContactos = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { concedido -> contactosConcedidos = concedido }

    FilaConValor("Permiso de contactos", if (contactosConcedidos) "Concedido" else "Negado") {
        if (contactosConcedidos) {
            contexto.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(
                    android.net.Uri.parse("package:${contexto.packageName}")
                )
            )
        } else {
            lanzadorContactos.launch(Manifest.permission.READ_CONTACTS)
        }
        ""
    }
    Text(
        text = "Sirve para buscar en la agenda el nombre del número que llama: la pantalla " +
            "de la llamada del teléfono no lo escribe. Sin este permiso se anuncia solo el número.",
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(Modifier.height(8.dp))

    FilaConValor("Texto crudo en el diagnóstico", if (ajustes.textoCrudo) "Sí" else "No") {
        val nuevo = !ajustes.textoCrudo
        almacen.guardarTextoCrudo(nuevo)
        estado.value = almacen.leer()
        if (nuevo) "Sí" else "No"
    }
    Text(
        text = "El texto crudo es lo que la app leyó de la pantalla, tal cual. Solo se " +
            "guarda cuando la llamada está sonando y la ventana es la de la llamada.",
        style = MaterialTheme.typography.bodySmall
    )

    var confirmarBorrado by remember { mutableStateOf(false) }
    Fila("Borrar el diagnóstico") { confirmarBorrado = true }

    if (confirmarBorrado) {
        AlertDialog(
            onDismissRequest = { confirmarBorrado = false },
            title = { Text("Borrar el diagnóstico") },
            text = { Text("Se borra lo que se guardó de la última llamada: nombre, número, repeticiones y texto leído.") },
            confirmButton = {
                TextButton(onClick = {
                    almacen.borrarDiagnostico()
                    estado.value = almacen.leer()
                    confirmarBorrado = false
                }) { Text("Borrar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmarBorrado = false }) { Text("Cancelar") }
            }
        )
    }

    // El diagnóstico se refresca solo mientras esta pantalla está abierta: la
    // llamada puede entrar con la app a la vista y el dato tiene que aparecer sin
    // tocar nada. No mueve el foco: el lector lo lee cuando el usuario lo enfoca.
    var ultimo by remember { mutableStateOf(almacen.leer()) }
    LaunchedEffect(Unit) {
        while (true) {
            ultimo = almacen.leer()
            delay(1500)
        }
    }

    Text(
        text = "Última llamada",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() }
    )
    Text(
        text = textoDiagnostico(ultimo),
        style = MaterialTheme.typography.bodyMedium
    )
}

/** El diagnóstico en palabras, para leerlo de un tirón al enfocarlo. */
fun textoDiagnostico(a: Ajustes): String {
    val partes = ArrayList<String>()

    if (a.diagnostico.isBlank()) {
        partes.add("Todavía no leyó ninguna llamada.")
    } else {
        val numero = a.ultimoNumero.ifBlank { "sin número" }
        val veces = when (a.ultimasRepeticiones) {
            0 -> "ninguna vez todavía"
            1 -> "1 vez"
            else -> "${a.ultimasRepeticiones} veces"
        }
        partes.add(lineaDeNombre(a.origenNombre, a.ultimoNombre, a.motivoNombre))
        partes.add("Número: $numero. Repetido: $veces.\n${a.diagnostico}")
    }

    partes.add(lineaDeServicio(horaDe(a.servicioConectado)))
    if (a.transiciones.isNotBlank()) {
        partes.add("Estado de llamada: " + a.transiciones.split("\n").joinToString("; ") + ".")
    } else if (a.estadoLlamada.isNotBlank()) {
        partes.add("Estado de llamada según el teléfono: ${a.estadoLlamada}.")
    }
    partes.add(
        lineaDeVentana(a.ventanaPaquete, a.ventanaClase, horaDe(a.ventanaHora), a.ventanaEsCandidata)
    )
    if (a.ventanasAbiertas.isNotBlank()) {
        partes.add(lineaDeVentanasAbiertas(a.ventanasAbiertas))
    }
    if (a.lecturas.isNotBlank()) {
        partes.add("Lecturas de la ventana: " + a.lecturas.split("\n").joinToString(" | ") + ".")
    }
    if (a.motivoDescarte.isNotBlank()) {
        partes.add("Último descarte: ${a.motivoDescarte}.")
    }

    return partes.joinToString("\n")
}

/** La hora de una marca de tiempo, o vacío si no hay marca. */
fun horaDe(marca: Long): String =
    if (marca <= 0L) "" else SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(marca))

/**
 * El apartado de la voz: una sola para las llamadas y las notificaciones.
 *
 * Antes vivía dentro de Llamadas y no tenía sentido ahí: es la voz de toda la
 * app. Lo que se cambie aquí se oye en las dos cosas.
 */
@Composable
fun PantallaVoz(
    estado: MutableState<Ajustes>,
    almacen: AlmacenAjustes,
    contexto: Context,
    abrirVoz: (Pantalla, Pantalla, Boolean) -> Unit
) {
    val ajustes = estado.value
    var nombreMotor by remember { mutableStateOf("") }

    LaunchedEffect(ajustes.motor) {
        Motor.nombreDelMotor(contexto, ajustes.motor) { nombreMotor = it }
    }

    Text(
        text = "Voz",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))

    Text(
        text = "Es una sola voz para las llamadas y para las notificaciones. Si se quiere " +
            "una voz aparte solo para las notificaciones, se elige en el apartado " +
            "Notificaciones.",
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(16.dp))

    // El motor no se elige a ciegas: se dice cuál responde de verdad, que en un
    // Samsung es el de Google aunque se pida el de Samsung.
    Fila("Motor de voz: ${nombreMotor.ifBlank { "buscándolo…" }}") {
        abrirVoz(Pantalla.Motores, Pantalla.Voz, false)
    }
    Text(
        text = "Se puede elegir cualquiera de los que tenga el teléfono. El del sistema es " +
            "el mismo que usa el lector de pantalla.",
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(Modifier.height(8.dp))

    Fila("Voz: ${etiquetaVoz(ajustes.voz)}") { abrirVoz(Pantalla.Voces, Pantalla.Voz, false) }

    FilaConValor("Velocidad", etiquetaVelocidad(ajustes.velocidad)) {
        val nuevo = siguienteVelocidad(ajustes.velocidad)
        almacen.guardarVelocidad(nuevo)
        estado.value = almacen.leer()
        Voz.iniciar(contexto, almacen.leer())
        etiquetaVelocidad(nuevo)
    }

    FilaConValor("Tono", etiquetaTono(ajustes.tono)) {
        val nuevo = siguienteTono(ajustes.tono)
        almacen.guardarTono(nuevo)
        estado.value = almacen.leer()
        Voz.iniciar(contexto, almacen.leer())
        etiquetaTono(nuevo)
    }

    FilaConValor("Canal de audio", etiquetaCanal(ajustes.canal)) {
        val nuevo = siguienteCanal(ajustes.canal)
        almacen.guardarCanal(nuevo)
        estado.value = almacen.leer()
        Voz.iniciar(contexto, almacen.leer())
        etiquetaCanal(nuevo)
    }
    Text(
        text = notaDelCanal(ajustes.canal),
        style = MaterialTheme.typography.bodySmall
    )
    Text(
        text = "Es el mismo canal para las llamadas y para las notificaciones. El de " +
            "notificaciones es el que ya respeta el silencio y el No molestar del teléfono.",
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(Modifier.height(8.dp))

    Fila("Probar la voz") {
        Voz.iniciar(contexto, ajustes)
        val ejemplo = armarAnuncio(
            ajustes.queLeer,
            ajustes.prefijo,
            "Juan",
            agruparNumero("8712345678")
        ) ?: "Llamada entrante"
        Voz.hablar(ejemplo, 1, false, { false })
    }

    Fila("Restablecer la voz") {
        almacen.restablecerVoz()
        estado.value = almacen.leer()
        Voz.iniciar(contexto, almacen.leer())
    }
}

@Composable
fun PantallaMotores(
    estado: MutableState<Ajustes>,
    almacen: AlmacenAjustes,
    contexto: Context,
    volver: Pantalla = Pantalla.Llamadas,
    paraAvisos: Boolean = false,
    ir: (Pantalla) -> Unit
) {
    val ajustes = estado.value
    val motorActual = if (paraAvisos) ajustes.motorAvisos else ajustes.motor
    var comprobando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf("") }
    var real by remember { mutableStateOf<String?>(null) }
    val motores = remember(motorActual) { Motor.motores(contexto) }

    fun guardar(cual: String) {
        if (paraAvisos) {
            almacen.guardarMotorAvisos(cual)
            almacen.guardarVozAvisos("")
        } else {
            almacen.guardarMotor(cual)
            almacen.guardarVoz("")
        }
        val leidos = almacen.leer()
        estado.value = leidos
        Voz.iniciar(contexto, leidos)
        Voz.iniciarAvisos(contexto, leidos)
    }

    Text(
        text = if (paraAvisos) "Motor de las notificaciones" else "Motor de voz",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))

    Fila(
        if (volver == Pantalla.Notificaciones) {
            "Volver a Notificaciones"
        } else if (volver == Pantalla.VozAvisos) {
            "Volver a la voz de las notificaciones"
        } else if (volver == Pantalla.Voz) {
            "Volver a Voz"
        } else {
            "Volver a Llamadas"
        }
    ) { ir(volver) }

    Text(
        text = "El motor es el programa del teléfono que pone la voz. El del sistema es " +
            "el que el teléfono tenga puesto, el mismo que usa el lector de pantalla.",
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(Modifier.height(8.dp))

    if (comprobando) {
        Text(
            text = "Comprobando el motor…",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(8.dp))
    }

    for (m in motores) {
        FilaElegible(m.etiqueta, motorActual == m.paquete) {
            if (m.paquete.isBlank()) {
                // El del sistema: no hay nada que comprobar.
                guardar("")
            } else {
                // Antes de darlo por bueno se le pregunta al teléfono con cuál
                // contestó: en un Samsung, pedir el de Samsung contesta Google.
                comprobando = true
                Motor.motorQueResponde(contexto, m.paquete) { contesto ->
                    comprobando = false
                    real = contesto
                    val decision = decidirMotor(m.paquete, contesto)
                    if (decision.avisar) {
                        aviso = m.paquete
                    } else {
                        guardar(m.paquete)
                    }
                }
            }
        }
    }

    if (aviso.isNotBlank()) {
        val pedido = aviso
        AlertDialog(
            onDismissRequest = { aviso = "" },
            title = { Text("Motor de voz") },
            text = {
                Text(
                    avisoDeMotor(
                        Motor.nombreDeMotor(contexto, pedido),
                        Motor.nombreDeMotor(contexto, real ?: "")
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    aviso = ""
                    guardar(pedido)
                }) { Text("Continuar") }
            },
            dismissButton = {
                TextButton(onClick = { aviso = "" }) { Text("Volver") }
            }
        )
    }
}

@Composable
fun PantallaVoces(
    estado: MutableState<Ajustes>,
    almacen: AlmacenAjustes,
    contexto: Context,
    volver: Pantalla = Pantalla.Llamadas,
    paraAvisos: Boolean = false,
    ir: (Pantalla) -> Unit
) {
    val ajustes = estado.value
    val motorActual = if (paraAvisos) ajustes.motorAvisos else ajustes.motor
    val vozActual = if (paraAvisos) ajustes.vozAvisos else ajustes.voz
    var voces by remember { mutableStateOf<List<Motor.OpcionDeVoz>?>(null) }

    LaunchedEffect(motorActual) {
        Motor.voces(contexto, motorActual) { voces = it }
    }

    fun guardar(cual: String) {
        if (paraAvisos) almacen.guardarVozAvisos(cual) else almacen.guardarVoz(cual)
        val leidos = almacen.leer()
        estado.value = leidos
        Voz.iniciar(contexto, leidos)
        Voz.iniciarAvisos(contexto, leidos)
    }

    Text(
        text = if (paraAvisos) "Voz de las notificaciones" else "Voz",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))

    Fila(
        if (volver == Pantalla.Notificaciones) {
            "Volver a Notificaciones"
        } else if (volver == Pantalla.VozAvisos) {
            "Volver a la voz de las notificaciones"
        } else if (volver == Pantalla.Voz) {
            "Volver a Voz"
        } else {
            "Volver a Llamadas"
        }
    ) { ir(volver) }

    FilaElegible("La del motor", vozActual.isBlank()) { guardar("") }

    val lista = voces
    when {
        lista == null -> Text(
            text = "Buscando las voces del teléfono…",
            style = MaterialTheme.typography.bodyMedium
        )
        lista.isEmpty() -> Text(
            text = "Este motor no ofrece voces para elegir. Se queda la del motor.",
            style = MaterialTheme.typography.bodyMedium
        )
        else -> {
            Text(
                text = "Voces del teléfono: ${lista.size}. Solo se muestran las que ya " +
                    "están descargadas y no piden internet.",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(8.dp))
            for (v in lista) {
                FilaElegible(v.etiqueta, vozActual == v.id) { guardar(v.id) }
            }
        }
    }
}

/**
 * La voz de las notificaciones: por defecto la misma de Llamadas, o una propia
 * con su motor, su voz, su velocidad y su tono.
 */
@Composable
fun PantallaVozAvisos(
    estado: MutableState<Ajustes>,
    almacen: AlmacenAjustes,
    contexto: Context,
    abrirVoz: (Pantalla, Pantalla, Boolean) -> Unit,
    ir: (Pantalla) -> Unit
) {
    val ajustes = estado.value
    var nombreMotor by remember { mutableStateOf("") }
    val disponible = remember(ajustes.motorAvisos, ajustes.vozPropia) {
        Voz.motorEstaEnElTelefono(contexto, ajustes)
    }

    LaunchedEffect(ajustes.motorAvisos, ajustes.vozPropia) {
        if (ajustes.vozPropia) {
            Motor.nombreDelMotor(contexto, ajustes.motorAvisos) { nombreMotor = it }
        }
    }

    Text(
        text = "Voz de las notificaciones",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))

    Fila("Volver a Notificaciones") { ir(Pantalla.Notificaciones) }

    Text(
        text = "Por defecto las notificaciones usan la misma voz que el resto de la app, la " +
            "del apartado Voz: lo que se cambie ahí se oye aquí también, y no hay dos " +
            "lugares que mantener.",
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(Modifier.height(8.dp))

    FilaElegible("La misma del apartado Voz", !ajustes.vozPropia) {
        almacen.guardarVozPropia(false)
        val leidos = almacen.leer()
        estado.value = leidos
        Voz.iniciar(contexto, leidos)
        Voz.cerrarAvisos()
    }

    FilaElegible("Una voz propia para las notificaciones", ajustes.vozPropia) {
        if (!ajustes.vozPropia) {
            // Arranca con lo mismo que tiene Llamadas: así, al separarla, la voz
            // no cambia de golpe.
            almacen.guardarMotorAvisos(ajustes.motor)
            almacen.guardarVozAvisos(ajustes.voz)
            almacen.guardarVelocidadAvisos(ajustes.velocidad)
            almacen.guardarTonoAvisos(ajustes.tono)
            almacen.guardarVozPropia(true)
            val leidos = almacen.leer()
            estado.value = leidos
            Voz.iniciarAvisos(contexto, leidos)
        }
    }

    if (!ajustes.vozPropia) return

    Spacer(Modifier.height(8.dp))
    if (!disponible) {
        Text(
            text = "El motor elegido ya no está en el teléfono, así que las notificaciones " +
                "están usando la voz de Llamadas. Se puede elegir otro motor aquí abajo.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(8.dp))
    }

    Fila("Motor de voz: ${nombreMotor.ifBlank { "buscándolo…" }}") {
        abrirVoz(Pantalla.Motores, Pantalla.VozAvisos, true)
    }
    Fila("Voz: ${etiquetaVoz(ajustes.vozAvisos)}") {
        abrirVoz(Pantalla.Voces, Pantalla.VozAvisos, true)
    }
    FilaConValor("Velocidad", etiquetaVelocidad(ajustes.velocidadAvisos)) {
        val nuevo = siguienteVelocidad(ajustes.velocidadAvisos)
        almacen.guardarVelocidadAvisos(nuevo)
        val leidos = almacen.leer()
        estado.value = leidos
        Voz.iniciarAvisos(contexto, leidos)
        etiquetaVelocidad(nuevo)
    }
    FilaConValor("Tono", etiquetaTono(ajustes.tonoAvisos)) {
        val nuevo = siguienteTono(ajustes.tonoAvisos)
        almacen.guardarTonoAvisos(nuevo)
        val leidos = almacen.leer()
        estado.value = leidos
        Voz.iniciarAvisos(contexto, leidos)
        etiquetaTono(nuevo)
    }
    Spacer(Modifier.height(8.dp))
    Fila("Probar la voz de las notificaciones") {
        Voz.iniciarAvisos(contexto, ajustes)
        Voz.hablarAviso(contexto, ajustes, "WhatsApp, Juan: ¿vienes?")
    }
}

@Composable
fun PantallaAcerca() {
    Text(
        text = "Acerca de",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = "Aviso de notificaciones y llamadas",
        style = MaterialTheme.typography.titleMedium
    )
    Text("Versión $VERSION", style = MaterialTheme.typography.bodyLarge)
    Spacer(Modifier.height(8.dp))
    Text(
        text = "Esta primera versión solo anuncia llamadas. Lee la pantalla de la llamada " +
            "entrante para saber el nombre y el número, sin pedir el papel de identificador " +
            "de llamadas.",
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(8.dp))
    Text("Código: $REPOSITORIO", style = MaterialTheme.typography.bodyMedium)
    Text("Licencia Apache 2.0", style = MaterialTheme.typography.bodyMedium)
}

/** Un renglón que se toca y no muestra ningún valor. */
@Composable
fun Fila(etiqueta: String, alTocar: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = alTocar)
            .padding(horizontal = 4.dp, vertical = 16.dp)
    ) {
        Text(
            text = etiqueta,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

/**
 * Un renglón que se toca para cambiar un valor.
 *
 * La etiqueta y el valor van separados a propósito:
 *
 * - El valor se expone como estado (`stateDescription`), que es lo que el marco
 *   lee como "en qué estado está esto".
 * - El texto se vuelve a crear cuando cambia el valor (`key`), para que ningún
 *   lector se quede con el nodo viejo. Eso es lo que pasaba antes, y pasaba
 *   igual con Jieshuo y con TalkBack.
 * - Y al tocar se anuncia el valor nuevo con `announceForAccessibility`, una
 *   sola vez. Si el nodo se refresca bien, el anuncio sobra pero no estorba; si
 *   el lector se quedara con el nodo viejo, de todos modos se entera. Es la red
 *   de seguridad que no depende del refresco.
 *
 * `alTocar` devuelve el valor nuevo ya escrito, para anunciar ese y no el viejo.
 */
/**
 * Un renglón de una lista donde se elige una cosa: dice si está elegido y, al
 * tocarlo, lo anuncia. La forma es la de docs/renglones.md: etiqueta fija, el
 * estado como descripción de estado y el anuncio al tocar.
 */
@Composable
fun FilaElegible(etiqueta: String, elegida: Boolean, alTocar: () -> Unit) {
    val vista = LocalView.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.RadioButton) {
                alTocar()
                vista.announceForAccessibility("Elegida: $etiqueta")
            }
            .semantics { stateDescription = if (elegida) "Elegida" else "No elegida" }
            .padding(horizontal = 4.dp, vertical = 16.dp)
    ) {
        Text(
            text = etiqueta,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
fun FilaConValor(etiqueta: String, valor: String, alTocar: () -> String) {
    val vista = LocalView.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) {
                val nuevo = alTocar()
                if (nuevo.isNotEmpty()) {
                    vista.announceForAccessibility("$etiqueta: $nuevo")
                }
            }
            .semantics { stateDescription = valor }
            .padding(horizontal = 4.dp, vertical = 16.dp)
    ) {
        Text(
            text = etiqueta,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        // El valor se recrea cuando cambia, para que el nodo que lo muestra no
        // sea el mismo de antes. Se recrea solo el texto, no el renglón: si se
        // recreara el renglón entero, el foco del lector podría saltar a otro
        // lado en cada cambio, y eso sería peor que el problema.
        key(valor) {
            Text(
                text = valor,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                // Se ve, pero no se lee dos veces: el valor ya va como estado.
                modifier = Modifier.clearAndSetSemantics { }
            )
        }
    }
}

/** Si el servicio de accesibilidad de esta app está encendido. */
fun accesibilidadActiva(contexto: Context): Boolean {
    val esperado = ComponentName(contexto, ServicioLlamadas::class.java).flattenToString()
    val habilitados = Settings.Secure.getString(
        contexto.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return habilitados.split(':').any { it.equals(esperado, ignoreCase = true) }
}

fun arrancarServicioVoz(contexto: Context) {
    val intencion = Intent(contexto, ServicioVoz::class.java)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        contexto.startForegroundService(intencion)
    } else {
        contexto.startService(intencion)
    }
}

/** Una app en la lista de la pantalla de notificaciones. */
data class FilaDeApp(val paquete: String, val etiqueta: String, val avisa: Boolean)

/**
 * El apartado de las notificaciones: el acceso, el interruptor, cuándo hablar,
 * las apps que avisan y la voz.
 *
 * La lista de apps se arma al abrir la pantalla y no se vuelve a ordenar
 * mientras está abierta: si se reordenara sola, un mensaje que llega movería los
 * renglones bajo el dedo mientras el lector los recorre.
 */
@Composable
fun PantallaNotificaciones(
    estado: MutableState<Ajustes>,
    almacen: AlmacenAjustes,
    contexto: Context,
    ir: (Pantalla) -> Unit
) {
    val ajustes = estado.value
    val acceso = notificacionesPermitidas(contexto)
    val lanzadorAvisos = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    var filas by remember { mutableStateOf<List<FilaDeApp>?>(null) }

    LaunchedEffect(Unit) {
        val leidos = almacen.leer()
        val vistas = leerAppsVistas(leidos.appsVistas)
        val silenciadas = leerSilenciadas(leidos.appsSinAviso)
        // Las apps que ya no están en el teléfono no dejan renglón fantasma: se
        // caen de la lista y del guardado.
        val vivas = limpiarFantasmas(vistas) { existeApp(contexto, it) }
        val siguen = limpiarSilenciadas(silenciadas) { existeApp(contexto, it) }
        if (vivas.size != vistas.size) almacen.guardarAppsVistas(escribirAppsVistas(vivas))
        if (siguen.size != silenciadas.size) {
            almacen.guardarAppsSinAviso(escribirSilenciadas(siguen))
        }
        filas = appsPorUltimaVez(vivas).map { paquete ->
            FilaDeApp(paquete, etiquetaDeApp(contexto, paquete), paquete !in siguen)
        }
    }

    Text(
        text = "Notificaciones",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))

    FilaConValor("Acceso a notificaciones", if (acceso) "Dado" else "No dado") {
        contexto.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        ""
    }
    Text(
        text = if (acceso) {
            "El teléfono ya deja que Aviso escuche las notificaciones."
        } else {
            "El teléfono no deja que una app se dé este acceso sola: se abre la pantalla " +
                "donde se da, y ahí hay que buscar Aviso y encenderlo. Sin esto no se oye " +
                "ninguna notificación."
        },
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(Modifier.height(8.dp))

    FilaConValor(
        "Avisar de las notificaciones",
        if (ajustes.avisosActivos) "Activado" else "Desactivado"
    ) {
        val nuevo = !ajustes.avisosActivos
        if (nuevo) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(contexto, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                lanzadorAvisos.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            // El servicio en primer plano es el que mantiene la voz disponible
            // cuando el teléfono está guardado.
            arrancarServicioVoz(contexto)
        }
        almacen.guardarAvisosActivos(nuevo)
        estado.value = almacen.leer()
        if (nuevo) "Activado" else "Desactivado"
    }
    Text(
        text = "Es un interruptor aparte del de Llamadas: se pueden tener las llamadas " +
            "prendidas y las notificaciones apagadas, o al revés.",
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(Modifier.height(16.dp))

    Text(
        text = "Historial",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))
    var apagarHistorial by remember { mutableStateOf(false) }
    FilaConValor(
        "Guardar historial de notificaciones",
        if (ajustes.historialActivo) "Sí, un día" else "No"
    ) {
        if (ajustes.historialActivo) {
            // Apagarlo borra lo guardado, así que primero se avisa.
            apagarHistorial = true
            ""
        } else {
            almacen.guardarHistorialActivo(true)
            estado.value = almacen.leer()
            "Sí, un día"
        }
    }
    Text(
        text = if (ajustes.historialActivo) {
            "Se guardan las últimas 24 horas de avisos, hasta 100, para poder consultarlos " +
                "después. Nunca se guardan códigos de verificación. Al apagarlo se borra lo " +
                "guardado."
        } else {
            "Apagado de fábrica: no se guarda nada de lo que la app dice. Al encenderlo " +
                "empieza a guardar desde ese momento."
        },
        style = MaterialTheme.typography.bodySmall
    )
    Fila("Ver el historial") { ir(Pantalla.Historial) }
    Spacer(Modifier.height(16.dp))

    if (apagarHistorial) {
        AlertDialog(
            onDismissRequest = { apagarHistorial = false },
            title = { Text("Apagar el historial") },
            text = { Text("Se va a borrar el historial y no se guardará nada más.") },
            confirmButton = {
                TextButton(onClick = {
                    almacen.guardarHistorialActivo(false)
                    almacen.guardarHistorial("")
                    estado.value = almacen.leer()
                    apagarHistorial = false
                }) { Text("Apagar") }
            },
            dismissButton = {
                val foco = remember { FocusRequester() }
                LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
                TextButton(
                    onClick = { apagarHistorial = false },
                    modifier = Modifier.focusRequester(foco)
                ) { Text("Cancelar") }
            }
        )
    }

    Text(
        text = "Cuándo hablar",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))
    for (opcion in listOf(
        CUANDO_SIEMPRE,
        CUANDO_PANTALLA_APAGADA,
        CUANDO_PANTALLA_APAGADA_SIN_LLAMADA
    )) {
        FilaElegible(etiquetaCuandoHablar(opcion), ajustes.cuandoHablar == opcion) {
            almacen.guardarCuandoHablar(opcion)
            estado.value = almacen.leer()
        }
    }
    Text(
        text = notaDeCuandoHablar(ajustes.cuandoHablar),
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(Modifier.height(16.dp))

    Text(
        text = "Aplicaciones que avisan",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))

    val lista = filas
    when {
        lista == null -> Text(
            text = "Armando la lista…",
            style = MaterialTheme.typography.bodyMedium
        )
        lista.isEmpty() -> Text(
            text = "Todavía ninguna app ha mandado una notificación. En cuanto manden una, " +
                "aparecen aquí. Mientras tanto se pueden elegir todas en el renglón de abajo.",
            style = MaterialTheme.typography.bodyMedium
        )
        else -> {
            Text(
                text = "Todas vienen marcadas. Desmarque la que no quiera oír. La que avisó " +
                    "más recientemente va primero.",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(8.dp))
            for (f in lista) {
                FilaCasilla(f.etiqueta, f.avisa) {
                    almacen.guardarSinAviso(f.paquete, f.avisa)
                    estado.value = almacen.leer()
                    filas = lista.map {
                        if (it.paquete == f.paquete) it.copy(avisa = !f.avisa) else it
                    }
                }
            }
        }
    }

    Fila("Ver todas las aplicaciones") { ir(Pantalla.TodasLasApps) }
    Spacer(Modifier.height(16.dp))

    Text(
        text = "Cómo se oye",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))
    var nombreMotorAvisos by remember { mutableStateOf("") }
    val motorDisponible = remember(ajustes.motorAvisos, ajustes.vozPropia) {
        Voz.motorEstaEnElTelefono(contexto, ajustes)
    }
    LaunchedEffect(ajustes.motorAvisos, ajustes.vozPropia) {
        if (ajustes.vozPropia) {
            Motor.nombreDelMotor(contexto, ajustes.motorAvisos) { nombreMotorAvisos = it }
        }
    }
    Fila("Voz: ${etiquetaVozDeAvisos(ajustes, nombreMotorAvisos, motorDisponible)}") {
        ir(Pantalla.VozAvisos)
    }
    Text(
        text = if (ajustes.vozPropia) {
            "Las notificaciones tienen su propia voz. Las llamadas siguen con la del " +
                "apartado Voz."
        } else {
            "Las notificaciones usan la misma voz que el resto de la app, la del apartado " +
                "Voz. Al tocar el renglón se puede elegir una voz aparte solo para las " +
                "notificaciones."
        },
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(Modifier.height(16.dp))

    // Igual que en Llamadas: se refresca solo mientras la pantalla está abierta,
    // para que una notificación que llega con la app a la vista se vea sin tocar
    // nada. No mueve el foco.
    var ultimo by remember { mutableStateOf(almacen.leer()) }
    LaunchedEffect(Unit) {
        while (true) {
            ultimo = almacen.leer()
            delay(1500)
        }
    }

    Text(
        text = "Última notificación",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() }
    )
    Text(
        text = textoDeNotificaciones(ultimo),
        style = MaterialTheme.typography.bodyMedium
    )
}

/** Lo último que se dijo o no se dijo, para saber que está funcionando. */
fun textoDeNotificaciones(a: Ajustes): String {
    val partes = ArrayList<String>()
    val ultimo = leerHistorial(a.historial).firstOrNull()
    if (ultimo == null) {
        partes.add("Todavía no ha dicho ninguna notificación.")
    } else {
        partes.add(
            "Lo último que dijo, a las ${horaDe(ultimo.hora)}: " + ultimo.frase
        )
    }
    if (a.motivoNotificacion.isNotBlank()) {
        partes.add("La última que no dijo: ${a.motivoNotificacion}.")
    }
    partes.add(
        if (a.servicioNotificaciones > 0L) {
            "El servicio de escucha está conectado desde las ${horaDe(a.servicioNotificaciones)}."
        } else {
            "El servicio de escucha no está conectado: falta el acceso, o el teléfono lo cerró."
        }
    )
    return partes.joinToString("\n")
}

/**
 * Todas las apps que tienen pantalla de inicio, para poder marcar una antes de
 * que mande su primera notificación.
 */
@Composable
fun PantallaTodasLasApps(
    estado: MutableState<Ajustes>,
    almacen: AlmacenAjustes,
    contexto: Context,
    ir: (Pantalla) -> Unit
) {
    var filas by remember { mutableStateOf<List<FilaDeApp>?>(null) }

    LaunchedEffect(Unit) {
        val silenciadas = leerSilenciadas(almacen.leer().appsSinAviso)
        filas = appsConPantallaDeInicio(contexto).map { (paquete, etiqueta) ->
            FilaDeApp(paquete, etiqueta, paquete !in silenciadas)
        }
    }

    Text(
        text = "Todas las aplicaciones",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))

    Fila("Volver a Notificaciones") { ir(Pantalla.Notificaciones) }

    val lista = filas
    when {
        lista == null -> Text(
            text = "Buscando las aplicaciones del teléfono…",
            style = MaterialTheme.typography.bodyMedium
        )
        lista.isEmpty() -> Text(
            text = "El teléfono no contestó la lista de aplicaciones.",
            style = MaterialTheme.typography.bodyMedium
        )
        else -> {
            Text(
                text = "Todas vienen marcadas, igual que en la lista corta. Desmarque la que " +
                    "no quiera oír. Van por orden de nombre.",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(8.dp))
            for (f in lista) {
                FilaCasilla(f.etiqueta, f.avisa) {
                    almacen.guardarSinAviso(f.paquete, f.avisa)
                    estado.value = almacen.leer()
                    filas = lista.map {
                        if (it.paquete == f.paquete) it.copy(avisa = !f.avisa) else it
                    }
                }
            }
        }
    }
}

/**
 * Una casilla con su app. Dice el nombre de la app y, como estado, si se avisa
 * de ella; al tocarla se anuncia cómo quedó.
 */
@Composable
fun FilaCasilla(etiqueta: String, marcada: Boolean, alTocar: () -> Unit) {
    val vista = LocalView.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Checkbox) {
                alTocar()
                val comoQuedo = if (marcada) "desmarcada" else "marcada"
                vista.announceForAccessibility("$etiqueta: $comoQuedo")
            }
            .semantics {
                stateDescription = if (marcada) {
                    "Avisar de esta app: marcada"
                } else {
                    "Avisar de esta app: desmarcada"
                }
            }
            .padding(horizontal = 4.dp, vertical = 16.dp)
    ) {
        Text(
            text = etiqueta,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

/** Si el teléfono ya le dio a Aviso el acceso a las notificaciones. */
fun notificacionesPermitidas(contexto: Context): Boolean {
    val componente = ComponentName(contexto, ServicioNotificaciones::class.java)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        val gestor = contexto.getSystemService(NotificationManager::class.java) ?: return false
        return runCatching { gestor.isNotificationListenerAccessGranted(componente) }
            .getOrDefault(false)
    }
    // Android 8.0 no tiene la consulta directa: se lee la lista del sistema.
    val habilitados = Settings.Secure.getString(
        contexto.contentResolver,
        "enabled_notification_listeners"
    ) ?: return false
    return habilitados.split(':').any {
        ComponentName.unflattenFromString(it) == componente
    }
}

/** Si la app está instalada y encendida. Para no dejar renglones fantasma. */
fun existeApp(contexto: Context, paquete: String): Boolean = runCatching {
    contexto.packageManager.getApplicationInfo(paquete, 0).enabled
}.getOrDefault(false)

/** El nombre visible de una app, o su paquete si el teléfono no lo sabe. */
fun etiquetaDeApp(contexto: Context, paquete: String): String = runCatching {
    val pm = contexto.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(paquete, 0)).toString()
}.getOrDefault(paquete)

/** Las apps con pantalla de inicio, por nombre. La propia no aparece. */
fun appsConPantallaDeInicio(contexto: Context): List<Pair<String, String>> {
    val pm = contexto.packageManager
    val intencion = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resueltas = runCatching { pm.queryIntentActivities(intencion, 0) }
        .getOrDefault(emptyList())
    return resueltas.mapNotNull { r ->
        val paquete = r.activityInfo?.packageName ?: return@mapNotNull null
        if (paquete == contexto.packageName) return@mapNotNull null
        val etiqueta = runCatching { r.loadLabel(pm).toString() }.getOrDefault(paquete)
        paquete to etiqueta
    }.distinctBy { it.first }.sortedBy { it.second.lowercase() }
}

/**
 * El historial de notificaciones: lo que la app alcanzó a decir, de la más nueva
 * a la más vieja.
 *
 * Los renglones no son botones a propósito: recorrer con el lector ya cuesta, y
 * un botón por renglón sería un toque de más por notificación y una manera de
 * borrar algo sin querer. Las dos acciones de borrar van arriba, antes de la
 * lista, y las dos preguntan.
 */
@Composable
fun PantallaHistorial(
    estado: MutableState<Ajustes>,
    almacen: AlmacenAjustes,
    ir: (Pantalla) -> Unit
) {
    val ajustes = estado.value
    val lista = leerHistorial(ajustes.historial)
    var confirmar by remember { mutableStateOf(false) }

    // Atrás vuelve un nivel, al apartado de Notificaciones, no al menú.
    BackHandler(enabled = true) { ir(Pantalla.Notificaciones) }

    Text(
        text = "Historial",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))

    Text(
        text = when {
            !ajustes.historialActivo ->
                "El historial está apagado: no se guarda nada. Se enciende en el apartado " +
                    "Notificaciones."
            lista.isEmpty() ->
                "Todavía no hay notificaciones guardadas. Se guardan las últimas 24 horas."
            else -> "Se guardan las últimas 24 horas. Ahora hay ${lista.size} " +
                (if (lista.size == 1) "notificación." else "notificaciones.")
        },
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(8.dp))

    if (lista.isNotEmpty()) {
        Fila("Borrar todo") { confirmar = true }
        Fila("Borrar las de una aplicación") { ir(Pantalla.HistorialPorApp) }
        Spacer(Modifier.height(8.dp))
    }

    if (confirmar) {
        AlertDialog(
            onDismissRequest = { confirmar = false },
            title = { Text("Borrar todo el historial") },
            text = {
                Text(
                    "Se borran las ${lista.size} notificaciones guardadas. Esto no se " +
                        "puede deshacer."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    almacen.guardarHistorial("")
                    estado.value = almacen.leer()
                    confirmar = false
                }) { Text("Eliminar") }
            },
            dismissButton = {
                // El foco arranca en Cancelar, para que un doble toque de más no
                // borre nada.
                val foco = remember { FocusRequester() }
                LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
                TextButton(
                    onClick = { confirmar = false },
                    modifier = Modifier.focusRequester(foco)
                ) { Text("Cancelar") }
            }
        )
    }

    for (a in lista) {
        Text(
            text = textoDeUnAviso(a),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 12.dp)
        )
    }
}

/**
 * Borrar solo lo de una aplicación. Es el borrado que de verdad se usa: "quita
 * lo de WhatsApp y déjame lo del banco".
 */
@Composable
fun PantallaHistorialPorApp(
    estado: MutableState<Ajustes>,
    almacen: AlmacenAjustes,
    ir: (Pantalla) -> Unit
) {
    val ajustes = estado.value
    val apps = appsDelHistorial(leerHistorial(ajustes.historial))
    var borrarPaquete by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = true) { ir(Pantalla.Historial) }

    Text(
        text = "Borrar las de una aplicación",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))

    Fila("Volver al historial") { ir(Pantalla.Historial) }

    when {
        apps.isEmpty() -> Text(
            text = "No hay nada guardado.",
            style = MaterialTheme.typography.bodyMedium
        )
        else -> {
            Text(
                text = "Se borran solo las de la aplicación que se elija. Las demás se " +
                    "quedan.",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(8.dp))
            for (a in apps) {
                Fila(
                    "${a.app}: ${a.cuantos} " +
                        (if (a.cuantos == 1) "notificación" else "notificaciones")
                ) { borrarPaquete = a.paquete }
            }
        }
    }

    val paquete = borrarPaquete
    if (paquete != null) {
        val nombre = apps.firstOrNull { it.paquete == paquete }?.app ?: paquete
        AlertDialog(
            onDismissRequest = { borrarPaquete = null },
            title = { Text("Borrar las de $nombre") },
            text = { Text("Se borran las notificaciones guardadas de $nombre. Las demás se quedan.") },
            confirmButton = {
                TextButton(onClick = {
                    almacen.guardarHistorial(
                        borrarDelHistorial(
                            almacen.leer().historial,
                            paquete,
                            System.currentTimeMillis()
                        )
                    )
                    estado.value = almacen.leer()
                    borrarPaquete = null
                }) { Text("Eliminar") }
            },
            dismissButton = {
                val foco = remember { FocusRequester() }
                LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
                TextButton(
                    onClick = { borrarPaquete = null },
                    modifier = Modifier.focusRequester(foco)
                ) { Text("Cancelar") }
            }
        )
    }
}
