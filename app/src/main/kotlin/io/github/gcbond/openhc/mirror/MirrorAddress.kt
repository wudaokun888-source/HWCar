package io.github.gcbond.openhc.mirror

import java.net.NetworkInterface
import java.util.Collections

/** 本机在局域网里的 IPv4，用来告诉手机连哪里。 */
internal object MirrorAddress {

    /**
     * 候选地址，按「手机更可能连得上」排序：192.168/16 最前（热点、家用路由都是这一段），
     * 其次 10/8、172.16/12，其他网段最后。回环、链路本地（169.254）直接排除。
     */
    fun candidates(): List<String> = runCatching {
        val out = ArrayList<Pair<Int, String>>()
        val all = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
        for (nif in Collections.list(all)) {
            val up = runCatching { nif.isUp && !nif.isLoopback }.getOrDefault(false)
            if (!up) continue
            for (address in Collections.list(nif.inetAddresses)) {
                val ip = address.hostAddress ?: continue
                if (address !is java.net.Inet4Address || address.isLoopbackAddress ||
                    address.isLinkLocalAddress || address.isAnyLocalAddress
                ) {
                    continue
                }
                out += rank(ip) to ip
            }
        }
        out.sortedBy { it.first }.map { it.second }.distinct()
    }.getOrDefault(emptyList())

    /** 最推荐的一个地址；没有就返回 null（没联网）。 */
    fun primary(): String? = candidates().firstOrNull()

    private fun rank(ip: String): Int = when {
        ip.startsWith("192.168.") -> 0
        ip.startsWith("10.") -> 1
        ip.startsWith("172.") && ip.split('.').getOrNull(1)?.toIntOrNull()?.let { it in 16..31 } == true -> 2
        else -> 3
    }
}
