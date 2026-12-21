package com.styleoai.app.ui.screens.auth

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.styleoai.app.R
import com.styleoai.app.data.remote.FirebaseBootstrap
import com.styleoai.app.ui.components.*
import com.styleoai.app.ui.theme.*
import com.styleoai.app.viewmodel.AuthFlowState

@Composable
fun LoginScreen(
    state: AuthFlowState,
    onContinueWithGoogle: () -> Unit
) {
    val c = StyleoTheme.colors
    val context = LocalContext.current
    val connectedProject = remember(context) { FirebaseBootstrap.projectId(context) }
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
        // Layered flowing purple waves at bottom matching StyleoAI visual identity
        WavyLoginBackdrop(modifier = Modifier.align(Alignment.BottomCenter))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(14.dp))
                StyleoBrandLogoMark(size = 76.dp)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.app_name),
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
                        .height(228.dp)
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

                Spacer(Modifier.height(24.dp))

                Text(
                    text = "Welcome Back!",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.login_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(Modifier.height(22.dp))

                if (state.error != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = c.errorContainer,
                        border = BorderStroke(1.dp, c.error.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Rounded.ErrorOutline,
                                contentDescription = "Sign-in error",
                                tint = c.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = state.error,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.error,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                } else if (state.infoMessage != null) {
                    FirebaseNoticeBanner(state.infoMessage)
                    Spacer(Modifier.height(12.dp))
                }

                // Modern Google Sign-In Button
                GoogleSignInActionButton(
                    text = stringResource(R.string.btn_continue_with_google),
                    loading = state.isLoading,
                    onClick = onContinueWithGoogle,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(16.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = c.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Role is verified automatically via server-issued credentials.",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textTertiary,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(12.dp))

                FirebaseNoticeBanner(
                    text = if (!connectedProject.isNullOrBlank()) {
                        stringResource(R.string.google_auth_notice_connected, connectedProject)
                    } else {
                        stringResource(R.string.google_auth_notice_unconfigured)
                    }
                )

                Spacer(Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { showPolicyDialog = "Privacy Policy" },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            stringResource(R.string.privacy_policy_title),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.primary
                        )
                    }
                    Text("&", style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
                    TextButton(
                        onClick = { showPolicyDialog = "Terms & Conditions" },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            stringResource(R.string.terms_title),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.primary
                        )
                    }
                }
                Spacer(Modifier.height(40.dp))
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
                        "StyleoAI uses your Google account profile (name, email, and avatar) to authenticate you and synchronize your credit wallet and creations. Uploaded photos use Android's zero-permission Photo Picker. You can permanently delete your account and data anytime from Profile & Settings."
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

@Composable
private fun GoogleSignInActionButton(
    text: String,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = StyleoTheme.colors
    val containerColor = if (c.isDark) c.cardElevated else Color.White
    val contentColor = if (c.isDark) c.textPrimary else Color(0xFF1F1B2E)

    Surface(
        modifier = modifier
            .height(56.dp)
            .shadow(
                elevation = if (c.isDark) 6.dp else 10.dp,
                shape = RoundedCornerShape(16.dp),
                ambientColor = BrandViolet.copy(alpha = 0.22f),
                spotColor = BrandViolet.copy(alpha = 0.22f)
            )
            .clip(RoundedCornerShape(16.dp))
            .testTag("google_sign_in_button")
            .clickable(
                enabled = !loading,
                role = Role.Button,
                onClick = onClick
            ),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(
            width = 1.4.dp,
            color = if (c.isDark) c.borderStrong else BrandViolet.copy(alpha = 0.24f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = c.primary,
                    strokeWidth = 2.4.dp
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.google_sign_in_loading),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = contentColor
                )
            } else {
                GoogleGMark(size = 22.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = contentColor
                )
            }
        }
    }
}

@Composable
private fun GoogleGMark(size: Dp) {
    Canvas(modifier = Modifier.size(size)) {
        val strokeWidth = this.size.minDimension * 0.22f
        val inset = strokeWidth / 2f
        val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
        val topLeft = Offset(inset, inset)
        val style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)

        // Google four-color G emblem
        drawArc(Color(0xFF4285F4), startAngle = -15f, sweepAngle = 60f, useCenter = false, topLeft = topLeft, size = arcSize, style = style)
        drawArc(Color(0xFF34A853), startAngle = 45f, sweepAngle = 100f, useCenter = false, topLeft = topLeft, size = arcSize, style = style)
        drawArc(Color(0xFFFBBC05), startAngle = 145f, sweepAngle = 70f, useCenter = false, topLeft = topLeft, size = arcSize, style = style)
        drawArc(Color(0xFFEA4335), startAngle = 215f, sweepAngle = 100f, useCenter = false, topLeft = topLeft, size = arcSize, style = style)

        val midY = this.size.height / 2f
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(this.size.width * 0.50f, midY),
            end = Offset(this.size.width - inset * 0.4f, midY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}
