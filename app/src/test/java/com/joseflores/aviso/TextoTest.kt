package com.joseflores.aviso

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextoTest {

    @Test
    fun elNumeroSeLeeEnGruposDeDos() {
        assertEquals("87 12 34 56 78", agruparNumero("8712345678"))
    }

    @Test
    fun elNumeroConLadaSeQuedaConElMasYElPaisJuntos() {
        assertEquals("+52 87 12 34 56 78", agruparNumero("+52 871 234 5678"))
    }

    @Test
    fun unNumeroCortoNoSeRompe() {
        assertEquals("9 11", agruparNumero("911"))
    }

    @Test
    fun lasEtiquetasDeBotonesNoSonNombres() {
        assertTrue(esEtiquetaDeBoton("Contestar"))
        assertTrue(esEtiquetaDeBoton("RECHAZAR"))
        assertTrue(esEtiquetaDeBoton("Recordar"))
    }

    @Test
    fun unNombreCualquieraNoEsEtiqueta() {
        assertEquals(false, esEtiquetaDeBoton("Juan Pérez"))
    }

    @Test
    fun nombreYNumeroVanJuntosCuandoSePidenLosDos() {
        assertEquals(
            "Llamada entrante de Juan, 87 12 34 56 78",
            armarAnuncio(LEER_NOMBRE_Y_NUMERO, "Llamada entrante de", "Juan", "87 12 34 56 78")
        )
    }

    @Test
    fun sinNombreCaeAlNumero() {
        assertEquals(
            "Llamada entrante de 87 12 34 56 78",
            armarAnuncio(LEER_NOMBRE, "Llamada entrante de", null, "87 12 34 56 78")
        )
    }

    @Test
    fun conSoloNumeroSeIgnoraElNombre() {
        assertEquals(
            "87 12 34 56 78",
            armarAnuncio(LEER_NUMERO, "", "Juan", "87 12 34 56 78")
        )
    }

    @Test
    fun sinNadaQueDecirDevuelveNada() {
        assertNull(armarAnuncio(LEER_NOMBRE_Y_NUMERO, "Llamada entrante de", null, null))
    }

    @Test
    fun elMarcadorDeSamsungCuentaComoLlamada() {
        assertTrue(esPaqueteDeLlamada("com.samsung.android.dialer", "com.samsung.android.dialer.InCallActivity"))
    }

    @Test
    fun unaAppCualquieraNoCuentaComoLlamada() {
        assertEquals(false, esPaqueteDeLlamada("com.whatsapp", "com.whatsapp.Conversation"))
        assertEquals(false, esPaqueteDeLlamada("com.android.systemui", "android.widget.FrameLayout"))
    }

    @Test
    fun unMarcadorDeOtraMarcaCuentaSiLaVentanaEsLaLlamada() {
        assertTrue(esPaqueteDeLlamada("com.miui.dialer", "com.miui.incall.InCallActivity"))
        assertEquals(false, esPaqueteDeLlamada("com.miui.dialer", "com.miui.contacts.ContactsActivity"))
    }

    @Test
    fun lasRepeticionesDanLaVuelta() {
        assertEquals(2, siguienteRepeticiones(1))
        assertEquals(3, siguienteRepeticiones(2))
        assertEquals(5, siguienteRepeticiones(3))
        assertEquals(REPETIR_HASTA_EL_TONO, siguienteRepeticiones(5))
        assertEquals(1, siguienteRepeticiones(REPETIR_HASTA_EL_TONO))
    }

    @Test
    fun laPantallaDeLlamadaDeSamsungCuentaComoCandidata() {
        assertTrue(
            esCandidataDeLlamada(
                "com.samsung.android.incallui",
                "com.samsung.android.incallui.InCallActivity"
            )
        )
        assertTrue(esCandidataDeLlamada("com.samsung.android.app.telephonyui", ""))
        assertTrue(esCandidataDeLlamada("com.samsung.android.dialer", ""))
    }

    @Test
    fun unaAppCualquieraNoEsCandidata() {
        assertEquals(false, esCandidataDeLlamada("com.whatsapp", "com.whatsapp.Conversation"))
        assertEquals(false, esCandidataDeLlamada("com.android.systemui", "android.widget.FrameLayout"))
        assertEquals(false, esCandidataDeLlamada("com.instagram.android", "com.instagram.MainActivity"))
    }

    @Test
    fun sinPermisoDeTelefonoSoloPasaLaPantallaDeLaLlamadaEnCurso() {
        assertTrue(parecePantallaDeLlamadaEnCurso("com.samsung.android.incallui.InCallActivity"))
        assertEquals(false, parecePantallaDeLlamadaEnCurso("com.samsung.android.dialer.MainActivity"))
    }

    @Test
    fun laVentanaSeCuentaConPaqueteClaseYHora() {
        assertEquals(
            "Última ventana a las 12:31:04: com.samsung.android.incallui, " +
                "com.samsung.android.incallui.InCallActivity. Parece de llamada.",
            lineaDeVentana(
                "com.samsung.android.incallui",
                "com.samsung.android.incallui.InCallActivity",
                "12:31:04",
                true
            )
        )
        assertEquals(
            "Última ventana: todavía no se vio ninguna.",
            lineaDeVentana("", "", "", false)
        )
    }

    @Test
    fun elServicioSeCuentaConHoraOSinElla() {
        assertEquals(
            "Servicio de accesibilidad: conectado desde las 12:30:58.",
            lineaDeServicio("12:30:58")
        )
        assertEquals(
            "Servicio de accesibilidad: todavía no se ha conectado.",
            lineaDeServicio("")
        )
    }

    @Test
    fun laLlamadaSeEncuentraAunqueLaVentanaActivaSeaOtra() {
        val ventanas = listOf(
            VentanaVista("com.android.systemui", "android.widget.ImageView"),
            VentanaVista(
                "com.samsung.android.incallui",
                "com.samsung.android.incallui.InCallActivity"
            )
        )
        assertEquals(
            VentanaVista(
                "com.samsung.android.incallui",
                "com.samsung.android.incallui.InCallActivity"
            ),
            elegirVentanaDeLlamada(ventanas, "com.android.systemui")
        )
    }

    @Test
    fun siHayVariasDeLlamadaGanaLaDelEvento() {
        val ventanas = listOf(
            VentanaVista("com.samsung.android.incallui", "android.widget.FrameLayout"),
            VentanaVista("com.samsung.android.dialer", "com.samsung.android.dialer.MainActivity")
        )
        assertEquals(
            VentanaVista("com.samsung.android.dialer", "com.samsung.android.dialer.MainActivity"),
            elegirVentanaDeLlamada(ventanas, "com.samsung.android.dialer")
        )
    }

    @Test
    fun sinVentanaDeLlamadaNoSeEligeNinguna() {
        val ventanas = listOf(
            VentanaVista("com.android.systemui", "android.widget.ImageView"),
            VentanaVista("com.whatsapp", "com.whatsapp.Conversation")
        )
        assertNull(elegirVentanaDeLlamada(ventanas, "com.android.systemui"))
    }

    @Test
    fun lasVentanasSeCuentanTodasEnUnaLinea() {
        val ventanas = listOf(
            VentanaVista("com.android.systemui", "android.widget.ImageView"),
            VentanaVista("com.samsung.android.incallui", "", "Llamada entrante")
        )
        assertEquals(
            "com.android.systemui/android.widget.ImageView; " +
                "com.samsung.android.incallui (título: Llamada entrante)",
            describirVentanas(ventanas)
        )
        assertEquals("", describirVentanas(emptyList()))
    }

    @Test
    fun lasDescripcionesDeLosBotonesNoSonNombres() {
        assertTrue(esEtiquetaDeBoton("Más opciones, Pulse dos veces para abrir."))
        assertTrue(esEtiquetaDeBoton("Más opciones"))
        assertTrue(
            esEtiquetaDeBoton("Responder, Deslice hacia la derecha con dos dedos para responder la llamada.")
        )
        assertTrue(
            esEtiquetaDeBoton("Rechazar, Deslice hacia la izquierda con dos dedos para rechazar la llamada.")
        )
        assertTrue(esEtiquetaDeBoton("Llamada entrante"))
    }

    @Test
    fun unNombreDeContactoNoEsBotonNiInstruccion() {
        assertEquals(false, esEtiquetaDeBoton("María Fernanda López"))
        assertEquals(false, esEtiquetaDeBoton("Mamá"))
        assertEquals(false, esEtiquetaDeBoton("Ferretería El Tornillo"))
    }

    @Test
    fun laLineaDeVentanasAbiertasSeLeeSola() {
        assertEquals(
            "Ventanas abiertas: com.android.systemui/android.widget.ImageView",
            lineaDeVentanasAbiertas("com.android.systemui/android.widget.ImageView")
        )
        assertEquals("Ventanas abiertas: no se pudo ver ninguna.", lineaDeVentanasAbiertas(""))
    }

    @Test
    fun elDiagnosticoDistingueDeDondeSalioElNombre() {
        assertEquals(
            "Nombre: Juan Pérez (de la agenda).",
            lineaDeNombre(ORIGEN_AGENDA, "Juan Pérez")
        )
        assertEquals(
            "Nombre: Juan Pérez (leído de la pantalla).",
            lineaDeNombre(ORIGEN_PANTALLA, "Juan Pérez")
        )
        assertEquals(
            "Nombre: sin nombre; el número no está en la agenda.",
            lineaDeNombre(ORIGEN_SIN_CONTACTO, null)
        )
        assertEquals(
            "Nombre: sin dato; falta el permiso de contactos.",
            lineaDeNombre(ORIGEN_SIN_DATO, null)
        )
    }
    @Test
    fun elDiagnosticoCortoNoSeToca() {
        val corto = "07:03:12  intento 2  com.samsung.android.incallui/android.widget.FrameLayout"
        assertEquals(corto, recortarDiagnostico(corto))
    }

    @Test
    fun elDiagnosticoLargoSeCortaAlTopeYAvisa() {
        val largo = "x".repeat(2000)
        val recortado = recortarDiagnostico(largo)
        assertEquals(TOPE_DIAGNOSTICO, recortado.length)
        assertTrue(recortado.endsWith("[cortado]"))
    }

    @Test
    fun elTopeSePuedeBajarParaLasPruebas() {
        // Con espacio para la marca completa, la marca va.
        assertTrue(recortarDiagnostico("1234567890".repeat(3), 20).endsWith("[cortado]"))
        // Sin espacio ni para la marca, se avisa con puntos suspensivos.
        val corto = recortarDiagnostico("1234567890", 8)
        assertEquals(8, corto.length)
        assertTrue(corto.endsWith("…"))
    }

    @Test
    fun laEtiquetaDeUnBotonNuncaEsNombre() {
        // Lo que la 0.1.4 tomó como nombre y salió en voz alta.
        assertTrue(esEtiquetaDeBoton("Más opciones, Pulse dos veces para abrir."))
        assertTrue(esEtiquetaDeBoton("Deslice hacia la derecha con dos dedos para responder"))
        assertTrue(esEtiquetaDeBoton("Contestar"))
        assertTrue(esEtiquetaDeBoton("Recordarme"))
        assertFalse(esEtiquetaDeBoton("Juan Pérez"))
        assertFalse(esEtiquetaDeBoton("Mamá"))
    }

    @Test
    fun elNombreDeLaPantallaSeLimpiaSinPermisoDeContactos() {
        // Como lo escribe la pantalla de Samsung, con separadores.
        assertEquals("Poncho", limpiarNombre("· Poncho · Móvil"))
        assertEquals("Poncho", limpiarNombre("Poncho · Móvil"))
        assertEquals("Poncho", limpiarNombre("  Poncho  "))
        assertEquals("", limpiarNombre("· ·"))
    }

    @Test
    fun unNombreDeVerdadNoPierdePalabras() {
        assertEquals("Juan Pérez", limpiarNombre("Juan Pérez"))
        assertEquals("Mamá", limpiarNombre("Mamá"))
        assertEquals("Casa", limpiarNombre("Casa"))
        // Solo se quita la etiqueta del tipo cuando viene con separador.
        assertEquals("Rosa Trabajo", limpiarNombre("Rosa Trabajo"))
    }
    @Test
    fun noSePierdeLaSegundaLectura() {
        // Lo que pasó en la llamada de Jesús: intentos 1, 3 y 4, sin el 2.
        val lista = mutableListOf<String>()
        guardarLectura(lista, "1 sin ventana")
        guardarLectura(lista, "2 sin ventana")
        guardarLectura(lista, "3 con número")
        guardarLectura(lista, "4 con número y nombre")
        assertEquals(
            listOf("1 sin ventana", "2 sin ventana", "3 con número", "4 con número y nombre"),
            lista
        )
    }

    @Test
    fun laListaDeLecturasSeRecortaSinPerderLosExtremos() {
        val lista = mutableListOf<String>()
        for (i in 1..12) guardarLectura(lista, "$i")
        assertEquals(8, lista.size)
        assertEquals("1", lista.first())
        assertEquals("12", lista.last())
    }

    @Test
    fun laLecturaQueAnuncioNuncaSePierde() {
        val lista = mutableListOf<String>()
        for (i in 1..6) guardarLectura(lista, "$i")
        lista[5] = lista[5] + MARCA_ANUNCIADO
        for (i in 7..20) guardarLectura(lista, "$i")
        assertEquals(8, lista.size)
        assertTrue(lista.any { it.contains(MARCA_ANUNCIADO) })
        assertEquals("1", lista.first())
        assertEquals("20", lista.last())
    }
    @Test
    fun elCanalDaLaVueltaYSusEtiquetasSeLeen() {
        assertEquals(CANAL_TIMBRE, siguienteCanal(CANAL_NOTIFICACIONES))
        assertEquals(CANAL_MULTIMEDIA, siguienteCanal(CANAL_TIMBRE))
        assertEquals(CANAL_ALARMA, siguienteCanal(CANAL_MULTIMEDIA))
        assertEquals(CANAL_NOTIFICACIONES, siguienteCanal(CANAL_ALARMA))
        assertEquals("Notificaciones", etiquetaCanal(CANAL_NOTIFICACIONES))
        assertEquals("Timbre", etiquetaCanal(CANAL_TIMBRE))
        assertEquals("Multimedia", etiquetaCanal(CANAL_MULTIMEDIA))
        assertEquals("Alarma", etiquetaCanal(CANAL_ALARMA))
    }

    @Test
    fun laNotaDelCanalDiceLoQueSeCalla() {
        assertTrue(notaDelCanal(CANAL_NOTIFICACIONES).contains("vibración"))
        assertTrue(notaDelCanal(CANAL_TIMBRE).contains("vibración"))
        assertTrue(notaDelCanal(CANAL_MULTIMEDIA).contains("Se oye"))
        assertTrue(notaDelCanal(CANAL_ALARMA).contains("Se oye"))
        // La única que avisa del silencio total es la alarma, porque a ella sí le pega.
        assertTrue(notaDelCanal(CANAL_ALARMA).contains("silencio total"))
    }

    @Test
    fun velocidadYTonoUsanLaMismaEscalaQueTictac() {
        // De 10 a 100, de diez en diez, con el 50 de centro: lo mismo que Tictac,
        // para que los números signifiquen lo mismo en las dos apps.
        assertEquals(10, VOZ_MINIMO)
        assertEquals(100, VOZ_MAXIMO)
        assertEquals(10, VOZ_PASO)
        assertEquals(50, VOZ_NORMAL)
        assertEquals(60, siguienteVelocidad(50))
        assertEquals(100, siguienteVelocidad(90))
        assertEquals(10, siguienteVelocidad(100))
        assertEquals(60, siguienteTono(50))
        assertEquals(100, siguienteTono(90))
        assertEquals(10, siguienteTono(100))
        // El 50 es la voz normal: 50 / 50 = 1.0.
        assertEquals(1.0f, VOZ_NORMAL / 50f, 0.001f)
        assertTrue(etiquetaVelocidad(50).startsWith("50 %"))
        assertTrue(etiquetaVelocidad(50).contains("normal"))
        assertTrue(etiquetaTono(50).contains("normal"))
        assertTrue(etiquetaVelocidad(100).startsWith("100 %"))
        assertTrue(etiquetaTono(10).startsWith("10 %"))
    }

    @Test
    fun laVozElegidaSeNombraOSediceLaDelMotor() {
        assertEquals("La del motor", etiquetaVoz(""))
        assertEquals("es-us-x-sfb-local", etiquetaVoz("es-us-x-sfb-local"))
    }
    // Los textos, en el orden en que los entrega la pantalla de Samsung. Es el
    // volcado de una llamada real del 25 de diciembre, donde la app dijo
    // "Llamada entrante de Última llamada: Ayer".
    private fun pantallaDeLlamadaReal(numero: String, nombre: String?): List<TextoDePantalla> {
        val lista = mutableListOf(
            TextoDePantalla("Más opciones, Pulse dos veces para abrir.", true),
            TextoDePantalla("Más opciones", false),
            TextoDePantalla(
                "Responder, Deslice hacia la derecha con dos dedos para responder la llamada.",
                true
            ),
            TextoDePantalla("Última llamada: Ayer", false),
            TextoDePantalla(
                "Rechazar, Deslice hacia la izquierda con dos dedos para rechazar la llamada.",
                true
            ),
            TextoDePantalla("Llamada entrante", false)
        )
        if (nombre != null) lista.add(TextoDePantalla(nombre, false))
        lista.add(TextoDePantalla("Móvil", false))
        lista.add(TextoDePantalla(numero, false))
        return lista
    }

    @Test
    fun elNombreEsElDeAntesDelNumeroYNoLaUltimaLlamada() {
        val textos = pantallaDeLlamadaReal("+52 871 345 9701", "Liliana")
        assertEquals("Liliana", nombreDeLaPantalla(textos, "+52 871 345 9701"))
    }

    @Test
    fun sinNombreEnLaPantallaNoSeInventaUno() {
        val textos = pantallaDeLlamadaReal("+52 872 114 5993", null)
        assertNull(nombreDeLaPantalla(textos, "+52 872 114 5993"))
    }

    @Test
    fun unDatoDeLaPantallaNuncaEsNombre() {
        assertTrue(esDatoDePantalla("Última llamada: Ayer"))
        assertTrue(esDatoDePantalla("Llamada perdida: Liliana"))
        assertFalse(esDatoDePantalla("Liliana"))
        assertFalse(esDatoDePantalla("Juan Pérez"))
        // Aunque venga sin dos puntos, si empieza así es un dato.
        assertTrue(esDatoDePantalla("Última llamada Ayer"))
    }

    @Test
    fun laEtiquetaDelTipoDeTelefonoNoEsNombre() {
        assertTrue(esTipoDeTelefono("Móvil"))
        assertTrue(esTipoDeTelefono("MÓVIL"))
        assertTrue(esTipoDeTelefono("Casa"))
        assertTrue(esTipoDeTelefono("Trabajo"))
        assertFalse(esTipoDeTelefono("Liliana"))
    }

    @Test
    fun conLlamadaEnEsperaSeTomaElDeLaLlamadaNueva() {
        val textos = listOf(
            TextoDePantalla("En llamada", false),
            TextoDePantalla("Liliana", false),
            TextoDePantalla("Móvil", false),
            TextoDePantalla("+52 871 345 9701", false),
            TextoDePantalla("Llamada en espera", false),
            TextoDePantalla("Pedro", false),
            TextoDePantalla("Móvil", false),
            TextoDePantalla("+52 551 122 3344", false)
        )
        assertEquals("Pedro", nombreDeLaPantalla(textos, "+52 551 122 3344"))
    }

    @Test
    fun sinNumeroSeUsaLaLlamadaEntranteComoAncla() {
        val textos = listOf(
            TextoDePantalla("Última llamada: Ayer", false),
            TextoDePantalla("Llamada entrante", false),
            TextoDePantalla("Rosa", false),
            TextoDePantalla("Casa", false)
        )
        assertEquals("Rosa", nombreDeLaPantalla(textos, null))
    }

    @Test
    fun unNombreDeVerdadConDosPalabrasSeRespeta() {
        val textos = pantallaDeLlamadaReal("+52 871 345 9701", "Jesús Aguilar")
        assertEquals("Jesús Aguilar", nombreDeLaPantalla(textos, "+52 871 345 9701"))
    }
    @Test
    fun elDiagnosticoDicePorDondeSalioElNombreDeLaPantalla() {
        val textos = pantallaDeLlamadaReal("+52 871 345 9701", "Liliana")
        val leido = leerNombre(textos, "+52 871 345 9701")
        assertEquals("Liliana", leido.nombre)
        assertEquals(NOMBRE_ANTES_DEL_NUMERO, leido.motivo)
        assertEquals(
            "Nombre: Liliana (leído de la pantalla, antes del número).",
            lineaDeNombre(ORIGEN_PANTALLA, "Liliana", leido.motivo)
        )
    }

    @Test
    fun cuandoNoHayNombreElDiagnosticoLoTambienLoDice() {
        val textos = pantallaDeLlamadaReal("+52 872 114 5993", null)
        val leido = leerNombre(textos, "+52 872 114 5993")
        assertNull(leido.nombre)
        assertEquals(NOMBRE_NO_ENCONTRADO, leido.motivo)
    }
    // Los tres casos que José pidió que quedaran cubiertos.

    @Test
    fun casoUnoNumeroEnContactosYPermisoDado_NombreDeLaAgenda() {
        val elegido = elegirNombre("Liliana", "Liliana", true)
        assertEquals("Liliana", elegido.nombre)
        assertEquals(ORIGEN_AGENDA, elegido.origen)
        // El nombre de la agenda gana aunque la pantalla traiga otro.
        val otro = elegirNombre("Liliana Pérez", "Liliana", true)
        assertEquals("Liliana Pérez", otro.nombre)
        assertEquals(ORIGEN_AGENDA, otro.origen)
    }

    @Test
    fun casoDosNumeroEnContactosSinPermiso_NombreDeLaPantalla() {
        val textos = pantallaDeLlamadaReal("+52 871 345 9701", "Liliana")
        val deLaPantalla = nombreDeLaPantalla(textos, "+52 871 345 9701")
        val elegido = elegirNombre(null, deLaPantalla, false)
        assertEquals("Liliana", elegido.nombre)
        assertEquals(ORIGEN_PANTALLA, elegido.origen)
        assertEquals(
            "Llamada entrante de Liliana, +52 87 13 45 97 01",
            armarAnuncio(
                LEER_NOMBRE_Y_NUMERO,
                "Llamada entrante de",
                elegido.nombre,
                agruparNumero("+52 871 345 9701")
            )
        )
    }

    @Test
    fun casoTresNumeroDesconocido_SoloElNumero() {
        val textos = pantallaDeLlamadaReal("+52 872 114 5993", null)
        val deLaPantalla = nombreDeLaPantalla(textos, "+52 872 114 5993")
        val elegido = elegirNombre(null, deLaPantalla, false)
        assertNull(elegido.nombre)
        assertEquals(ORIGEN_SIN_DATO, elegido.origen)
        assertEquals(
            "Llamada entrante de +52 87 21 14 59 93",
            armarAnuncio(
                LEER_NOMBRE_Y_NUMERO,
                "Llamada entrante de",
                elegido.nombre,
                agruparNumero("+52 872 114 5993")
            )
        )
    }

    @Test
    fun conPermisoYNumeroDesconocidoTampocoSeInventaNombre() {
        val elegido = elegirNombre(null, null, true)
        assertNull(elegido.nombre)
        assertEquals(ORIGEN_SIN_CONTACTO, elegido.origen)
    }
    @Test
    fun elMotorDelSistemaSiempreSeAcepta() {
        val d = decidirMotor("", null)
        assertTrue(d.guardar)
        assertFalse(d.avisar)
    }

    @Test
    fun siContestaElMismoMotorSeAceptaSinAvisar() {
        val d = decidirMotor("com.google.android.tts", "com.google.android.tts")
        assertTrue(d.guardar)
        assertFalse(d.avisar)
    }

    @Test
    fun siContestaOtroMotorSeAvisaYNoSeGuarda() {
        // Lo que pasa en un Samsung: se pide el de Samsung y contesta Google.
        val d = decidirMotor("com.samsung.android.tts", "com.google.android.tts")
        assertFalse(d.guardar)
        assertTrue(d.avisar)
    }

    @Test
    fun siNoSePudoSaberQueMotorContestoSeAceptaSinAvisar() {
        val d = decidirMotor("com.samsung.android.tts", null)
        assertTrue(d.guardar)
        assertFalse(d.avisar)
    }

    @Test
    fun elAvisoDelMotorDiceElHecho() {
        assertEquals(
            "El teléfono no deja que otras apps usen las voces de Samsung. " +
                "Si continúa, Aviso usará las de Google.",
            avisoDeMotor("Samsung", "Google")
        )
    }
}
