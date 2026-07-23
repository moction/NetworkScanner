package com.example.networkscanner.model

/** Type de connexion détecté pour l'appareil de l'utilisateur (les autres appareils
 *  du réseau ne permettent pas de distinguer Wi-Fi/Ethernet sans accès au routeur). */
enum class ConnectionType {
    WIFI, ETHERNET, UNKNOWN
}

/** Catégorie d'appareil, déduite du nom d'hôte / du vendeur (constructeur MAC). */
enum class DeviceCategory {
    PHONE, COMPUTER, CAMERA, TV_STREAMING, ROBOT, PRINTER, ROUTER, IOT, UNKNOWN
}

data class Device(
    val ip: String,
    val mac: String?,
    val hostname: String?,
    val vendor: String?,
    val isSelf: Boolean = false,
    val connectionType: ConnectionType = ConnectionType.UNKNOWN,
    val category: DeviceCategory = DeviceCategory.UNKNOWN,
    val responseTimeMs: Long? = null,
    val lastSeenAt: Long = System.currentTimeMillis(),
    val customName: String? = null
) {
    /** Identifiant stable utilisé pour la personnalisation et la navigation (MAC si connue, sinon IP). */
    val stableId: String
        get() = mac ?: ip

    /** Nom "par défaut" tel que détecté sur le réseau, sans la personnalisation. */
    val defaultName: String
        get() = hostname?.takeIf { it.isNotBlank() && it != ip } ?: vendor ?: ip

    val displayName: String
        get() = customName?.takeIf { it.isNotBlank() } ?: defaultName
}

