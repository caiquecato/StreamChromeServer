package com.streamchrome.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streamchrome.android.data.AddonConfig
import com.streamchrome.android.ui.SettingsUiState
import com.streamchrome.android.ui.components.BadgePill
import com.streamchrome.android.ui.components.FocusableCard
import com.streamchrome.android.ui.theme.AppColors

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    addons: List<AddonConfig>,
    translateSynopsisPt: Boolean,
    onManifestInputChange: (String) -> Unit,
    onAddAddon: () -> Unit,
    onRemoveAddon: (String) -> Unit,
    onToggleTranslateSynopsis: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    onBack: () -> Unit,
) {
    val isTv = isTvDevice(LocalContext.current)
    val horizontalPad = if (isTv) 36.dp else 16.dp

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background),
        contentPadding = PaddingValues(
            start = horizontalPad,
            end = horizontalPad,
            top = if (isTv) 24.dp else 14.dp,
            bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FocusableCard(onClick = onBack, cornerRadius = 999.dp, containerColor = AppColors.CardElevated) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = AppColors.TextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text("Voltar", color = AppColors.TextPrimary, fontSize = 13.sp)
                    }
                }
                Text(
                    text = "Configurações",
                    color = AppColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Addon input panel
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppColors.Surface, RoundedCornerShape(14.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "AIOStreams / Stremio Addons",
                    color = AppColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Cole a URL HTTPS (ou stremio://) terminando em /manifest.json. Suas credenciais ficam salvas localmente apenas neste aparelho.",
                    color = AppColors.TextMuted,
                    fontSize = 13.sp,
                )

                OutlinedTextField(
                    value = state.manifestInput,
                    onValueChange = onManifestInputChange,
                    placeholder = {
                        Text("https://.../manifest.json", color = AppColors.TextMuted, fontSize = 13.sp)
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = AppColors.TextPrimary,
                        unfocusedTextColor = AppColors.TextPrimary,
                        focusedContainerColor = AppColors.Background,
                        unfocusedContainerColor = AppColors.Background,
                        focusedBorderColor = AppColors.FocusBorder,
                        unfocusedBorderColor = AppColors.BorderSubtle,
                        cursorColor = AppColors.Accent,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FocusableCard(
                        onClick = { if (!state.isValidating) onAddAddon() },
                        enabled = !state.isValidating,
                        containerColor = AppColors.Accent,
                        focusedColor = AppColors.FocusBorder,
                        cornerRadius = 10.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (state.isValidating) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                text = if (state.isValidating) "Validando..." else "Validar e Adicionar",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                            )
                        }
                    }
                }

                if (!state.message.isNullOrBlank()) {
                    Text(
                        text = state.message,
                        color = if (state.isError) AppColors.Danger else AppColors.Success,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        // Configured addons list
        item {
            Text(
                text = "Addons configurados (${addons.size})",
                color = AppColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        if (addons.isEmpty()) {
            item {
                Text(
                    text = "Nenhum addon configurado ainda.",
                    color = AppColors.TextMuted,
                    fontSize = 13.sp,
                )
            }
        } else {
            items(addons, key = { it.key }) { addon ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AppColors.Surface, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = addon.name,
                            color = AppColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                        )
                        Text(
                            text = addon.maskedUrl,
                            color = AppColors.TextMuted,
                            fontSize = 12.sp,
                        )
                        if (addon.resources.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                addon.resources.take(4).forEach { res ->
                                    BadgePill(text = res)
                                }
                            }
                        }
                    }

                    FocusableCard(
                        onClick = { onRemoveAddon(addon.key) },
                        containerColor = Color(0xFF2B1418),
                        focusedColor = Color(0xFF451A22),
                        cornerRadius = 10.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Remover",
                                tint = AppColors.Danger,
                                modifier = Modifier.size(18.dp),
                            )
                            Text("Remover", color = AppColors.Danger, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        // Translation toggle + history reset
        item {
            Spacer(Modifier.height(4.dp))
            FocusableCard(
                onClick = { onToggleTranslateSynopsis(!translateSynopsisPt) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Traduzir sinopses para Português (PT-BR)",
                            color = AppColors.TextPrimary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                        )
                        Text(
                            text = "Mantém títulos originais e traduz apenas descrições.",
                            color = AppColors.TextMuted,
                            fontSize = 12.sp,
                        )
                    }
                    Switch(
                        checked = translateSynopsisPt,
                        onCheckedChange = onToggleTranslateSynopsis,
                        colors = SwitchDefaults.colors(checkedTrackColor = AppColors.Accent),
                    )
                }
            }
        }

        item {
            FocusableCard(
                onClick = onClearHistory,
                containerColor = AppColors.CardElevated,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Limpar histórico de Continuar Assistindo",
                        color = AppColors.TextPrimary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}
