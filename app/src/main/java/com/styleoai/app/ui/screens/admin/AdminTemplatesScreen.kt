package com.styleoai.app.ui.screens.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.styleoai.app.model.*
import com.styleoai.app.ui.components.*
import com.styleoai.app.ui.theme.*
import kotlinx.coroutines.flow.Flow

@Composable
fun AdminTemplatesScreen(
    templates: List<StyleTemplate>,
    categories: List<TemplateCategory>,
    models: List<AiModelConfig>,
    observeVersions: (String) -> Flow<List<TemplateVersionRecord>>,
    onSaveTemplate: (
        existingId: String?, name: String, description: String, category: String,
        previewImageUri: String, referenceImageUri: String?, generationType: GenerationType,
        prompt: String, negativePrompt: String, modelId: String, creditCost: Int,
        aspectRatio: String, resolution: String, trending: Boolean, status: TemplateStatus,
        sortOrder: Int, onDone: () -> Unit
    ) -> Unit,
    onSetStatus: (String, TemplateStatus) -> Unit,
    onToggleTrending: (String) -> Unit,
    onDelete: (String) -> Unit,
    onTestGenerate: (StyleTemplate) -> Unit
) {
    val c = StyleoTheme.colors
    var filter by remember { mutableStateOf("All") }
    var editing by remember { mutableStateOf<StyleTemplate?>(null) }
    var creatingNew by remember { mutableStateOf(false) }
    var versionsTarget by remember { mutableStateOf<StyleTemplate?>(null) }

    val filtered = remember(templates, filter) {
        when (filter) {
            "Published" -> templates.filter { it.status == TemplateStatus.PUBLISHED }
            "Draft" -> templates.filter { it.status == TemplateStatus.DRAFT }
            "Unpublished" -> templates.filter { it.status == TemplateStatus.UNPUBLISHED }
            "Trending" -> templates.filter { it.trending }
            else -> templates
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Templates",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary
                )
                Text(
                    "Draft → Test → Preview → Publish",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
            }
            Surface(
                onClick = { creatingNew = true },
                shape = RoundedCornerShape(14.dp),
                color = c.primary,
                modifier = Modifier.heightIn(min = 48.dp).testTag("admin_add_template_fab")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text("Add Template", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = Color.White)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("All", "Published", "Draft", "Unpublished", "Trending")) { tab ->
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

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            items(filtered, key = { it.id }) { tpl ->
                GlassCard(shape = RoundedCornerShape(20.dp)) {
                    Column {
                        // Big Preview Banner matching Ref 1 & Ref 2 Admin Templates
                        Box(modifier = Modifier.fillMaxWidth().height(160.dp)) {
                            StyleoImage(
                                uri = tpl.previewImageUri,
                                contentDescription = tpl.name,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0x33000000), Color.Transparent, Color(0xD90E0A1D))
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                if (tpl.trending) FlameTrendingBadge() else Spacer(Modifier.width(1.dp))
                                StatusBadge(
                                    text = tpl.status.label,
                                    color = when (tpl.status) {
                                        TemplateStatus.PUBLISHED -> Color.White
                                        TemplateStatus.DRAFT -> Color(0xFFFEF3C7)
                                        TemplateStatus.UNPUBLISHED -> Color(0xFFE5E7EB)
                                    },
                                    containerColor = when (tpl.status) {
                                        TemplateStatus.PUBLISHED -> SuccessEmerald
                                        TemplateStatus.DRAFT -> Color(0xCC92400E)
                                        TemplateStatus.UNPUBLISHED -> Color(0xCC374151)
                                    }
                                )
                            }
                            Column(
                                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    tpl.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${tpl.category} · v${tpl.version} · ${tpl.creditCost} Credits · ${tpl.usageCount} uses",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE2DCF5)
                                )
                            }
                        }

                        // Action Bar
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    onClick = { editing = tpl },
                                    shape = RoundedCornerShape(12.dp),
                                    color = c.primaryContainer,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                        Icon(Icons.Outlined.Edit, contentDescription = null, tint = c.primary, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = c.onPrimaryContainer)
                                    }
                                }
                                Surface(
                                    onClick = { onTestGenerate(tpl) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = c.infoContainer,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = c.info, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(2.dp))
                                        Text("Test", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = c.info)
                                    }
                                }
                                Surface(
                                    onClick = {
                                        onSetStatus(
                                            tpl.id,
                                            if (tpl.status == TemplateStatus.PUBLISHED) TemplateStatus.UNPUBLISHED else TemplateStatus.PUBLISHED
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (tpl.status == TemplateStatus.PUBLISHED) c.warningContainer else c.successContainer,
                                    modifier = Modifier.weight(1.1f).heightIn(min = 48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            if (tpl.status == TemplateStatus.PUBLISHED) "Unpublish" else "Publish",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (tpl.status == TemplateStatus.PUBLISHED) c.warning else c.success
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IconButton(onClick = { onToggleTrending(tpl.id) }) {
                                        Icon(
                                            if (tpl.trending) Icons.Rounded.LocalFireDepartment else Icons.Outlined.LocalFireDepartment,
                                            contentDescription = "Toggle trending",
                                            tint = if (tpl.trending) BrandFlame else c.textTertiary
                                        )
                                    }
                                    IconButton(onClick = { versionsTarget = tpl }) {
                                        Icon(Icons.Outlined.History, contentDescription = "Version history", tint = c.textSecondary)
                                    }
                                }
                                IconButton(onClick = { onDelete(tpl.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = c.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (creatingNew || editing != null) {
        TemplateEditorDialog(
            initial = editing,
            categories = categories,
            models = models,
            onDismiss = { creatingNew = false; editing = null },
            onSave = { name, desc, cat, prevUri, refUri, genType, prompt, neg, modelId, cost, ratio, res, trending, status, order ->
                onSaveTemplate(
                    editing?.id, name, desc, cat, prevUri, refUri, genType, prompt, neg,
                    modelId, cost, ratio, res, trending, status, order
                ) {
                    creatingNew = false
                    editing = null
                }
            }
        )
    }

    versionsTarget?.let { tpl ->
        val versions by observeVersions(tpl.id).collectAsStateWithLifecycle(initialValue = emptyList())
        AlertDialog(
            onDismissRequest = { versionsTarget = null },
            containerColor = c.cardElevated,
            title = { Text("${tpl.name} Versions", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    versions.forEach { v ->
                        GlassCard {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("v${v.version} · ${v.modelId} · ${v.creditCost} cr", style = MaterialTheme.typography.titleSmall, color = c.primary)
                                Text(v.prompt, style = MaterialTheme.typography.bodySmall, color = c.textSecondary, maxLines = 2)
                                Text("${formatTimestamp(v.savedAt)} by ${v.savedBy}", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { versionsTarget = null }) { Text("Close", color = c.primary) }
            }
        )
    }
}

@Composable
private fun TemplateEditorDialog(
    initial: StyleTemplate?,
    categories: List<TemplateCategory>,
    models: List<AiModelConfig>,
    onDismiss: () -> Unit,
    onSave: (
        name: String, description: String, category: String, previewUri: String,
        referenceUri: String?, genType: GenerationType, prompt: String, negPrompt: String,
        modelId: String, cost: Int, ratio: String, res: String, trending: Boolean,
        status: TemplateStatus, sortOrder: Int
    ) -> Unit
) {
    val c = StyleoTheme.colors
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: (categories.firstOrNull()?.name ?: "Cyberpunk")) }
    var previewUri by remember { mutableStateOf(initial?.previewImageUri ?: "res://img_tpl_cyberpunk") }
    var refUri by remember { mutableStateOf(initial?.referenceImageUri) }
    var genType by remember { mutableStateOf(initial?.generationType ?: GenerationType.BOTH) }
    var prompt by remember { mutableStateOf(initial?.prompt ?: "") }
    var negPrompt by remember { mutableStateOf(initial?.negativePrompt ?: "") }
    var modelId by remember { mutableStateOf(initial?.modelId ?: (models.firstOrNull()?.id ?: "model_studio_fast")) }
    var costText by remember { mutableStateOf((initial?.creditCost ?: 3).toString()) }
    var ratio by remember { mutableStateOf(initial?.aspectRatio ?: "3:4") }
    var res by remember { mutableStateOf(initial?.resolution ?: "2K") }
    var trending by remember { mutableStateOf(initial?.trending ?: false) }
    var status by remember { mutableStateOf(initial?.status ?: TemplateStatus.DRAFT) }
    var sortOrderText by remember { mutableStateOf((initial?.sortOrder ?: 10).toString()) }

    val previewPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) previewUri = uri.toString()
    }
    val refPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) refUri = uri.toString()
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.9f),
            shape = RoundedCornerShape(24.dp),
            color = c.card,
            border = BorderStroke(1.dp, c.borderStrong)
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    if (initial == null) "Create Template" else "Edit Template (v${initial.version + 1})",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary
                )
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Template Name") }, colors = styleoTextFieldColors(), modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, colors = styleoTextFieldColors(), modifier = Modifier.fillMaxWidth(), maxLines = 2)
                Text("Category", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                val categoryOptions = remember(categories, category) {
                    (categories.map { it.name } + listOf(category)).filter { it.isNotBlank() }.distinct()
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categoryOptions) { catOption ->
                        FilterChip(
                            selected = category.equals(catOption, ignoreCase = true),
                            onClick = { category = catOption },
                            label = { Text(catOption) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = costText, onValueChange = { costText = it.filter(Char::isDigit) }, label = { Text("Credits") }, colors = styleoTextFieldColors(), modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = sortOrderText, onValueChange = { sortOrderText = it.filter(Char::isDigit) }, label = { Text("Order") }, colors = styleoTextFieldColors(), modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                Text("Aspect Ratio & Resolution", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AspectRatioOption.entries) { opt ->
                        FilterChip(selected = ratio == opt.code, onClick = { ratio = opt.code }, label = { Text(opt.code) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(OutputResolution.entries) { opt ->
                        FilterChip(selected = res == opt.code, onClick = { res = opt.code }, label = { Text(opt.code) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                Text("Media Assets (Uploaded Separately)", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { previewPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text("Gallery Preview", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = { refPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text(if (refUri == null) "AI Ref (Opt)" else "Ref Attached", style = MaterialTheme.typography.labelSmall, color = c.primary)
                    }
                }
                Text("Generation Type", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GenerationType.entries.forEach { t ->
                        FilterChip(selected = genType == t, onClick = { genType = t }, label = { Text(t.label, style = MaterialTheme.typography.labelSmall) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                OutlinedTextField(value = prompt, onValueChange = { prompt = it }, label = { Text("AI Prompt (Server-side only)") }, colors = styleoTextFieldColors(), modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(value = negPrompt, onValueChange = { negPrompt = it }, label = { Text("Negative Prompt (Optional)") }, colors = styleoTextFieldColors(), modifier = Modifier.fillMaxWidth(), singleLine = true)
                Text("Model", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(models) { m ->
                        FilterChip(selected = modelId == m.id, onClick = { modelId = m.id }, label = { Text(m.displayName) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    item {
                        FilterChip(selected = trending, onClick = { trending = !trending }, label = { Text("Trending") }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                    items(listOf(TemplateStatus.DRAFT, TemplateStatus.PUBLISHED, TemplateStatus.UNPUBLISHED)) { st ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st.label) }, modifier = Modifier.heightIn(min = 48.dp))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Text("Cancel", color = c.textSecondary)
                    }
                    GradientButton(
                        text = when (status) {
                            TemplateStatus.PUBLISHED -> "Save & Publish"
                            TemplateStatus.UNPUBLISHED -> "Save Unpublished"
                            TemplateStatus.DRAFT -> "Save Draft"
                        },
                        onClick = {
                            onSave(
                                name, description, category, previewUri, refUri, genType, prompt, negPrompt,
                                modelId, costText.toIntOrNull() ?: 3, ratio, res, trending, status, sortOrderText.toIntOrNull() ?: 10
                            )
                        },
                        modifier = Modifier.weight(1.3f)
                    )
                }
            }
        }
    }
}
