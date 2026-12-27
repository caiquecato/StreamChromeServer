package com.streamchrome.android.data

import android.graphics.Bitmap
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.URLDecoder
import java.security.SecureRandom
import kotlin.concurrent.thread

class AddonQrReceiver(
    private val onManifestReceived: (String) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val token = buildToken()

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var running = false

    var activeUrl: String? = null
        private set

    fun start(): String? {
        val ip = findLanIpv4() ?: return null
        val socket = runCatching { ServerSocket(8799) }
            .getOrElse { runCatching { ServerSocket(0) }.getOrNull() }
            ?: return null

        serverSocket = socket
        running = true
        val url = "http://$ip:${socket.localPort}/?t=$token"
        activeUrl = url

        thread(isDaemon = true, name = "addon-qr-receiver") {
            while (running) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                thread(isDaemon = true, name = "addon-qr-client") {
                    runCatching { handleClient(client) }
                }
            }
        }
        return url
    }

    fun stop() {
        running = false
        runCatching { serverSocket?.close() }
        serverSocket = null
        activeUrl = null
    }

    private fun handleClient(socket: java.net.Socket) {
        socket.use { s ->
            s.soTimeout = 10_000
            val input = BufferedInputStream(s.getInputStream())
            val headerBytes = ByteArrayOutputStream()
            var match = 0
            while (headerBytes.size() < 16_384) {
                val b = input.read()
                if (b == -1) return
                headerBytes.write(b)
                match = when {
                    match == 0 && b == '\r'.code -> 1
                    match == 1 && b == '\n'.code -> 2
                    match == 2 && b == '\r'.code -> 3
                    match == 3 && b == '\n'.code -> 4
                    b == '\r'.code -> 1
                    else -> 0
                }
                if (match == 4) break
            }

            val headerText = headerBytes.toString("UTF-8")
            val lines = headerText.split("\r\n")
            val reqLine = lines.firstOrNull().orEmpty().split(" ")
            val method = reqLine.getOrNull(0).orEmpty()
            val pathWithQuery = reqLine.getOrNull(1).orEmpty()
            val path = pathWithQuery.substringBefore('?')
            val query = parseQuery(pathWithQuery.substringAfter('?', ""))
            val contentLength = lines
                .drop(1)
                .firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
                ?.substringAfter(':')
                ?.trim()
                ?.toIntOrNull()
                ?.coerceIn(0, 16_384) ?: 0

            val body = if (contentLength > 0) {
                val buf = ByteArray(contentLength)
                var read = 0
                while (read < contentLength) {
                    val n = input.read(buf, read, contentLength - read)
                    if (n == -1) break
                    read += n
                }
                String(buf, 0, read, Charsets.UTF_8)
            } else {
                ""
            }

            val out = s.getOutputStream()
            val providedToken = query["t"]
                ?: parseForm(body)["t"]
                ?: ""

            if (method == "GET" && path == "/") {
                if (providedToken != token) {
                    writeResponse(out, 403, "text/plain; charset=utf-8", "Invalid token.")
                    return
                }
                writeResponse(out, 200, "text/html; charset=utf-8", buildFormHtml(token))
                return
            }

            if (method == "POST" && path == "/addon") {
                val form = parseForm(body)
                if ((form["t"] ?: providedToken) != token) {
                    writeResponse(out, 403, "text/plain; charset=utf-8", "Invalid token.")
                    return
                }
                val rawUrl = (form["url"] ?: "").trim()
                if (!rawUrl.startsWith("https://", ignoreCase = true) &&
                    !rawUrl.startsWith("http://", ignoreCase = true)
                ) {
                    writeResponse(out, 400, "text/html; charset=utf-8", buildResultHtml("Cole um link válido (http:// ou https://).", true))
                    return
                }
                mainHandler.post { onManifestReceived(rawUrl) }
                writeResponse(out, 200, "text/html; charset=utf-8", buildResultHtml("Addon enviado para a TV! Você já pode fechar esta página.", false))
                return
            }

            writeResponse(out, 404, "text/plain; charset=utf-8", "Not found.")
        }
    }

    private fun writeResponse(out: java.io.OutputStream, status: Int, contentType: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val statusText = when (status) {
            200 -> "OK"
            400 -> "Bad Request"
            403 -> "Forbidden"
            else -> "Not Found"
        }
        val header = "HTTP/1.1 $status $statusText\r\n" +
            "Content-Type: $contentType\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Connection: close\r\n\r\n"
        out.write(header.toByteArray(Charsets.US_ASCII))
        out.write(bytes)
        out.flush()
    }

    private fun parseQuery(q: String): Map<String, String> = parseForm(q)

    private fun parseForm(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        val map = LinkedHashMap<String, String>()
        for (pair in raw.split('&')) {
            val idx = pair.indexOf('=')
            if (idx <= 0) continue
            val k = runCatching { URLDecoder.decode(pair.substring(0, idx), "UTF-8") }.getOrDefault(pair.substring(0, idx))
            val v = runCatching { URLDecoder.decode(pair.substring(idx + 1), "UTF-8") }.getOrDefault(pair.substring(idx + 1))
            map[k] = v
        }
        return map
    }

    private fun buildFormHtml(t: String): String = """
        <!DOCTYPE html>
        <html lang="pt-BR">
        <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>StreamChrome TV Addon</title>
        <style>
          body{margin:0;padding:24px;background:#111418;color:#f4f4f5;font-family:-apple-system,Segoe UI,Roboto,sans-serif}
          .card{max-width:440px;margin:24px auto;background:#1c2026;border:1px solid #2d333b;border-radius:16px;padding:20px}
          h1{font-size:20px;margin:0 0 8px}
          p{font-size:14px;color:#a1a1aa;margin:0 0 16px;line-height:1.45}
          textarea{width:100%;box-sizing:border-box;min-height:110px;padding:12px;border-radius:10px;border:1px solid #3f4652;background:#111418;color:#fff;font-size:14px;margin-bottom:14px}
          button{width:100%;padding:14px;border:0;border-radius:10px;background:#f5ab24;color:#111418;font-size:15px;font-weight:700;cursor:pointer}
        </style>
        </head>
        <body>
          <div class="card">
            <h1>Enviar Addon para a TV</h1>
            <p>Cole abaixo o link <code>manifest.json</code> do seu addon (ex: AIOStreams, Torrentio) e toque em enviar.</p>
            <form method="POST" action="/addon">
              <input type="hidden" name="t" value="$t">
              <textarea name="url" placeholder="https://.../manifest.json" required></textarea>
              <button type="submit">Enviar para a TV</button>
            </form>
          </div>
        </body>
        </html>
    """.trimIndent()

    private fun buildResultHtml(message: String, isError: Boolean): String = """
        <!DOCTYPE html>
        <html lang="pt-BR">
        <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <title>StreamChrome TV</title>
        <style>
          body{margin:0;padding:24px;background:#111418;color:#f4f4f5;font-family:-apple-system,Segoe UI,Roboto,sans-serif}
          .card{max-width:440px;margin:40px auto;background:#1c2026;border:1px solid #2d333b;border-radius:16px;padding:24px;text-align:center}
          p{font-size:16px;color:${if (isError) "#f87171" else "#34d399"};font-weight:600}
        </style>
        </head>
        <body><div class="card"><p>$message</p></div></body>
        </html>
    """.trimIndent()

    companion object {
        private fun buildToken(): String {
            val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
            val rnd = SecureRandom()
            return buildString(10) {
                repeat(10) { append(chars[rnd.nextInt(chars.length)]) }
            }
        }

        fun findLanIpv4(): String? {
            return runCatching {
                val ifaces = NetworkInterface.getNetworkInterfaces() ?: return null
                for (iface in ifaces) {
                    if (!iface.isUp || iface.isLoopback) continue
                    for (addr in iface.inetAddresses) {
                        if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                            return addr.hostAddress
                        }
                    }
                }
                null
            }.getOrNull()
        }

        fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
            return runCatching {
                val hints = mapOf(EncodeHintType.MARGIN to 1)
                val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
                val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
                for (x in 0 until sizePx) {
                    for (y in 0 until sizePx) {
                        bmp.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
                    }
                }
                bmp
            }.getOrNull()
        }
    }
}
