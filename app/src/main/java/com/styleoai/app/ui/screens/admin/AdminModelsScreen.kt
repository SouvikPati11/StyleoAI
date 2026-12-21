package com.styleoai.app.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.styleoai.app.model.AiModelConfig
import com.styleoai.app.ui.components.*
import com.styleoai.app.ui.theme.*

@Composable
fun AdminModelsScreen(
    models: List<AiModelConfig>,
    onUpdateModel: (AiModelConfig) -> Unit
) {
    val c = StyleoTheme.colors
    var editing by remember { mutableStateOf<AiModelConfig?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(c.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "AI Model Management",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary
                )
                Text(
                    "Configure supported backend adapters, credit pricing, defaults, and fallbacks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
            }
        }

        item {
            FirebaseNoticeBanner("Only implemented provider adapters can be enabled. API keys remain strictly server-side in Google Secret Manager / Firebase AI Logic.")
        }

        items(models, key = { it.id }) { model ->
            GlassCard(borderColor = if (model.enabled) c.borderStrong else c.border) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(model.displayName, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                            Text("${model.providerName} · ${model.adapterKey}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                        }
                        Switch(
                            checked = model.enabled,
                            onCheckedChange = { onUpdateModel(model.copy(enabled = it)) }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusBadge(model.tier, c.primary, c.primaryContainer)
                        if (model.defaultForT2i) StatusBadge("DEFAULT T2I", c.info, c.infoContainer)
                        if (model.defaultForI2i) StatusBadge("DEFAULT I2I", c.success, c.successContainer)
                        StatusBadge(model.healthStatus, c.warning, c.warningContainer)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Credit Cost: ${model.creditCost} cr", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = c.warning)
                        Text("Est. API: ${formatInr(model.estimatedCostPerGenInr)}/gen", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = BrandPink)
                    }
                    Text("Calls: ${model.totalCalls} · Errors: ${model.failedCalls} · Fallback: ${model.fallbackModelId ?: "None"}", style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
                    Text("Ratios: ${model.supportedRatios} · Resolutions: ${model.supportedResolutions}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onUpdateModel(model.copy(defaultForT2i = true)) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Set T2I", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = { onUpdateModel(model.copy(defaultForI2i = true)) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Set I2I", style = MaterialTheme.typography.labelSmall) }
                        OutlinedButton(
                            onClick = { editing = model },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text("Configure", style = MaterialTheme.typography.labelSmall, color = c.primary) }
                    }
                }
            }
        }
    }

    editing?.let { m ->
        var costText by remember(m) { mutableStateOf(m.creditCost.toString()) }
        var estCostText by remember(m) { mutableStateOf(m.estimatedCostPerGenInr.toString()) }
        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = c.cardElevated,
            title = { Text("Configure ${m.displayName}", color = c.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it.filter(Char::isDigit) },
                        label = { Text("Credits per generation") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = styleoTextFieldColors(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = estCostText,
                        onValueChange = { estCostText = it },
                        label = { Text("Estimated API cost (INR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = styleoTextFieldColors(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateModel(
                        m.copy(
                            creditCost = costText.toIntOrNull()?.coerceAtLeast(1) ?: m.creditCost,
                            estimatedCostPerGenInr = estCostText.toDoubleOrNull()?.coerceAtLeast(0.1) ?: m.estimatedCostPerGenInr
                        )
                    )
                    editing = null
                }) { Text("Save", color = c.primary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) { Text("Cancel", color = c.textSecondary) }
            }
        )
    }
}
