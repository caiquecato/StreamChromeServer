package com.streamchrome.android.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.google.android.gms.cast.MediaTrack
import com.streamchrome.android.cast.CastRouteInfo
import com.streamchrome.android.cast.ChromecastController
import com.streamchrome.android.cast.ChromecastDiscoveryHandle
import com.streamchrome.android.cast.DlnaController
import com.streamchrome.android.cast.DlnaDevice
import com.streamchrome.android.cast.DlnaParsers
import com.streamchrome.android.cast.ExternalCastHelper
import com.streamchrome.android.cast.RemoteTrackInfo
import com.streamchrome.android.data.StreamSource
import com.streamchrome.android.data.SubtitleItem
import com.streamchrome.android.ui.ConnectedCastTarget
import com.streamchrome.android.ui.theme.LocalAppPalette
import com.streamchrome.android.ui.theme.LocalStrings
import kotlinx.coroutines.launch

@Composable
fun CastDialog(
    stream: StreamSource? = null,
    title: String = "",
    subtitle: String = "",
    posterUrl: String = "",
    subtitleUrl: String? = null,
    subtitleLanguage: String? = null,
    subtitleLabel: String? = null,
    externalSubtitles: List<SubtitleItem> = emptyList(),
    preferredAudioLanguage: String? = null,
    positionMs: Long = 0L,
    connectedTarget: ConnectedCastTarget? = null,
    autoCastStream: Boolean = false,
    onTargetConnected: (ConnectedCastTarget?) -> Unit = {},
    onCastStarted: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalAppPalette.current
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()

    var scanTick by remember { mutableIntStateOf(0) }
    var isScanning by remember { mutableStateOf(true) }
    var isBusy by remember { mutableStateOf(false) }

    var castRoutes by remember { mutableStateOf<List<CastRouteInfo>>(emptyList()) }
    var dlnaDevices by remember { mutableStateOf<List<DlnaDevice>>(emptyList()) }
    var discoveryHandle by remember { mutableStateOf<ChromecastDiscoveryHandle?>(null) }

    var activeDeviceLabel by remember(connectedTarget) {
        mutableStateOf(
            connectedTarget?.let {
                "${it.name} (${if (it.isChromecast) "Chromecast" else "DLNA"})"
            }
        )
    }
    var activeDlnaDevice by remember(connectedTarget) { mutableStateOf(connectedTarget?.dlnaDevice) }
    var activeIsChromecast by remember(connectedTarget) { mutableStateOf(connectedTarget?.isChromecast == true) }
    var dlnaPaused by remember { mutableStateOf(false) }

    var remoteAudioTracks by remember { mutableStateOf<List<RemoteTrackInfo>>(emptyList()) }
    var remoteTextTracks by remember { mutableStateOf<List<RemoteTrackInfo>>(emptyList()) }
    var showRemoteAudioPicker by remember { mutableStateOf(false) }
    var showRemoteTextPicker by remember { mutableStateOf(false) }
    var showDevicePicker by remember(connectedTarget) { mutableStateOf(connectedTarget == null) }
    var autoCastAttemptedUrl by remember(stream?.url) { mutableStateOf("") }

    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val wvcInstalled = remember(context) { ExternalCastHelper.isWebVideoCasterInstalled(context) }

    LaunchedEffect(activeDeviceLabel, activeIsChromecast) {
        if (activeDeviceLabel == null && ChromecastController.isConnected(context)) {
            val ccName = ChromecastController.connectedDeviceName(context) ?: "Chromecast"
            activeIsChromecast = true
            activeDlnaDevice = null
            activeDeviceLabel = "$ccName (Chromecast)"
            showDevicePicker = false
            onTargetConnected(ConnectedCastTarget(name = ccName, isChromecast = true))
        }
    }

    // Netflix-style instant handoff: if a TV is already connected and the user tapped a stream, send it immediately.
    LaunchedEffect(autoCastStream, stream?.url, connectedTarget?.name) {
        val target = connectedTarget ?: return@LaunchedEffect
        val media = stream ?: return@LaunchedEffect
        if (!autoCastStream || autoCastAttemptedUrl == media.url) return@LaunchedEffect
        autoCastAttemptedUrl = media.url
        isBusy = true
        isError = false
        statusMessage = strings.sendingTo(target.name)
        val res = if (target.isChromecast) {
            ChromecastController.castToRoute(
                context = context,
                routeId = target.routeId,
                stream = media,
                title = title,
                subtitle = subtitle,
                posterUrl = posterUrl,
                subtitleUrl = subtitleUrl,
                positionMs = positionMs,
                preferredAudioLanguage = preferredAudioLanguage,
                subtitleLanguage = subtitleLanguage,
                subtitleLabel = subtitleLabel,
                externalSubtitles = externalSubtitles,
            )
        } else {
            val dlna = target.dlnaDevice
            if (dlna != null) {
                runCatching {
                    DlnaController.play(
                        device = dlna,
                        streamUrl = media.url,
                        title = title,
                        mimeType = DlnaParsers.inferVideoMimeType(media.url, media.filename),
                    )
                    target.name
                }
            } else {
                Result.failure(IllegalStateException(strings.castConnectFailed))
            }
        }
        isBusy = false
        res.onSuccess { devName ->
            activeDlnaDevice = target.dlnaDevice
            activeIsChromecast = target.isChromecast
            activeDeviceLabel = "$devName (${if (target.isChromecast) "Chromecast" else "DLNA"})"
            showDevicePicker = false
            statusMessage = null
            onCastStarted()
        }.onFailure { err ->
            isError = true
            statusMessage = err.message ?: strings.castConnectFailed
            showDevicePicker = true
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            discoveryHandle?.stop()
        }
    }

    LaunchedEffect(scanTick) {
        isScanning = true
        discoveryHandle?.stop()
        discoveryHandle = ChromecastController.startDiscovery(context) { routes ->
            castRoutes = routes
        }
        dlnaDevices = DlnaController.discoverDevices(context)
        isScanning = false
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface, RoundedCornerShape(16.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.castToTitle,
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = strings.castToSubtitle,
                        color = palette.textMuted,
                        fontSize = 12.sp,
                    )
                }
                if (isScanning || isBusy) {
                    CircularProgressIndicator(
                        color = palette.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (activeDeviceLabel != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.card, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = strings.castingOn(activeDeviceLabel.orEmpty()),
                        color = palette.success,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (stream != null || activeIsChromecast) {
                            FocusableCard(
                                onClick = {
                                    scope.launch {
                                        val dlna = activeDlnaDevice
                                        if (dlna != null && stream != null) {
                                            runCatching {
                                                if (dlnaPaused) {
                                                    DlnaController.play(
                                                        dlna,
                                                        stream.url,
                                                        title,
                                                        DlnaParsers.inferVideoMimeType(stream.url, stream.filename),
                                                    )
                                                } else {
                                                    DlnaController.pause(dlna)
                                                }
                                                dlnaPaused = !dlnaPaused
                                            }
                                        } else {
                                            ChromecastController.togglePause(context)
                                        }
                                    }
                                },
                                containerColor = palette.surface,
                                cornerRadius = 8.dp,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = if (dlnaPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                        contentDescription = strings.pause,
                                        tint = palette.textPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = if (dlnaPaused) strings.resume else strings.pause,
                                        color = palette.textPrimary,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }

                        FocusableCard(
                            onClick = {
                                scope.launch {
                                    val dlna = activeDlnaDevice
                                    if (dlna != null) {
                                        runCatching { DlnaController.stop(dlna) }
                                    } else {
                                        ChromecastController.stopCasting(context)
                                    }
                                    activeDlnaDevice = null
                                    activeIsChromecast = false
                                    activeDeviceLabel = null
                                    dlnaPaused = false
                                    onTargetConnected(null)
                                    statusMessage = strings.castEnded
                                    isError = false
                                }
                            },
                            containerColor = palette.danger.copy(alpha = 0.14f),
                            cornerRadius = 8.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Stop,
                                    contentDescription = strings.stop,
                                    tint = palette.danger,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(strings.disconnectTv, color = palette.danger, fontSize = 12.sp)
                            }
                        }
                    }

                    if (activeIsChromecast) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FocusableCard(
                                onClick = {
                                    scope.launch {
                                        remoteAudioTracks = ChromecastController.getRemoteTracks(context, MediaTrack.TYPE_AUDIO)
                                        showRemoteAudioPicker = true
                                    }
                                },
                                containerColor = palette.surface,
                                cornerRadius = 8.dp,
                            ) {
                                Text(
                                    text = strings.tvAudioTracks,
                                    color = palette.textPrimary,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                )
                            }
                            FocusableCard(
                                onClick = {
                                    scope.launch {
                                        remoteTextTracks = ChromecastController.getRemoteTracks(context, MediaTrack.TYPE_TEXT)
                                        showRemoteTextPicker = true
                                    }
                                },
                                containerColor = palette.surface,
                                cornerRadius = 8.dp,
                            ) {
                                Text(
                                    text = strings.tvSubtitleTracks,
                                    color = palette.textPrimary,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                )
                            }
                        }
                    } else if (activeDlnaDevice != null) {
                        Text(
                            text = strings.dlnaNoTrackSwitchHint,
                            color = palette.textMuted,
                            fontSize = 11.sp,
                        )
                    }

                    if (!showDevicePicker) {
                        FocusableCard(
                            onClick = { showDevicePicker = true },
                            containerColor = palette.surface,
                            cornerRadius = 8.dp,
                        ) {
                            Text(
                                text = strings.switchDevice,
                                color = palette.textMuted,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            if (!statusMessage.isNullOrBlank() && (isError || activeDeviceLabel == null)) {
                Text(
                    text = statusMessage.orEmpty(),
                    color = if (isError) palette.danger else palette.success,
                    fontSize = 12.sp,
                )
            }

            // Discovered network devices scroll independently while External Apps stay pinned
            if (showDevicePicker || activeDeviceLabel == null) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 200.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (castRoutes.isNotEmpty()) {
                    item {
                        Text(
                            text = strings.chromecastSection,
                            color = palette.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    items(castRoutes, key = { "cc_${it.id}" }) { route ->
                        CastTargetRow(
                            icon = Icons.Default.Cast,
                            title = route.name,
                            subtitle = route.description.ifBlank { "Google Cast" },
                            enabled = !isBusy,
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    isError = false
                                    statusMessage = strings.connectingTo(route.name)
                                    val res = if (stream != null) {
                                        ChromecastController.castToRoute(
                                            context = context,
                                            routeId = route.id,
                                            stream = stream,
                                            title = title,
                                            subtitle = subtitle,
                                            posterUrl = posterUrl,
                                            subtitleUrl = subtitleUrl,
                                            positionMs = positionMs,
                                            preferredAudioLanguage = preferredAudioLanguage,
                                            subtitleLanguage = subtitleLanguage,
                                            subtitleLabel = subtitleLabel,
                                            externalSubtitles = externalSubtitles,
                                        )
                                    } else {
                                        ChromecastController.connectToRoute(context, route.id)
                                    }
                                    isBusy = false
                                    res.onSuccess { devName ->
                                        activeDlnaDevice = null
                                        activeIsChromecast = true
                                        activeDeviceLabel = "$devName (Chromecast)"
                                        statusMessage = null
                                        onTargetConnected(ConnectedCastTarget(name = devName, isChromecast = true, routeId = route.id))
                                        if (stream != null) onCastStarted()
                                    }.onFailure { err ->
                                        isError = true
                                        statusMessage = err.message ?: strings.castConnectFailed
                                    }
                                }
                            },
                        )
                    }
                }

                if (dlnaDevices.isNotEmpty()) {
                    item {
                        Text(
                            text = strings.dlnaSection,
                            color = palette.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    items(dlnaDevices, key = { "dlna_${it.avTransportUrl}" }) { device ->
                        val dlnaSubtitle = if (device.host.isNotBlank() && !device.name.contains(device.host)) {
                            "DLNA · ${device.host}"
                        } else {
                            "DLNA"
                        }
                        CastTargetRow(
                            icon = Icons.Default.Tv,
                            title = device.name,
                            subtitle = dlnaSubtitle,
                            enabled = !isBusy,
                            onClick = {
                                scope.launch {
                                    isBusy = true
                                    isError = false
                                    statusMessage = strings.sendingTo(device.name)
                                    val res = if (stream != null) {
                                        runCatching {
                                            DlnaController.play(
                                                device = device,
                                                streamUrl = stream.url,
                                                title = title,
                                                mimeType = DlnaParsers.inferVideoMimeType(stream.url, stream.filename),
                                            )
                                        }
                                    } else {
                                        Result.success(Unit)
                                    }
                                    isBusy = false
                                    res.onSuccess {
                                        activeDlnaDevice = device
                                        activeIsChromecast = false
                                        activeDeviceLabel = "${device.name} (DLNA)"
                                        dlnaPaused = false
                                        statusMessage = null
                                        onTargetConnected(ConnectedCastTarget(name = device.name, isChromecast = false, dlnaDevice = device))
                                        if (stream != null) onCastStarted()
                                    }.onFailure { err ->
                                        isError = true
                                        statusMessage = err.message ?: strings.dlnaRefused
                                    }
                                }
                            },
                        )
                    }
                }

                if (!isScanning && castRoutes.isEmpty() && dlnaDevices.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.background, RoundedCornerShape(10.dp))
                                .padding(12.dp),
                        ) {
                            Text(
                                text = strings.noTvFoundHint,
                                color = palette.textMuted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
            }

            if (stream != null) {
                HorizontalDivider(color = palette.border)

                Text(
                    text = strings.externalAppsSection,
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )

                if (wvcInstalled) {
                    CastTargetRow(
                        icon = Icons.Default.CastConnected,
                        title = strings.wvcTitle,
                        subtitle = strings.wvcSubtitle,
                        enabled = !isBusy,
                        accentIcon = palette.accent,
                        onClick = {
                            val launched = ExternalCastHelper.launchExternalCaster(
                                context = context,
                                stream = stream,
                                title = title,
                                subtitleUrl = subtitleUrl,
                                preferWebVideoCaster = true,
                            )
                            if (launched) {
                                onCastStarted()
                                onDismiss()
                            } else {
                                isError = true
                                statusMessage = strings.wvcOpenError
                            }
                        },
                    )
                }

                CastTargetRow(
                    icon = Icons.Default.PlayArrow,
                    title = strings.openExternalAppTitle,
                    subtitle = strings.openExternalAppSubtitle,
                    enabled = !isBusy,
                    onClick = {
                        val launched = ExternalCastHelper.launchExternalCaster(
                            context = context,
                            stream = stream,
                            title = title,
                            subtitleUrl = subtitleUrl,
                            preferWebVideoCaster = false,
                        )
                        if (launched) {
                            onCastStarted()
                            onDismiss()
                        } else {
                            isError = true
                            statusMessage = strings.noExternalAppError
                        }
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FocusableCard(
                    onClick = { if (!isScanning) scanTick++ },
                    enabled = !isScanning,
                    cornerRadius = 8.dp,
                    containerColor = palette.card,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = strings.rescan,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isScanning) strings.scanning else strings.rescan,
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                        )
                    }
                }

                FocusableCard(
                    onClick = onDismiss,
                    cornerRadius = 8.dp,
                    containerColor = palette.card,
                ) {
                    Text(
                        text = strings.close,
                        color = palette.focusBorder,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }

    if (showRemoteAudioPicker) {
        RemoteTrackPickerDialog(
            title = strings.tvAudioTracks,
            tracks = remoteAudioTracks,
            allowDisable = false,
            emptyHint = strings.castEmbeddedAudioLimitHint,
            onSelect = { id ->
                scope.launch {
                    ChromecastController.setRemoteTrack(context, MediaTrack.TYPE_AUDIO, id)
                    showRemoteAudioPicker = false
                }
            },
            onDismiss = { showRemoteAudioPicker = false },
        )
    }

    if (showRemoteTextPicker) {
        RemoteTrackPickerDialog(
            title = strings.tvSubtitleTracks,
            tracks = remoteTextTracks,
            allowDisable = true,
            emptyHint = strings.noTracksFound,
            onSelect = { id ->
                scope.launch {
                    ChromecastController.setRemoteTrack(context, MediaTrack.TYPE_TEXT, id)
                    showRemoteTextPicker = false
                }
            },
            onDismiss = { showRemoteTextPicker = false },
        )
    }
}

@Composable
private fun RemoteTrackPickerDialog(
    title: String,
    tracks: List<RemoteTrackInfo>,
    allowDisable: Boolean,
    emptyHint: String,
    onSelect: (Long?) -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, color = palette.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (allowDisable) {
                    item {
                        CastTargetRow(
                            icon = Icons.Default.Stop,
                            title = strings.disableSubtitles,
                            subtitle = "",
                            enabled = true,
                            onClick = { onSelect(null) },
                        )
                    }
                }
                if (tracks.isEmpty()) {
                    item {
                        Text(emptyHint, color = palette.textMuted, fontSize = 13.sp)
                    }
                } else {
                    items(tracks, key = { it.id }) { track ->
                        CastTargetRow(
                            icon = if (track.selected) Icons.Default.CastConnected else Icons.Default.Tv,
                            title = track.name,
                            subtitle = track.language,
                            enabled = true,
                            accentIcon = if (track.selected) palette.success else null,
                            onClick = { onSelect(track.id) },
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                FocusableCard(onClick = onDismiss, cornerRadius = 8.dp, containerColor = palette.card) {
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
private fun CastTargetRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
    accentIcon: Color? = null,
) {
    val palette = LocalAppPalette.current
    FocusableCard(
        onClick = onClick,
        enabled = enabled,
        cornerRadius = 10.dp,
        containerColor = palette.card,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentIcon ?: palette.textPrimary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
