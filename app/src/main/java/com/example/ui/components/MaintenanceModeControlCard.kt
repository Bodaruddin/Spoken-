package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MaintenanceModeConfig
import com.example.ui.theme.PastelTokens

@Composable
fun MaintenanceModeControlCard(
    config: MaintenanceModeConfig,
    onToggle: (enabled: Boolean) -> Unit,
    onSaveDetails: (estimatedTime: String, message: String, subMessage: String) -> Unit,
    onPreviewClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showConfirmEnableDialog by remember { mutableStateOf(false) }
    var showCustomizeDialog by remember { mutableStateOf(false) }

    val borderColor = if (config.enabled) Color(0xFFF59E0B) else PastelTokens.CardBorderStrong
    val badgeBg = if (config.enabled) Color(0xFFFEF3C7) else Color(0xFFDCFCE7)
    val badgeText = if (config.enabled) Color(0xFFB45309) else Color(0xFF15803D)
    val badgeDot = if (config.enabled) Color(0xFFF59E0B) else Color(0xFF22C55E)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White.copy(alpha = 0.96f),
        border = BorderStroke(if (config.enabled) 1.8.dp else 1.2.dp, borderColor),
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("maintenance_mode_control_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    if (config.enabled) {
                                        listOf(Color(0xFF6D28D9), Color(0xFFF59E0B))
                                    } else {
                                        listOf(PastelTokens.RoyalPurple, Color(0xFFA855F7))
                                    }
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = "Maintenance mode",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Maintenance Mode",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PastelTokens.DeepIndigoText
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = badgeBg
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(badgeDot)
                                    )
                                    Text(
                                        text = if (config.enabled) "ON" else "OFF",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = badgeText
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (config.enabled) {
                                "Students blocked from downloading • ETA: ${config.estimatedTime.ifBlank { "Soon" }}"
                            } else {
                                "Students have full access & normal cloud sync"
                            },
                            fontSize = 11.5.sp,
                            color = PastelTokens.MidVioletText
                        )
                    }
                }

                Switch(
                    checked = config.enabled,
                    onCheckedChange = { wantEnable ->
                        if (wantEnable) {
                            showConfirmEnableDialog = true
                        } else {
                            onToggle(false)
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(0xFF7C3AED),
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = PastelTokens.CardBorderStrong
                    ),
                    modifier = Modifier.testTag("maintenance_mode_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showCustomizeDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, PastelTokens.SoftViolet),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("maintenance_customize_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = PastelTokens.RoyalPurple,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Edit Message / ETA",
                        color = PastelTokens.RoyalPurple,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                Button(
                    onClick = onPreviewClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (config.enabled) Color(0xFF5B21B6) else PastelTokens.BgSoftLavender,
                        contentColor = if (config.enabled) Color.White else PastelTokens.DeepIndigoText
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("maintenance_preview_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Preview",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (config.enabled) Color.White else PastelTokens.DeepIndigoText,
                        maxLines = 1
                    )
                }
            }
        }
    }

    if (showConfirmEnableDialog) {
        var etaInput by remember { mutableStateOf(config.estimatedTime.ifBlank { "Soon" }) }
        AlertDialog(
            onDismissRequest = { showConfirmEnableDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    text = "Enable Maintenance Mode?",
                    fontWeight = FontWeight.ExtraBold,
                    color = PastelTokens.DeepIndigoText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "While enabled, students will not download exams, games, or updates and will only see the Maintenance Mode screen. Teachers and admins keep full access.",
                        fontSize = 13.sp,
                        color = PastelTokens.MidVioletText
                    )
                    OutlinedTextField(
                        value = etaInput,
                        onValueChange = { etaInput = it.take(28) },
                        label = { Text("Estimated Time (e.g. Soon, 30 mins)", color = PastelTokens.MidVioletText) },
                        singleLine = true,
                        textStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.4f),
                            focusedBorderColor = PastelTokens.RoyalPurple,
                            unfocusedBorderColor = PastelTokens.CardBorderStrong,
                            focusedTextColor = PastelTokens.DeepIndigoText,
                            unfocusedTextColor = PastelTokens.DeepIndigoText
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("maintenance_confirm_eta_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveDetails(etaInput.ifBlank { "Soon" }, config.message, config.subMessage)
                        onToggle(true)
                        showConfirmEnableDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF6D28D9),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("maintenance_confirm_enable_btn")
                ) {
                    Text("Enable Now", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmEnableDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    if (showCustomizeDialog) {
        var etaInput by remember { mutableStateOf(config.estimatedTime.ifBlank { "Soon" }) }
        var msgInput by remember { mutableStateOf(config.message) }
        var subMsgInput by remember { mutableStateOf(config.subMessage) }
        val presets = listOf("Soon", "15 mins", "30 mins", "1 hour", "Tonight")
        val fieldStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 14.sp)
        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Color.White,
            unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.4f),
            focusedBorderColor = PastelTokens.RoyalPurple,
            unfocusedBorderColor = PastelTokens.CardBorderStrong,
            focusedTextColor = PastelTokens.DeepIndigoText,
            unfocusedTextColor = PastelTokens.DeepIndigoText,
            focusedLabelColor = PastelTokens.RoyalPurple,
            unfocusedLabelColor = PastelTokens.MidVioletText
        )

        AlertDialog(
            onDismissRequest = { showCustomizeDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    text = "Customize Maintenance Page",
                    fontWeight = FontWeight.ExtraBold,
                    color = PastelTokens.DeepIndigoText
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = etaInput,
                        onValueChange = { etaInput = it.take(28) },
                        label = { Text("Estimated Time", color = PastelTokens.MidVioletText) },
                        singleLine = true,
                        textStyle = fieldStyle,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("maintenance_eta_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { preset ->
                            val selected = etaInput.equals(preset, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (selected) PastelTokens.RoyalPurple else PastelTokens.BgSoftLavender,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { etaInput = preset }
                            ) {
                                Text(
                                    text = preset,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else PastelTokens.DeepIndigoText,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = msgInput,
                        onValueChange = { msgInput = it.take(180) },
                        label = { Text("Main Message", color = PastelTokens.MidVioletText) },
                        textStyle = fieldStyle,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("maintenance_message_input")
                    )
                    OutlinedTextField(
                        value = subMsgInput,
                        onValueChange = { subMsgInput = it.take(100) },
                        label = { Text("Sub-message", color = PastelTokens.MidVioletText) },
                        textStyle = fieldStyle,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("maintenance_submessage_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveDetails(etaInput, msgInput, subMsgInput)
                        showCustomizeDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PastelTokens.RoyalPurple,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("maintenance_save_details_btn")
                ) {
                    Text("Save", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCustomizeDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = PastelTokens.RoyalPurple, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}
