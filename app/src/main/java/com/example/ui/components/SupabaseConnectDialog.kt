package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.remote.SupabaseConnectionState
import com.example.data.remote.SupabaseService
import com.example.ui.MainViewModel
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.PastelTokens

@Composable
fun SupabaseConnectDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val supabaseStatus by viewModel.supabaseStatus.collectAsState()
    var inputUrl by remember { mutableStateOf(viewModel.supabaseService.supabaseUrl) }
    var inputKey by remember { mutableStateOf(viewModel.supabaseService.supabaseAnonKey) }
    var showSqlSchema by remember { mutableStateOf(false) }
    var copiedFeedback by remember { mutableStateOf(false) }

    val currentUser by viewModel.currentUser.collectAsState()
    val isAdminSession by viewModel.isAdminSession.collectAsState()
    val isAdmin = currentUser.role == com.example.data.model.Role.ADMIN || isAdminSession

    if (!isAdmin) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val fieldStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 13.5.sp)
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = PastelTokens.RoyalPurple,
        unfocusedBorderColor = PastelTokens.CardBorderStrong,
        focusedTextColor = PastelTokens.DeepIndigoText,
        unfocusedTextColor = PastelTokens.DeepIndigoText,
        focusedContainerColor = Color.White,
        unfocusedContainerColor = PastelTokens.BgSoftLavender.copy(alpha = 0.45f),
        focusedLabelColor = PastelTokens.RoyalPurple,
        unfocusedLabelColor = PastelTokens.MidVioletText,
        cursorColor = PastelTokens.RoyalPurple,
        focusedPlaceholderColor = PastelTokens.MutedLavenderText,
        unfocusedPlaceholderColor = PastelTokens.MutedLavenderText
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        titleContentColor = PastelTokens.DeepIndigoText,
        textContentColor = PastelTokens.MidVioletText,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PastelTokens.TintGreenBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text("⚡", fontSize = 20.sp)
                }
                Column {
                    Text(
                        "Supabase Cloud Database",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        color = PastelTokens.DeepIndigoText
                    )
                    Text(
                        "PostgreSQL Backend & Data Sync",
                        fontSize = 11.sp,
                        color = PastelTokens.MidVioletText
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PastelTokens.TintBlueBg,
                    border = BorderStroke(1.dp, PastelTokens.SkyBlue.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("🛡️", fontSize = 14.sp)
                        Text(
                            text = "Admin Authorized: ${currentUser.name}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = PastelTokens.DeepIndigoText
                        )
                    }
                }

                // Connection Status Pill
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when (supabaseStatus) {
                        is SupabaseConnectionState.Connected -> PastelTokens.TintGreenBg
                        is SupabaseConnectionState.Connecting -> PastelTokens.TintPeachBg
                        is SupabaseConnectionState.Error -> Color(0xFFFFE4EC)
                        else -> PastelTokens.BgSoftLavender
                    },
                    border = BorderStroke(
                        1.dp,
                        when (supabaseStatus) {
                            is SupabaseConnectionState.Connected -> PastelTokens.MintGreen
                            is SupabaseConnectionState.Connecting -> PastelTokens.SunnyGold
                            is SupabaseConnectionState.Error -> PastelTokens.SoftCoral
                            else -> PastelTokens.CardBorderStrong
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    when (supabaseStatus) {
                                        is SupabaseConnectionState.Connected -> PastelTokens.MintGreenDeep
                                        is SupabaseConnectionState.Connecting -> Color(0xFFD97706)
                                        is SupabaseConnectionState.Error -> Color(0xFFBE123C)
                                        else -> PastelTokens.MutedLavenderText
                                    }
                                )
                        )
                        Text(
                            text = when (supabaseStatus) {
                                is SupabaseConnectionState.Connected -> "Connected: ${(supabaseStatus as SupabaseConnectionState.Connected).message}"
                                is SupabaseConnectionState.Connecting -> "Testing connection to Supabase..."
                                is SupabaseConnectionState.Error -> "Connection failed: ${(supabaseStatus as SupabaseConnectionState.Error).message}"
                                is SupabaseConnectionState.Disconnected -> "Offline / Local Mode (Room SQLite active)"
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = when (supabaseStatus) {
                                is SupabaseConnectionState.Connected -> Color(0xFF065F46)
                                is SupabaseConnectionState.Connecting -> Color(0xFF92400E)
                                is SupabaseConnectionState.Error -> Color(0xFFBE123C)
                                else -> PastelTokens.DeepIndigoText
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = inputUrl,
                    onValueChange = { inputUrl = it },
                    label = { Text("Supabase Project URL", color = PastelTokens.MidVioletText) },
                    placeholder = { Text("https://your-project.supabase.co", color = PastelTokens.MutedLavenderText) },
                    textStyle = fieldStyle,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                OutlinedTextField(
                    value = inputKey,
                    onValueChange = { inputKey = it },
                    label = { Text("Supabase Anon Key (Public)", color = PastelTokens.MidVioletText) },
                    placeholder = { Text("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...", color = PastelTokens.MutedLavenderText) },
                    textStyle = fieldStyle,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                val isDialogConnected = supabaseStatus is SupabaseConnectionState.Connected
                val isDialogConnecting = supabaseStatus is SupabaseConnectionState.Connecting
                Button(
                    onClick = { viewModel.connectSupabase(inputUrl, inputKey) },
                    enabled = !isDialogConnecting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("test_connect_supabase_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PastelTokens.MintGreenDeep,
                        contentColor = Color.White
                    )
                ) {
                    if (isDialogConnecting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Connecting...", fontWeight = FontWeight.Bold, color = Color.White)
                    } else {
                        Icon(Icons.Filled.CloudDone, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isDialogConnected) "Connected • Re-test" else "Test & Connect Supabase",
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                HorizontalDivider(color = PastelTokens.CardBorder)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showSqlSchema = !showSqlSchema }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "SQL Schema Blueprint",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = PastelTokens.RoyalPurple
                    )
                    Icon(
                        if (showSqlSchema) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = PastelTokens.RoyalPurple
                    )
                }

                if (showSqlSchema) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DeepNavy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = SupabaseService.SQL_SCHEMA_BLUEPRINT,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = Color(0xFFE2E8F0),
                                lineHeight = 14.sp
                            )

                            Button(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    val clip = ClipData.newPlainText("Supabase Schema", SupabaseService.SQL_SCHEMA_BLUEPRINT)
                                    clipboard.setPrimaryClip(clip)
                                    copiedFeedback = true
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PastelTokens.RoyalPurple,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    if (copiedFeedback) "Copied to Clipboard!" else "Copy SQL Schema",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Text(
                    "Tip: You can also set SUPABASE_URL and SUPABASE_ANON_KEY permanently in the Secrets panel in AI Studio so it connects automatically on every build.",
                    fontSize = 11.sp,
                    color = PastelTokens.MidVioletText,
                    lineHeight = 14.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PastelTokens.RoyalPurple,
                    contentColor = Color.White
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Done", fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    )
}
