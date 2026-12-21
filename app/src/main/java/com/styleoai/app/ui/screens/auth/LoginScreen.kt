package com.styleoai.app.ui.screens.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.styleoai.app.R
import com.styleoai.app.model.CountryCodeOption
import com.styleoai.app.model.SUPPORTED_COUNTRIES
import com.styleoai.app.ui.components.*
import com.styleoai.app.ui.theme.*
import com.styleoai.app.viewmodel.AuthFlowState

@Composable
fun LoginScreen(
    state: AuthFlowState,
    onCountryCodeChange: (CountryCodeOption) -> Unit,
    onPhoneChange: (String) -> Unit,
    onOtpChange: (String) -> Unit,
    onSendOtp: () -> Unit,
    onVerifyOtp: () -> Unit,
    onChangeNumber: () -> Unit,
    onResendOtp: () -> Unit
) {
    val c = StyleoTheme.colors
    var countryMenuExpanded by remember { mutableStateOf(false) }
    var showPolicyDialog by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (c.isDark) {
                        listOf(Color(0xFF1A1038), c.background, c.background)
                    } else {
                        listOf(Color(0xFFEDE7FE), Color(0xFFFAF8FF), c.surface)
                    }
                )
            )
    ) {
        // Layered flowing purple waves at bottom matching Reference Images 1 & 2
        WavyLoginBackdrop(modifier = Modifier.align(Alignment.BottomCenter))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedContent(targetState = state.otpSent, label = "auth_step") { isOtpStep ->
                if (!isOtpStep) {
                    // ---- PHONE LOGIN STEP ----
                    Column(
                        modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.height(14.dp))
                        StyleoBrandLogoMark(size = 76.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "StyleoAI",
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = c.textPrimary
                        )
                        Text(
                            text = "Create. Transform. Shine.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = c.primary
                        )

                        Spacer(Modifier.height(18.dp))

                        // Hero Portrait Showcase Card
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .height(220.dp)
                                .shadow(
                                    elevation = if (c.isDark) 8.dp else 14.dp,
                                    shape = RoundedCornerShape(28.dp),
                                    ambientColor = BrandViolet.copy(alpha = 0.28f),
                                    spotColor = BrandViolet.copy(alpha = 0.28f)
                                )
                                .clip(RoundedCornerShape(28.dp))
                                .border(2.dp, c.borderStrong.copy(alpha = 0.7f), RoundedCornerShape(28.dp))
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_hero_studio),
                                contentDescription = "StyleoAI portrait showcase",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(Color.Transparent, Color.Transparent, Color(0xCC120D24))
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = BrandViolet.copy(alpha = 0.9f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            "AI Studio Ready",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(22.dp))

                        Text(
                            text = "Welcome Back!",
                            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                            color = c.textPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Login to continue",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary
                        )

                        Spacer(Modifier.height(18.dp))

                        // Combined country code + mobile input row
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            borderColor = c.borderStrong
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box {
                                    Row(
                                        modifier = Modifier
                                            .testTag("country_code_selector")
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { countryMenuExpanded = true }
                                            .padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = state.countryCode.iso,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = c.primary,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(c.primaryContainer)
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                        Text(
                                            text = state.countryCode.dialCode,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = c.textPrimary
                                        )
                                        Icon(
                                            Icons.Rounded.ArrowDropDown,
                                            contentDescription = "Select country code",
                                            tint = c.textSecondary
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = countryMenuExpanded,
                                        onDismissRequest = { countryMenuExpanded = false },
                                        containerColor = c.cardElevated
                                    ) {
                                        SUPPORTED_COUNTRIES.forEach { option ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        "${option.iso}  ${option.name} (${option.dialCode})",
                                                        color = c.textPrimary
                                                    )
                                                },
                                                onClick = {
                                                    onCountryCodeChange(option)
                                                    countryMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(28.dp)
                                        .background(c.border)
                                )

                                OutlinedTextField(
                                    value = state.phoneNumber,
                                    onValueChange = onPhoneChange,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("phone_number_input"),
                                    placeholder = { Text("Enter Mobile Number", color = c.textTertiary) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = Color.Transparent,
                                        unfocusedBorderColor = Color.Transparent,
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        focusedTextColor = c.textPrimary,
                                        unfocusedTextColor = c.textPrimary,
                                        cursorColor = c.primary
                                    )
                                )
                            }
                        }

                        if (state.error != null) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = state.error,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.error,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        GradientButton(
                            text = "Send OTP",
                            trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                            onClick = onSendOtp,
                            loading = state.isLoading,
                            enabled = state.phoneNumber.length >= 7,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "send_otp_button"
                        )

                        Spacer(Modifier.height(14.dp))

                        Text(
                            text = "Role is resolved automatically from your account record.",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textTertiary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(10.dp))

                        val context = androidx.compose.ui.platform.LocalContext.current
                        val connectedProject = remember(context) { com.styleoai.app.data.remote.FirebaseBootstrap.projectId(context) }
                        FirebaseNoticeBanner(
                            text = if (!connectedProject.isNullOrBlank()) {
                                "Protected by Firebase Phone Auth & App Check ($connectedProject)."
                            } else {
                                "Firebase Phone Auth & App Check activate once google-services.json is connected."
                            }
                        )

                        Spacer(Modifier.height(12.dp))

                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = { showPolicyDialog = "Privacy Policy" },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Privacy Policy", style = MaterialTheme.typography.bodySmall, color = c.primary)
                            }
                            Text("&", style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
                            TextButton(
                                onClick = { showPolicyDialog = "Terms & Conditions" },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Terms & Conditions", style = MaterialTheme.typography.bodySmall, color = c.primary)
                            }
                        }
                        Spacer(Modifier.height(40.dp))
                    }
                } else {
                    // ---- 6-BOX OTP VERIFICATION STEP (matches Reference Image 2) ----
                    Column(
                        modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onChangeNumber,
                                modifier = Modifier.testTag("otp_back_button")
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = c.textPrimary
                                )
                            }
                            Text(
                                text = "Verify OTP",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = c.textPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.size(48.dp))
                        }

                        Spacer(Modifier.height(22.dp))

                        // Shield Checkmark Emblem
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(CircleShape)
                                .background(c.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(66.dp)
                                    .shadow(8.dp, RoundedCornerShape(20.dp), ambientColor = BrandViolet.copy(alpha = 0.4f))
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(BrandGradient),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = "OTP Security",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(22.dp))

                        Text(
                            text = "Enter OTP",
                            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                            color = c.textPrimary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "We have sent a 6 digit OTP\nto ${state.countryCode.dialCode} ${state.phoneNumber}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(26.dp))

                        // 6 Individual Digit Boxes powered by a single hidden BasicTextField
                        BasicTextField(
                            value = state.otpCode,
                            onValueChange = onOtpChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("otp_input"),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            cursorBrush = SolidColor(Color.Transparent),
                            decorationBox = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                                ) {
                                    repeat(6) { idx ->
                                        val char = state.otpCode.getOrNull(idx)?.toString() ?: ""
                                        val isActive = state.otpCode.length == idx
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(58.dp),
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (char.isNotEmpty()) c.primaryContainer.copy(alpha = 0.65f) else c.card,
                                            border = BorderStroke(
                                                width = if (isActive) 2.dp else 1.2.dp,
                                                color = when {
                                                    isActive -> c.primary
                                                    char.isNotEmpty() -> c.borderStrong
                                                    else -> c.border
                                                }
                                            )
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = char,
                                                    style = MaterialTheme.typography.headlineSmall.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = c.textPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        )

                        Spacer(Modifier.height(14.dp))

                        if (state.infoMessage != null) {
                            FirebaseNoticeBanner(state.infoMessage)
                            Spacer(Modifier.height(10.dp))
                        }
                        if (state.error != null) {
                            Text(
                                text = state.error,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.error,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(10.dp))
                        }

                        GradientButton(
                            text = "Verify OTP",
                            onClick = onVerifyOtp,
                            loading = state.isLoading,
                            enabled = state.otpCode.length == 6,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "verify_otp_button"
                        )

                        Spacer(Modifier.height(14.dp))

                        if (state.resendSeconds > 0) {
                            Text(
                                text = "Resend OTP in 00:${state.resendSeconds.toString().padStart(2, '0')}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = c.textSecondary
                            )
                        } else {
                            TextButton(
                                onClick = onResendOtp,
                                modifier = Modifier
                                    .testTag("resend_otp_button")
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Resend OTP", color = c.primary, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        TextButton(
                            onClick = onChangeNumber,
                            modifier = Modifier
                                .testTag("change_number_button")
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Change Number", color = c.primary, fontWeight = FontWeight.Medium)
                        }
                        Spacer(Modifier.height(60.dp))
                    }
                }
            }
        }
    }

    showPolicyDialog?.let { title ->
        AlertDialog(
            onDismissRequest = { showPolicyDialog = null },
            containerColor = c.cardElevated,
            title = { Text(title, color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (title == "Privacy Policy") {
                        "StyleoAI collects only your mobile number and creative assets required to generate photos and maintain your credit wallet. Uploaded photos use Android's zero-permission Photo Picker. You can permanently delete your account and data anytime from Profile & Settings."
                    } else {
                        "By using StyleoAI you agree not to generate abusive, illegal, or non-consensual imagery. Free trials with AutoPay disclose the authentication amount, renewal date, and cancellation rights before activation. All digital billing in Play Store distributions complies with Google Play Billing policies."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { showPolicyDialog = null }) {
                    Text("Close", color = c.primary, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}
