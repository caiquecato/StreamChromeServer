package com.streamchrome.android.cast

import android.content.Context
import android.net.wifi.WifiManager
import com.streamchrome.android.data.StremioRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

object DlnaController {

    private const val SSDP_ADDRESS = "239.255.255.250"
    private const val SSDP_PORT = 1900
    private val XML_MEDIA_TYPE = "text/xml; charset=utf-8".toMediaType()

    suspend fun discoverDevices(context: Context, timeoutMs: Long = 3500L): List<DlnaDevice> =
        withContext(Dispatchers.IO) {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val multicastLock = runCatching {
                wifiManager?.createMulticastLock("StreamChromeDlna")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }.getOrNull()

            val locations = linkedSetOf<String>()
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket().apply {
                    soTimeout = 600
                    broadcast = true
                }
                val group = InetAddress.getByName(SSDP_ADDRESS)
                val targets = listOf(
                    "urn:schemas-upnp-org:service:AVTransport:1",
                    "urn:schemas-upnp-org:device:MediaRenderer:1",
                )
                for (st in targets) {
                    val payload = (
                        "M-SEARCH * HTTP/1.1\r\n" +
                            "HOST: $SSDP_ADDRESS:$SSDP_PORT\r\n" +
                            "MAN: \"ssdp:discover\"\r\n" +
                            "MX: 2\r\n" +
                            "ST: $st\r\n\r\n"
                        ).toByteArray(Charsets.UTF_8)
                    val packet = DatagramPacket(payload, payload.size, group, SSDP_PORT)
                    runCatching { socket.send(packet) }
                }

                val deadline = System.currentTimeMillis() + timeoutMs
                val buf = ByteArray(4096)
                while (System.currentTimeMillis() < deadline) {
                    try {
                        val resp = DatagramPacket(buf, buf.size)
                        socket.receive(resp)
                        val text = String(resp.data, resp.offset, resp.length, Charsets.UTF_8)
                        DlnaParsers.extractSsdpLocation(text)?.let { locations.add(it) }
                    } catch (_: SocketTimeoutException) {
                        // Continue polling until deadline
                    }
                }
            } catch (_: Exception) {
                // Socket blocked or network unavailable
            } finally {
                runCatching { socket?.close() }
                runCatching {
                    if (multicastLock?.isHeld == true) multicastLock.release()
                }
            }

            if (locations.isEmpty()) return@withContext emptyList()

            coroutineScope {
                locations.map { loc ->
                    async { fetchAndParseDescription(loc) }
                }.awaitAll()
                    .filterNotNull()
                    .distinctBy { it.avTransportUrl }
                    .sortedBy { it.name.lowercase() }
            }
        }

    private fun fetchAndParseDescription(locationUrl: String): DlnaDevice? {
        return try {
            val req = Request.Builder().url(locationUrl).build()
            StremioRepository.httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val xml = resp.body?.string().orEmpty()
                DlnaParsers.parseDeviceDescriptionXml(locationUrl, xml)
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun play(device: DlnaDevice, streamUrl: String, title: String, mimeType: String) {
        runCatching {
            sendSoapAction(
                device.avTransportUrl,
                "Stop",
                DlnaParsers.buildTransportActionSoap("Stop"),
            )
        }
        sendSoapAction(
            device.avTransportUrl,
            "SetAVTransportURI",
            DlnaParsers.buildSetAvTransportSoap(streamUrl, title, mimeType),
        )
        sendSoapAction(
            device.avTransportUrl,
            "Play",
            DlnaParsers.buildTransportActionSoap("Play", "<Speed>1</Speed>"),
        )
    }

    suspend fun pause(device: DlnaDevice) {
        sendSoapAction(
            device.avTransportUrl,
            "Pause",
            DlnaParsers.buildTransportActionSoap("Pause"),
        )
    }

    suspend fun stop(device: DlnaDevice) {
        sendSoapAction(
            device.avTransportUrl,
            "Stop",
            DlnaParsers.buildTransportActionSoap("Stop"),
        )
    }

    private suspend fun sendSoapAction(controlUrl: String, action: String, soapXml: String) =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url(controlUrl)
                .header("SOAPAction", "\"urn:schemas-upnp-org:service:AVTransport:1#$action\"")
                .post(soapXml.toRequestBody(XML_MEDIA_TYPE))
                .build()
            StremioRepository.httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("TV DLNA retornou HTTP ${resp.code} ($action)")
                }
            }
        }
}
