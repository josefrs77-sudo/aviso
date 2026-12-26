package com.joseflores.aviso

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/**
 * Servicio en primer plano que mantiene la voz lista mientras la app está
 * activa.
 *
 * Hace falta por dos razones: Android 17 no deja usar el audio a una app que no
 * está a la vista y no tiene un servicio en primer plano, y además mantiene el
 * proceso vivo entre llamada y llamada.
 */
class ServicioVoz : Service() {

    override fun onCreate() {
        super.onCreate()
        crearCanal()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notificacion = construirNotificacion()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(ID, notificacion, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(ID, notificacion)
        }
        val ajustes = AlmacenAjustes(this).leer()
        Voz.iniciar(this, ajustes)
        // Si José eligió una voz propia para los avisos, se abre de una vez: así
        // la primera notificación no espera a que abra el motor.
        Voz.iniciarAvisos(this, ajustes)
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        Voz.detener()
        super.onDestroy()
    }

    private fun crearCanal() {
        val gestor = getSystemService(NotificationManager::class.java) ?: return
        val canal = NotificationChannel(
            CANAL,
            "Aviso de llamadas",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Mantiene la app lista para decir quién llama."
            setShowBadge(false)
        }
        gestor.createNotificationChannel(canal)
    }

    private fun construirNotificacion(): Notification =
        Notification.Builder(this, CANAL)
            .setContentTitle("Aviso activo")
            .setContentText("Dice quién llama y lee las notificaciones.")
            .setSmallIcon(android.R.drawable.ic_menu_call)
            .setOngoing(true)
            .build()

    companion object {
        const val CANAL = "aviso_servicio"
        const val ID = 1
    }
}
