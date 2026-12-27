package com.styleoai.app.ui.screens.user

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.styleoai.app.model.*
import com.styleoai.app.ui.components.*
import com.styleoai.app.ui.theme.*
import com.styleoai.app.viewmodel.GeneratorDraft

private val EXAMPLE_PROMPTS = listOf(
    "A beautiful portrait with soft flowers & golden sunlight",
    "Dramatic rain-lit neon portrait on a Tokyo rooftop",
    "Minimalist luxury magazine headshot with rim light",
    "Golden-hour desert fashion editorial at sunset"
)

@Composable
fun CreateScreen(
    draft: GeneratorDraft,
    wallet: WalletSummary?,
    templates: List<StyleTemplate>,
    models: List<AiModelConfig>,
    settings: AppSettings,
    onUpdateDraft: ((GeneratorDraft) -> GeneratorDraft) -> Unit,
    onSubmit: () -> Unit,
    onOpenWallet: () -> Unit
) {
    val c = StyleoTheme.colors
    // Zero-permission Android Photo Picker (Google Play compliant!)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUpdateDraft { it.copy(inputImageUri = uri.toString()) }
        }
    }

    val selectedTemplate = templates.firstOrNull { it.id == draft.selectedTemplateId }
    val enabledModels = models.filter {
        it.enabled && if (draft.mode == GenerationType.IMAGE_TO_IMAGE) it.supportsI2i else it.supportsT2i
    }
    val selectedModel = enabledModels.firstOrNull { it.id == draft.selectedModelId }
        ?: enabledModels.firstOrNull {
            if (draft.mode == GenerationType.IMAGE_TO_IMAGE) it.defaultForI2i else it.defaultForT2i
        }
        ?: enabledModels.firstOrNull()
    val resMultiplier = OutputResolution.entries.firstOrNull { it.code == draft.resolution }?.multiplier ?: 1
    val estimatedCost = selectedTemplate?.creditCost ?: ((selectedModel?.creditCost ?: 2) * resMultiplier)
    val availableCredits = wallet?.availableCredits ?: 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "AI Generator",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                color = c.textPrimary
            )
            CreditPill(credits = availableCredits, onClick = onOpenWallet)
        }

        // Segmented Toggle: Text to Image | Image to Image
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.surfaceVariant)
                .border(1.dp, c.border, RoundedCornerShape(16.dp))
                .padding(4.dp)
        ) {
            listOf(GenerationType.TEXT_TO_IMAGE, GenerationType.IMAGE_TO_IMAGE).forEach { mode ->
                val active = draft.mode == mode
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("mode_${mode.name}")
                        .clickable { onUpdateDraft { it.copy(mode = mode) } },
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) c.primary else Color.Transparent
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (mode == GenerationType.TEXT_TO_IMAGE) "Text to Image" else "Image to Image",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (active) Color.White else c.textSecondary
                        )
                    }
                }
            }
        }

        // Prompt Box (custom creation only; templates use Photo Upload directly)
        if (selectedTemplate == null) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft.prompt,
                    onValueChange = { value ->
                        onUpdateDraft { it.copy(prompt = value) }
                    },
                    placeholder = {
                        Text(
                            "Enter your prompt...\n(e.g. a dramatic Cyberpunk portrait in neon rain)",
                            color = c.textTertiary
                        )
                    },
                    trailingIcon = {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = "Prompt enhancer",
                            tint = c.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(18.dp),
                    colors = styleoTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("prompt_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(EXAMPLE_PROMPTS) { sample ->
                        AssistChip(
                            onClick = { onUpdateDraft { it.copy(prompt = sample) } },
                            label = { Text(sample.take(26) + "…", maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        } else {
            GlassCard(shape = RoundedCornerShape(16.dp), borderColor = c.primary.copy(alpha = 0.5f)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StyleoImage(
                        uri = selectedTemplate.previewImageUri,
                        contentDescription = selectedTemplate.name,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            selectedTemplate.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.textPrimary
                        )
                        Text(
                            "${selectedTemplate.category} · ${selectedTemplate.aspectRatio} · ${selectedTemplate.resolution} · Photo Upload",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                    }
                }
            }
        }

        // Source Photo Upload (Image-to-Image)
        if (draft.mode == GenerationType.IMAGE_TO_IMAGE) {
            Text("Source Photograph", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("upload_photo_card"),
                borderColor = if (draft.inputImageUri != null) c.primary else c.borderStrong,
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
            ) {
                if (draft.inputImageUri != null) {
                    Box(modifier = Modifier.fillMaxWidth().height(196.dp)) {
                        StyleoImage(
                            uri = draft.inputImageUri,
                            contentDescription = "Uploaded source photo",
                            modifier = Modifier.fillMaxSize()
                        )
                        FilledTonalIconButton(
                            onClick = { onUpdateDraft { it.copy(inputImageUri = null) } },
                            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove photo")
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(c.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, tint = c.primary, modifier = Modifier.size(26.dp))
                        }
                        Text("Tap to upload photo", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                        Text("Uses zero-permission Android Photo Picker", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                }
            }
        }

        // Horizontal Select Style Thumbnail Cards matching Ref 1 & Ref 2
        if (templates.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Select Style",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = c.textPrimary
                    )
                    if (selectedTemplate != null) {
                        TextButton(
                            onClick = { onUpdateDraft { it.copy(selectedTemplateId = null) } },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Clear", color = c.primary)
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(templates, key = { it.id }) { tpl ->
                        val isSelected = draft.selectedTemplateId == tpl.id
                        Column(
                            modifier = Modifier
                                .width(84.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onUpdateDraft {
                                        it.copy(
                                            selectedTemplateId = if (isSelected) null else tpl.id,
                                            mode = if (isSelected) it.mode else GenerationType.IMAGE_TO_IMAGE,
                                            userInstruction = "",
                                            aspectRatio = tpl.aspectRatio,
                                            resolution = tpl.resolution,
                                            selectedModelId = tpl.modelId
                                        )
                                    }
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(78.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) c.primary else c.border,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                            ) {
                                StyleoImage(
                                    uri = tpl.previewImageUri,
                                    contentDescription = tpl.name,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(20.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(c.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                            Text(
                                text = tpl.name,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isSelected) c.primary else c.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Aspect Ratio Square Chips matching Ref 1 & Ref 2
        if (selectedTemplate == null) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Aspect Ratio", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AspectRatioOption.entries.forEach { opt ->
                        val active = draft.aspectRatio == opt.code
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable { onUpdateDraft { it.copy(aspectRatio = opt.code) } },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) c.primaryContainer else c.card,
                            border = BorderStroke(if (active) 1.8.dp else 1.dp, if (active) c.primary else c.border)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = opt.code,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (active) c.onPrimaryContainer else c.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Output Resolution", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutputResolution.entries.forEach { res ->
                        val active = draft.resolution == res.code
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable { onUpdateDraft { it.copy(resolution = res.code) } },
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) c.primary else c.card,
                            border = BorderStroke(1.dp, if (active) c.primary else c.border)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = res.code,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (active) Color.White else c.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            if (settings.allowUserModelSelection && enabledModels.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AI Model", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                    enabledModels.forEach { model ->
                        val chosen = selectedModel?.id == model.id
                        GlassCard(
                            borderColor = if (chosen) c.primary else c.border,
                            backgroundColor = if (chosen) c.primaryContainer.copy(alpha = if (c.isDark) 0.45f else 0.55f) else c.card,
                            onClick = { onUpdateDraft { it.copy(selectedModelId = model.id) } },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(model.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                                    Text("${model.tier} · ${model.providerName}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                }
                                StatusBadge("${model.creditCost} cr", c.warning, c.warningContainer)
                            }
                        }
                    }
                }
            }
        }

        // Estimated Cost Preview + Generate CTA
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Estimated Cost: ", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            Text(
                "$estimatedCost Credits",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = c.primary
            )
        }

        if (draft.error != null) {
            Text(draft.error, style = MaterialTheme.typography.bodySmall, color = c.error)
        }

        GradientButton(
            text = "Generate",
            trailingIcon = Icons.Rounded.AutoAwesome,
            onClick = onSubmit,
            loading = draft.isSubmitting,
            enabled = availableCredits >= estimatedCost && !draft.isSubmitting,
            modifier = Modifier.fillMaxWidth(),
            testTag = "generate_submit_button"
        )

        if (availableCredits < estimatedCost) {
            TextButton(
                onClick = onOpenWallet,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("Need more credits? Recharge Wallet", color = c.primary, fontWeight = FontWeight.SemiBold)
            }
        }

        if (com.styleoai.app.BuildConfig.ENABLE_SANDBOX_MODE || !com.styleoai.app.data.remote.StyleoApiClient.isConfigured()) {
            FirebaseNoticeBanner(
                text = if (com.styleoai.app.BuildConfig.ENABLE_SANDBOX_MODE) {
                    "Preview mode: outputs are clearly labeled previews until live generation is enabled."
                } else {
                    "Backend URL not configured yet. Deploy the StyleoAI backend and set STYLEO_API_BASE_URL for live Gemini image generation."
                }
            )
        }
    }
}
