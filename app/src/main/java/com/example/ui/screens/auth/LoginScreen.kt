package com.example.ui.screens.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AcademicClasses
import com.example.data.remote.SupabaseConnectionState
import com.example.ui.MainViewModel
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import kotlinx.coroutines.launch

enum class AuthMode {
    SIGN_IN,
    CREATE_ACCOUNT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    var authMode by remember { mutableStateOf(AuthMode.SIGN_IN) }

    // Unified Sign In States
    val coroutineScope = rememberCoroutineScope()
    var isAuthenticating by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var securityPin by remember { mutableStateOf("") }
    var pinVisible by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<String?>(null) }

    // Academic Classes from Repository (kept fresh from Supabase)
    val academicClasses by viewModel.academicClasses.collectAsState()
    LaunchedEffect(Unit) {
        viewModel.refreshAcademicClassesFromCloud(force = false)
    }
    LaunchedEffect(authMode) {
        if (authMode == AuthMode.CREATE_ACCOUNT) {
            viewModel.refreshAcademicClassesFromCloud()
        }
    }

    // Student Registration States
    var regName by remember { mutableStateOf("") }
    var regEmail by remember { mutableStateOf("") }
    var regClass by remember {
        mutableStateOf(academicClasses.firstOrNull() ?: AcademicClasses.DEFAULT_CLASS)
    }
    LaunchedEffect(academicClasses) {
        if (academicClasses.isNotEmpty() && academicClasses.none { it.equals(regClass, ignoreCase = true) }) {
            regClass = academicClasses.first()
        }
    }
    var regClassDropdownExpanded by remember { mutableStateOf(false) }
    var regPin by remember { mutableStateOf("") }
    var regConfirmPin by remember { mutableStateOf("") }
    var regPinVisible by remember { mutableStateOf(false) }
    var regError by remember { mutableStateOf<String?>(null) }
    var isRegistering by remember { mutableStateOf(false) }

    val allowStudentReg by viewModel.allowStudentRegistration.collectAsState()
    val supabaseStatus by viewModel.supabaseStatus.collectAsState()
    val forceLogoutNotice by viewModel.forceLogoutNotice.collectAsState()
    val isSupabaseReady = supabaseStatus is SupabaseConnectionState.Connected

    val fieldTextStyle = androidx.compose.ui.text.TextStyle(
        fontFamily = BodyFontFamily,
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        color = LoginPastelColors.InkDark
    )
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = LoginPastelColors.FieldBg,
        unfocusedContainerColor = LoginPastelColors.FieldBg,
        focusedBorderColor = LoginPastelColors.FieldBorderFocused,
        unfocusedBorderColor = LoginPastelColors.FieldBorder,
        focusedTextColor = LoginPastelColors.InkDark,
        unfocusedTextColor = LoginPastelColors.InkDark,
        cursorColor = LoginPastelColors.AccentPurple,
        focusedLeadingIconColor = LoginPastelColors.AccentPurple,
        unfocusedLeadingIconColor = LoginPastelColors.AccentPurple,
        focusedTrailingIconColor = LoginPastelColors.InkMuted,
        unfocusedTrailingIconColor = LoginPastelColors.InkMuted,
        focusedPlaceholderColor = LoginPastelColors.InkPlaceholder,
        unfocusedPlaceholderColor = LoginPastelColors.InkPlaceholder
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("login_screen")
    ) {
        // Edge-to-edge silky pastel lavender-pink backdrop
        LoginPastelBackdrop()

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val minViewportHeight = maxHeight

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = minViewportHeight),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Main form content constrained nicely for both phones & tablets
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 18.dp)
                        .padding(top = 12.dp, bottom = 14.dp)
                        .widthIn(max = 520.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Hero Owl Mascot + Speech Bubble + Book + Star + Speakly Title
                    LoginHeroMascotSection()

                    // 2. Glossy Frosted Mode Selector Capsule
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.88f),
                        border = BorderStroke(1.5.dp, Color(0xFFD8C2FF)),
                        shadowElevation = 8.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val isSignIn = authMode == AuthMode.SIGN_IN
                            Box(
                                modifier = Modifier
                                    .weight(0.95f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .then(
                                        if (isSignIn) {
                                            Modifier
                                                .background(LoginPastelColors.ActiveTabBrush)
                                                .border(
                                                    1.2.dp,
                                                    Color.White.copy(alpha = 0.72f),
                                                    RoundedCornerShape(50)
                                                )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable {
                                        authMode = AuthMode.SIGN_IN
                                        loginError = null
                                    }
                                    .testTag("tab_sign_in"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Login,
                                        contentDescription = null,
                                        tint = if (isSignIn) Color.White else LoginPastelColors.InkDark,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Sign In",
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSignIn) Color.White else LoginPastelColors.InkDark,
                                        maxLines = 1
                                    )
                                }
                            }

                            val isRegister = authMode == AuthMode.CREATE_ACCOUNT
                            Box(
                                modifier = Modifier
                                    .weight(1.35f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .then(
                                        if (isRegister) {
                                            Modifier
                                                .background(LoginPastelColors.ActiveTabBrush)
                                                .border(
                                                    1.2.dp,
                                                    Color.White.copy(alpha = 0.72f),
                                                    RoundedCornerShape(50)
                                                )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable {
                                        authMode = AuthMode.CREATE_ACCOUNT
                                        regError = null
                                    }
                                    .testTag("tab_create_account"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PersonAdd,
                                        contentDescription = null,
                                        tint = if (isRegister) Color.White else LoginPastelColors.InkDark,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Create Student Account",
                                        fontFamily = BodyFontFamily,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isRegister) Color.White else LoginPastelColors.InkDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // 3. Primary Auth Card
                    if (authMode == AuthMode.SIGN_IN) {
                        LoginFrostedCard(
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                // Header with circular glossy purple lock badge
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(58.dp)
                                            .shadow(
                                                elevation = 8.dp,
                                                shape = CircleShape,
                                                ambientColor = Color(0xFF7C3AED).copy(alpha = 0.42f),
                                                spotColor = Color(0xFF7C3AED).copy(alpha = 0.42f)
                                            )
                                            .clip(CircleShape)
                                            .background(LoginPastelColors.IconBadgeBrush)
                                            .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "Sign In to Your Account",
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 19.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = LoginPastelColors.InkDark
                                        )
                                        Text(
                                            text = "Enter your email and security PIN to access your portal",
                                            fontFamily = BodyFontFamily,
                                            fontSize = 12.5.sp,
                                            lineHeight = 16.sp,
                                            color = LoginPastelColors.InkMuted
                                        )
                                    }
                                }

                                // Email or User ID pill input
                                OutlinedTextField(
                                    value = email,
                                    onValueChange = {
                                        email = it
                                        loginError = null
                                    },
                                    textStyle = fieldTextStyle,
                                    placeholder = {
                                        Text(
                                            text = "Email or User ID",
                                            fontFamily = BodyFontFamily,
                                            color = LoginPastelColors.InkPlaceholder,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Email,
                                            contentDescription = null,
                                            tint = LoginPastelColors.AccentPurple,
                                            modifier = Modifier
                                                .padding(start = 4.dp)
                                                .size(22.dp)
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_email_input"),
                                    shape = RoundedCornerShape(50),
                                    colors = fieldColors,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                                )

                                // Security PIN pill input
                                OutlinedTextField(
                                    value = securityPin,
                                    onValueChange = {
                                        securityPin = it
                                        loginError = null
                                    },
                                    textStyle = fieldTextStyle,
                                    placeholder = {
                                        Text(
                                            text = "Security PIN",
                                            fontFamily = BodyFontFamily,
                                            color = LoginPastelColors.InkPlaceholder,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = LoginPastelColors.AccentPurple,
                                            modifier = Modifier
                                                .padding(start = 4.dp)
                                                .size(22.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { pinVisible = !pinVisible }) {
                                            Icon(
                                                imageVector = if (pinVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                                contentDescription = if (pinVisible) "Hide PIN" else "Show PIN",
                                                tint = LoginPastelColors.InkMuted
                                            )
                                        }
                                    },
                                    visualTransformation = if (pinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_password_input"),
                                    shape = RoundedCornerShape(50),
                                    colors = fieldColors,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                                )

                                // Error Banner
                                AnimatedVisibility(visible = loginError != null) {
                                    loginError?.let { err ->
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = LoginPastelColors.ErrorBg,
                                            border = BorderStroke(1.2.dp, LoginPastelColors.ErrorBorder),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Error,
                                                    contentDescription = null,
                                                    tint = LoginPastelColors.ErrorInk,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = err,
                                                    fontFamily = BodyFontFamily,
                                                    color = LoginPastelColors.ErrorInk,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }

                                // Notice Banner (e.g., signed out by teacher/admin)
                                AnimatedVisibility(visible = forceLogoutNotice != null && loginError == null) {
                                    forceLogoutNotice?.let { notice ->
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = Color(0xFFFEF3C7),
                                            border = BorderStroke(1.2.dp, Color(0xFFF59E0B).copy(alpha = 0.65f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("force_logout_notice_banner")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Error,
                                                    contentDescription = null,
                                                    tint = Color(0xFFB45309),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = notice,
                                                    fontFamily = BodyFontFamily,
                                                    color = Color(0xFF92400E),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Primary Gradient Sign In Button (purple → violet → cyan-blue)
                                Button(
                                    onClick = {
                                        viewModel.clearForceLogoutNotice()
                                        if (!isAuthenticating) {
                                            isAuthenticating = true
                                            loginError = null
                                            coroutineScope.launch {
                                                val result = viewModel.unifiedLoginAsync(
                                                    email,
                                                    securityPin,
                                                    preferredRole = null
                                                )
                                                isAuthenticating = false
                                                if (result is MainViewModel.UnifiedLoginResult.Error) {
                                                    loginError = result.message
                                                } else {
                                                    loginError = null
                                                }
                                            }
                                        }
                                    },
                                    enabled = !isAuthenticating,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .shadow(
                                            elevation = 10.dp,
                                            shape = RoundedCornerShape(50),
                                            ambientColor = Color(0xFF6344F5).copy(alpha = 0.42f),
                                            spotColor = Color(0xFF21B0FF).copy(alpha = 0.38f)
                                        )
                                        .testTag("login_submit_button"),
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(LoginPastelColors.PrimaryCtaBrush)
                                            .border(
                                                1.5.dp,
                                                Color.White.copy(alpha = 0.65f),
                                                RoundedCornerShape(50)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isAuthenticating) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    color = Color.White,
                                                    strokeWidth = 2.dp
                                                )
                                                Text(
                                                    text = if (isSupabaseReady) "Connecting..." else "Signing in...",
                                                    fontFamily = DisplayFontFamily,
                                                    fontSize = 14.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White
                                                )
                                            }
                                        } else {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.Login,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                                Text(
                                                    text = "Sign In",
                                                    fontFamily = DisplayFontFamily,
                                                    fontSize = 17.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }

                                // Link to Create Student Account (48.dp touch height)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            authMode = AuthMode.CREATE_ACCOUNT
                                            regError = null
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("link_create_account"),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "New Student? ",
                                        fontFamily = BodyFontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = LoginPastelColors.InkDark
                                    )
                                    Text(
                                        text = "Create an account now",
                                        fontFamily = BodyFontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = LoginPastelColors.AccentPurple
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = LoginPastelColors.AccentPurple,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        // 4. Universal Single Sign-On Information Card
                        LoginFrostedCard(
                            cornerRadius = 24.dp,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = LoginPastelColors.AccentPurple,
                                        modifier = Modifier.size(42.dp)
                                    )
                                }

                                Spacer(Modifier.width(10.dp))

                                Box(
                                    modifier = Modifier
                                        .height(54.dp)
                                        .width(2.2.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(LoginPastelColors.AccentPurple)
                                )

                                Spacer(Modifier.width(14.dp))

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "Universal Single Sign-On",
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = LoginPastelColors.InkDark,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Speakly automatically routes you to the Administrator, Faculty, or Student portal upon verifying your registered email and PIN.",
                                        fontFamily = BodyFontFamily,
                                        fontSize = 11.8.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = LoginPastelColors.InkMuted,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                    } else {
                        // CREATE STUDENT ACCOUNT FORM (Matching Frosted Pastel Theme)
                        LoginFrostedCard(
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 20.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .shadow(
                                                elevation = 8.dp,
                                                shape = CircleShape,
                                                ambientColor = Color(0xFF7C3AED).copy(alpha = 0.42f),
                                                spotColor = Color(0xFF7C3AED).copy(alpha = 0.42f)
                                            )
                                            .clip(CircleShape)
                                            .background(LoginPastelColors.IconBadgeBrush)
                                            .border(2.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PersonAdd,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Create Student Account",
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 18.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = LoginPastelColors.InkDark
                                        )
                                        Text(
                                            text = "Register your profile for English roleplays & drills",
                                            fontFamily = BodyFontFamily,
                                            fontSize = 12.sp,
                                            color = LoginPastelColors.InkMuted
                                        )
                                    }
                                }

                                if (!allowStudentReg) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = LoginPastelColors.ErrorBg,
                                        border = BorderStroke(1.2.dp, LoginPastelColors.ErrorBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Lock,
                                                    contentDescription = null,
                                                    tint = LoginPastelColors.ErrorInk,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "Student Registration Restricted",
                                                    fontFamily = DisplayFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = LoginPastelColors.ErrorInk
                                                )
                                            }
                                            Text(
                                                text = "Self-registration for students is currently closed by the Institution Administrator. Please contact academic staff to be enrolled.",
                                                fontFamily = BodyFontFamily,
                                                fontSize = 12.sp,
                                                color = LoginPastelColors.ErrorInk
                                            )
                                        }
                                    }
                                } else {
                                    OutlinedTextField(
                                        value = regName,
                                        onValueChange = {
                                            regName = it
                                            regError = null
                                        },
                                        textStyle = fieldTextStyle,
                                        placeholder = {
                                            Text(
                                                "Full Name (e.g. Jordan Smith)",
                                                fontFamily = BodyFontFamily,
                                                color = LoginPastelColors.InkPlaceholder,
                                                fontSize = 14.sp
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.Person,
                                                contentDescription = null,
                                                tint = LoginPastelColors.AccentPurple
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("register_student_name"),
                                        shape = RoundedCornerShape(50),
                                        colors = fieldColors,
                                        singleLine = true
                                    )

                                    OutlinedTextField(
                                        value = regEmail,
                                        onValueChange = {
                                            regEmail = it
                                            regError = null
                                        },
                                        textStyle = fieldTextStyle,
                                        placeholder = {
                                            Text(
                                                "Email Address",
                                                fontFamily = BodyFontFamily,
                                                color = LoginPastelColors.InkPlaceholder,
                                                fontSize = 14.sp
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.Email,
                                                contentDescription = null,
                                                tint = LoginPastelColors.AccentPurple
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("register_student_email"),
                                        shape = RoundedCornerShape(50),
                                        colors = fieldColors,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                                    )

                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "Academic Class / Batch",
                                            fontFamily = BodyFontFamily,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = LoginPastelColors.AccentPurple,
                                            modifier = Modifier.padding(start = 8.dp)
                                        )
                                        ExposedDropdownMenuBox(
                                            expanded = regClassDropdownExpanded,
                                            onExpandedChange = {
                                                val next = !regClassDropdownExpanded
                                                regClassDropdownExpanded = next
                                                if (next) {
                                                    viewModel.refreshAcademicClassesFromCloud()
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            OutlinedTextField(
                                                value = regClass,
                                                onValueChange = {},
                                                readOnly = true,
                                                textStyle = fieldTextStyle,
                                                trailingIcon = {
                                                    ExposedDropdownMenuDefaults.TrailingIcon(
                                                        expanded = regClassDropdownExpanded
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Rounded.School,
                                                        contentDescription = null,
                                                        tint = LoginPastelColors.AccentPurple
                                                    )
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                                                shape = RoundedCornerShape(50),
                                                colors = fieldColors
                                            )

                                            ExposedDropdownMenu(
                                                expanded = regClassDropdownExpanded,
                                                onDismissRequest = { regClassDropdownExpanded = false },
                                                modifier = Modifier
                                                    .background(Color.White)
                                                    .heightIn(max = 260.dp)
                                            ) {
                                                academicClasses.forEach { className ->
                                                    val isSelected = regClass == className
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                text = className,
                                                                fontFamily = BodyFontFamily,
                                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                                color = if (isSelected) LoginPastelColors.AccentPurple else LoginPastelColors.InkDark
                                                            )
                                                        },
                                                        leadingIcon = {
                                                            if (isSelected) {
                                                                Icon(
                                                                    imageVector = Icons.Rounded.Check,
                                                                    contentDescription = null,
                                                                    tint = LoginPastelColors.AccentPurple,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                            }
                                                        },
                                                        onClick = {
                                                            regClass = className
                                                            regClassDropdownExpanded = false
                                                            regError = null
                                                        },
                                                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = regPin,
                                        onValueChange = {
                                            regPin = it
                                            regError = null
                                        },
                                        textStyle = fieldTextStyle,
                                        placeholder = {
                                            Text(
                                                "Set Security PIN (4-6 digits)",
                                                fontFamily = BodyFontFamily,
                                                color = LoginPastelColors.InkPlaceholder,
                                                fontSize = 14.sp
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = LoginPastelColors.AccentPurple
                                            )
                                        },
                                        trailingIcon = {
                                            IconButton(onClick = { regPinVisible = !regPinVisible }) {
                                                Icon(
                                                    imageVector = if (regPinVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                                    contentDescription = if (regPinVisible) "Hide PIN" else "Show PIN",
                                                    tint = LoginPastelColors.InkMuted
                                                )
                                            }
                                        },
                                        visualTransformation = if (regPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(50),
                                        colors = fieldColors,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                                    )

                                    OutlinedTextField(
                                        value = regConfirmPin,
                                        onValueChange = {
                                            regConfirmPin = it
                                            regError = null
                                        },
                                        textStyle = fieldTextStyle,
                                        placeholder = {
                                            Text(
                                                "Confirm Security PIN",
                                                fontFamily = BodyFontFamily,
                                                color = LoginPastelColors.InkPlaceholder,
                                                fontSize = 14.sp
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = LoginPastelColors.AccentPurple
                                            )
                                        },
                                        visualTransformation = if (regPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(50),
                                        colors = fieldColors,
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                                    )

                                    AnimatedVisibility(visible = regError != null) {
                                        regError?.let { err ->
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = LoginPastelColors.ErrorBg,
                                                border = BorderStroke(1.2.dp, LoginPastelColors.ErrorBorder),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Rounded.Error,
                                                        contentDescription = null,
                                                        tint = LoginPastelColors.ErrorInk,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Text(
                                                        text = err,
                                                        fontFamily = BodyFontFamily,
                                                        color = LoginPastelColors.ErrorInk,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            if (isRegistering) return@Button
                                            if (regName.isBlank() || regEmail.isBlank() || regPin.isBlank()) {
                                                regError = "Please fill in all required fields."
                                            } else if (regPin.trim().length < 4) {
                                                regError = "Security PIN must be at least 4 digits."
                                            } else if (regPin.trim() != regConfirmPin.trim()) {
                                                regError = "Security PINs do not match. Please re-enter."
                                            } else {
                                                isRegistering = true
                                                regError = null
                                                coroutineScope.launch {
                                                    val result = viewModel.registerStudentAsync(
                                                        regName,
                                                        regEmail,
                                                        regClass,
                                                        regPin
                                                    )
                                                    isRegistering = false
                                                    if (result is MainViewModel.UnifiedLoginResult.Error) {
                                                        regError = result.message
                                                    } else {
                                                        regError = null
                                                    }
                                                }
                                            }
                                        },
                                        enabled = !isRegistering,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(54.dp)
                                            .shadow(
                                                elevation = 10.dp,
                                                shape = RoundedCornerShape(50),
                                                ambientColor = Color(0xFF6344F5).copy(alpha = 0.42f),
                                                spotColor = Color(0xFF21B0FF).copy(alpha = 0.38f)
                                            )
                                            .testTag("register_student_button"),
                                        shape = RoundedCornerShape(50),
                                        contentPadding = PaddingValues(),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(LoginPastelColors.PrimaryCtaBrush)
                                                .border(
                                                    1.5.dp,
                                                    Color.White.copy(alpha = 0.65f),
                                                    RoundedCornerShape(50)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isRegistering) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(18.dp),
                                                        color = Color.White,
                                                        strokeWidth = 2.dp
                                                    )
                                                    Text(
                                                        text = "Creating Account...",
                                                        fontFamily = DisplayFontFamily,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White
                                                    )
                                                }
                                            } else {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        Icons.AutoMirrored.Rounded.Login,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Text(
                                                        text = "Create Student Account & Enter",
                                                        fontFamily = DisplayFontFamily,
                                                        fontSize = 14.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .clickable {
                                            authMode = AuthMode.SIGN_IN
                                            loginError = null
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Already have an account? ",
                                        fontFamily = BodyFontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = LoginPastelColors.InkDark
                                    )
                                    Text(
                                        text = "Sign In",
                                        fontFamily = BodyFontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = LoginPastelColors.AccentPurple
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        tint = LoginPastelColors.AccentPurple,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Full-bleed curved magenta-violet bottom banner wave
                LoginFooterWaveBanner()
            }
        }
    }
}
