package com.streamchrome.android.cast

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.streamchrome.android.data.StreamSource

object ExternalCastHelper {

    const val WVC_PACKAGE = "com.instantbits.cast.webvideo"

    fun isWebVideoCasterInstalled(context: Context): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(WVC_PACKAGE, 0)
            true
        }.getOrDefault(false)
    }

    fun launchExternalCaster(
        context: Context,
        stream: StreamSource,
        title: String,
        subtitleUrl: String? = null,
        preferWebVideoCaster: Boolean = false,
    ): Boolean {
        val mime = DlnaParsers.inferVideoMimeType(stream.url, stream.filename)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(stream.url), mime)
            putExtra("title", title)
            putExtra("secure_uri", true)
            if (stream.proxyHeaders.isNotEmpty()) {
                val hdrArray = stream.proxyHeaders.flatMap { (k, v) -> listOf(k, v) }.toTypedArray()
                putExtra("headers", hdrArray)
            }
            if (!subtitleUrl.isNullOrBlank()) {
                putExtra("subs", arrayOf(Uri.parse(subtitleUrl)))
                putExtra("subtitles_location", subtitleUrl)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (preferWebVideoCaster && isWebVideoCasterInstalled(context)) {
                setPackage(WVC_PACKAGE)
            }
        }

        val target = if (preferWebVideoCaster && viewIntent.`package` != null) {
            viewIntent
        } else {
            Intent.createChooser(viewIntent, "Transmitir / Abrir vídeo com").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        return runCatching {
            context.startActivity(target)
            true
        }.getOrDefault(false)
    }
}
