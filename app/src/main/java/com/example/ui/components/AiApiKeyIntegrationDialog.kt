package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.service.GeminiSpeechEvaluator
import com.example.ui.MainViewModel
import com.example.ui.theme.PastelTokens

@Composable
fun AiApiKeyIntegrationDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val isConfigured by viewModel.isGeminiConfigured.collectAsState()
    val keySource by viewModel.apiKeySource.collectAsState()
    val savedKey by viewModel.geminiApiKey.collectAsState()
    val activeModel by viewModel.activeAiModel.collectAsState()
    val voiceReplyEnabled by viewModel.aiVoiceReplyEnabled.collectAsState()
    val isTesting by viewModel.isTestingKey.collectAsState()
    val testResult by viewModel.aiKeyTestResult.collectAsState()

    val providerType by viewModel.aiProviderType.collectAsState()
    val customUrl by viewModel.customEndpointUrl.collectAsState()
    val customModel by viewModel.customModelName.collectAsState()

    var selectedTab by remember(providerType) { mutableStateOf(if (providerType == "CUSTOM_ENDPOINT") 1 else 0) }
    var inputKey by remember(savedKey) { mutableStateOf(savedKey) }
    var inputCustomUrl by remember(customUrl) { mutableStateOf(customUrl) }
    var inputCustomModel by remember(customModel) { mutableStateOf(customModel) }
    var isKeyVisible by remember { mutableStateOf(false) }

    val fieldStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = PastelTokens.RoyalPurple,
        unfocusedBorderColor = PastelTokens.CardBorderStrong,
        focusedTextColor = PastelTokens.DeepIndigoText,
        unfocusedTextColor = PastelTokens.DeepIndigoText,
        focusedContainerColor = Color.White,
        unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
        cursorColor = PastelTokens.RoyalPurple,
        focusedPlaceholderColor = PastelTokens.MutedLavenderText,
        unfocusedPlaceholderColor = PastelTokens.MutedLavenderText
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color.White,
            border = BorderStroke(1.5.dp, PastelTokens.CardBorderStrong),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
                .testTag("ai_api_key_dialog")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                PastelTokens.TintLavenderBg.copy(alpha = 0.45f),
                                Color.White,
                                Color.White
                            )
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Header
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
                            Surface(
                                shape = CircleShape,
                                color = PastelTokens.TintLavenderBg,
                                border = BorderStroke(1.2.dp, PastelTokens.SoftViolet),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = PastelTokens.RoyalPurple,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "AI Speech Integration",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = PastelTokens.DeepIndigoText
                                )
                                Text(
                                    text = "Nova Real-Time Voice & CEFR Scoring",
                                    fontSize = 11.sp,
                                    color = PastelTokens.MidVioletText
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("close_api_key_dialog_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = PastelTokens.MidVioletText
                            )
                        }
                    }

                    HorizontalDivider(color = PastelTokens.CardBorder)

                    // Status Banner Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isConfigured) PastelTokens.TintGreenBg else PastelTokens.TintPeachBg,
                        border = BorderStroke(
                            1.2.dp,
                            if (isConfigured) PastelTokens.MintGreen else PastelTokens.SunnyGold
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isConfigured) Icons.Rounded.CheckCircle else Icons.Rounded.Key,
                                contentDescription = null,
                                tint = if (isConfigured) PastelTokens.MintGreenDeep else Color(0xFFB45309),
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isConfigured) "AI Voice Coach Connected" else "API Key Configuration Required",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (isConfigured) Color(0xFF065F46) else Color(0xFF92400E)
                                )
                                Text(
                                    text = "Status: $keySource",
                                    fontSize = 11.sp,
                                    color = PastelTokens.MidVioletText
                                )
                            }
                        }
                    }

                    // Mode Selection Tabs
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = PastelTokens.BgSoftLavender,
                        contentColor = PastelTokens.RoyalPurple,
                        indicator = { tabPositions ->
                            TabRowDefaults.SecondaryIndicator(
                                Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = PastelTokens.RoyalPurple
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = {
                                selectedTab = 0
                                viewModel.setAiProviderType("GEMINI")
                            },
                            selectedContentColor = PastelTokens.RoyalPurple,
                            unselectedContentColor = PastelTokens.MidVioletText,
                            text = {
                                Text(
                                    "Google Gemini",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedTab == 0) PastelTokens.RoyalPurple else PastelTokens.MidVioletText
                                )
                            }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = {
                                selectedTab = 1
                                viewModel.setAiProviderType("CUSTOM_ENDPOINT")
                            },
                            selectedContentColor = PastelTokens.RoyalPurple,
                            unselectedContentColor = PastelTokens.MidVioletText,
                            text = {
                                Text(
                                    "Custom / Proxy Endpoint",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedTab == 1) PastelTokens.RoyalPurple else PastelTokens.MidVioletText
                                )
                            }
                        )
                    }

                    if (selectedTab == 0) {
                        Text(
                            text = "Connect Google Gemini to power real-time conversational speaking practice with Nova. API keys can be generated at https://aistudio.google.com/app/apikey (e.g. AIzaSy... or AQ...).",
                            fontSize = 11.5.sp,
                            color = PastelTokens.MidVioletText,
                            lineHeight = 16.sp
                        )

                        if (inputKey.trim().startsWith("cc_")) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PastelTokens.TintPeachBg,
                                border = BorderStroke(1.dp, PastelTokens.SunnyGold),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = Color(0xFFB45309),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Proxy Key Format Detected",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF92400E)
                                        )
                                        Text(
                                            text = "Your key starts with 'cc_'. If this key is for an OpenAI-compatible proxy, switch to the 'Custom / Proxy Endpoint' tab above.",
                                            fontSize = 11.sp,
                                            color = Color(0xFF92400E),
                                            lineHeight = 15.sp
                                        )
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Gemini API Key",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.DeepIndigoText
                            )
                            OutlinedTextField(
                                value = inputKey,
                                onValueChange = { inputKey = it },
                                placeholder = {
                                    Text(
                                        "Enter Gemini API key (e.g. AIzaSy... or AQ...)",
                                        fontSize = 13.sp,
                                        color = PastelTokens.MutedLavenderText
                                    )
                                },
                                textStyle = fieldStyle,
                                singleLine = true,
                                visualTransformation = if (isKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { isKeyVisible = !isKeyVisible }) {
                                        Icon(
                                            imageVector = if (isKeyVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = "Toggle key visibility",
                                            tint = PastelTokens.MidVioletText
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("api_key_input_field")
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Gemini Model",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.DeepIndigoText
                            )
                            GeminiSpeechEvaluator.AVAILABLE_MODELS.forEach { (modelId, label) ->
                                val isSelected = activeModel == modelId
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) PastelTokens.TintLavenderBg else PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
                                    border = BorderStroke(
                                        if (isSelected) 1.4.dp else 1.dp,
                                        if (isSelected) PastelTokens.RoyalPurple else PastelTokens.CardBorder
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.setAiModel(modelId) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        RadioButton(
                                            selected = isSelected,
                                            onClick = { viewModel.setAiModel(modelId) },
                                            colors = RadioButtonDefaults.colors(
                                                selectedColor = PastelTokens.RoyalPurple,
                                                unselectedColor = PastelTokens.MutedLavenderText
                                            )
                                        )
                                        Column {
                                            Text(
                                                text = label,
                                                fontSize = 12.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = PastelTokens.DeepIndigoText
                                            )
                                            Text(
                                                text = modelId,
                                                fontSize = 10.sp,
                                                color = PastelTokens.MidVioletText
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = { viewModel.testGeminiApiKey(inputKey) },
                            enabled = !isTesting && (inputKey.isNotBlank() || isConfigured),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PastelTokens.SkyBlueDeep,
                                contentColor = Color.White,
                                disabledContainerColor = PastelTokens.CardBorder,
                                disabledContentColor = PastelTokens.MutedLavenderText
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("test_api_key_btn")
                        ) {
                            if (isTesting) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Testing Connection...", fontSize = 13.sp, color = Color.White)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                val canTestGemini = !isTesting && (inputKey.isNotBlank() || isConfigured)
                                Text(
                                    "Test Connection to Gemini",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (canTestGemini) Color.White else PastelTokens.MutedLavenderText
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Connect any OpenAI-compatible API endpoint or proxy server (works with custom keys including 'cc_...' and 'sk-...').",
                            fontSize = 11.5.sp,
                            color = PastelTokens.MidVioletText,
                            lineHeight = 16.sp
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Base URL",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.DeepIndigoText
                            )
                            OutlinedTextField(
                                value = inputCustomUrl,
                                onValueChange = { inputCustomUrl = it },
                                placeholder = { Text("https://api.openai.com/v1", fontSize = 13.sp, color = PastelTokens.MutedLavenderText) },
                                textStyle = fieldStyle,
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_endpoint_url_input")
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "API Key / Bearer Token",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.DeepIndigoText
                            )
                            OutlinedTextField(
                                value = inputKey,
                                onValueChange = { inputKey = it },
                                placeholder = { Text("cc_... or sk-...", fontSize = 13.sp, color = PastelTokens.MutedLavenderText) },
                                textStyle = fieldStyle,
                                singleLine = true,
                                visualTransformation = if (isKeyVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { isKeyVisible = !isKeyVisible }) {
                                        Icon(
                                            imageVector = if (isKeyVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = "Toggle key visibility",
                                            tint = PastelTokens.MidVioletText
                                        )
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_endpoint_key_input")
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Model Name",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = PastelTokens.DeepIndigoText
                            )
                            OutlinedTextField(
                                value = inputCustomModel,
                                onValueChange = { inputCustomModel = it },
                                placeholder = { Text("gpt-4o-mini", fontSize = 13.sp, color = PastelTokens.MutedLavenderText) },
                                textStyle = fieldStyle,
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_endpoint_model_input")
                            )
                        }

                        Button(
                            onClick = {
                                viewModel.testCustomEndpoint(inputCustomUrl, inputKey, inputCustomModel)
                            },
                            enabled = !isTesting && inputCustomUrl.isNotBlank() && inputKey.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PastelTokens.VibrantViolet,
                                contentColor = Color.White,
                                disabledContainerColor = PastelTokens.CardBorder,
                                disabledContentColor = PastelTokens.MutedLavenderText
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("test_custom_endpoint_btn")
                        ) {
                            if (isTesting) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Testing Custom Endpoint...", fontSize = 13.sp, color = Color.White)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Lan,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                val canTestCustom = !isTesting && inputCustomUrl.isNotBlank() && inputKey.isNotBlank()
                                Text(
                                    "Test Custom Endpoint",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (canTestCustom) Color.White else PastelTokens.MutedLavenderText
                                )
                            }
                        }
                    }

                    // Test result banner
                    AnimatedVisibility(visible = testResult != null) {
                        testResult?.let { msg ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (msg.startsWith("✅")) PastelTokens.TintGreenBg else PastelTokens.TintPeachBg,
                                border = BorderStroke(1.dp, if (msg.startsWith("✅")) PastelTokens.MintGreen else PastelTokens.SunnyGold),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = msg,
                                    fontSize = 11.5.sp,
                                    color = if (msg.startsWith("✅")) Color(0xFF065F46) else Color(0xFF92400E),
                                    modifier = Modifier.padding(12.dp),
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }

                    // Voice Reply Toggle
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PastelTokens.BgSoftLavender.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, PastelTokens.CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = PastelTokens.RoyalPurple,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = "Nova Conversational Voice",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp,
                                        color = PastelTokens.DeepIndigoText
                                    )
                                    Text(
                                        text = "Nova speaks replies aloud automatically",
                                        fontSize = 10.5.sp,
                                        color = PastelTokens.MidVioletText
                                    )
                                }
                            }
                            Switch(
                                checked = voiceReplyEnabled,
                                onCheckedChange = { viewModel.setAiVoiceReplyEnabled(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = PastelTokens.RoyalPurple,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = PastelTokens.CardBorderStrong
                                )
                            )
                        }
                    }

                    // Save and Clear Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (savedKey.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.clearCustomGeminiApiKey()
                                    inputKey = ""
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, PastelTokens.SoftCoral),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = Color(0xFFBE123C)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("clear_api_key_btn")
                            ) {
                                Text("Clear Key", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFBE123C))
                            }
                        }

                        Button(
                            onClick = {
                                viewModel.saveCustomGeminiApiKey(inputKey)
                                if (selectedTab == 1) {
                                    val urlSaved = viewModel.setCustomEndpointUrl(inputCustomUrl)
                                    if (!urlSaved) return@Button
                                    viewModel.setCustomModelName(inputCustomModel)
                                    viewModel.setAiProviderType("CUSTOM_ENDPOINT")
                                } else {
                                    viewModel.setAiProviderType("GEMINI")
                                }
                                onDismiss()
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PastelTokens.RoyalPurple,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(if (savedKey.isNotBlank()) 1.4f else 1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_api_key_btn")
                        ) {
                            Text("Save Configuration", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
