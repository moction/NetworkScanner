package com.example.networkscanner.network

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Résolution constructeur à partir d'un préfixe MAC (OUI, les 3 premiers octets).
 *
 * Le module embarque une table locale couvrant les constructeurs les plus courants
 * (elle n'est pas exhaustive : la base IEEE complète compte plus de 50 000 entrées).
 * Si l'appareil a un accès Internet, une requête optionnelle vers l'API publique
 * macvendors.com est tentée pour les préfixes inconnus, avec mise en cache mémoire.
 * En cas d'échec (pas de réseau, quota dépassé...), on retombe silencieusement sur
 * "Constructeur inconnu".
 */
object OuiVendors {

    private val cache = ConcurrentHashMap<String, String?>()

    // Table locale : préfixe OUI (6 hex chars, majuscules, sans séparateur) -> vendeur.
    private val LOCAL_TABLE: Map<String, String> = mapOf(
        "3C5AB4" to "Google, Inc.",
        "F4F5D8" to "Google, Inc.",
        "F4F5E8" to "Google, Inc.",
        "94EB2C" to "Google, Inc.",
        "A4772B" to "Apple, Inc.",
        "F0DBF8" to "Apple, Inc.",
        "AC87A3" to "Apple, Inc.",
        "DCA904" to "Apple, Inc.",
        "3C0754" to "Apple, Inc.",
        "F0B479" to "Apple, Inc.",
        "E4E4AB" to "Apple, Inc.",
        "001A11" to "Google, Inc.",
        "84D6D0" to "Samsung Electronics",
        "E8508B" to "Samsung Electronics",
        "5C0A5B" to "Samsung Electronics",
        "8CC8CD" to "Samsung Electronics",
        "18B430" to "Micro-Star INTL CO., LTD.",
        "E0D55E" to "Micro-Star INTL CO., LTD.",
        "AC1F6B" to "Dell Inc.",
        "F8BC12" to "Dell Inc.",
        "B8CA3A" to "Dell Inc.",
        "D4BED9" to "Dell Inc.",
        "E4B97A" to "Beijing Roborock Technology Co., Ltd",
        "50EC50" to "Beijing Roborock Technology Co., Ltd",
        "A0B4A5" to "Hunan Fn-Link Technology Limited",
        "6055F9" to "Hunan Fn-Link Technology Limited",
        "40A5EF" to "Sichuan AI-Link Technology Co., Ltd",
        "D07AB5" to "Sichuan AI-Link Technology Co., Ltd",
        "C48E8F" to "Espressif Inc.",
        "24DCC3" to "Espressif Inc.",
        "3C61D0" to "Espressif Inc.",
        "84CCA8" to "Espressif Inc.",
        "A020A6" to "Espressif Inc.",
        "7CDFA1" to "Espressif Inc.",
        "60A423" to "Husqvarna AB",
        "0C47C9" to "Amazon Technologies Inc.",
        "44650D" to "Amazon Technologies Inc.",
        "F0272D" to "Amazon Technologies Inc.",
        "B47C9C" to "Amazon Technologies Inc.",
        "7CD1C3" to "Xiaomi Communications Co Ltd",
        "28E31F" to "Xiaomi Communications Co Ltd",
        "64B473" to "Xiaomi Communications Co Ltd",
        "FCF152" to "Xiaomi Communications Co Ltd",
        "9C8E99" to "Huawei Technologies Co.,Ltd",
        "10C61F" to "Huawei Technologies Co.,Ltd",
        "F84D89" to "TP-LINK Technologies Co.,Ltd.",
        "50C7BF" to "TP-LINK Technologies Co.,Ltd.",
        "C0A0BB" to "Freebox SAS",
        "F4CA41" to "Freebox SAS",
        "88157F" to "Freebox SAS",
        "B0EED7" to "Netgear",
        "204E71" to "Netgear",
        "9C34EA" to "Sonos, Inc.",
        "5CAAFD" to "Sonos, Inc.",
        "B8E937" to "Sonos, Inc.",
        "3495DB" to "Wyze Labs Inc",
        "2CAA8E" to "Wyze Labs Inc",
        "EC71DB" to "Ubiquiti Networks Inc.",
        "24A43C" to "Ubiquiti Networks Inc.",
        "B4FBE4" to "Ubiquiti Networks Inc.",
        "AC220B" to "Hewlett Packard",
        "3C4A92" to "Hewlett Packard",
        "0022FA" to "Brother Industries, Ltd.",
        "30055C" to "Brother Industries, Ltd.",
        "000AE4" to "Canon Inc.",
        "F4F26D" to "Canon Inc.",
        "88C633" to "Intel Corporate",
        "3464A9" to "Intel Corporate",
        "FCAA14" to "Intel Corporate",
        "001C42" to "Parallels, Inc.",
        "525400" to "QEMU / Virtual Machine",
        "080027" to "Oracle VirtualBox",
        "00155D" to "Microsoft (Hyper-V)"
    )

    fun localLookup(mac: String): String? {
        val prefix = normalizePrefix(mac) ?: return null
        return LOCAL_TABLE[prefix]
    }

    /**
     * Tente une résolution en ligne (best effort). À appeler depuis un thread d'IO.
     * Retourne null si hors-ligne, en échec, ou si le préfixe est déjà connu localement.
     */
    fun onlineLookup(mac: String): String? {
        val prefix = normalizePrefix(mac) ?: return null
        LOCAL_TABLE[prefix]?.let { return it }
        cache[prefix]?.let { return it }
        if (cache.containsKey(prefix)) return null

        return try {
            val url = URL("https://api.macvendors.com/${prefix}")
            val conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = 1500
            conn.readTimeout = 1500
            conn.requestMethod = "GET"
            val code = conn.responseCode
            val result = if (code == 200) {
                BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText().trim() }
            } else null
            cache[prefix] = result
            result
        } catch (e: Exception) {
            cache[prefix] = null
            null
        }
    }

    private fun normalizePrefix(mac: String): String? {
        val clean = mac.replace(":", "").replace("-", "").uppercase(Locale.ROOT)
        if (clean.length < 6) return null
        return clean.substring(0, 6)
    }
}
