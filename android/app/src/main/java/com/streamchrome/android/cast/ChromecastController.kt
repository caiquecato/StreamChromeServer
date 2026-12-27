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
import com.streamchrome.android.data.SubtitleItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class CastRouteInfo(
    val id: String,
    val name: String,
    val description: String,
)

data class RemoteTrackInfo(
    val id: Long,
    val name: String,
    val language: String,
    val selected: Boolean,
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

    fun connectedDeviceName(context: Context): String? {
        return runCatching {
            val session = CastContext.getSharedInstance(context.applicationContext)
                .sessionManager.currentCastSession
            if (session != null && session.isConnected) {
                session.castDevice?.friendlyName ?: "Chromecast"
            } else {
                null
            }
        }.getOrNull()
    }

    fun isConnected(context: Context): Boolean = connectedDeviceName(context) != null

    suspend fun connectToRoute(
        context: Context,
        routeId: String,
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
            connectedSession.castDevice?.friendlyName ?: targetRoute.name
        }
    }

    private fun normalizeLangCode(raw: String?): String {
        return when (val clean = raw?.trim()?.lowercase().orEmpty()) {
            "pob", "pt-br", "pt_br", "portuguese (br)" -> "pt"
            "por", "portuguese" -> "pt"
            "eng", "english", "en-us" -> "en"
            "spa", "esp", "spanish", "es-419" -> "es"
            "fre", "fra", "french" -> "fr"
            "ger", "deu", "german" -> "de"
            "ita", "italian" -> "it"
            "jpn", "jap", "japanese" -> "ja"
            "kor", "korean" -> "ko"
            "rus", "russian" -> "ru"
            else -> clean.substringBefore('-').substringBefore('_')
        }
    }

    suspend fun castToRoute(
        context: Context,
        routeId: String?,
        stream: StreamSource,
        title: String,
        subtitle: String,
        posterUrl: String,
        subtitleUrl: String?,
        positionMs: Long,
        preferredAudioLanguage: String? = null,
        subtitleLanguage: String? = null,
        subtitleLabel: String? = null,
        externalSubtitles: List<SubtitleItem> = emptyList(),
    ): Result<String> = withContext(Dispatchers.Main) {
        runCatching {
            val appCtx = context.applicationContext
            val castCtx = CastContext.getSharedInstance(appCtx)
            var session = castCtx.sessionManager.currentCastSession
            var deviceName = session?.takeIf { it.isConnected }?.castDevice?.friendlyName

            if (session == null || !session.isConnected || (routeId != null && routeId.isNotBlank())) {
                val router = MediaRouter.getInstance(appCtx)
                if (!routeId.isNullOrBlank()) {
                    val targetRoute = router.routes.firstOrNull { it.id == routeId }
                        ?: throw IllegalStateException("Dispositivo Chromecast não encontrado.")
                    router.selectRoute(targetRoute)
                    deviceName = targetRoute.name
                }
                val deadline = System.currentTimeMillis() + 8000L
                while ((session == null || !session.isConnected) && System.currentTimeMillis() < deadline) {
                    delay(250L)
                    session = castCtx.sessionManager.currentCastSession
                }
            }
            val connectedSession = session?.takeIf { it.isConnected }
                ?: throw IllegalStateException("Tempo esgotado conectando ao Chromecast.")
            val resolvedName = connectedSession.castDevice?.friendlyName ?: deviceName ?: "Chromecast"

            val remoteClient = connectedSession.remoteMediaClient
                ?: throw IllegalStateException("Chromecast sem cliente de mídia ativo.")

            val meta = MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply {
                putString(MediaMetadata.KEY_TITLE, title)
                if (subtitle.isNotBlank()) putString(MediaMetadata.KEY_SUBTITLE, subtitle)
                if (posterUrl.isNotBlank()) addImage(WebImage(Uri.parse(posterUrl)))
            }

            val tracksToRegister = mutableListOf<MediaTrack>()
            val subtitleIdByUrl = mutableMapOf<String, Long>()
            var nextTrackId = 1L
            val allSubs = buildList {
                addAll(externalSubtitles)
                if (!subtitleUrl.isNullOrBlank() && none { it.url == subtitleUrl }) {
                    add(
                        SubtitleItem(
                            url = subtitleUrl,
                            lang = subtitleLanguage?.takeIf { it.isNotBlank() } ?: "pt-BR",
                            label = subtitleLabel?.takeIf { it.isNotBlank() } ?: "Legenda",
                            addonName = "selected",
                        )
                    )
                }
            }.distinctBy { it.url }.take(20)
            for (sub in allSubs) {
                val subMime = if (sub.url.contains(".vtt", ignoreCase = true)) {
                    "text/vtt"
                } else {
                    "application/x-subrip"
                }
                val id = nextTrackId++
                tracksToRegister.add(
                    MediaTrack.Builder(id, MediaTrack.TYPE_TEXT)
                        .setName(sub.label.ifBlank { sub.lang.ifBlank { "Legenda $id" } })
                        .setSubtype(MediaTrack.SUBTYPE_SUBTITLES)
                        .setContentId(sub.url)
                        .setContentType(subMime)
                        .setLanguage(sub.lang.ifBlank { "und" })
                        .build()
                )
                subtitleIdByUrl[sub.url] = id
            }
            val activeSubtitleTrackId = subtitleUrl?.let { subtitleIdByUrl[it] }

            val mediaInfo = MediaInfo.Builder(stream.url)
                .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
                .setContentType(DlnaParsers.inferVideoMimeType(stream.url, stream.filename))
                .setMetadata(meta)
                .apply {
                    if (tracksToRegister.isNotEmpty()) {
                        setMediaTracks(tracksToRegister)
                    }
                }
                .build()

            val loadRequest = MediaLoadRequestData.Builder()
                .setMediaInfo(mediaInfo)
                .setAutoplay(true)
                .setCurrentTime(positionMs.coerceAtLeast(0L))
                .apply {
                    if (activeSubtitleTrackId != null) {
                        setActiveTrackIds(longArrayOf(activeSubtitleTrackId))
                    }
                }
                .build()

            remoteClient.load(loadRequest)

            // Wait briefly for receiver to expose embedded tracks and apply preferred audio language.
            val targetAudioLang = normalizeLangCode(preferredAudioLanguage)
            if (targetAudioLang.isNotEmpty() && targetAudioLang != "und") {
                val trackDeadline = System.currentTimeMillis() + 5000L
                while (System.currentTimeMillis() < trackDeadline) {
                    val tracks = remoteClient.mediaStatus?.mediaInfo?.mediaTracks
                        ?: remoteClient.mediaInfo?.mediaTracks.orEmpty()
                    val audioTracks = tracks.filter { it.type == MediaTrack.TYPE_AUDIO }
                    if (audioTracks.isNotEmpty()) {
                        val matched = audioTracks.firstOrNull {
                            normalizeLangCode(it.language) == targetAudioLang ||
                                (it.name ?: "").contains(targetAudioLang, ignoreCase = true)
                        }
                        if (matched != null) {
                            val active = remoteClient.mediaStatus?.activeTrackIds?.toMutableSet() ?: mutableSetOf()
                            val audioIds = audioTracks.map { it.id }.toSet()
                            active.removeAll(audioIds)
                            active.add(matched.id)
                            if (activeSubtitleTrackId != null) active.add(activeSubtitleTrackId)
                            remoteClient.setActiveMediaTracks(active.toLongArray())
                        }
                        break
                    }
                    delay(350L)
                }
            }

            resolvedName
        }
    }

    suspend fun getRemoteTracks(
        context: Context,
        trackType: Int,
    ): List<RemoteTrackInfo> = withContext(Dispatchers.Main) {
        runCatching {
            val client = CastContext.getSharedInstance(context.applicationContext)
                .sessionManager.currentCastSession?.remoteMediaClient ?: return@runCatching emptyList()
            val activeIds = client.mediaStatus?.activeTrackIds?.toSet().orEmpty()
            val tracks = client.mediaStatus?.mediaInfo?.mediaTracks
                ?: client.mediaInfo?.mediaTracks.orEmpty()
            tracks.filter { it.type == trackType }.map { track ->
                val lang = track.language.orEmpty()
                val label = track.name?.takeIf { it.isNotBlank() }
                    ?: lang.takeIf { it.isNotBlank() }
                    ?: "Track ${track.id}"
                RemoteTrackInfo(
                    id = track.id,
                    name = label,
                    language = lang,
                    selected = track.id in activeIds,
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun setRemoteTrack(
        context: Context,
        trackType: Int,
        trackId: Long?,
    ): Result<Unit> = withContext(Dispatchers.Main) {
        runCatching {
            val client = CastContext.getSharedInstance(context.applicationContext)
                .sessionManager.currentCastSession?.remoteMediaClient
                ?: throw IllegalStateException("Nenhum dispositivo Chromecast conectado.")
            val tracks = client.mediaStatus?.mediaInfo?.mediaTracks
                ?: client.mediaInfo?.mediaTracks.orEmpty()
            val sameTypeIds = tracks.filter { it.type == trackType }.map { it.id }.toSet()
            val nextIds = client.mediaStatus?.activeTrackIds?.toMutableSet() ?: mutableSetOf()
            nextIds.removeAll(sameTypeIds)
            if (trackId != null) {
                nextIds.add(trackId)
            }
            client.setActiveMediaTracks(nextIds.toLongArray())
            Unit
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
