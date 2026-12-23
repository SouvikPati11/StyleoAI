package com.styleoai.app.ui.screens.user

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.styleoai.app.model.*
import com.styleoai.app.ui.components.*
import com.styleoai.app.ui.theme.*
import com.styleoai.app.util.ImageUploadValidator
import com.styleoai.app.util.ValidatedImageMeta
import com.styleoai.app.viewmodel.GeneratorDraft

@Composable
fun TemplateGenerationScreen(
    template: StyleTemplate,
    draft: GeneratorDraft,
    wallet: WalletSummary?,
    models: List<AiModelConfig>,
    isFavorite: Boolean,
    isAdminTestMode: Boolean = false,
    onToggleFavorite: (String) -> Unit,
    onUpdateDraft: ((GeneratorDraft) -> GeneratorDraft) -> Unit,
    onGenerate: () -> Unit,
    onOpenWallet: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = StyleoTheme.colors
    val context = LocalContext.current

    var photoError by remember(template.id) { mutableStateOf<String?>(null) }
    var photoMeta by remember(template.id) { mutableStateOf<ValidatedImageMeta?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            ImageUploadValidator.validateUri(context, uri).fold(
                onSuccess = { meta ->
                    photoError = null
                    photoMeta = meta
                    onUpdateDraft {
                        it.copy(
                            mode = GenerationType.IMAGE_TO_IMAGE,
                            inputImageUri = uri.toString()
                        )
                    }
                },
                onFailure = { err ->
                    photoError = err.message ?: "Invalid photo selected."
                }
            )
        }
    }

    val supportsImageToImage = template.generationType == GenerationType.IMAGE_TO_IMAGE ||
        template.generationType == GenerationType.BOTH
    val supportsBoth = template.generationType == GenerationType.BOTH
    val requiresUserPhoto = draft.mode == GenerationType.IMAGE_TO_IMAGE
    val modelConfig = models.firstOrNull { it.id == template.modelId }
    val availableCredits = wallet?.availableCredits ?: 0
    val hasEnoughCredits = availableCredits >= template.creditCost
    val hasValidPhoto = !draft.inputImageUri.isNullOrBlank()
    val canGenerate = hasEnoughCredits &&
        !draft.isSubmitting &&
        (!requiresUserPhoto || hasValidPhoto)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("template_screen_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = c.textPrimary
                )
            }
            Text(
                text = if (isAdminTestMode) "Test Template" else template.name,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isAdminTestMode) {
                    IconButton(
                        onClick = { onToggleFavorite(template.id) },
                        modifier = Modifier.testTag("template_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isFavorite) "Remove favorite" else "Add favorite",
                            tint = if (isFavorite) BrandPink else c.textSecondary
                        )
                    }
                }
                CreditPill(credits = availableCredits, onClick = onOpenWallet)
                Spacer(Modifier.width(4.dp))
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isAdminTestMode) {
                StatusBadge(
                    text = "ADMIN TEST MODE · Status: ${template.status.label}",
                    color = c.warning,
                    containerColor = c.warningContainer
                )
            }

            // Step 1: Template Preview Hero Image
            GlassCard(shape = RoundedCornerShape(24.dp), borderColor = c.borderStrong) {
                Box(modifier = Modifier.fillMaxWidth().height(256.dp)) {
                    StyleoImage(
                        uri = template.previewImageUri,
                        contentDescription = template.name,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0x33000000), Color.Transparent, Color(0xCC0D0A1B))
                                )
                            )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        if (template.trending) {
                            FlameTrendingBadge()
                        } else {
                            StatusBadge(
                                text = template.category,
                                color = Color.White,
                                containerColor = Color(0xCC161229)
                            )
                        }
                        StatusBadge(
                            text = "${template.creditCost} Credits",
                            color = Color.White,
                            containerColor = Color(0xCC5B21B6)
                        )
                    }
                    Column(
                        modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = template.name,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "Style Reference Example · ${template.aspectRatio} · ${template.resolution}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFE2DCF5)
                        )
                    }
                }
            }

            // Template Info & Style Specs
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = template.description.ifBlank { "Upload your photo to transform it with this curated StyleoAI look." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    StatusBadge(template.category, c.primary, c.primaryContainer)
                    StatusBadge(template.generationType.label, c.info, c.infoContainer)
                    StatusBadge("${template.aspectRatio} · ${template.resolution}", c.textSecondary, c.surfaceVariant)
                    if (modelConfig != null) {
                        StatusBadge(modelConfig.displayName, c.textSecondary, c.surfaceVariant)
                    }
                }
            }

            // Optional mode selector ONLY for templates supporting BOTH I2I and T2I
            if (supportsBoth) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.surfaceVariant)
                        .border(1.dp, c.border, RoundedCornerShape(14.dp))
                        .padding(4.dp)
                ) {
                    listOf(
                        GenerationType.IMAGE_TO_IMAGE to "Use My Photo",
                        GenerationType.TEXT_TO_IMAGE to "Prompt Only"
                    ).forEach { (mode, label) ->
                        val active = draft.mode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("template_mode_${mode.name}")
                                .clickable { onUpdateDraft { it.copy(mode = mode) } },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) c.primary else Color.Transparent
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (active) Color.White else c.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Step 2: Example / Style Preview vs User Photo guidance
            if (!template.referenceImageUri.isNullOrBlank()) {
                GlassCard(shape = RoundedCornerShape(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StyleoImage(
                            uri = template.referenceImageUri,
                            contentDescription = "Template style reference",
                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp))
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Expected Result Style",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = c.textPrimary
                            )
                            Text(
                                text = "Your uploaded photo is used as the source subject and styled to match this look.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary
                            )
                        }
                    }
                }
            }

            // Step 3: User Source Photo Upload
            if (supportsImageToImage && requiresUserPhoto) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Upload Your Photo",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = c.textPrimary
                        )
                        StatusBadge("Required", c.primary, c.primaryContainer)
                    }

                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("template_upload_photo_card"),
                        borderColor = when {
                            photoError != null -> c.error
                            hasValidPhoto -> c.primary
                            else -> c.borderStrong
                        },
                        onClick = {
                            if (!hasValidPhoto) {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        }
                    ) {
                        if (hasValidPhoto) {
                            Column {
                                Box(modifier = Modifier.fillMaxWidth().height(230.dp)) {
                                    StyleoImage(
                                        uri = draft.inputImageUri,
                                        contentDescription = "Selected source photo",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(10.dp)
                                    ) {
                                        StatusBadge(
                                            text = buildString {
                                                append("Source Photo")
                                                photoMeta?.let {
                                                    append(" · ")
                                                    append(ImageUploadValidator.formatSize(it.sizeBytes))
                                                }
                                            },
                                            color = Color.White,
                                            containerColor = Color(0xCC110D20)
                                        )
                                    }
                                    FilledTonalIconButton(
                                        onClick = {
                                            photoMeta = null
                                            photoError = null
                                            onUpdateDraft { it.copy(inputImageUri = null) }
                                        },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                            .testTag("template_remove_photo_button")
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove photo")
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("template_replace_photo_button"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Outlined.Cached, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Replace")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            photoMeta = null
                                            photoError = null
                                            onUpdateDraft { it.copy(inputImageUri = null) }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("template_clear_photo_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, c.error.copy(alpha = 0.5f))
                                    ) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = c.error, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Remove", color = c.error)
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(c.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AddPhotoAlternate,
                                        contentDescription = "Upload photo",
                                        tint = c.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Text(
                                    text = "Upload Photo",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = c.textPrimary
                                )
                                Text(
                                    text = "JPEG, PNG, or WebP up to 10 MB. Uses Android Photo Picker (no storage permission needed).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary
                                )
                                Spacer(Modifier.height(4.dp))
                                OutlinedButton(
                                    onClick = {
                                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("template_upload_photo_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Choose from Gallery")
                                }
                            }
                        }
                    }

                    if (photoError != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = c.errorContainer,
                            border = BorderStroke(1.dp, c.error.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = c.error, modifier = Modifier.size(18.dp))
                                Text(photoError!!, style = MaterialTheme.typography.bodySmall, color = c.error)
                            }
                        }
                    }
                }
            }

            // Optional Refinement Instruction (never required!)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Optional Refinement",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary
                )
                OutlinedTextField(
                    value = draft.userInstruction,
                    onValueChange = { value ->
                        onUpdateDraft { it.copy(userInstruction = value.take(500)) }
                    },
                    placeholder = {
                        Text(
                            "Leave blank to apply this template's exact style, or add a small tweak (e.g., softer lighting)...",
                            color = c.textTertiary
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(16.dp),
                    colors = styleoTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("template_optional_instruction_input")
                )
            }

            // Admin test-only preview of prompt (never shown to regular users!)
            if (isAdminTestMode) {
                GlassCard(borderColor = c.warning.copy(alpha = 0.4f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Stored AI Instructions (Admin Only)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = c.warning)
                        Text(template.prompt, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        if (template.negativePrompt.isNotBlank()) {
                            Text("Negative: ${template.negativePrompt}", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
                        }
                    }
                }
            }

            if (draft.isSubmitting) {
                GlassCard {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        PulsingStudioLoader("Preparing template transformation…")
                    }
                }
            }

            if (draft.error != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = c.errorContainer,
                    border = BorderStroke(1.dp, c.error.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = c.error, modifier = Modifier.size(18.dp))
                            Text(draft.error, style = MaterialTheme.typography.bodySmall, color = c.error)
                        }
                        if (canGenerate) {
                            TextButton(onClick = onGenerate, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text("Retry", color = c.error, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Sticky Bottom Generate Action Bar
        Surface(
            color = c.surface,
            border = BorderStroke(1.dp, c.border.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GradientButton(
                    text = when {
                        draft.isSubmitting -> "Generating…"
                        requiresUserPhoto && !hasValidPhoto -> "Upload a Photo to Generate"
                        !hasEnoughCredits -> "Need ${template.creditCost} Credits"
                        requiresUserPhoto -> "Generate with My Photo (${template.creditCost} cr)"
                        else -> "Generate (${template.creditCost} cr)"
                    },
                    trailingIcon = Icons.Rounded.AutoAwesome,
                    onClick = {
                        if (!hasEnoughCredits) onOpenWallet()
                        else if (requiresUserPhoto && !hasValidPhoto) {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        } else {
                            onGenerate()
                        }
                    },
                    loading = draft.isSubmitting,
                    enabled = !draft.isSubmitting,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "template_generate_submit_button"
                )
                if (!hasEnoughCredits) {
                    Text(
                        text = "Tap above to recharge your wallet (Available: $availableCredits cr).",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.warning
                    )
                }
            }
        }
    }
}
