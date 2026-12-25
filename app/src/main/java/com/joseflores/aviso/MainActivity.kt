package com.joseflores.aviso

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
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

const val VERSION = "0.1.10"
const val REPOSITORIO = "https://github.com/josefrs77-sudo/aviso"

class MainActivity : ComponentActivity() {

    private lateinit var almacen: AlmacenAjustes
    private val estado = mutableStateOf(Ajustes())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        almacen = AlmacenAjustes(this)
        estado.value = almacen.leer()
        if (estado.value.activo) {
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
    data object Menu : Pantalla
    data object Voces : Pantalla
    data object Acerca : Pantalla
}

@Composable
fun AppAviso(estado: MutableState<Ajustes>, almacen: AlmacenAjustes) {
    val contexto = LocalContext.current
    var pantalla by remember { mutableStateOf<Pantalla>(Pantalla.Inicio) }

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
                Pantalla.Llamadas -> PantallaLlamadas(estado, almacen, contexto) { pantalla = it }
                Pantalla.Menu -> PantallaMenu(estado, almacen, contexto) { pantalla = it }
                Pantalla.Voces -> PantallaVoces(estado, almacen, contexto) { pantalla = it }
                Pantalla.Acerca -> PantallaAcerca()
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
        } else {
            contexto.stopService(Intent(contexto, ServicioVoz::class.java))
            Voz.detener()
        }
        almacen.guardarActivo(nuevo)
        estado.value = almacen.leer()
        if (nuevo) "Activado" else "Desactivado"
    }
    Text(
        text = "El interruptor de las notificaciones llegará con esa parte, y también vivirá aquí.",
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

    Fila("Probar la voz") {
        Voz.iniciar(contexto, ajustes)
        val ejemplo = armarAnuncio(ajustes.queLeer, ajustes.prefijo, "Juan", agruparNumero("8712345678"))
            ?: "Llamada entrante"
        Voz.hablar(ejemplo, 1, false, { false })
    }

    Spacer(Modifier.height(16.dp))
    Text(
        text = "Cómo se oye",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))

    // El motor no se elige: se usa el del teléfono, como el lector de pantalla.
    // Aquí se dice cuál responde de verdad, que en un Samsung es el de Google.
    var nombreMotor by remember { mutableStateOf("") }
    LaunchedEffect(ajustes.motor) {
        Motor.nombreDelMotor(contexto, ajustes.motor) { nombreMotor = it }
    }
    Text(
        text = "Motor de voz: ${nombreMotor.ifBlank { "buscándolo…" }}",
        style = MaterialTheme.typography.bodyMedium
    )
    Text(
        text = "Es el del teléfono, el mismo que usa el lector de pantalla.",
        style = MaterialTheme.typography.bodySmall
    )
    Spacer(Modifier.height(8.dp))

    Fila("Voz: ${etiquetaVoz(ajustes.voz)}") { ir(Pantalla.Voces) }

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
    Spacer(Modifier.height(8.dp))

    Fila("Restablecer la voz") {
        almacen.restablecerVoz()
        estado.value = almacen.leer()
        Voz.iniciar(contexto, almacen.leer())
    }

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

@Composable
fun PantallaVoces(
    estado: MutableState<Ajustes>,
    almacen: AlmacenAjustes,
    contexto: Context,
    ir: (Pantalla) -> Unit
) {
    val ajustes = estado.value
    var voces by remember { mutableStateOf<List<Motor.OpcionDeVoz>?>(null) }

    LaunchedEffect(ajustes.motor) {
        Motor.voces(contexto, ajustes.motor) { voces = it }
    }

    Text(
        text = "Voz",
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { heading() }
    )
    Spacer(Modifier.height(8.dp))

    Fila("Volver a Llamadas") { ir(Pantalla.Llamadas) }

    FilaElegible("La del motor", ajustes.voz.isBlank()) {
        almacen.guardarVoz("")
        estado.value = almacen.leer()
        Voz.iniciar(contexto, almacen.leer())
    }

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
                FilaElegible(v.etiqueta, ajustes.voz == v.id) {
                    almacen.guardarVoz(v.id)
                    estado.value = almacen.leer()
                    Voz.iniciar(contexto, almacen.leer())
                }
            }
        }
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
