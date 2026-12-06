package com.streamchrome.android.cast

import java.net.URI
import java.util.Locale

data class DlnaDevice(
    val name: String,
    val host: String,
    val locationUrl: String,
    val avTransportUrl: String,
)

object DlnaParsers {

    private val LOCATION_HEADER_REGEX = Regex("(?im)^LOCATION:\\s*(\\S+)")
    private val FRIENDLY_NAME_REGEX = Regex("(?is)<friendlyName\\b[^>]*>(.*?)</friendlyName>")
    private val SERVICE_BLOCK_REGEX = Regex("(?is)<service\\b[^>]*>(.*?)</service>")
    private val SERVICE_TYPE_REGEX = Regex("(?is)<serviceType\\b[^>]*>(.*?)</serviceType>")
    private val CONTROL_URL_REGEX = Regex("(?is)<controlURL\\b[^>]*>(.*?)</controlURL>")

    fun extractSsdpLocation(responseText: String): String? {
        val raw = LOCATION_HEADER_REGEX.find(responseText)?.groupValues?.get(1)?.trim().orEmpty()
        return raw.takeIf { it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true) }
    }

    fun parseDeviceDescriptionXml(locationUrl: String, xml: String): DlnaDevice? {
        val baseUri = try {
            URI(locationUrl.trim())
        } catch (_: Exception) {
            return null
        }

        var controlUrl = ""
        for (match in SERVICE_BLOCK_REGEX.findAll(xml)) {
            val block = match.groupValues[1]
            val serviceType = SERVICE_TYPE_REGEX.find(block)?.groupValues?.get(1)?.trim().orEmpty()
            if (serviceType.contains("AVTransport", ignoreCase = true)) {
                controlUrl = CONTROL_URL_REGEX.find(block)?.groupValues?.get(1)?.trim().orEmpty()
                if (controlUrl.isNotEmpty()) break
            }
        }
        if (controlUrl.isEmpty()) return null

        val resolvedControl = try {
            baseUri.resolve(xmlUnescape(controlUrl)).toString()
        } catch (_: Exception) {
            return null
        }

        val rawName = FRIENDLY_NAME_REGEX.find(xml)?.groupValues?.get(1)?.trim().orEmpty()
        val host = baseUri.host?.trim().orEmpty()
        val name = xmlUnescape(rawName).ifEmpty { host.ifEmpty { "Smart TV (DLNA)" } }

        return DlnaDevice(
            name = name,
            host = host,
            locationUrl = locationUrl.trim(),
            avTransportUrl = resolvedControl,
        )
    }

    fun xmlEscape(text: String): String {
        val sb = StringBuilder(text.length + 16)
        for (ch in text) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun xmlUnescape(text: String): String {
        return text
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .trim()
    }

    fun inferVideoMimeType(url: String, filename: String = ""): String {
        val cleanUrl = url.substringBefore('?').substringBefore('#').lowercase(Locale.ROOT)
        val cleanName = filename.lowercase(Locale.ROOT)
        return when {
            cleanUrl.endsWith(".m3u8") || cleanName.endsWith(".m3u8") -> "application/x-mpegURL"
            cleanUrl.endsWith(".mp4") || cleanUrl.endsWith(".m4v") ||
                cleanName.endsWith(".mp4") || cleanName.endsWith(".m4v") -> "video/mp4"
            cleanUrl.endsWith(".webm") || cleanName.endsWith(".webm") -> "video/webm"
            cleanUrl.endsWith(".mkv") || cleanName.endsWith(".mkv") -> "video/x-matroska"
            cleanUrl.endsWith(".ts") || cleanName.endsWith(".ts") -> "video/mp2t"
            else -> "video/mp4"
        }
    }

    fun buildSetAvTransportSoap(streamUrl: String, title: String, mimeType: String): String {
        val safeUrl = xmlEscape(streamUrl)
        val safeTitle = xmlEscape(title.ifBlank { "StreamChrome" })
        val safeMime = xmlEscape(mimeType.ifBlank { "video/mp4" })

        val didl = """
            <DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/">
            <item id="0" parentID="-1" restricted="1">
            <dc:title>$safeTitle</dc:title>
            <upnp:class>object.item.videoItem</upnp:class>
            <res protocolInfo="http-get:*:$safeMime:*">$safeUrl</res>
            </item>
            </DIDL-Lite>
        """.trimIndent()

        val escapedDidl = xmlEscape(didl)
        return """
            <?xml version="1.0" encoding="utf-8"?>
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
            <s:Body>
            <u:SetAVTransportURI xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
            <InstanceID>0</InstanceID>
            <CurrentURI>$safeUrl</CurrentURI>
            <CurrentURIMetaData>$escapedDidl</CurrentURIMetaData>
            </u:SetAVTransportURI>
            </s:Body>
            </s:Envelope>
        """.trimIndent()
    }

    fun buildTransportActionSoap(action: String, extraXml: String = ""): String {
        val body = buildString {
            append("<InstanceID>0</InstanceID>")
            if (extraXml.isNotBlank()) append(extraXml)
        }
        return """
            <?xml version="1.0" encoding="utf-8"?>
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
            <s:Body>
            <u:$action xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">$body</u:$action>
            </s:Body>
            </s:Envelope>
        """.trimIndent()
    }
}
