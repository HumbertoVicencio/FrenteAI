package com.example.data.local

import android.content.Context
import android.content.SharedPreferences

/**
 * Persistencia simple (SharedPreferences) para la fecha de última sincronización
 * de manuales, equivalente al Preferences.Default usado en el cliente MAUI
 * (OfflineSyncService.cs). Se inicializa en MainActivity.onCreate.
 *
 * La clave se scopea por usuario (userEmail): el backend excluye de
 * /api/documentos/sincronizar todo documento aprobado ANTES de "desde"
 * (DocumentService.GetDocumentosParaSincronizarAsync), así que si el cursor fuera
 * global, el primer usuario que sincroniza en el dispositivo lo dejaba en "ahora" y
 * cualquier otra cuenta que iniciara sesión después recibía una lista vacía del
 * backend y la auto-descarga no hacía nada — sin error, sin aviso — aunque esa
 * cuenta nunca hubiera descargado nada localmente. La descarga manual de un
 * documento puntual no pasa por este cursor, por eso esa sí funcionaba siempre.
 */
object SyncPreferences {
    private const val PREFS_NAME = "documaint_sync_prefs"
    private const val KEY_LAST_SYNC_PREFIX = "last_sync_date_utc_"

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getLastSyncDate(userEmail: String): String? = prefs.getString(KEY_LAST_SYNC_PREFIX + userEmail, null)

    fun setLastSyncDate(userEmail: String, isoUtc: String) {
        prefs.edit().putString(KEY_LAST_SYNC_PREFIX + userEmail, isoUtc).apply()
    }
}
