package com.joseflores.aviso

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract

/**
 * El nombre del contacto que tiene ese número en la agenda.
 *
 * La pantalla de llamada de Samsung no escribe el nombre como texto, así que
 * hay que sacarlo de la agenda. Se hace como manda la referencia de
 * ContactsContract.PhoneLookup: el número se agrega tal cual a
 * CONTENT_FILTER_URI y la comparación la hace el proveedor de contactos.
 *
 * Si no hay coincidencia, el cursor viene vacío; en ese caso se reintenta una
 * sola vez con el número en dígitos puros, por si el formato estorbara.
 */
fun nombreEnAgenda(contexto: Context, numero: String): String? {
    if (numero.isBlank()) return null
    if (!tienePermisoDeContactos(contexto)) return null

    buscarContacto(contexto, numero)?.let { return it }

    val soloDigitos = numero.filter { it.isDigit() || it == '+' }
    if (soloDigitos.isNotEmpty() && soloDigitos != numero) {
        return buscarContacto(contexto, soloDigitos)
    }
    return null
}

/** Una sola consulta a la agenda, pidiendo únicamente el nombre. */
private fun buscarContacto(contexto: Context, numero: String): String? {
    val uri = Uri.withAppendedPath(
        ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
        Uri.encode(numero)
    )
    val proyeccion = arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME)
    return runCatching {
        contexto.contentResolver.query(uri, proyeccion, null, null, null)?.use { fila ->
            if (fila.moveToFirst()) {
                fila.getString(0)?.trim()?.takeIf { it.isNotEmpty() }
            } else {
                null
            }
        }
    }.getOrNull()
}

/** Si el permiso de contactos está concedido. */
fun tienePermisoDeContactos(contexto: Context): Boolean =
    contexto.checkSelfPermission(Manifest.permission.READ_CONTACTS) ==
        PackageManager.PERMISSION_GRANTED
