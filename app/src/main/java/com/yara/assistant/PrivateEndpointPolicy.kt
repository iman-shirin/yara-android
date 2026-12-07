package com.yara.assistant

import java.net.InetAddress
import java.net.URI

object PrivateEndpointPolicy {
    fun validationError(baseUrl: String): String? {
        val uri = runCatching { URI(baseUrl.trim()) }.getOrNull()
            ?: return "نشانی Private LM معتبر نیست."
        if (uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) {
            return "نشانی پایه نباید شامل اطلاعات ورود، query یا fragment باشد."
        }
        if (uri.port != -1 && uri.port !in 1..65535) return "شماره پورت Private LM معتبر نیست."
        if (uri.scheme.equals("https", ignoreCase = true)) return null
        if (!uri.scheme.equals("http", ignoreCase = true)) {
            return "نشانی Private LM باید با HTTP یا HTTPS شروع شود."
        }

        val host = uri.host?.removePrefix("[")?.removeSuffix("]")?.lowercase()
            ?: return "میزبان نشانی Private LM معتبر نیست."
        if (host == "localhost" || host.endsWith(".local") || isPrivateAddress(host)) return null

        return "HTTP فقط برای localhost یا نشانی خصوصی شبکه مجاز است؛ برای سرور عمومی از HTTPS استفاده کن."
    }

    private fun isPrivateAddress(host: String): Boolean {
        val octets = host.split('.')
        if (octets.size == 4) {
            val values = octets.map { it.toIntOrNull() ?: return false }
            if (values.any { it !in 0..255 }) return false
            val first = values[0]
            val second = values[1]
            return first == 10 ||
                first == 127 ||
                (first == 192 && second == 168) ||
                (first == 172 && second in 16..31) ||
                (first == 169 && second == 254) ||
                (first == 100 && second in 64..127)
        }

        if (!host.contains(':')) return false
        val bytes = runCatching { InetAddress.getByName(host).address }.getOrNull() ?: return false
        if (bytes.size != 16) return false
        val loopback = bytes.dropLast(1).all { it == 0.toByte() } && bytes.last() == 1.toByte()
        val uniqueLocal = (bytes[0].toInt() and 0xfe) == 0xfc
        val linkLocal = (bytes[0].toInt() and 0xff) == 0xfe &&
            (bytes[1].toInt() and 0xc0) == 0x80
        return loopback || uniqueLocal || linkLocal
    }
}
