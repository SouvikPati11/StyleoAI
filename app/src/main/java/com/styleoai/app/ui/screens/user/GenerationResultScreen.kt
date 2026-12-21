package com.styleoai.app.ui.screens.user

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.styleoai.app.model.GenerationJob
import com.styleoai.app.model.JobStatus
import com.styleoai.app.ui.components.*
import com.styleoai.app.ui.theme.*

@Composable
fun GenerationResultScreen(
    job: GenerationJob?,
    onBack: () -> Unit,
    onGenerateAgain: (GenerationJob) -> Unit,
    onDelete: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val c = StyleoTheme.colors
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("result_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = c.textPrimary)
            }
            Text(
                "Result",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = c.textPrimary
            )
            if (job != null) {
                IconButton(onClick = { confirmDelete = true }, modifier = Modifier.testTag("result_delete_button")) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete creation", tint = c.error)
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }
        }

        if (job == null) {
            EmptyStatePanel(
                icon = Icons.Outlined.AutoAwesome,
                title = "No generation selected",
                subtitle = "Start a new creation or choose one from your history.",
                actionText = "Back",
                onAction = onBack
            )
            return@Column
        }

        // Main large rounded preview matching Ref 1 & Ref 2
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            borderColor = c.borderStrong
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(410.dp)
                    .background(c.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                when (job.status) {
                    JobStatus.QUEUED, JobStatus.PROCESSING -> {
                        PulsingStudioLoader(
                            label = if (job.status == JobStatus.QUEUED) "Queued in studio pipeline…"
                            else "Rendering your ${job.resolution} creation…"
                        )
                    }
                    JobStatus.COMPLETED -> {
                        StyleoImage(
                            uri = job.outputImageUri,
                            contentDescription = job.templateName,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(modifier = Modifier.align(Alignment.TopStart).padding(12.dp)) {
                            StatusBadge(
                                text = if (job.isPreviewPlaceholder) "PREVIEW OUTPUT" else "COMPLETED",
                                color = if (job.isPreviewPlaceholder) Color.White else SuccessEmerald,
                                containerColor = Color(0xCC110D20)
                            )
                        }
                    }
                    JobStatus.FAILED, JobStatus.CANCELLED -> {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = c.error, modifier = Modifier.size(44.dp))
                            Text("Generation Failed", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                            Text(
                                job.errorMessage ?: "Credits were released back to your wallet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // Side-by-side Download & Share buttons matching Ref 1 & Ref 2
        if (job.status == JobStatus.COMPLETED) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("result_download_button")
                        .clickable { saveImageToCacheWithFeedback(context, job.outputImageUri, job.templateName) },
                    shape = RoundedCornerShape(14.dp),
                    color = c.card,
                    border = BorderStroke(1.dp, c.borderStrong)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Download", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("result_share_button")
                        .clickable { shareGeneratedImage(context, job.outputImageUri, job.templateName) },
                    shape = RoundedCornerShape(14.dp),
                    color = c.card,
                    border = BorderStroke(1.dp, c.borderStrong)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                    }
                }
            }
        }

        GradientButton(
            text = "Generate Again",
            icon = Icons.Rounded.Refresh,
            onClick = { onGenerateAgain(job) },
            modifier = Modifier.fillMaxWidth(),
            testTag = "result_generate_again_button"
        )

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("result_view_gallery_button")
                .clickable(onClick = onBack),
            shape = RoundedCornerShape(14.dp),
            color = c.surfaceVariant,
            border = BorderStroke(1.dp, c.border)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Outlined.Collections, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("View in Gallery", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
            }
        }

        if (job.isPreviewPlaceholder) {
            FirebaseNoticeBanner(
                text = "Live AI generation requires Firebase AI Logic. Showing clearly labeled sample preview output."
            )
        }

        // Metadata
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Job Details", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                MetaRow("Style / Template", job.templateName)
                if (job.templateVersion > 0) MetaRow("Template Version", "v${job.templateVersion}")
                MetaRow("Type", job.generationType.label)
                MetaRow("Status", job.status.label)
                MetaRow("Format", "${job.aspectRatio} · ${job.resolution}")
                MetaRow("Model", job.modelId)
                MetaRow("Credits Charged", "${job.creditCost} cr")
                MetaRow("Created", formatTimestamp(job.createdAt))
                HorizontalDivider(color = c.border)
                Text("Prompt", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
                Text(job.prompt, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
        }
    }

    if (confirmDelete && job != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = c.cardElevated,
            title = { Text("Delete Creation?", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("This removes the image from your creation history.", color = c.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete(job.id)
                    onBack()
                }) { Text("Delete", color = c.error, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = c.textSecondary) }
            }
        )
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    val c = StyleoTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
        Text(value, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
    }
}
