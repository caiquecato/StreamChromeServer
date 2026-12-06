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
import com.streamchrome.android.cast.CastRouteInfo
import com.streamchrome.android.cast.ChromecastController
import com.streamchrome.android.cast.ChromecastDiscoveryHandle
import com.streamchrome.android.cast.DlnaController
import com.streamchrome.android.cast.DlnaDevice
import com.streamchrome.android.cast.DlnaParsers
import com.streamchrome.android.cast.ExternalCastHelper
import com.streamchrome.android.data.StreamSource
import com.streamchrome.android.ui.theme.LocalAppPalette
import com.streamchrome.android.ui.theme.LocalStrings
import kotlinx.coroutines.launch

@Composable
fun CastDialog(
    stream: StreamSource,
    title: String,
    subtitle: String,
    posterUrl: String,
    subtitleUrl: String?,
    positionMs: Long = 0L,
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

    var activeDeviceLabel by remember { mutableStateOf<String?>(null) }
    var activeDlnaDevice by remember { mutableStateOf<DlnaDevice?>(null) }
    var dlnaPaused by remember { mutableStateOf(false) }

    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val wvcInstalled = remember(context) { ExternalCastHelper.isWebVideoCasterInstalled(context) }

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
                        FocusableCard(
                            onClick = {
                                scope.launch {
                                    val dlna = activeDlnaDevice
                                    if (dlna != null) {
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
                                    activeDeviceLabel = null
                                    dlnaPaused = false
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
                                Text(strings.stop, color = palette.danger, fontSize = 12.sp)
                            }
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
                                    val res = ChromecastController.castToRoute(
                                        context = context,
                                        routeId = route.id,
                                        stream = stream,
                                        title = title,
                                        subtitle = subtitle,
                                        posterUrl = posterUrl,
                                        subtitleUrl = subtitleUrl,
                                        positionMs = positionMs,
                                    )
                                    isBusy = false
                                    res.onSuccess { devName ->
                                        activeDlnaDevice = null
                                        activeDeviceLabel = "$devName (Chromecast)"
                                        statusMessage = null
                                        onCastStarted()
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
                                    val res = runCatching {
                                        DlnaController.play(
                                            device = device,
                                            streamUrl = stream.url,
                                            title = title,
                                            mimeType = DlnaParsers.inferVideoMimeType(stream.url, stream.filename),
                                        )
                                    }
                                    isBusy = false
                                    res.onSuccess {
                                        activeDlnaDevice = device
                                        activeDeviceLabel = "${device.name} (DLNA)"
                                        dlnaPaused = false
                                        statusMessage = null
                                        onCastStarted()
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
