package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.service.NovaVoicePersona
import com.example.service.VoiceSpeedPreset
import com.example.ui.theme.PastelTokens

@Composable
fun NovaVoiceStudioDialog(
    selectedPersona: NovaVoicePersona,
    activeVoiceLabel: String,
    voiceReplyEnabled: Boolean,
    cloudHumanVoiceEnabled: Boolean,
    isSpeaking: Boolean,
    onSelectPersona: (NovaVoicePersona) -> Unit,
    onToggleVoiceReply: (Boolean) -> Unit,
    onToggleCloudHumanVoice: (Boolean) -> Unit,
    onPreviewVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onDismiss: () -> Unit,
    selectedSpeed: VoiceSpeedPreset = VoiceSpeedPreset.NATURAL,
    onSelectSpeed: (VoiceSpeedPreset) -> Unit = {}
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val cardShape = RoundedCornerShape(28.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp)
                .heightIn(max = 650.dp)
                .shadow(
                    elevation = 22.dp,
                    shape = cardShape,
                    ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f),
                    spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f)
                )
                .clip(cardShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFF8F3FF),
                            Color(0xFFEDE3FF),
                            Color(0xFFF5EDFF)
                        )
                    )
                )
                .border(
                    width = 2.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.96f),
                            Color(0xFFA855F7).copy(alpha = 0.85f),
                            Color.White.copy(alpha = 0.92f)
                        )
                    ),
                    shape = cardShape
                )
                .testTag("nova_voice_studio_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Pinned Glossy Purple Header Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xFF7B2FF7),
                                    Color(0xFF6B21E8),
                                    Color(0xFF9333EA)
                                )
                            )
                        )
                ) {
                    // Top specular gloss highlight
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.25f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .shadow(
                                    elevation = 6.dp,
                                    shape = CircleShape,
                                    ambientColor = Color(0xFFEC4899).copy(alpha = 0.4f),
                                    spotColor = Color(0xFFEC4899).copy(alpha = 0.4f)
                                )
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFFEC4899), Color(0xFFA855F7))
                                    )
                                )
                                .border(1.5.dp, Color.White.copy(alpha = 0.88f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = "Female Voice Studio",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Nova Voice Studio",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeVoiceLabel,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFE0F2FE),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_voice_studio_btn")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9))
                                        )
                                    )
                                    .border(1.3.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close Voice Studio",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Scrollable Voice List & Toggles
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val indianPersonas = NovaVoicePersona.entries.filter { it.isIndianVoice }
                    val globalEnglishPersonas = NovaVoicePersona.entries.filter { !it.isIndianVoice && !it.isAssameseVoice }
                    val assamesePersonas = NovaVoicePersona.entries.filter { it.isAssameseVoice }

                    VoiceSectionLabel(
                        text = "Indian English Female Voices (Default)",
                        dotColor = Color(0xFF7C3AED),
                        textColor = Color(0xFF5B21B6)
                    )

                    indianPersonas.forEach { persona ->
                        VoicePersonaOptionCard(
                            persona = persona,
                            isSelected = persona == selectedPersona,
                            isDefault = persona == NovaVoicePersona.DEFAULT,
                            onSelect = { onSelectPersona(persona) }
                        )
                    }

                    VoiceSectionLabel(
                        text = "English Female Voices (UK • US • AU)",
                        dotColor = Color(0xFF0284C7),
                        textColor = Color(0xFF0369A1),
                        modifier = Modifier.padding(top = 6.dp)
                    )

                    globalEnglishPersonas.forEach { persona ->
                        VoicePersonaOptionCard(
                            persona = persona,
                            isSelected = persona == selectedPersona,
                            isDefault = false,
                            onSelect = { onSelectPersona(persona) }
                        )
                    }

                    VoiceSectionLabel(
                        text = "Assamese Female Voices (অসমীয়া)",
                        dotColor = Color(0xFF059669),
                        textColor = Color(0xFF047857),
                        modifier = Modifier.padding(top = 6.dp)
                    )

                    assamesePersonas.forEach { persona ->
                        VoicePersonaOptionCard(
                            persona = persona,
                            isSelected = persona == selectedPersona,
                            isDefault = false,
                            onSelect = { onSelectPersona(persona) }
                        )
                    }

                    // Speaking Pace Selector
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.90f),
                        border = BorderStroke(1.2.dp, PastelTokens.CardBorderStrong),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = null,
                                    tint = PastelTokens.RoyalPurple,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Speaking Pace",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PastelTokens.DeepIndigoText
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                VoiceSpeedPreset.entries.forEach { preset ->
                                    val isSpeedSelected = preset == selectedSpeed
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                if (isSpeedSelected) {
                                                    Brush.verticalGradient(
                                                        listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9))
                                                    )
                                                } else {
                                                    Brush.verticalGradient(
                                                        listOf(Color(0xFFF6F1FF), Color(0xFFEDE4FF))
                                                    )
                                                }
                                            )
                                            .border(
                                                width = if (isSpeedSelected) 1.5.dp else 1.dp,
                                                color = if (isSpeedSelected) Color.White.copy(alpha = 0.85f) else PastelTokens.CardBorderStrong,
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable { onSelectSpeed(preset) }
                                            .padding(horizontal = 6.dp, vertical = 8.dp)
                                            .testTag("voice_speed_${preset.id.lowercase()}")
                                    ) {
                                        Text(
                                            text = preset.label,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (isSpeedSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (isSpeedSelected) Color.White else PastelTokens.DeepIndigoText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Toggles
                    val switchColors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(0xFF7C3AED),
                        checkedBorderColor = Color(0xFF6D28D9),
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFFDCD0F5),
                        uncheckedBorderColor = Color(0xFFBBA6E8)
                    )
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.90f),
                        border = BorderStroke(1.2.dp, PastelTokens.CardBorderStrong),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Auto-Speak Replies",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PastelTokens.DeepIndigoText
                                    )
                                    Text(
                                        text = "Nova automatically reads replies aloud",
                                        fontSize = 11.sp,
                                        color = PastelTokens.MidVioletText
                                    )
                                }
                                Switch(
                                    checked = voiceReplyEnabled,
                                    onCheckedChange = onToggleVoiceReply,
                                    colors = switchColors
                                )
                            }
                            HorizontalDivider(color = Color(0xFFE6D8FA))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Ultra-Natural Human Audio",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PastelTokens.DeepIndigoText
                                    )
                                    Text(
                                        text = "Uses HD studio female voice when active, with natural on-device fallback",
                                        fontSize = 11.sp,
                                        color = PastelTokens.MidVioletText
                                    )
                                }
                                Switch(
                                    checked = cloudHumanVoiceEnabled,
                                    onCheckedChange = onToggleCloudHumanVoice,
                                    colors = switchColors
                                )
                            }
                        }
                    }
                }

                // Pinned Footer Buttons
                Surface(
                    color = Color(0xFFF3EBFF).copy(alpha = 0.96f),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        HorizontalDivider(color = Color(0xFFE0D0FA))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { if (isSpeaking) onStopVoice() else onPreviewVoice() },
                                border = BorderStroke(1.5.dp, Color(0xFF7C3AED)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color.White,
                                    contentColor = Color(0xFF6D28D9)
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("preview_nova_voice_btn")
                            ) {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isSpeaking) "Stop Preview" else "Preview Voice",
                                    tint = Color(0xFF6D28D9),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isSpeaking) "Stop" else "Hear ${selectedPersona.displayName}",
                                    color = Color(0xFF6D28D9),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .shadow(
                                        elevation = 8.dp,
                                        shape = RoundedCornerShape(16.dp),
                                        ambientColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f),
                                        spotColor = PastelTokens.RoyalPurple.copy(alpha = 0.35f)
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                Color(0xFF7B2FF7),
                                                Color(0xFF6B21E8),
                                                Color(0xFF9333EA)
                                            )
                                        )
                                    )
                                    .border(1.4.dp, Color.White.copy(alpha = 0.78f), RoundedCornerShape(16.dp))
                                    .clickable { onDismiss() }
                            ) {
                                Text(
                                    text = "Done",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceSectionLabel(
    text: String,
    dotColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = textColor
        )
    }
}

@Composable
private fun VoicePersonaOptionCard(
    persona: NovaVoicePersona,
    isSelected: Boolean,
    isDefault: Boolean = false,
    onSelect: () -> Unit
) {
    val cardShape = RoundedCornerShape(18.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .shadow(
                elevation = if (isSelected) 7.dp else 2.dp,
                shape = cardShape,
                ambientColor = if (isSelected) PastelTokens.RoyalPurple.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.08f),
                spotColor = if (isSelected) PastelTokens.RoyalPurple.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.08f)
            )
            .clip(cardShape)
            .background(
                if (isSelected) {
                    Brush.horizontalGradient(
                        listOf(Color(0xFFEDE4FF), Color(0xFFE0F2FE))
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.96f), Color(0xFFF7F2FF).copy(alpha = 0.95f))
                    )
                }
            )
            .border(
                width = if (isSelected) 1.8.dp else 1.1.dp,
                brush = if (isSelected) {
                    Brush.horizontalGradient(
                        if (persona.isAssameseVoice) listOf(Color(0xFF10B981), Color(0xFF06B6D4))
                        else listOf(Color(0xFF7C3AED), Color(0xFF0EA5E9))
                    )
                } else {
                    Brush.horizontalGradient(
                        listOf(PastelTokens.CardBorderStrong, PastelTokens.CardBorderStrong)
                    )
                },
                shape = cardShape
            )
            .clickable { onSelect() }
            .testTag("voice_persona_${persona.id.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isSelected && persona.isAssameseVoice -> Brush.linearGradient(listOf(Color(0xFF10B981), Color(0xFF06B6D4)))
                            isSelected -> Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFF38BDF8)))
                            persona.isAssameseVoice -> Brush.linearGradient(listOf(Color(0xFF10B981), Color(0xFF0D9488)))
                            persona.isIndianVoice -> Brush.linearGradient(listOf(Color(0xFFA855F7), Color(0xFF6D28D9)))
                            else -> Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF4F46E5)))
                        }
                    )
                    .border(1.4.dp, Color.White.copy(alpha = 0.85f), CircleShape)
            ) {
                Text(
                    text = persona.displayName.first().toString(),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (persona.nativeName.isNotBlank()) "${persona.displayName} • ${persona.nativeName}" else persona.displayName,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = PastelTokens.DeepIndigoText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = when {
                            persona.isAssameseVoice -> Color(0xFFD1FAE5)
                            persona.isIndianVoice -> Color(0xFFE0F2FE)
                            else -> Color(0xFFCCFBF1)
                        },
                        border = BorderStroke(
                            0.8.dp,
                            when {
                                persona.isAssameseVoice -> Color(0xFF6EE7B7)
                                persona.isIndianVoice -> Color(0xFF7DD3FC)
                                else -> Color(0xFF5EEAD4)
                            }
                        )
                    ) {
                        Text(
                            text = persona.localeBadge,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                persona.isAssameseVoice -> Color(0xFF047857)
                                persona.isIndianVoice -> Color(0xFF0369A1)
                                else -> Color(0xFF0F766E)
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (isDefault) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFEDE9FE),
                            border = BorderStroke(0.8.dp, Color(0xFFC4B5FD))
                        ) {
                            Text(
                                text = "Default",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF6D28D9),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = persona.subtitle,
                    fontSize = 12.sp,
                    color = PastelTokens.MidVioletText
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = if (persona.isAssameseVoice) Color(0xFF059669) else Color(0xFF7C3AED),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}
