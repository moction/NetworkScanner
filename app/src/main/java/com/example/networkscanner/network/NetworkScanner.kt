package com.example.networkscanner.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import com.example.networkscanner.model.ConnectionType
import com.example.networkscanner.model.Device
import com.example.networkscanner.model.DeviceCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.FileReader
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.Locale

/**
 * Scanner de réseau local.
 *
 * Stratégie :
 *  1. Détermine l'IP locale et le masque du sous-réseau (Wi-Fi ou Ethernet).
 *  2. "Ping sweep" concurrent sur toutes les adresses du sous-réseau (limité à /24
 *     par sécurité/performance) pour peupler le cache ARP du système.
 *  3. Lecture de /proc/net/arp pour récupérer les couples IP <-> MAC (peut être
 *     restreint selon la version d'Android / le fabricant : les MAC absentes sont
 *     alors affichées comme inconnues, seule l'IP reste disponible).
 *  4. Résolution du nom d'hôte (reverse DNS / mDNS local) quand disponible.
 *  5. Résolution du constructeur via [OuiVendors] à partir du préfixe MAC.
 *
 * Limitation connue : Android ne permet pas de savoir si un AUTRE appareil du
 * réseau est relié en Wi-Fi ou en Ethernet (cette information n'existe que côté
 * routeur/box). Seul l'appareil courant peut être classé avec certitude.
 */
class NetworkScanner(private val context: Context) {

    data class ScanResult(
        val devices: List<Device>,
        val subnetCidr: String,
        val localIp: String?
    )

    suspend fun scan(onProgress: (Int, Int) -> Unit = { _, _ -> }): ScanResult = withContext(Dispatchers.IO) {
        val localIp = getLocalIpv4()
        val prefixLength = getPrefixLength() ?: 24
        val effectivePrefix = if (prefixLength < 24) 24 else prefixLength // borne la portée du scan

        if (localIp == null) {
            return@withContext ScanResult(emptyList(), "-", null)
        }

        val hostAddresses = hostsInSubnet(localIp, effectivePrefix)
        val total = hostAddresses.size
        var done = 0

        // 1) Ping sweep concurrent pour peupler le cache ARP du noyau.
        val pingResults: List<Pair<String, Long>> = hostAddresses.map { ip ->
            async {
                val elapsed = measureReachability(ip)
                done++
                onProgress(done, total)
                if (elapsed != null) ip to elapsed else null
            }
        }.awaitAll().filterNotNull()

        val responseTimes: Map<String, Long> = pingResults.toMap()
        val reachable: MutableSet<String> = responseTimes.keys.toMutableSet()

        // L'appareil local répond toujours "présent" même sans ping explicite.
        reachable.add(localIp)

        // 2) Table ARP : IP -> MAC
        val arpTable = readArpTable()

        // On inclut aussi les entrées ARP connues même si le ping a échoué
        // (pare-feu qui bloque ICMP mais laisse une entrée ARP récente).
        val allIps = (reachable + arpTable.keys).toSortedSet(compareBy { ipSortKey(it) })

        val currentConnType = currentConnectionType()
        val scanTimestamp = System.currentTimeMillis()

        val devices = allIps.map { ip ->
            val mac = arpTable[ip]
            val hostname = resolveHostname(ip)
            val vendor = mac?.let { OuiVendors.localLookup(it) ?: runCatching { OuiVendors.onlineLookup(it) }.getOrNull() }
            val isSelf = ip == localIp
            Device(
                ip = ip,
                mac = mac,
                hostname = hostname,
                vendor = vendor,
                isSelf = isSelf,
                connectionType = if (isSelf) currentConnType else ConnectionType.UNKNOWN,
                category = guessCategory(hostname, vendor),
                responseTimeMs = responseTimes[ip],
                lastSeenAt = scanTimestamp
            )
        }.sortedWith(compareByDescending<Device> { it.isSelf }.thenBy { ipSortKey(it.ip) })

        ScanResult(devices, "$localIp/$effectivePrefix", localIp)
    }

    private fun ipSortKey(ip: String): Long {
        val parts = ip.split(".").mapNotNull { it.toIntOrNull() }
        if (parts.size != 4) return 0L
        return (parts[0].toLong() shl 24) or (parts[1].toLong() shl 16) or (parts[2].toLong() shl 8) or parts[3].toLong()
    }

    private fun getLocalIpv4(): String? {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addresses = iface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress
                    }
                }
            }
        } catch (e: Exception) {
            // ignore
        }
        return null
    }

    private fun getPrefixLength(): Int? {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                for (addr in iface.interfaceAddresses) {
                    if (addr.address is Inet4Address && !addr.address.isLoopbackAddress) {
                        return addr.networkPrefixLength.toInt()
                    }
                }
            }
        } catch (e: Exception) {
            // ignore
        }
        return null
    }

    private fun hostsInSubnet(localIp: String, prefixLength: Int): List<String> {
        val parts = localIp.split(".").map { it.toInt() }
        if (parts.size != 4) return emptyList()
        val hostBits = 32 - prefixLength
        val numHosts = (1 shl hostBits) - 2 // exclut réseau + broadcast
        if (prefixLength < 24 || numHosts <= 0 || numHosts > 254) {
            // Sécurité : on se limite à un balayage de type /24 maximum.
            val base = "${parts[0]}.${parts[1]}.${parts[2]}"
            return (1..254).map { "$base.$it" }
        }
        val base = "${parts[0]}.${parts[1]}.${parts[2]}"
        return (1..numHosts).map { "$base.$it" }
    }

    /** Retourne le temps de réponse en millisecondes si l'hôte répond, sinon null. */
    private fun measureReachability(ip: String): Long? {
        val start = System.nanoTime()
        return try {
            val addr = InetAddress.getByName(ip)
            if (addr.isReachable(300)) {
                return elapsedMs(start)
            }
            // Repli : tentative de connexion TCP rapide sur des ports courants,
            // certains appareils bloquent ICMP mais répondent sur TCP.
            for (port in intArrayOf(80, 443, 22, 8080, 445)) {
                try {
                    Socket().use { socket ->
                        socket.connect(java.net.InetSocketAddress(addr, port), 150)
                        return elapsedMs(start)
                    }
                } catch (e: Exception) {
                    // essaie le port suivant
                }
            }
            null
        } catch (e: Exception) {
            null
        }
    }

    private fun elapsedMs(startNanos: Long): Long = (System.nanoTime() - startNanos) / 1_000_000

    private fun readArpTable(): Map<String, String> {
        val result = mutableMapOf<String, String>()
        try {
            val file = File("/proc/net/arp")
            if (!file.exists()) return result
            BufferedReader(FileReader(file)).use { reader ->
                reader.readLine() // en-tête
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val tokens = line!!.trim().split(Regex("\\s+"))
                    if (tokens.size >= 4) {
                        val ip = tokens[0]
                        val mac = tokens[3]
                        if (mac != "00:00:00:00:00:00" && mac.isNotBlank()) {
                            result[ip] = mac.uppercase(Locale.ROOT)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            // Lecture restreinte sur certaines versions d'Android : on continue
            // simplement sans les adresses MAC des autres appareils.
        }
        return result
    }

    private fun resolveHostname(ip: String): String? {
        return try {
            val addr = InetAddress.getByName(ip)
            val name = addr.canonicalHostName
            if (name == ip) null else name
        } catch (e: Exception) {
            null
        }
    }

    private fun currentConnectionType(): ConnectionType {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return ConnectionType.UNKNOWN
        val network = cm.activeNetwork ?: return ConnectionType.UNKNOWN
        val caps = cm.getNetworkCapabilities(network) ?: return ConnectionType.UNKNOWN
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> ConnectionType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> ConnectionType.ETHERNET
            else -> ConnectionType.UNKNOWN
        }
    }

    private fun guessCategory(hostname: String?, vendor: String?): DeviceCategory {
        val h = (hostname ?: "").lowercase(Locale.ROOT)
        val v = (vendor ?: "").lowercase(Locale.ROOT)
        val text = "$h $v"
        return when {
            "cam" in h || "camera" in text -> DeviceCategory.CAMERA
            "chromecast" in h || "google" in v && "cast" in h -> DeviceCategory.TV_STREAMING
            "roborock" in v || "husqvarna" in v || "robot" in h || "bot" in h -> DeviceCategory.ROBOT
            "printer" in text || "brother" in v || "canon" in v || "epson" in v -> DeviceCategory.PRINTER
            "router" in h || "freebox" in v || "netgear" in v || "tp-link" in v || "ubiquiti" in v -> DeviceCategory.ROUTER
            "espressif" in v || "esp32" in h || "esp8266" in h || "sonos" in v || "wyze" in v -> DeviceCategory.IOT
            "iphone" in h || "android" in h || "galaxy" in h || "pixel" in h || "phone" in h -> DeviceCategory.PHONE
            "dell" in v || "hp" in v || "intel" in v || "msi" in v || "micro-star" in v || "laptop" in h || "pc" in h -> DeviceCategory.COMPUTER
            else -> DeviceCategory.UNKNOWN
        }
    }
}
