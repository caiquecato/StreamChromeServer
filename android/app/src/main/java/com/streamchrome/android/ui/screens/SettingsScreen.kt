package com.streamchrome.android.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.streamchrome.android.data.AddonConfig
import com.streamchrome.android.data.AddonQrReceiver
import com.streamchrome.android.data.AppLanguage
import com.streamchrome.android.data.AppPreferences
import com.streamchrome.android.data.AppearanceStyle
import com.streamchrome.android.data.PosterDensity
import com.streamchrome.android.data.ThemeMode
import com.streamchrome.android.ui.SettingsUiState
import com.streamchrome.android.ui.UpdateUiState
import com.streamchrome.android.ui.components.BadgePill
import com.streamchrome.android.ui.components.FocusableCard
import com.streamchrome.android.ui.components.FocusableChip
import com.streamchrome.android.ui.components.SegmentedToggle
import com.streamchrome.android.ui.theme.LocalAppPalette
import com.streamchrome.android.ui.theme.LocalStrings
import com.streamchrome.android.ui.theme.stylePreviewAccent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    updateState: UpdateUiState,
    preferences: AppPreferences,
    addons: List<AddonConfig>,
    onSelectStyle: (AppearanceStyle) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectPosterDensity: (PosterDensity) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleTranslateSynopses: (Boolean) -> Unit,
    onToggleAutoResume: (Boolean) -> Unit,
    onSelectSeekStepSec: (Int) -> Unit,
    onManifestInputChange: (String) -> Unit,
    onAddAddon: () -> Unit,
    onRemoveAddon: (String) -> Unit,
    onClearHistory: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadAndInstallUpdate: () -> Unit,
    onBack: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val strings = LocalStrings.current
    val isTv = isTvDevice(LocalContext.current)
    val horizontalPad = if (isTv) 36.dp else 16.dp
    var showQrDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentPadding = PaddingValues(
            start = horizontalPad,
            end = horizontalPad,
            top = if (isTv) 22.dp else 12.dp,
            bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FocusableCard(
                    onClick = onBack,
                    cornerRadius = 999.dp,
                    containerColor = palette.card,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.back,
                            tint = palette.textPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(strings.back, color = palette.textPrimary, fontSize = 13.sp)
                    }
                }
                Text(
                    text = strings.settings,
                    color = palette.textPrimary,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Section 1: Appearance (5 Desktop Styles + Theme + Poster Density)
        item {
            SettingsGroupCard(title = strings.appearanceSection) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = strings.styleLabel,
                            color = palette.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppearanceStyle.entries.forEach { style ->
                                FocusableChip(
                                    label = style.displayName,
                                    selected = preferences.style == style,
                                    leadingDotColor = stylePreviewAccent(style),
                                    onClick = { onSelectStyle(style) },
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = palette.border)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = strings.themeLabel,
                            color = palette.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        SegmentedToggle(
                            options = listOf(
                                ThemeMode.SYSTEM to strings.themeSystem,
                                ThemeMode.DARK to strings.themeDark,
                                ThemeMode.LIGHT to strings.themeLight,
                            ),
                            selected = preferences.themeMode,
                            onSelect = onSelectThemeMode,
                            fillWidth = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    HorizontalDivider(color = palette.border)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = strings.posterDensityLabel,
                            color = palette.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        SegmentedToggle(
                            options = listOf(
                                PosterDensity.COMPACT to strings.densityCompact,
                                PosterDensity.STANDARD to strings.densityStandard,
                                PosterDensity.COMFORTABLE to strings.densityComfortable,
                            ),
                            selected = preferences.posterDensity,
                            onSelect = onSelectPosterDensity,
                            fillWidth = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // Section 2: Language & Metadata
        item {
            SettingsGroupCard(title = strings.languageSection) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = strings.appLanguageLabel,
                            color = palette.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        SegmentedToggle(
                            options = AppLanguage.entries.map { it to it.label },
                            selected = preferences.language,
                            onSelect = onSelectLanguage,
                            fillWidth = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    HorizontalDivider(color = palette.border)

                    val isEnglish = preferences.language == AppLanguage.EN
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.translateSynopsesTitle,
                                color = if (isEnglish) palette.textMuted else palette.textPrimary,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                            )
                            Text(
                                text = if (isEnglish) {
                                    strings.translateSynopsesDescEnglish
                                } else {
                                    strings.translateSynopsesDescActive(preferences.language.label)
                                },
                                color = palette.textMuted,
                                fontSize = 12.sp,
                            )
                        }
                        Switch(
                            checked = preferences.translateSynopses && !isEnglish,
                            enabled = !isEnglish,
                            onCheckedChange = onToggleTranslateSynopses,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = palette.accent,
                                checkedThumbColor = palette.onAccent,
                            ),
                        )
                    }
                }
            }
        }

        // Section 3: Stremio Addons
        item {
            SettingsGroupCard(title = strings.addonsSection) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = strings.addonsHint,
                        color = palette.textMuted,
                        fontSize = 12.sp,
                    )

                    OutlinedTextField(
                        value = state.manifestInput,
                        onValueChange = onManifestInputChange,
                        placeholder = {
                            Text(strings.manifestPlaceholder, color = palette.textMuted, fontSize = 13.sp)
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            focusedContainerColor = palette.background,
                            unfocusedContainerColor = palette.background,
                            focusedBorderColor = palette.focusBorder,
                            unfocusedBorderColor = palette.border,
                            cursorColor = palette.accent,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FocusableCard(
                            onClick = { if (!state.isValidating) onAddAddon() },
                            enabled = !state.isValidating,
                            containerColor = palette.accent,
                            focusedColor = palette.accent,
                            cornerRadius = 10.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (state.isValidating) {
                                    CircularProgressIndicator(
                                        color = palette.onAccent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = palette.onAccent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Text(
                                    text = if (state.isValidating) strings.validating else strings.addAddon,
                                    color = palette.onAccent,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                )
                            }
                        }

                        FocusableCard(
                            onClick = { showQrDialog = true },
                            containerColor = if (isTv) palette.accent.copy(alpha = 0.22f) else palette.card,
                            focusedColor = palette.cardFocused,
                            cornerRadius = 10.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.QrCode2,
                                    contentDescription = null,
                                    tint = if (isTv) palette.accent else palette.textPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = strings.sendFromPhoneQr,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                )
                            }
                        }
                    }

                    if (!state.message.isNullOrBlank()) {
                        Text(
                            text = state.message,
                            color = if (state.isError) palette.danger else palette.success,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    HorizontalDivider(color = palette.border)

                    Text(
                        text = strings.configuredAddonsCount(addons.size),
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )

                    if (addons.isEmpty()) {
                        Text(
                            text = strings.noAddonsYet,
                            color = palette.textMuted,
                            fontSize = 13.sp,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            addons.forEach { addon ->
                                AddonRow(
                                    addon = addon,
                                    removeLabel = strings.remove,
                                    onRemove = { onRemoveAddon(addon.key) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 4: Playback
        item {
            SettingsGroupCard(title = strings.playbackSection) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.autoResumeTitle,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                            )
                            Text(
                                text = strings.autoResumeDesc,
                                color = palette.textMuted,
                                fontSize = 12.sp,
                            )
                        }
                        Switch(
                            checked = preferences.autoResume,
                            onCheckedChange = onToggleAutoResume,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = palette.accent,
                                checkedThumbColor = palette.onAccent,
                            ),
                        )
                    }

                    HorizontalDivider(color = palette.border)

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = strings.skipIntervalLabel,
                            color = palette.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        SegmentedToggle(
                            options = listOf(10 to "10s", 15 to "15s", 30 to "30s"),
                            selected = preferences.seekStepSec,
                            onSelect = onSelectSeekStepSec,
                            fillWidth = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    HorizontalDivider(color = palette.border)

                    FocusableCard(
                        onClick = onClearHistory,
                        containerColor = palette.card,
                        cornerRadius = 10.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = strings.clearHistoryButton,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            }
        }

        // Section 5: Updates
        item {
            SettingsGroupCard(title = strings.updatesSection) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = strings.currentVersionLabel(updateState.currentVersion),
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                    )

                    if (!updateState.statusMessage.isNullOrBlank()) {
                        Text(
                            text = updateState.statusMessage,
                            color = when {
                                updateState.isError -> palette.danger
                                updateState.info?.available == true -> palette.accent
                                else -> palette.success
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    if (updateState.downloading) {
                        LinearProgressIndicator(
                            progress = { (updateState.progressPct / 100f).coerceIn(0f, 1f) },
                            color = palette.accent,
                            trackColor = palette.card,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FocusableCard(
                            onClick = { if (!updateState.checking && !updateState.downloading) onCheckUpdates() },
                            enabled = !updateState.checking && !updateState.downloading,
                            containerColor = palette.card,
                            focusedColor = palette.cardFocused,
                            cornerRadius = 10.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (updateState.checking) {
                                    CircularProgressIndicator(
                                        color = palette.textPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        tint = palette.textPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    text = if (updateState.checking) strings.checkingUpdates else strings.checkForUpdates,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                )
                            }
                        }

                        if (updateState.info?.available == true) {
                            FocusableCard(
                                onClick = { if (!updateState.downloading) onDownloadAndInstallUpdate() },
                                enabled = !updateState.downloading,
                                containerColor = palette.accent,
                                focusedColor = palette.accent,
                                cornerRadius = 10.dp,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (updateState.downloading) {
                                        CircularProgressIndicator(
                                            color = palette.onAccent,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = if (updateState.downloading) {
                                            strings.downloadingUpdate(updateState.progressPct)
                                        } else {
                                            strings.downloadAndInstall
                                        },
                                        color = palette.onAccent,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 6: About
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${strings.appName} · Android Mobile & TV",
                    color = palette.textMuted,
                    fontSize = 12.sp,
                )
                Text(
                    text = "v${updateState.currentVersion}",
                    color = palette.textMuted,
                    fontSize = 12.sp,
                )
            }
        }
    }

    if (showQrDialog) {
        AddonQrDialog(
            onManifestReceived = { url ->
                onManifestInputChange(url)
                onAddAddon()
                showQrDialog = false
            },
            onDismiss = { showQrDialog = false },
        )
    }
}

@Composable
private fun AddonQrDialog(
    onManifestReceived: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val strings = LocalStrings.current
    var statusText by remember { mutableStateOf(strings.qrWaiting) }
    var serverUrl by remember { mutableStateOf<String?>(null) }
    var qrBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }

    DisposableEffect(Unit) {
        val receiver = AddonQrReceiver { receivedUrl ->
            statusText = strings.qrReceived
            onManifestReceived(receivedUrl)
        }
        val startedUrl = receiver.start()
        serverUrl = startedUrl
        qrBitmap = startedUrl?.let { AddonQrReceiver.generateQrBitmap(it, 512) }
        if (startedUrl == null) {
            statusText = strings.qrNoWifi
        }
        onDispose {
            receiver.stop()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface, RoundedCornerShape(16.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = strings.qrDialogTitle,
                color = palette.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = strings.qrDialogHint,
                color = palette.textMuted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )

            val bmp = qrBitmap
            if (bmp != null) {
                Box(
                    modifier = Modifier
                        .background(androidx.compose.ui.graphics.Color.White, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = strings.qrDialogTitle,
                        modifier = Modifier.size(210.dp),
                    )
                }
            }

            if (!serverUrl.isNullOrBlank()) {
                Text(
                    text = serverUrl.orEmpty(),
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }

            Text(
                text = statusText,
                color = if (serverUrl == null) palette.danger else palette.success,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )

            FocusableCard(
                onClick = onDismiss,
                cornerRadius = 8.dp,
                containerColor = palette.card,
            ) {
                Text(
                    text = strings.close,
                    color = palette.focusBorder,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val palette = LocalAppPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.surface, RoundedCornerShape(palette.cardCornerDp.dp))
                .padding(16.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun AddonRow(
    addon: AddonConfig,
    removeLabel: String,
    onRemove: () -> Unit,
) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.card, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = addon.name,
                color = palette.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = addon.maskedUrl,
                color = palette.textMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (addon.resources.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    addon.resources.take(4).forEach { res ->
                        BadgePill(
                            text = res,
                            backgroundColor = palette.surface,
                            textColor = palette.textSecondary,
                        )
                    }
                }
            }
        }

        FocusableCard(
            onClick = onRemove,
            containerColor = palette.danger.copy(alpha = 0.14f),
            focusedColor = palette.danger.copy(alpha = 0.28f),
            cornerRadius = 8.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = removeLabel,
                    tint = palette.danger,
                    modifier = Modifier.size(16.dp),
                )
                Text(removeLabel, color = palette.danger, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
