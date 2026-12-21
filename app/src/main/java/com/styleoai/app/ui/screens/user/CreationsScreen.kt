package com.styleoai.app.ui.screens.user

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.styleoai.app.model.GenerationJob
import com.styleoai.app.model.JobStatus
import com.styleoai.app.ui.components.*
import com.styleoai.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreationsScreen(
    jobs: List<GenerationJob>,
    onOpenJob: (String) -> Unit,
    onDeleteJob: (String) -> Unit,
    onStartCreate: () -> Unit
) {
    val c = StyleoTheme.colors
    val context = LocalContext.current
    var filter by remember { mutableStateOf("All") }
    var sheetJob by remember { mutableStateOf<GenerationJob?>(null) }

    val now = remember(jobs.size) { System.currentTimeMillis() }
    val filtered = remember(jobs, filter, now) {
        when (filter) {
            "Today" -> jobs.filter { it.createdAt >= now - 86_400_000L }
            "This Week" -> jobs.filter { it.createdAt >= now - 7 * 86_400_000L }
            "Failed" -> jobs.filter { it.status == JobStatus.FAILED }
            else -> jobs
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            "My Creations",
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
            color = c.textPrimary
        )
        Text(
            "${jobs.size} total generations in your gallery",
            style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary
        )
        Spacer(Modifier.height(12.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("All", "Today", "This Week", "Failed")) { tab ->
                val selected = filter == tab
                FilterChip(
                    selected = selected,
                    onClick = { filter = tab },
                    label = { Text(tab, fontWeight = FontWeight.SemiBold) },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = c.primary,
                        selectedLabelColor = Color.White,
                        containerColor = c.card,
                        labelColor = c.textSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = c.border,
                        selectedBorderColor = c.primary
                    )
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Outlined.PhotoLibrary,
                title = "No creations yet",
                subtitle = "Generate your first AI photo using a prompt or trending template.",
                actionText = "Open AI Studio",
                onAction = onStartCreate
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 104.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { job ->
                    GlassCard(
                        onClick = { onOpenJob(job.id) },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("creation_card_${job.id}")
                    ) {
                        Box(modifier = Modifier.fillMaxWidth().height(210.dp)) {
                            StyleoImage(
                                uri = job.outputImageUri ?: job.inputImageUri,
                                contentDescription = job.templateName,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0x22000000), Color.Transparent, Color(0xE00C0918))
                                        )
                                    )
                            )
                            Box(modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
                                StatusBadge(
                                    text = if (job.isPreviewPlaceholder && job.status == JobStatus.COMPLETED) "PREVIEW" else job.status.label,
                                    color = when (job.status) {
                                        JobStatus.COMPLETED -> if (job.isPreviewPlaceholder) Color.White else SuccessEmerald
                                        JobStatus.FAILED -> ErrorCoral
                                        else -> WarningAmber
                                    },
                                    containerColor = Color(0xCC110D20)
                                )
                            }
                            IconButton(
                                onClick = { sheetJob = job },
                                modifier = Modifier.align(Alignment.TopEnd)
                            ) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "More actions", tint = Color.White)
                            }
                            Column(
                                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    job.templateName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${job.aspectRatio} · ${job.creditCost} cr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFD5CEE8)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    sheetJob?.let { job ->
        ModalBottomSheet(
            onDismissRequest = { sheetJob = null },
            containerColor = c.cardElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(job.templateName, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                Text("${job.generationType.label} · ${formatTimestamp(job.createdAt)}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).clickable {
                            saveImageToCacheWithFeedback(context, job.outputImageUri, job.templateName)
                            sheetJob = null
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = c.surfaceVariant,
                        border = BorderStroke(1.dp, c.border)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Outlined.Download, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Download", color = c.textPrimary)
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).clickable {
                            shareGeneratedImage(context, job.outputImageUri, job.templateName)
                            sheetJob = null
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = c.surfaceVariant,
                        border = BorderStroke(1.dp, c.border)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            Icon(Icons.Outlined.Share, contentDescription = null, tint = c.textPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share", color = c.textPrimary)
                        }
                    }
                }
                GradientButton(
                    text = "Open Details",
                    onClick = {
                        sheetJob = null
                        onOpenJob(job.id)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(
                    onClick = {
                        onDeleteJob(job.id)
                        sheetJob = null
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = c.error, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete Creation", color = c.error)
                }
            }
        }
    }
}
