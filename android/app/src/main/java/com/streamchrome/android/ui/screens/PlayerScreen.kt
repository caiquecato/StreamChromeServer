package com.streamchrome.android.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.streamchrome.android.data.AppLanguage
import com.streamchrome.android.data.LocalizedStrings
import com.streamchrome.android.data.StremioRepository
import com.streamchrome.android.data.SubtitleItem
import com.streamchrome.android.ui.ConnectedCastTarget
import com.streamchrome.android.ui.PlaybackLaunchRequest
import com.streamchrome.android.ui.components.CastDialog
import com.streamchrome.android.ui.components.FocusableCard
import com.streamchrome.android.ui.theme.LocalAppPalette
import com.streamchrome.android.ui.theme.LocalStrings
import kotlinx.coroutines.delay
import java.util.Locale

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private data class TrackChoice(
    val label: String,
    val selected: Boolean,
    val trackGroup: TrackGroup?,
    val trackIndex: Int,
    val language: String = "",
    val subtitleItem: SubtitleItem? = null,
)

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

private fun friendlyLanguageName(
    code: String?,
    appLanguage: AppLanguage,
    strings: LocalizedStrings,
): String {
    val raw = code?.trim()?.lowercase(Locale.ROOT).orEmpty()
    if (raw.isEmpty() || raw == "und") return strings.unknownTrack
    if (raw in setOf("pt-br", "pt_br", "pob")) return strings.ptBrLabel
    val iso = when (raw) {
        "pt", "por" -> "pt"
        "en", "eng", "en-us" -> "en"
        "es", "spa", "es-419" -> "es"
        "fr", "fre", "fra" -> "fr"
        "de", "ger", "deu" -> "de"
        "it", "ita" -> "it"
        "ja", "jpn" -> "ja"
        "ko", "kor" -> "ko"
        "ru", "rus" -> "ru"
        else -> raw
    }
    val displayLocale = Locale(appLanguage.code)
    return Locale(iso).getDisplayLanguage(displayLocale)
        .replaceFirstChar { it.uppercase(displayLocale) }
        .ifBlank { raw.uppercase(Locale.ROOT) }
}

private fun collectTracks(
    player: ExoPlayer,
    trackType: Int,
    appLanguage: AppLanguage,
    strings: LocalizedStrings,
    externalSubtitles: List<SubtitleItem> = emptyList(),
): List<TrackChoice> {
    val list = mutableListOf<TrackChoice>()
    var counter = 1
    for (group in player.currentTracks.groups) {
        if (group.type != trackType) continue
        for (i in 0 until group.length) {
            if (!group.isTrackSupported(i)) continue
            val fmt = group.getTrackFormat(i)
            val lang = friendlyLanguageName(fmt.language, appLanguage, strings)
            val rawLabel = fmt.label?.trim().orEmpty()
            val metaParts = buildList {
                if (rawLabel.isNotEmpty() && !rawLabel.equals(lang, ignoreCase = true)) {
                    add(rawLabel)
                }
                if (trackType == C.TRACK_TYPE_AUDIO && fmt.channelCount > 0) {
                    add("${fmt.channelCount}ch")
                }
            }
            val display = if (metaParts.isNotEmpty()) {
                "$lang (${metaParts.joinToString(" · ")})"
            } else if (lang == strings.unknownTrack) {
                strings.trackNumber(counter)
            } else {
                lang
            }
            val matchedSub = if (trackType == C.TRACK_TYPE_TEXT && externalSubtitles.isNotEmpty()) {
                externalSubtitles.firstOrNull {
                    rawLabel.isNotEmpty() && it.label.equals(rawLabel, ignoreCase = true)
                } ?: externalSubtitles.firstOrNull {
                    !fmt.language.isNullOrBlank() && it.lang.equals(fmt.language, ignoreCase = true)
                }
            } else null
            list.add(
                TrackChoice(
                    label = display,
                    selected = group.isTrackSelected(i),
                    trackGroup = group.mediaTrackGroup,
                    trackIndex = i,
                    language = fmt.language.orEmpty(),
                    subtitleItem = matchedSub,
                )
            )
            counter++
        }
    }
    return list
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    playback: PlaybackLaunchRequest?,
    appLanguage: AppLanguage = AppLanguage.EN,
    seekStepSec: Int = 10,
    connectedTarget: ConnectedCastTarget? = null,
    onTargetConnected: (ConnectedCastTarget?) -> Unit = {},
    isLoadingNextEpisode: Boolean = false,
    onNextEpisode: () -> Unit = {},
    onSaveProgress: (positionMs: Long, durationMs: Long) -> Unit,
    onBack: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val strings = LocalStrings.current

    if (playback == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            FocusableCard(onClick = onBack, containerColor = palette.card) {
                Text(
                    text = strings.noStreamSelected,
                    color = palette.textPrimary,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        return
    }

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val seekStepMs = seekStepSec.coerceAtLeast(5) * 1000L

    DisposableEffect(activity) {
        val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (!isTvDevice(context)) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            activity?.requestedOrientation = prevOrientation
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    var useDvHevcFallback by remember(playback.videoId, playback.stream.url) { mutableStateOf(false) }
    var fallbackSeekMs by remember(playback.videoId, playback.stream.url) { mutableLongStateOf(playback.resumePositionMs) }

    val exoPlayer = remember(playback.videoId, playback.stream.url, useDvHevcFallback) {
        val dataSourceFactory = OkHttpDataSource.Factory(StremioRepository.httpClient).apply {
            if (playback.stream.proxyHeaders.isNotEmpty()) {
                setDefaultRequestProperties(playback.stream.proxyHeaders)
            }
        }
        val mediaSourceFactory = DefaultMediaSourceFactory(context)
            .setDataSourceFactory(dataSourceFactory)
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
            .apply {
                if (useDvHevcFallback) {
                    setMediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                        val effectiveMime = if (mimeType.equals(MimeTypes.VIDEO_DOLBY_VISION, ignoreCase = true)) {
                            MimeTypes.VIDEO_H265
                        } else {
                            mimeType
                        }
                        MediaCodecSelector.DEFAULT.getDecoderInfos(
                            effectiveMime,
                            requiresSecureDecoder,
                            requiresTunnelingDecoder,
                        )
                    }
                }
            }
        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .build().apply {
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setPreferredAudioLanguage(appLanguage.code)
                    .setPreferredTextLanguage(appLanguage.code)
                    .build()
                val subtitleConfigs = playback.subtitles.map { sub ->
                    val mime = if (sub.url.contains(".vtt", ignoreCase = true)) {
                        MimeTypes.TEXT_VTT
                    } else {
                        MimeTypes.APPLICATION_SUBRIP
                    }
                    MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                        .setMimeType(mime)
                        .setLanguage(sub.lang)
                        .setLabel(sub.label)
                        .setSelectionFlags(0)
                        .build()
                }
                val item = MediaItem.Builder()
                    .setUri(Uri.parse(playback.stream.url))
                    .setSubtitleConfigurations(subtitleConfigs)
                    .build()
                setMediaItem(item)
                val initialSeek = if (useDvHevcFallback) fallbackSeekMs else playback.resumePositionMs
                if (initialSeek > 0L) {
                    seekTo(initialSeek)
                }
                prepare()
                playWhenReady = true
            }
    }

    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(playback.resumePositionMs) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubMs by remember { mutableLongStateOf(0L) }
    var playerError by remember { mutableStateOf<String?>(null) }

    var showHud by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubDialog by remember { mutableStateOf(false) }
    var showCastDialog by remember { mutableStateOf(false) }
    var selectedAudioLang by remember(playback.videoId, playback.stream.url) { mutableStateOf<String?>(null) }
    var selectedSubItem by remember(playback.videoId, playback.stream.url) { mutableStateOf<SubtitleItem?>(null) }
    var subtitlesDisabled by remember(playback.videoId, playback.stream.url) { mutableStateOf(false) }

    val playPauseFocus = remember { FocusRequester() }
    val rootFocus = remember { FocusRequester() }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                val msg = error.localizedMessage ?: ""
                val isVideoCodecFailure = !useDvHevcFallback && (
                    error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                        error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                        msg.contains("dolby-vision", ignoreCase = true) ||
                        msg.contains("MediaCodecVideoRenderer", ignoreCase = true)
                    )
                if (isVideoCodecFailure) {
                    fallbackSeekMs = exoPlayer.currentPosition.coerceAtLeast(playback.resumePositionMs)
                    playerError = null
                    isBuffering = true
                    useDvHevcFallback = true
                    return
                }
                playerError = msg.ifBlank { strings.playbackErrorFallback }
                showHud = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            onSaveProgress(exoPlayer.currentPosition, exoPlayer.duration)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer) {
        var ticks = 0
        while (true) {
            if (!isScrubbing) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            val dur = exoPlayer.duration
            if (dur > 0L) durationMs = dur
            if (ticks % 10 == 0 && dur > 0L) {
                onSaveProgress(exoPlayer.currentPosition, dur)
            }
            ticks++
            delay(500L)
        }
    }

    LaunchedEffect(showHud, isPlaying, showAudioDialog, showSubDialog, showCastDialog, interactionTick) {
        if (showHud && isPlaying && !showAudioDialog && !showSubDialog && !showCastDialog && playerError == null) {
            delay(4500L)
            showHud = false
        }
    }

    LaunchedEffect(showHud) {
        if (showHud) {
            delay(60L)
            runCatching { playPauseFocus.requestFocus() }
        } else {
            runCatching { rootFocus.requestFocus() }
        }
    }

    BackHandler {
        when {
            showCastDialog -> showCastDialog = false
            showAudioDialog -> showAudioDialog = false
            showSubDialog -> showSubDialog = false
            else -> onBack()
        }
    }

    fun bumpHud(reveal: Boolean = true) {
        if (reveal) showHud = true
        interactionTick++
    }

    fun seekRelative(deltaMs: Long) {
        val dur = exoPlayer.duration.coerceAtLeast(0L)
        val target = (exoPlayer.currentPosition + deltaMs).let { pos ->
            if (dur > 0L) pos.coerceIn(0L, dur) else pos.coerceAtLeast(0L)
        }
        exoPlayer.seekTo(target)
        positionMs = target
        bumpHud(true)
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            exoPlayer.play()
        }
        bumpHud(true)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable()
            .pointerInput(Unit) {
                detectTapGestures {
                    showHud = !showHud
                    interactionTick++
                }
            }
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (showAudioDialog || showSubDialog || showCastDialog) return@onPreviewKeyEvent false

                when (keyEvent.key) {
                    Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                        togglePlayPause()
                        true
                    }
                    Key.DirectionCenter, Key.Enter -> {
                        if (!showHud) {
                            togglePlayPause()
                            true
                        } else {
                            interactionTick++
                            false
                        }
                    }
                    Key.DirectionLeft -> {
                        if (!showHud) {
                            seekRelative(-seekStepMs)
                            true
                        } else {
                            interactionTick++
                            false
                        }
                    }
                    Key.DirectionRight -> {
                        if (!showHud) {
                            seekRelative(seekStepMs)
                            true
                        } else {
                            interactionTick++
                            false
                        }
                    }
                    Key.DirectionUp, Key.DirectionDown, Key.Menu -> {
                        if (!showHud) {
                            bumpHud(true)
                            true
                        } else {
                            interactionTick++
                            false
                        }
                    }
                    else -> false
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    isFocusable = false
                    isFocusableInTouchMode = false
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (isBuffering && playerError == null) {
            CircularProgressIndicator(
                color = palette.accent,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        if (playerError != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(palette.surface.copy(alpha = 0.94f), RoundedCornerShape(14.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = playerError ?: strings.playbackErrorFallback,
                    color = palette.danger,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FocusableCard(
                        onClick = onBack,
                        containerColor = palette.accent,
                        focusedColor = palette.accent,
                    ) {
                        Text(
                            text = strings.backToSources,
                            color = palette.onAccent,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                    FocusableCard(
                        onClick = { showCastDialog = true },
                        containerColor = palette.card,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cast,
                                contentDescription = strings.castToTv,
                                tint = palette.textPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = strings.castToTv,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showHud && playerError == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xCC000000), Color.Transparent),
                            )
                        )
                        .displayCutoutPadding()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FocusableCard(
                        onClick = onBack,
                        cornerRadius = 999.dp,
                        containerColor = Color(0xCC1C1E22),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = strings.back,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(strings.back, color = Color.White, fontSize = 13.sp)
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playback.title,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (playback.subtitle.isNotBlank()) {
                            Text(
                                text = playback.subtitle,
                                color = Color(0xFFCBD5E1),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    FocusableCard(
                        onClick = {
                            bumpHud(true)
                            showCastDialog = true
                        },
                        cornerRadius = 10.dp,
                        containerColor = if (connectedTarget != null) palette.accent.copy(alpha = 0.28f) else Color(0xCC1C1E22),
                    ) {
                        Icon(
                            imageVector = if (connectedTarget != null) Icons.Default.CastConnected else Icons.Default.Cast,
                            contentDescription = strings.castToTv,
                            tint = if (connectedTarget != null) palette.accent else Color.White,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .size(19.dp),
                        )
                    }

                    FocusableCard(
                        onClick = {
                            bumpHud(true)
                            showAudioDialog = true
                        },
                        cornerRadius = 10.dp,
                        containerColor = Color(0xCC1C1E22),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Audiotrack,
                                contentDescription = strings.audio,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(strings.audio, color = Color.White, fontSize = 13.sp)
                        }
                    }

                    FocusableCard(
                        onClick = {
                            bumpHud(true)
                            showSubDialog = true
                        },
                        cornerRadius = 10.dp,
                        containerColor = Color(0xCC1C1E22),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Subtitles,
                                contentDescription = strings.subtitles,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(strings.subtitles, color = Color.White, fontSize = 13.sp)
                        }
                    }
                }

                // Bottom Controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color(0xDD000000)),
                            )
                        )
                        .displayCutoutPadding()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val displayedPos = if (isScrubbing) scrubMs else positionMs
                    val maxSlider = durationMs.coerceAtLeast(1L).toFloat()

                    Slider(
                        value = displayedPos.toFloat().coerceIn(0f, maxSlider),
                        onValueChange = { nextVal ->
                            isScrubbing = true
                            scrubMs = nextVal.toLong()
                            bumpHud(true)
                        },
                        onValueChangeFinished = {
                            exoPlayer.seekTo(scrubMs)
                            positionMs = scrubMs
                            isScrubbing = false
                            bumpHud(true)
                        },
                        valueRange = 0f..maxSlider,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = Color(0x55FFFFFF),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${formatDurationMs(displayedPos)} / ${formatDurationMs(durationMs)}",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            FocusableCard(
                                onClick = { seekRelative(-seekStepMs) },
                                cornerRadius = 999.dp,
                                containerColor = Color(0xCC1C1E22),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FastRewind,
                                        contentDescription = "-${seekStepSec}s",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text("${seekStepSec}s", color = Color.White, fontSize = 12.sp)
                                }
                            }

                            FocusableCard(
                                onClick = { togglePlayPause() },
                                cornerRadius = 999.dp,
                                containerColor = palette.accent,
                                focusedColor = palette.accent,
                                modifier = Modifier.focusRequester(playPauseFocus),
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) strings.pause else strings.play,
                                    tint = palette.onAccent,
                                    modifier = Modifier
                                        .padding(12.dp)
                                        .size(28.dp),
                                )
                            }

                            FocusableCard(
                                onClick = { seekRelative(seekStepMs) },
                                cornerRadius = 999.dp,
                                containerColor = Color(0xCC1C1E22),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text("${seekStepSec}s", color = Color.White, fontSize = 12.sp)
                                    Icon(
                                        imageVector = Icons.Default.FastForward,
                                        contentDescription = "+${seekStepSec}s",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            if (playback.nextEpisode != null) {
                                FocusableCard(
                                    onClick = {
                                        if (!isLoadingNextEpisode) {
                                            bumpHud(true)
                                            onNextEpisode()
                                        }
                                    },
                                    enabled = !isLoadingNextEpisode,
                                    cornerRadius = 999.dp,
                                    containerColor = Color(0xCC1C1E22),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        if (isLoadingNextEpisode) {
                                            CircularProgressIndicator(
                                                color = palette.accent,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.SkipNext,
                                                contentDescription = strings.nextEpisode,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Text(
                                            text = if (isLoadingNextEpisode) strings.loadingNextEpisode else strings.nextEpisode,
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.width(72.dp))
                    }
                }
            }
        }
    }

    if (showAudioDialog) {
        val choices = collectTracks(exoPlayer, C.TRACK_TYPE_AUDIO, appLanguage, strings)
        TrackSelectorDialog(
            title = strings.audioTrackDialogTitle,
            choices = choices,
            allowDisable = false,
            disableSelected = false,
            onDisable = {},
            onSelect = { choice ->
                selectedAudioLang = choice.language.ifBlank { null }
                choice.trackGroup?.let { tg ->
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                        .setOverrideForType(TrackSelectionOverride(tg, choice.trackIndex))
                        .build()
                }
                showAudioDialog = false
                bumpHud(true)
            },
            onDismiss = { showAudioDialog = false },
        )
    }

    if (showSubDialog) {
        val choices = collectTracks(exoPlayer, C.TRACK_TYPE_TEXT, appLanguage, strings, playback.subtitles)
        val textDisabled = exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) ||
            choices.none { it.selected }
        TrackSelectorDialog(
            title = strings.subtitlesDialogTitle,
            choices = choices,
            allowDisable = true,
            disableSelected = textDisabled,
            onDisable = {
                subtitlesDisabled = true
                selectedSubItem = null
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
                showSubDialog = false
                bumpHud(true)
            },
            onSelect = { choice ->
                subtitlesDisabled = false
                selectedSubItem = choice.subtitleItem
                choice.trackGroup?.let { tg ->
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .setOverrideForType(TrackSelectionOverride(tg, choice.trackIndex))
                        .build()
                }
                showSubDialog = false
                bumpHud(true)
            },
            onDismiss = { showSubDialog = false },
        )
    }

    if (showCastDialog) {
        CastDialog(
            stream = playback.stream,
            title = playback.title,
            subtitle = playback.subtitle,
            posterUrl = playback.poster,
            subtitleUrl = if (subtitlesDisabled) null else selectedSubItem?.url,
            subtitleLanguage = if (subtitlesDisabled) null else selectedSubItem?.lang,
            subtitleLabel = if (subtitlesDisabled) null else selectedSubItem?.label,
            externalSubtitles = playback.subtitles,
            preferredAudioLanguage = selectedAudioLang ?: appLanguage.code,
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
            connectedTarget = connectedTarget,
            onTargetConnected = onTargetConnected,
            onCastStarted = { exoPlayer.pause() },
            onDismiss = {
                showCastDialog = false
                bumpHud(true)
            },
        )
    }
}

@Composable
private fun TrackSelectorDialog(
    title: String,
    choices: List<TrackChoice>,
    allowDisable: Boolean,
    disableSelected: Boolean,
    onDisable: () -> Unit,
    onSelect: (TrackChoice) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val strings = LocalStrings.current

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface, RoundedCornerShape(16.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (allowDisable) {
                    item {
                        TrackChoiceRow(
                            label = strings.disableSubtitles,
                            selected = disableSelected,
                            onClick = onDisable,
                        )
                    }
                }

                if (choices.isEmpty()) {
                    item {
                        Text(
                            text = strings.noTracksFound,
                            color = palette.textMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                } else {
                    items(choices) { choice ->
                        TrackChoiceRow(
                            label = choice.label,
                            selected = choice.selected,
                            onClick = { onSelect(choice) },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                FocusableCard(
                    onClick = onDismiss,
                    cornerRadius = 8.dp,
                    containerColor = palette.card,
                ) {
                    Text(
                        text = strings.close,
                        color = palette.focusBorder,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalAppPalette.current
    FocusableCard(
        onClick = onClick,
        selected = selected,
        cornerRadius = 10.dp,
        containerColor = palette.card,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                color = palette.textPrimary,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = palette.success,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
