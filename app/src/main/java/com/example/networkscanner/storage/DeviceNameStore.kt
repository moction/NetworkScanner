package com.example.networkscanner.storage

import android.content.Context

/**
 * Stocke localement (sur ce téléphone uniquement, via SharedPreferences) les noms
 * personnalisés que l'utilisateur donne à un appareil. Cette personnalisation
 * n'est pas envoyée au réseau ni au routeur : c'est un simple alias d'affichage
 * propre à cette application.
 */
class DeviceNameStore(context: Context) {

    private val prefs = context.getSharedPreferences("device_names", Context.MODE_PRIVATE)

    fun getName(stableId: String): String? = prefs.getString(stableId, null)

    fun setName(stableId: String, name: String?) {
        prefs.edit().apply {
            if (name.isNullOrBlank()) remove(stableId) else putString(stableId, name.trim())
        }.apply()
    }
}
