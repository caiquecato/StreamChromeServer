package com.streamchrome.android.cast

import android.content.Context
import android.net.Uri
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaTrack
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.common.images.WebImage
import com.streamchrome.android.data.StreamSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class CastRouteInfo(
    val id: String,
    val name: String,
    val description: String,
)

class ChromecastDiscoveryHandle(
    private val router: MediaRouter,
    private val callback: MediaRouter.Callback,
) {
    fun stop() {
        runCatching { router.removeCallback(callback) }
    }
}

object ChromecastController {

    private fun buildSelector(): MediaRouteSelector {
        return MediaRouteSelector.Builder()
            .addControlCategory(
                CastMediaControlIntent.categoryForCast(
                    CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID
                )
            )
            .build()
    }

    suspend fun startDiscovery(
        context: Context,
        onRoutesChanged: (List<CastRouteInfo>) -> Unit,
    ): ChromecastDiscoveryHandle? = withContext(Dispatchers.Main) {
        val castReady = runCatching { CastContext.getSharedInstance(context.applicationContext) }.isSuccess
        if (!castReady) {
            onRoutesChanged(emptyList())
            return@withContext null
        }

        val router = runCatching { MediaRouter.getInstance(context.applicationContext) }.getOrNull()
            ?: run {
                onRoutesChanged(emptyList())
                return@withContext null
            }

        val selector = buildSelector()
        fun snapshot(): List<CastRouteInfo> {
            return router.routes
                .filter { !it.isDefault && it.isEnabled && it.matchesSelector(selector) }
                .map { CastRouteInfo(id = it.id, name = it.name, description = it.description.orEmpty()) }
                .distinctBy { it.id }
                .sortedBy { it.name.lowercase() }
        }

        val cb = object : MediaRouter.Callback() {
            override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) {
                onRoutesChanged(snapshot())
            }

            override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) {
                onRoutesChanged(snapshot())
            }

            override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) {
                onRoutesChanged(snapshot())
            }
        }

        router.addCallback(selector, cb, MediaRouter.CALLBACK_FLAG_REQUEST_DISCOVERY)
        onRoutesChanged(snapshot())
        ChromecastDiscoveryHandle(router, cb)
    }

    suspend fun castToRoute(
        context: Context,
        routeId: String,
        stream: StreamSource,
        title: String,
        subtitle: String,
        posterUrl: String,
        subtitleUrl: String?,
        positionMs: Long,
    ): Result<String> = withContext(Dispatchers.Main) {
        runCatching {
            val appCtx = context.applicationContext
            val castCtx = CastContext.getSharedInstance(appCtx)
            val router = MediaRouter.getInstance(appCtx)
            val targetRoute = router.routes.firstOrNull { it.id == routeId }
                ?: throw IllegalStateException("Dispositivo Chromecast não encontrado.")

            router.selectRoute(targetRoute)

            var session = castCtx.sessionManager.currentCastSession
            val deadline = System.currentTimeMillis() + 8000L
            while ((session == null || !session.isConnected) && System.currentTimeMillis() < deadline) {
                delay(250L)
                session = castCtx.sessionManager.currentCastSession
            }
            val connectedSession = session?.takeIf { it.isConnected }
                ?: throw IllegalStateException("Tempo esgotado conectando ao Chromecast.")

            val remoteClient = connectedSession.remoteMediaClient
                ?: throw IllegalStateException("Chromecast sem cliente de mídia ativo.")

            val meta = MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply {
                putString(MediaMetadata.KEY_TITLE, title)
                if (subtitle.isNotBlank()) putString(MediaMetadata.KEY_SUBTITLE, subtitle)
                if (posterUrl.isNotBlank()) addImage(WebImage(Uri.parse(posterUrl)))
            }

            val mediaInfo = MediaInfo.Builder(stream.url)
                .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
                .setContentType(DlnaParsers.inferVideoMimeType(stream.url, stream.filename))
                .setMetadata(meta)
                .apply {
                    if (!subtitleUrl.isNullOrBlank()) {
                        val subMime = if (subtitleUrl.contains(".vtt", ignoreCase = true)) {
                            "text/vtt"
                        } else {
                            "application/x-subrip"
                        }
                        val track = MediaTrack.Builder(1L, MediaTrack.TYPE_TEXT)
                            .setName("Legenda")
                            .setSubtype(MediaTrack.SUBTYPE_SUBTITLES)
                            .setContentId(subtitleUrl)
                            .setContentType(subMime)
                            .setLanguage("pt-BR")
                            .build()
                        setMediaTracks(listOf(track))
                    }
                }
                .build()

            val loadRequest = MediaLoadRequestData.Builder()
                .setMediaInfo(mediaInfo)
                .setAutoplay(true)
                .setCurrentTime(positionMs.coerceAtLeast(0L))
                .apply {
                    if (!subtitleUrl.isNullOrBlank()) {
                        setActiveTrackIds(longArrayOf(1L))
                    }
                }
                .build()

            remoteClient.load(loadRequest)
            targetRoute.name
        }
    }

    suspend fun togglePause(context: Context): Unit = withContext(Dispatchers.Main) {
        runCatching {
            val client = CastContext.getSharedInstance(context.applicationContext)
                .sessionManager.currentCastSession?.remoteMediaClient ?: return@runCatching
            if (client.isPlaying) client.pause() else client.play()
        }
    }

    suspend fun stopCasting(context: Context): Unit = withContext(Dispatchers.Main) {
        runCatching {
            CastContext.getSharedInstance(context.applicationContext)
                .sessionManager.endCurrentSession(true)
        }
    }
}
