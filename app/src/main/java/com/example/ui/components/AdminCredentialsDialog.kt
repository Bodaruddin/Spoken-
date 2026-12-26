package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.MainViewModel
import com.example.ui.theme.PastelTokens

@Composable
fun AdminCredentialsDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsState()

    val hasCustomCredentials = remember { viewModel.hasCustomAdminCredentials() }
    var adminName by remember { mutableStateOf(currentUser.name) }
    var adminEmail by remember { mutableStateOf(currentUser.email) }
    var adminPassword by remember { mutableStateOf("") }
    var adminPin by remember { mutableStateOf("") }

    var passwordVisible by remember { mutableStateOf(false) }
    var pinVisible by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }

    val fieldStyle = TextStyle(color = PastelTokens.DeepIndigoText, fontSize = 14.sp)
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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color.White,
            border = BorderStroke(1.2.dp, PastelTokens.CardBorderStrong),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 24.dp)
                .testTag("admin_credentials_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(PastelTokens.TintLavenderBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Security,
                                contentDescription = null,
                                tint = PastelTokens.RoyalPurple,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Admin Credentials",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp,
                                color = PastelTokens.DeepIndigoText
                            )
                            Text(
                                text = "Manage administrator login & security PIN",
                                fontSize = 11.sp,
                                color = PastelTokens.MidVioletText
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = PastelTokens.MidVioletText)
                    }
                }

                HorizontalDivider(color = PastelTokens.CardBorder)

                OutlinedTextField(
                    value = adminName,
                    onValueChange = { adminName = it },
                    label = { Text("Administrator Name", color = PastelTokens.MidVioletText) },
                    leadingIcon = {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(18.dp))
                    },
                    textStyle = fieldStyle,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_name_field")
                )

                OutlinedTextField(
                    value = adminEmail,
                    onValueChange = { adminEmail = it },
                    label = { Text("Admin Email / Login Identifier", color = PastelTokens.MidVioletText) },
                    leadingIcon = {
                        Icon(Icons.Filled.Email, contentDescription = null, tint = PastelTokens.RoyalPurple, modifier = Modifier.size(18.dp))
                    },
                    textStyle = fieldStyle,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_email_field")
                )

                OutlinedTextField(
                    value = adminPassword,
                    onValueChange = { adminPassword = it },
                    label = { Text("New Admin Password", color = PastelTokens.MidVioletText) },
                    placeholder = {
                        Text(
                            if (hasCustomCredentials) "Leave blank to keep current password" else "Min 4 characters",
                            fontSize = 12.sp,
                            color = PastelTokens.MutedLavenderText
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = "Toggle visibility",
                                tint = PastelTokens.MidVioletText
                            )
                        }
                    },
                    textStyle = fieldStyle,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_password_field")
                )

                OutlinedTextField(
                    value = adminPin,
                    onValueChange = { if (it.length <= 6 && it.all { char -> char.isDigit() }) adminPin = it },
                    label = { Text("New Security PIN (4-6 digits)", color = PastelTokens.MidVioletText) },
                    placeholder = {
                        Text(
                            if (hasCustomCredentials) "Leave blank to keep current PIN" else "4-6 digit PIN",
                            fontSize = 12.sp,
                            color = PastelTokens.MutedLavenderText
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Key, contentDescription = null, tint = PastelTokens.MintGreenDeep, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        IconButton(onClick = { pinVisible = !pinVisible }) {
                            Icon(
                                if (pinVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = "Toggle visibility",
                                tint = PastelTokens.MidVioletText
                            )
                        }
                    },
                    textStyle = fieldStyle,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_pin_field")
                )

                AnimatedVisibility(visible = feedbackMessage != null) {
                    feedbackMessage?.let { msg ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSuccess) PastelTokens.TintGreenBg else Color(0xFFFFE4EC),
                            border = BorderStroke(
                                1.dp,
                                if (isSuccess) PastelTokens.MintGreen else PastelTokens.SoftCoral
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = msg,
                                color = if (isSuccess) Color(0xFF065F46) else Color(0xFFBE123C),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PastelTokens.CardBorderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PastelTokens.RoyalPurple),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold, color = PastelTokens.RoyalPurple)
                    }

                    Button(
                        onClick = {
                            if (adminName.isBlank()) {
                                feedbackMessage = "Administrator name cannot be empty."
                                isSuccess = false
                                return@Button
                            }
                            if (adminEmail.isBlank()) {
                                feedbackMessage = "Email cannot be empty."
                                isSuccess = false
                                return@Button
                            }
                            if ((!hasCustomCredentials && adminPassword.length < 4) ||
                                (adminPassword.isNotEmpty() && adminPassword.length < 4)
                            ) {
                                feedbackMessage = "Password must be at least 4 characters."
                                isSuccess = false
                                return@Button
                            }
                            if ((!hasCustomCredentials && adminPin.length < 4) ||
                                (adminPin.isNotEmpty() && adminPin.length < 4)
                            ) {
                                feedbackMessage = "Security PIN must be at least 4 digits."
                                isSuccess = false
                                return@Button
                            }

                            val success = viewModel.updateAdminCredentials(
                                name = adminName,
                                email = adminEmail,
                                newPassword = adminPassword,
                                newPin = adminPin
                            )
                            if (success) {
                                feedbackMessage = "Admin credentials updated successfully!"
                                isSuccess = true
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PastelTokens.RoyalPurple,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 48.dp)
                            .testTag("save_admin_credentials_btn")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Credentials", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}
