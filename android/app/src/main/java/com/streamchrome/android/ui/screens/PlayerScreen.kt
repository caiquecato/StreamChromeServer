package com.streamchrome.android.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.streamchrome.android.data.StremioRepository
import com.streamchrome.android.ui.PlaybackLaunchRequest
import com.streamchrome.android.ui.components.FocusableCard
import com.streamchrome.android.ui.theme.AppColors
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

private fun friendlyLanguageName(code: String?): String {
    val raw = code?.trim()?.lowercase(Locale.ROOT).orEmpty()
    return when (raw) {
        "pt", "por", "pt-br", "pob" -> "Português"
        "en", "eng", "en-us" -> "Inglês"
        "es", "spa", "es-419" -> "Espanhol"
        "fr", "fre", "fra" -> "Francês"
        "de", "ger", "deu" -> "Alemão"
        "it", "ita" -> "Italiano"
        "ja", "jpn" -> "Japonês"
        "ko", "kor" -> "Coreano"
        "ru", "rus" -> "Russo"
        "", "und" -> "Desconhecido"
        else -> Locale(raw).displayLanguage.replaceFirstChar { it.uppercase() }.ifBlank { raw.uppercase() }
    }
}

private fun collectTracks(player: ExoPlayer, trackType: Int): List<TrackChoice> {
    val list = mutableListOf<TrackChoice>()
    var counter = 1
    for (group in player.currentTracks.groups) {
        if (group.type != trackType) continue
        for (i in 0 until group.length) {
            if (!group.isTrackSupported(i)) continue
            val fmt = group.getTrackFormat(i)
            val lang = friendlyLanguageName(fmt.language)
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
            } else if (lang == "Desconhecido") {
                "Faixa $counter"
            } else {
                lang
            }
            list.add(
                TrackChoice(
                    label = display,
                    selected = group.isTrackSelected(i),
                    trackGroup = group.mediaTrackGroup,
                    trackIndex = i,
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
    onSaveProgress: (positionMs: Long, durationMs: Long) -> Unit,
    onBack: () -> Unit,
) {
    if (playback == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            FocusableCard(onClick = onBack) {
                Text(
                    text = "Stream não selecionado. Voltar",
                    color = AppColors.TextPrimary,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        return
    }

    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    // Keep screen awake + hide system bars while in player
    DisposableEffect(activity) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val exoPlayer = remember(playback.videoId, playback.stream.url) {
        val dataSourceFactory = OkHttpDataSource.Factory(StremioRepository.httpClient).apply {
            if (playback.stream.proxyHeaders.isNotEmpty()) {
                setDefaultRequestProperties(playback.stream.proxyHeaders)
            }
        }
        val mediaSourceFactory = DefaultMediaSourceFactory(context)
            .setDataSourceFactory(dataSourceFactory)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build().apply {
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
                if (playback.resumePositionMs > 0L) {
                    seekTo(playback.resumePositionMs)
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
                playerError = error.localizedMessage ?: "Erro ao reproduzir este stream."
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

    // Periodic progress tracker & persistence every 5s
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

    // Auto-hide HUD after 4.5s while playing
    LaunchedEffect(showHud, isPlaying, showAudioDialog, showSubDialog, interactionTick) {
        if (showHud && isPlaying && !showAudioDialog && !showSubDialog && playerError == null) {
            delay(4500L)
            showHud = false
        }
    }

    // Focus Play/Pause whenever HUD opens for D-pad ergonomics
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
                if (showAudioDialog || showSubDialog) return@onPreviewKeyEvent false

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
                            seekRelative(-10_000L)
                            true
                        } else {
                            interactionTick++
                            false
                        }
                    }
                    Key.DirectionRight -> {
                        if (!showHud) {
                            seekRelative(10_000L)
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
                color = AppColors.Accent,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        if (playerError != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color(0xE6141B29), RoundedCornerShape(14.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = playerError ?: "Erro de reprodução",
                    color = AppColors.Danger,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                FocusableCard(
                    onClick = onBack,
                    containerColor = AppColors.Accent,
                    focusedColor = AppColors.FocusBorder,
                ) {
                    Text(
                        text = "Voltar às fontes",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }

        // Unified Compose HUD (touch + Android TV D-pad)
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
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FocusableCard(
                        onClick = onBack,
                        cornerRadius = 999.dp,
                        containerColor = Color(0xCC1E293B),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Voltar",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Text("Voltar", color = Color.White, fontSize = 13.sp)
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
                            showAudioDialog = true
                        },
                        cornerRadius = 10.dp,
                        containerColor = Color(0xCC1E293B),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Audiotrack,
                                contentDescription = "Áudio",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Text("Áudio", color = Color.White, fontSize = 13.sp)
                        }
                    }

                    FocusableCard(
                        onClick = {
                            bumpHud(true)
                            showSubDialog = true
                        },
                        cornerRadius = 10.dp,
                        containerColor = Color(0xCC1E293B),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Subtitles,
                                contentDescription = "Legendas",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Text("Legendas", color = Color.White, fontSize = 13.sp)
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
                        .padding(horizontal = 24.dp, vertical = 18.dp),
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
                            thumbColor = AppColors.FocusBorder,
                            activeTrackColor = AppColors.Accent,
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
                                onClick = { seekRelative(-10_000L) },
                                cornerRadius = 999.dp,
                                containerColor = Color(0xCC1E293B),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Replay10,
                                    contentDescription = "Voltar 10 segundos",
                                    tint = Color.White,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }

                            FocusableCard(
                                onClick = { togglePlayPause() },
                                cornerRadius = 999.dp,
                                containerColor = AppColors.Accent,
                                focusedColor = AppColors.FocusBorder,
                                modifier = Modifier.focusRequester(playPauseFocus),
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (isPlaying) "Pausar" else "Reproduzir",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .padding(12.dp)
                                        .size(28.dp),
                                )
                            }

                            FocusableCard(
                                onClick = { seekRelative(10_000L) },
                                cornerRadius = 999.dp,
                                containerColor = Color(0xCC1E293B),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Forward10,
                                    contentDescription = "Avançar 10 segundos",
                                    tint = Color.White,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }

                        Spacer(Modifier.width(72.dp))
                    }
                }
            }
        }
    }

    if (showAudioDialog) {
        val choices = collectTracks(exoPlayer, C.TRACK_TYPE_AUDIO)
        TrackSelectorDialog(
            title = "Faixa de Áudio",
            choices = choices,
            allowDisable = false,
            disableSelected = false,
            onDisable = {},
            onSelect = { choice ->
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
        val choices = collectTracks(exoPlayer, C.TRACK_TYPE_TEXT)
        val textDisabled = exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) ||
            choices.none { it.selected }
        TrackSelectorDialog(
            title = "Legendas",
            choices = choices,
            allowDisable = true,
            disableSelected = textDisabled,
            onDisable = {
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
                showSubDialog = false
                bumpHud(true)
            },
            onSelect = { choice ->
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
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AppColors.Surface, RoundedCornerShape(16.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                color = AppColors.TextPrimary,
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
                            label = "Desativar legendas",
                            selected = disableSelected,
                            onClick = onDisable,
                        )
                    }
                }

                if (choices.isEmpty()) {
                    item {
                        Text(
                            text = "Nenhuma faixa encontrada neste stream.",
                            color = AppColors.TextMuted,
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
                    containerColor = AppColors.CardElevated,
                ) {
                    Text(
                        text = "Fechar",
                        color = AppColors.FocusBorder,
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
    FocusableCard(
        onClick = onClick,
        selected = selected,
        cornerRadius = 10.dp,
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
                color = AppColors.TextPrimary,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selecionado",
                    tint = AppColors.Success,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
