package com.joseflores.aviso

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Las reglas de las notificaciones, probadas en el ordenador: qué se dice, qué
 * no, y qué se recuerda para no repetirlo.
 */
class NotificacionesTest {

    private fun mensaje(
        entrada: EntradaDeNotificacion,
        contexto: ContextoAviso = contextoNormal(),
        antes: Recuerdo? = null,
        ahora: Long = 10_000L
    ) = decidirAviso(entrada, contexto, antes, ahora)

    private fun contextoNormal(
        avisos: Boolean = true,
        cuando: Int = CUANDO_PANTALLA_APAGADA,
        silenciadas: Set<String> = emptySet(),
        pantallaEncendida: Boolean = false,
        enLlamada: Boolean = false
    ) = ContextoAviso(
        avisosActivos = avisos,
        cuando = cuando,
        silenciadas = silenciadas,
        pantallaEncendida = pantallaEncendida,
        enLlamada = enLlamada,
        paquetePropio = "com.joseflores.aviso"
    )

    private fun deWhatsApp(
        mensajes: List<MensajeDeNotificacion> = listOf(
            MensajeDeNotificacion("Juan", "¿vienes?", 1000L)
        ),
        titulo: String = "Juan",
        texto: String = "¿vienes?"
    ) = EntradaDeNotificacion(
        paquete = "com.whatsapp",
        clave = "0|com.whatsapp|1|null|10",
        app = "WhatsApp",
        titulo = titulo,
        texto = texto,
        textoLargo = "",
        mensajes = mensajes
    )

    private fun deGmail(titulo: String = "Ana", texto: String = "Te manda el archivo") =
        EntradaDeNotificacion(
            paquete = "com.google.android.gm",
            clave = "0|com.google.android.gm|2|null|11",
            app = "Gmail",
            titulo = titulo,
            texto = texto,
            textoLargo = ""
        )

    @Test
    fun laConversacionDiceAppPersonaYMensaje() {
        val d = mensaje(deWhatsApp())
        assertTrue(d.avisar)
        assertEquals("WhatsApp, Juan: ¿vienes?", d.texto)
    }

    @Test
    fun sinRemitenteSeDiceSoloLaAppYElMensaje() {
        val d = mensaje(deWhatsApp(mensajes = listOf(MensajeDeNotificacion("", "Ya salí", 5L))))
        assertEquals("WhatsApp: Ya salí", d.texto)
    }

    @Test
    fun variosDeUnTironDicenCuantosYElUltimo() {
        val d = mensaje(
            deWhatsApp(
                mensajes = listOf(
                    MensajeDeNotificacion("Juan", "hola", 1L),
                    MensajeDeNotificacion("Juan", "¿estás?", 2L),
                    MensajeDeNotificacion("Juan", "¿vienes?", 3L)
                )
            )
        )
        assertEquals("WhatsApp, Juan: 3 mensajes, el último: ¿vienes?", d.texto)
    }

    @Test
    fun soloSeDiceElMensajeNuevoDeLaConversacion() {
        val antes = Recuerdo(
            cuando = 1000L,
            cuantos = 1,
            huella = huellaDeMensaje(MensajeDeNotificacion("Juan", "¿vienes?", 1000L))
        )
        val d = mensaje(
            deWhatsApp(
                mensajes = listOf(
                    MensajeDeNotificacion("Juan", "¿vienes?", 1000L),
                    MensajeDeNotificacion("Juan", "ya voy", 2000L)
                )
            ),
            antes = antes
        )
        assertTrue(d.avisar)
        assertEquals("WhatsApp, Juan: ya voy", d.texto)
    }

    @Test
    fun siNoHayMensajeNuevoNoSeRepiteLaConversacion() {
        val antes = Recuerdo(
            cuando = 2000L,
            cuantos = 2,
            huella = huellaDeMensaje(MensajeDeNotificacion("Juan", "ya voy", 2000L))
        )
        val d = mensaje(
            deWhatsApp(
                mensajes = listOf(
                    MensajeDeNotificacion("Juan", "¿vienes?", 1000L),
                    MensajeDeNotificacion("Juan", "ya voy", 2000L)
                )
            ),
            antes = antes
        )
        assertFalse(d.avisar)
        assertEquals(MOTIVO_YA_DICHA, d.motivo)
    }

    @Test
    fun laMismaConversacionConHorasNuevasNoSeRepite() {
        // El caso que reportó José: WhatsApp vuelve a publicar la misma
        // conversación con las horas renovadas y el mismo último mensaje.
        val antes = Recuerdo(
            cuando = 1_000L,
            cuantos = 2,
            huella = huellaDeMensaje(MensajeDeNotificacion("Juan", "ya voy", 1_000L))
        )
        val d = mensaje(
            deWhatsApp(
                mensajes = listOf(
                    MensajeDeNotificacion("Juan", "¿vienes?", 5_000L),
                    MensajeDeNotificacion("Juan", "ya voy", 6_000L)
                )
            ),
            antes = antes
        )
        assertFalse(d.avisar)
        assertEquals(MOTIVO_YA_DICHA, d.motivo)
    }

    @Test
    fun unMensajeNuevoSeDiceSoloEl() {
        val antes = Recuerdo(
            cuando = 1_000L,
            cuantos = 2,
            huella = huellaDeMensaje(MensajeDeNotificacion("Juan", "ya voy", 1_000L))
        )
        val d = mensaje(
            deWhatsApp(
                mensajes = listOf(
                    MensajeDeNotificacion("Juan", "¿vienes?", 5_000L),
                    MensajeDeNotificacion("Juan", "ya voy", 6_000L),
                    MensajeDeNotificacion("Juan", "aquí estoy", 7_000L)
                )
            ),
            antes = antes
        )
        assertTrue(d.avisar)
        assertEquals("WhatsApp, Juan: aquí estoy", d.texto)
    }

    @Test
    fun siLaListaSeRecortoSeDiceElUltimo() {
        // La lista de mensajes se recorta: el anterior ya no aparece, pero el
        // último es distinto, así que hay algo nuevo que decir.
        val antes = Recuerdo(
            cuando = 1_000L,
            cuantos = 6,
            huella = huellaDeMensaje(MensajeDeNotificacion("Juan", "mensaje viejo", 1_000L))
        )
        val d = mensaje(
            deWhatsApp(
                mensajes = listOf(
                    MensajeDeNotificacion("Juan", "uno", 9_000L),
                    MensajeDeNotificacion("Juan", "el de ahora", 9_500L)
                )
            ),
            antes = antes
        )
        assertTrue(d.avisar)
        assertEquals("WhatsApp, Juan: el de ahora", d.texto)
    }

    @Test
    fun unRecuerdoViejoCaduca() {
        val memoria = mapOf("k" to Recuerdo(cuando = 0L, cuantos = 1, huella = "x"))
        assertTrue(leerMemoria(escribirMemoria(memoria, CADUCIDAD_MEMORIA_MS + 1)).isEmpty())
        assertEquals(1, leerMemoria(escribirMemoria(memoria, CADUCIDAD_MEMORIA_MS - 1)).size)
    }

    @Test
    fun laClaveDeLaConversacionJuntaAppYUnaHuellaDelTitulo() {
        val entrada = deWhatsApp()
        val clave = claveDeConversacion(entrada)
        assertTrue(clave.startsWith("conv|com.whatsapp|"))
        // El nombre no queda escrito: solo su huella.
        assertFalse(clave.contains("Juan"))
        assertEquals("", claveDeConversacion(entrada.copy(titulo = "")))
        // Y la misma conversación da siempre la misma clave.
        assertEquals(clave, claveDeConversacion(entrada.copy(clave = "otra|clave")))
    }

    @Test
    fun enUnGrupoSeDiceElGrupoYQuienEscribio() {
        val d = mensaje(
            deWhatsApp(
                titulo = "Familia",
                mensajes = listOf(MensajeDeNotificacion("Carlos", "nos vemos el domingo", 1_000L))
            )
        )
        assertEquals("WhatsApp, grupo Familia, Carlos: nos vemos el domingo", d.texto)
    }

    @Test
    fun enUnGrupoConVariosSeDiceElGrupoYElUltimoDeQuien() {
        val d = mensaje(
            deWhatsApp(
                titulo = "Familia",
                mensajes = listOf(
                    MensajeDeNotificacion("Carlos", "uno", 1_000L),
                    MensajeDeNotificacion("Ana", "dos", 2_000L),
                    MensajeDeNotificacion("Carlos", "tres", 3_000L)
                )
            )
        )
        assertEquals("WhatsApp, grupo Familia: 3 mensajes, el último de Carlos: tres", d.texto)
    }

    @Test
    fun enUnoAUnoNoSeDiceGrupo() {
        // WhatsApp pone el nombre del contacto en el título y también como
        // remitente: ahí no hay grupo que anunciar.
        val d = mensaje(deWhatsApp(titulo = "Juan"))
        assertEquals("WhatsApp, Juan: ¿vienes?", d.texto)
    }

    @Test
    fun siElTituloEsElNombreDeLaAppNoSeDiceGrupo() {
        val d = mensaje(deWhatsApp(titulo = "WhatsApp", mensajes = listOf(MensajeDeNotificacion("Juan", "hola", 1L))))
        assertEquals("WhatsApp, Juan: hola", d.texto)
    }

    @Test
    fun elRemitenteQueEsNumeroSeDiceEnPares() {
        val d = mensaje(
            deWhatsApp(
                titulo = "Familia",
                mensajes = listOf(
                    MensajeDeNotificacion("+528721202357", "hola", 1_000L)
                )
            )
        )
        assertEquals("WhatsApp, grupo Familia, +52 87 21 20 23 57: hola", d.texto)
    }

    @Test
    fun elRemitenteQueEsNumeroEnUnoAUnoTambienVaEnPares() {
        val d = mensaje(
            deWhatsApp(
                titulo = "8721202357",
                mensajes = listOf(MensajeDeNotificacion("8721202357", "hola", 1_000L))
            )
        )
        assertEquals("WhatsApp, 87 21 20 23 57: hola", d.texto)
    }

    @Test
    fun unaNotificacionNormalDiceAppTituloYTexto() {
        val d = mensaje(deGmail())
        assertEquals("Gmail, Ana: Te manda el archivo", d.texto)
    }

    @Test
    fun sinTituloSeDiceSoloLaApp() {
        val d = mensaje(deGmail(titulo = "", texto = "Tienes una factura"))
        assertEquals("Gmail: Tienes una factura", d.texto)
    }

    @Test
    fun elTituloQueEsElNombreDeLaAppNoSeDiceDosVeces() {
        val d = mensaje(deGmail(titulo = "Gmail", texto = "3 mensajes nuevos"))
        assertEquals("Gmail: 3 mensajes nuevos", d.texto)
    }

    @Test
    fun unaNotificacionSinNadaQueDecirNoHabla() {
        val d = mensaje(deGmail(titulo = "", texto = ""))
        assertFalse(d.avisar)
        assertEquals(MOTIVO_NADA_QUE_DECIR, d.motivo)
    }

    @Test
    fun elResumenDeUnGrupoNoSeDice() {
        val entrada = deGmail().copy(esResumenDeGrupo = true)
        val d = mensaje(entrada)
        assertFalse(d.avisar)
        assertEquals(MOTIVO_RESUMEN_DE_GRUPO, d.motivo)
    }

    @Test
    fun unaNotificacionEnCursoNoSeDice() {
        val d = mensaje(deGmail().copy(estaEnCurso = true))
        assertFalse(d.avisar)
        assertEquals(MOTIVO_EN_CURSO, d.motivo)
    }

    @Test
    fun laPropiaAppNoSeAnunciaASiMisma() {
        val d = mensaje(deGmail().copy(paquete = "com.joseflores.aviso"))
        assertFalse(d.avisar)
        assertEquals(MOTIVO_PROPIA, d.motivo)
    }

    @Test
    fun unaAppDesmarcadaNoSeDice() {
        val d = mensaje(deGmail(), contextoNormal(silenciadas = setOf("com.google.android.gm")))
        assertFalse(d.avisar)
        assertEquals(MOTIVO_SILENCIADA, d.motivo)
    }

    @Test
    fun conLosAvisosApagadosNoSeDiceNada() {
        val d = mensaje(deGmail(), contextoNormal(avisos = false))
        assertFalse(d.avisar)
        assertEquals(MOTIVO_APAGADO, d.motivo)
    }

    @Test
    fun conLaPantallaEncendidaSeCallaSiAsiSeEligio() {
        val d = mensaje(deGmail(), contextoNormal(pantallaEncendida = true))
        assertFalse(d.avisar)
        assertEquals(MOTIVO_PANTALLA, d.motivo)
    }

    @Test
    fun conLaPantallaEncendidaSiSeEligioSiempreHabla() {
        val d = mensaje(
            deGmail(),
            contextoNormal(pantallaEncendida = true, cuando = CUANDO_SIEMPRE)
        )
        assertTrue(d.avisar)
    }

    @Test
    fun laTerceraOpcionSeCallaTambienEnLlamada() {
        val d = mensaje(
            deGmail(),
            contextoNormal(enLlamada = true, cuando = CUANDO_PANTALLA_APAGADA_SIN_LLAMADA)
        )
        assertFalse(d.avisar)
        assertEquals(MOTIVO_LLAMADA, d.motivo)
    }

    @Test
    fun elMismoTextoNoSeDiceDosVeces() {
        val primera = mensaje(deGmail())
        assertTrue(primera.avisar)
        val segunda = mensaje(deGmail(), antes = primera.recuerdo)
        assertFalse(segunda.avisar)
        assertEquals(MOTIVO_YA_DICHA, segunda.motivo)
    }

    @Test
    fun siElTextoCambiaSeVuelveADecir() {
        val primera = mensaje(deGmail(texto = "Te manda el archivo"))
        val segunda = mensaje(deGmail(texto = "Te manda otro archivo"), antes = primera.recuerdo)
        assertTrue(segunda.avisar)
    }

    @Test
    fun loQueNoSeDijoSeRecuerdaIgualParaNoSoltarloDespues() {
        val callada = mensaje(deGmail(), contextoNormal(avisos = false))
        assertFalse(callada.avisar)
        // Al prender los avisos, la misma notificación no se suelta de golpe.
        val despues = mensaje(deGmail(), antes = callada.recuerdo)
        assertFalse(despues.avisar)
    }

    @Test
    fun elRecuerdoDeUnaConversacionApuntaAlUltimoMensaje() {
        val d = mensaje(
            deWhatsApp(
                mensajes = listOf(
                    MensajeDeNotificacion("Juan", "uno", 500L),
                    MensajeDeNotificacion("Juan", "dos", 900L)
                )
            ),
            ahora = 12_345L
        )
        assertEquals(12_345L, d.recuerdo.cuando)
        assertEquals(2, d.recuerdo.cuantos)
        assertEquals(
            huellaDeMensaje(MensajeDeNotificacion("Juan", "dos", 900L)),
            d.recuerdo.huella
        )
    }

    @Test
    fun elAvisoSeCortaSinPartirPalabrasYSeNota() {
        val largo = (1..60).joinToString(" ") { "palabra$it" }
        val corto = recortarAviso(largo, 40)
        assertTrue(corto.length <= 41)
        assertTrue(corto.endsWith("…"))
        assertFalse(corto.contains("palabra5 "))
    }

    @Test
    fun loCortoNoSeToca() {
        assertEquals("Hola", recortarAviso("Hola", 40))
    }

    @Test
    fun losSaltosDeLineaSeVuelvenEspacios() {
        assertEquals("uno dos tres", limpiarTexto("uno\n\ndos   tres "))
    }

    @Test
    fun lasAppsVistasSeGuardanYSeLeen() {
        val mapa = mapOf("com.whatsapp" to 100L, "com.google.android.gm" to 200L)
        val leido = leerAppsVistas(escribirAppsVistas(mapa))
        assertEquals(mapa, leido)
    }

    @Test
    fun unaListaVaciaSeLeeVacia() {
        assertTrue(leerAppsVistas("").isEmpty())
        assertTrue(leerMemoria("").isEmpty())
        assertTrue(leerSilenciadas("").isEmpty())
    }

    @Test
    fun laListaSeOrdenaPorLaUltimaVezQueAviso() {
        val vistas = mapOf("a" to 100L, "b" to 300L, "c" to 200L)
        assertEquals(listOf("b", "c", "a"), appsPorUltimaVez(vistas))
    }

    @Test
    fun unaAppDesinstaladaNoDejaRenglonFantasma() {
        val vistas = mapOf("viva" to 1L, "muerta" to 2L)
        val limpias = limpiarFantasmas(vistas) { it == "viva" }
        assertEquals(setOf("viva"), limpias.keys)
    }

    @Test
    fun lasDesmarcadasSeGuardanYSeLeen() {
        val cuales = setOf("com.whatsapp", "com.google.android.gm")
        assertEquals(cuales, leerSilenciadas(escribirSilenciadas(cuales)))
    }

    @Test
    fun laMemoriaSeGuardaYSeLee() {
        val mapa = mapOf("clave1" to Recuerdo(10L, 2, "huella"), "clave2" to Recuerdo(20L, 0, "otra"))
        val leido = leerMemoria(escribirMemoria(mapa, 0L))
        assertEquals(Recuerdo(10L, 2, "huella"), leido["clave1"])
        assertEquals(Recuerdo(20L, 0, "otra"), leido["clave2"])
    }

    @Test
    fun laMemoriaNoCreceSinFin() {
        val mapa = (1..(TOPE_MEMORIA + 20)).associate { "clave$it" to Recuerdo(it.toLong(), 0, "h") }
        val leido = leerMemoria(escribirMemoria(mapa, 0L))
        assertEquals(TOPE_MEMORIA, leido.size)
        // Se van las más viejas, no las que se acaban de guardar.
        assertNull(leido["clave1"])
        assertTrue(leido.containsKey("clave${TOPE_MEMORIA + 20}"))
    }

    @Test
    fun laOpcionPorDefectoEsPantallaApagadaYSinLlamada() {
        assertEquals(CUANDO_PANTALLA_APAGADA_SIN_LLAMADA, Ajustes().cuandoHablar)
        assertEquals(
            "Solo con la pantalla apagada y sin llamada",
            etiquetaCuandoHablar(CUANDO_PANTALLA_APAGADA_SIN_LLAMADA)
        )
    }

    @Test
    fun lasTresOpcionesDeCuandoHablarTienenNombre() {
        val nombres = listOf(
            CUANDO_SIEMPRE,
            CUANDO_PANTALLA_APAGADA,
            CUANDO_PANTALLA_APAGADA_SIN_LLAMADA
        ).map { etiquetaCuandoHablar(it) }
        assertEquals(3, nombres.toSet().size)
        assertTrue(nombres.none { it.isBlank() })
    }

    // ------------------------------------------------- la voz de los avisos ---

    @Test
    fun porDefectoLosAvisosHeredanLaVozCompartida() {
        val a = Ajustes(motor = "com.google.android.tts", voz = "es-us-x-esf-local", velocidad = 70)
        assertEquals(vozCompartida(a), vozDeAvisos(a))
        assertFalse(a.vozPropia)
    }

    @Test
    fun conVozPropiaLosAvisosUsanLaSuya() {
        val a = Ajustes(
            motor = "com.google.android.tts",
            voz = "es-us-x-esf-local",
            velocidad = 70,
            vozPropia = true,
            motorAvisos = "com.google.android.tts",
            vozAvisos = "es-mx-x-ela-local",
            velocidadAvisos = 40,
            tonoAvisos = 60
        )
        assertEquals(VozElegida("com.google.android.tts", "es-mx-x-ela-local", 40, 60), vozDeAvisos(a))
    }

    @Test
    fun siElMotorDeLosAvisosYaNoEstaSeCaeAlCompartido() {
        val a = Ajustes(
            motor = "com.google.android.tts",
            vozPropia = true,
            motorAvisos = "com.un.motor.que.ya.no.esta"
        )
        assertEquals(vozCompartida(a), vozDeAvisosQueSirve(a, motorDisponible = false))
        assertEquals(vozDeAvisos(a), vozDeAvisosQueSirve(a, motorDisponible = true))
    }

    @Test
    fun elRenglonDiceCuandoHereda() {
        assertEquals(
            "la misma que en el apartado Voz",
            etiquetaVozDeAvisos(Ajustes(), nombreMotor = "", motorDisponible = true)
        )
    }

    @Test
    fun elRenglonDiceCuandoElMotorElegidoYaNoEsta() {
        val a = Ajustes(vozPropia = true, motorAvisos = "com.un.motor.que.ya.no.esta")
        val texto = etiquetaVozDeAvisos(a, nombreMotor = "", motorDisponible = false)
        assertTrue(texto.contains("apartado Voz"))
    }

    @Test
    fun elRenglonDiceElMotorYLaVozCuandoEsPropia() {
        val a = Ajustes(vozPropia = true, vozAvisos = "es-mx-x-ela-local")
        val texto = etiquetaVozDeAvisos(a, nombreMotor = "Google", motorDisponible = true)
        assertTrue(texto.startsWith("Google,"))
        assertTrue(texto.contains("es-mx-x-ela-local"))
    }
}
