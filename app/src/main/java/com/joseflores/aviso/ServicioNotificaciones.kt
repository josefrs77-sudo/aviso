package com.joseflores.aviso

import android.app.Notification
import android.content.ComponentName
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat

/**
 * Escucha las notificaciones del teléfono y las dice en voz alta.
 *
 * Este servicio lo conecta el sistema cuando el usuario le da "acceso a
 * notificaciones" en Ajustes; la app no puede dárselo a sí misma. Aquí solo se
 * lee, se decide y se habla: las reglas están en [decidirAviso], que se prueba
 * en el ordenador.
 *
 * El manifiesto le pide al sistema que no le entregue las notificaciones en
 * curso ni las silenciosas (`disabled_filter_types`), y aun así se vuelven a
 * filtrar aquí: el filtro del sistema es la primera puerta, no la única.
 */
class ServicioNotificaciones : NotificationListenerService() {

    private val manejador = Handler(Looper.getMainLooper())

    override fun onListenerConnected() {
        super.onListenerConnected()
        AlmacenAjustes(this).guardarServicioNotificaciones()
    }

    /**
     * El sistema puede desconectar el servicio (al quitar y volver a dar el
     * acceso, por ejemplo). Se pide volver a conectar: es lo único que la
     * documentación permite llamar aquí.
     */
    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        AlmacenAjustes(this).borrarServicioNotificaciones()
        runCatching {
            requestRebind(ComponentName(this, ServicioNotificaciones::class.java))
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?, rankingMap: RankingMap?) {
        val aviso = sbn ?: return
        // Se espera un instante a que la notificación se asiente: cuando una app
        // publica el resumen y la individual casi juntas, decidir en el acto
        // anuncia cosas que un segundo después ya no valen. Es el mismo retraso
        // que usa la librería de referencia.
        manejador.postDelayed({ procesar(aviso) }, RETRASO_MS)
    }

    private fun procesar(aviso: StatusBarNotification) {
        val almacen = AlmacenAjustes(this)
        val ajustes = almacen.leer()
        val entrada = leer(aviso)

        // La app queda apuntada siempre, aunque su casilla esté desmarcada: así
        // el renglón sigue en la lista y se puede volver a marcar.
        almacen.guardarAppVista(entrada.paquete, System.currentTimeMillis())

        val ahora = System.currentTimeMillis()
        val memoria = leerMemoria(ajustes.memoriaAvisos).toMutableMap()
        // Se busca por la clave de la notificación y, si no está, por la de la
        // conversación: la app puede cambiar su clave interna al republicar.
        val claveConversacion = claveDeConversacion(entrada)
        val antes = memoria[entrada.clave]
            ?: if (claveConversacion.isNotBlank()) memoria[claveConversacion] else null
        val decision = decidirAviso(entrada, contextoDe(ajustes), antes, ahora)

        // El recuerdo se guarda se diga o no: cuando los avisos vuelvan, no se
        // sueltan de golpe los mensajes viejos.
        memoria[entrada.clave] = decision.recuerdo
        if (claveConversacion.isNotBlank()) memoria[claveConversacion] = decision.recuerdo
        almacen.guardarMemoriaAvisos(escribirMemoria(memoria, ahora))

        if (decision.avisar) {
            Voz.hablarAviso(this, ajustes, decision.texto)
            // Al historial solo va lo que de verdad se dijo: si no se anunció,
            // no hay nada que consultar después.
            if (ajustes.historialActivo) {
                almacen.guardarHistorial(
                    agregarAlHistorial(
                        ajustes.historial,
                        AvisoGuardado(ahora, entrada.paquete, entrada.app, decision.texto),
                        ahora
                    )
                )
            }
        } else {
            // Del aviso que no se dijo solo se guarda el motivo y la app, nunca
            // su contenido.
            almacen.guardarMotivoNotificacion("${decision.motivo} · ${entrada.app}")
        }
    }

    // Cuando una notificación se cancela, su recuerdo NO se borra: las apps
    // cancelan y vuelven a publicar lo mismo, y borrarlo hacía que se anunciara
    // otra vez. El recuerdo caduca solo, por tiempo.

    /** La notificación del sistema, ya convertida en algo que se puede decidir. */
    private fun leer(sbn: StatusBarNotification): EntradaDeNotificacion {
        val n = sbn.notification
        val extras = n.extras
        return EntradaDeNotificacion(
            paquete = sbn.packageName,
            clave = sbn.key ?: "",
            app = nombreDeApp(sbn.packageName),
            titulo = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty(),
            texto = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty(),
            textoLargo = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty(),
            esResumenDeGrupo = (n.flags and Notification.FLAG_GROUP_SUMMARY) != 0,
            estaEnCurso = sbn.isOngoing,
            mensajes = mensajesDe(n)
        )
    }

    /**
     * Los mensajes de una notificación de conversación, con su remitente y su
     * hora. Es lo que permite decir "WhatsApp, Juan: ¿vienes?" y, sobre todo,
     * decir solo el mensaje nuevo.
     */
    private fun mensajesDe(n: Notification): List<MensajeDeNotificacion> {
        val estilo = runCatching {
            NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        }.getOrNull() ?: return emptyList()
        return runCatching {
            estilo.messages.map { m ->
                MensajeDeNotificacion(
                    remitente = nombreDelRemitente(m),
                    texto = m.text?.toString().orEmpty(),
                    hora = m.timestamp
                )
            }
        }.getOrDefault(emptyList())
    }

    /**
     * El nombre de quien manda el mensaje. Se usa `sender`, que es lo que trae
     * la librería en todas sus versiones: si un día falta, el aviso sale sin
     * nombre y se sigue oyendo el mensaje.
     */
    @Suppress("DEPRECATION")
    private fun nombreDelRemitente(m: NotificationCompat.MessagingStyle.Message): String =
        m.sender?.toString().orEmpty()

    private fun nombreDeApp(paquete: String): String = runCatching {
        val pm = packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(paquete, 0)).toString()
    }.getOrDefault(paquete)

    private fun contextoDe(ajustes: Ajustes): ContextoAviso {
        val energia = getSystemService(PowerManager::class.java)
        // Si el teléfono no contesta, se da por encendida: mejor callarse que
        // hablar encima del lector de pantalla.
        val encendida = energia?.isInteractive ?: true
        return ContextoAviso(
            avisosActivos = ajustes.avisosActivos,
            cuando = ajustes.cuandoHablar,
            silenciadas = leerSilenciadas(ajustes.appsSinAviso),
            pantallaEncendida = encendida,
            enLlamada = enLlamada(),
            paquetePropio = packageName
        )
    }

    /** Si hay una llamada sonando o en curso, sin pedir ningún permiso. */
    private fun enLlamada(): Boolean {
        val audio = getSystemService(AudioManager::class.java) ?: return false
        return when (audio.mode) {
            AudioManager.MODE_IN_CALL,
            AudioManager.MODE_RINGTONE,
            AudioManager.MODE_IN_COMMUNICATION -> true
            else -> false
        }
    }
}

/** Lo que se espera antes de decidir, en milisegundos. */
const val RETRASO_MS = 200L
