package com.styleoai.app.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.styleoai.app.model.StyleTemplate
import com.styleoai.app.model.TemplateCategory
import com.styleoai.app.ui.components.*
import com.styleoai.app.ui.theme.*

@Composable
fun AdminCategoriesScreen(
    categories: List<TemplateCategory>,
    templates: List<StyleTemplate>,
    isBusy: Boolean,
    errorMessage: String?,
    onClearError: () -> Unit,
    onCreateCategory: (name: String, description: String, sortOrder: Int, active: Boolean, onDone: () -> Unit) -> Unit,
    onUpdateCategory: (id: String, name: String, description: String, sortOrder: Int, active: Boolean, onDone: () -> Unit) -> Unit,
    onDeleteCategory: (id: String, reassignToCategoryId: String?, onDone: () -> Unit) -> Unit,
    onMoveTemplate: (templateId: String, targetCategoryId: String) -> Unit
) {
    val c = StyleoTheme.colors
    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<TemplateCategory?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deletingTarget by remember { mutableStateOf<TemplateCategory?>(null) }
    var manageTemplatesTarget by remember { mutableStateOf<TemplateCategory?>(null) }

    val filtered = remember(categories, search) {
        val q = search.trim()
        if (q.isBlank()) categories
        else categories.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.description.contains(q, ignoreCase = true) ||
                it.slug.contains(q, ignoreCase = true)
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
                    "Categories",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary
                )
                Text(
                    "Create, edit, safely delete & move templates",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
            }
            Surface(
                onClick = {
                    onClearError()
                    creating = true
                },
                shape = RoundedCornerShape(14.dp),
                color = c.primary,
                modifier = Modifier.heightIn(min = 48.dp).testTag("admin_add_category_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(
                        "Add Category",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search categories...", color = c.textTertiary) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = c.textSecondary) },
            trailingIcon = {
                if (search.isNotBlank()) {
                    IconButton(onClick = { search = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = c.textSecondary)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = styleoTextFieldColors(),
            modifier = Modifier.fillMaxWidth().testTag("admin_category_search")
        )

        if (isBusy) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = c.primary,
                trackColor = c.primaryContainer
            )
        }

        if (!errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = c.errorContainer,
                border = BorderStroke(1.dp, c.error.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = c.error, modifier = Modifier.size(18.dp))
                        Text(errorMessage, style = MaterialTheme.typography.bodySmall, color = c.error)
                    }
                    IconButton(onClick = onClearError) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss error", tint = c.error)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Outlined.Category,
                title = "No categories found",
                subtitle = "Create a category to organize templates for users."
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                items(filtered, key = { it.id }) { cat ->
                    val assignedCount = templates.count { it.category.equals(cat.name, ignoreCase = true) }
                    GlassCard(shape = RoundedCornerShape(18.dp), borderColor = if (cat.active) c.border else c.warning.copy(alpha = 0.4f)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = cat.name,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = c.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        StatusBadge(
                                            text = if (cat.active) "Active" else "Hidden",
                                            color = if (cat.active) c.success else c.warning,
                                            containerColor = if (cat.active) c.successContainer else c.warningContainer
                                        )
                                    }
                                    Text(
                                        text = cat.description.ifBlank { "No description added." },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                StatusBadge(
                                    text = "$assignedCount tpl",
                                    color = c.primary,
                                    containerColor = c.primaryContainer
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = {
                                        onClearError()
                                        editing = cat
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = c.primaryContainer,
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("edit_category_${cat.slug}")
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                        Icon(Icons.Outlined.Edit, contentDescription = null, tint = c.primary, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = c.onPrimaryContainer)
                                    }
                                }
                                Surface(
                                    onClick = {
                                        onClearError()
                                        manageTemplatesTarget = cat
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = c.infoContainer,
                                    modifier = Modifier.weight(1.25f).heightIn(min = 48.dp).testTag("assign_templates_${cat.slug}")
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                        Icon(Icons.Outlined.SwapHoriz, contentDescription = null, tint = c.info, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Templates", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = c.info)
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        onClearError()
                                        deletingTarget = cat
                                    },
                                    modifier = Modifier.testTag("delete_category_${cat.slug}")
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete ${cat.name}", tint = c.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        CategoryEditorDialog(
            initial = editing,
            isBusy = isBusy,
            errorMessage = errorMessage,
            onDismiss = {
                onClearError()
                creating = false
                editing = null
            },
            onSave = { name, desc, sortOrder, active ->
                val target = editing
                if (target == null) {
                    onCreateCategory(name, desc, sortOrder, active) {
                        creating = false
                    }
                } else {
                    onUpdateCategory(target.id, name, desc, sortOrder, active) {
                        editing = null
                    }
                }
            }
        )
    }

    deletingTarget?.let { target ->
        val assignedCount = templates.count { it.category.equals(target.name, ignoreCase = true) }
        val otherCategories = categories.filter { it.id != target.id }
        DeleteCategoryDialog(
            category = target,
            assignedCount = assignedCount,
            otherCategories = otherCategories,
            isBusy = isBusy,
            onDismiss = {
                onClearError()
                deletingTarget = null
            },
            onConfirmDelete = { reassignToId ->
                onDeleteCategory(target.id, reassignToId) {
                    deletingTarget = null
                }
            }
        )
    }

    manageTemplatesTarget?.let { target ->
        ManageCategoryTemplatesDialog(
            category = target,
            allCategories = categories,
            templates = templates,
            isBusy = isBusy,
            onMoveTemplate = onMoveTemplate,
            onDismiss = { manageTemplatesTarget = null }
        )
    }
}

@Composable
private fun CategoryEditorDialog(
    initial: TemplateCategory?,
    isBusy: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (name: String, description: String, sortOrder: Int, active: Boolean) -> Unit
) {
    val c = StyleoTheme.colors
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var sortOrderText by remember { mutableStateOf((initial?.sortOrder ?: 10).toString()) }
    var active by remember { mutableStateOf(initial?.active ?: true) }
    var validationError by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f),
            shape = RoundedCornerShape(24.dp),
            color = c.card,
            border = BorderStroke(1.dp, c.borderStrong)
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    if (initial == null) "Create Category" else "Edit Category",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = c.textPrimary
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; validationError = null },
                    label = { Text("Category Name") },
                    singleLine = true,
                    colors = styleoTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("category_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (Optional)") },
                    maxLines = 3,
                    colors = styleoTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("category_desc_input")
                )
                OutlinedTextField(
                    value = sortOrderText,
                    onValueChange = { sortOrderText = it.filter(Char::isDigit) },
                    label = { Text("Sort Order") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = styleoTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Visible to Users", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                val shownError = validationError ?: errorMessage
                if (!shownError.isNullOrBlank()) {
                    Text(shownError, style = MaterialTheme.typography.bodySmall, color = c.error)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("Cancel", color = c.textSecondary)
                    }
                    GradientButton(
                        text = if (initial == null) "Create" else "Save",
                        loading = isBusy,
                        enabled = !isBusy,
                        onClick = {
                            val trimmed = name.trim()
                            if (trimmed.length < 2 || trimmed.length > 40) {
                                validationError = "Enter a category name between 2 and 40 characters."
                            } else {
                                onSave(trimmed, description.trim(), sortOrderText.toIntOrNull() ?: 10, active)
                            }
                        },
                        modifier = Modifier.weight(1.2f),
                        testTag = "category_save_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun DeleteCategoryDialog(
    category: TemplateCategory,
    assignedCount: Int,
    otherCategories: List<TemplateCategory>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmDelete: (reassignToCategoryId: String?) -> Unit
) {
    val c = StyleoTheme.colors
    var selectedReassignId by remember(category.id) { mutableStateOf(otherCategories.firstOrNull()?.id) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        containerColor = c.cardElevated,
        title = {
            Text("Delete \"${category.name}\"?", color = c.textPrimary, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (assignedCount == 0) {
                    Text(
                        "No templates are assigned to this category. It can be safely deleted.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                } else if (otherCategories.isEmpty()) {
                    Text(
                        "$assignedCount template(s) are still inside \"${category.name}\", and there is no other category to reassign them to. Create another category first.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.error
                    )
                } else {
                    Text(
                        "$assignedCount template(s) belong to \"${category.name}\". Choose where to move them before deleting:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(otherCategories, key = { it.id }) { alt ->
                            FilterChip(
                                selected = selectedReassignId == alt.id,
                                onClick = { selectedReassignId = alt.id },
                                label = { Text(alt.name) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val canDelete = assignedCount == 0 || (otherCategories.isNotEmpty() && selectedReassignId != null)
            Button(
                onClick = { onConfirmDelete(if (assignedCount > 0) selectedReassignId else null) },
                enabled = canDelete && !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = c.error),
                modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_delete_category_button")
            ) {
                Text(if (assignedCount > 0) "Move & Delete" else "Delete", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = c.textSecondary)
            }
        }
    )
}

@Composable
private fun ManageCategoryTemplatesDialog(
    category: TemplateCategory,
    allCategories: List<TemplateCategory>,
    templates: List<StyleTemplate>,
    isBusy: Boolean,
    onMoveTemplate: (templateId: String, targetCategoryId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = StyleoTheme.colors
    val inCategory = templates.filter { it.category.equals(category.name, ignoreCase = true) }
    val outsideCategory = templates.filter { !it.category.equals(category.name, ignoreCase = true) }
    val otherCategories = allCategories.filter { it.id != category.id }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.84f),
            shape = RoundedCornerShape(24.dp),
            color = c.card,
            border = BorderStroke(1.dp, c.borderStrong)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${category.name} Templates",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = c.textPrimary
                        )
                        Text(
                            "Assign templates in or move them out to another category.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = c.textSecondary)
                    }
                }

                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Assigned (${inCategory.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = c.primary
                    )
                    if (inCategory.isEmpty()) {
                        Text("No templates currently assigned.", style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
                    } else {
                        inCategory.forEach { tpl ->
                            var moveMenu by remember(tpl.id) { mutableStateOf(false) }
                            GlassCard(shape = RoundedCornerShape(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tpl.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                                        Text("${tpl.aspectRatio} · ${tpl.resolution} · ${tpl.creditCost} cr", style = MaterialTheme.typography.labelSmall, color = c.textSecondary)
                                    }
                                    if (otherCategories.isNotEmpty()) {
                                        Box {
                                            OutlinedButton(
                                                onClick = { moveMenu = true },
                                                enabled = !isBusy,
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Move to")
                                            }
                                            DropdownMenu(
                                                expanded = moveMenu,
                                                onDismissRequest = { moveMenu = false },
                                                containerColor = c.cardElevated
                                            ) {
                                                otherCategories.forEach { dest ->
                                                    DropdownMenuItem(
                                                        text = { Text(dest.name, color = c.textPrimary) },
                                                        onClick = {
                                                            moveMenu = false
                                                            onMoveTemplate(tpl.id, dest.id)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Add from Other Categories (${outsideCategory.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = c.textPrimary
                    )
                    if (outsideCategory.isEmpty()) {
                        Text("All templates are already in ${category.name}.", style = MaterialTheme.typography.bodySmall, color = c.textTertiary)
                    } else {
                        outsideCategory.forEach { tpl ->
                            GlassCard(shape = RoundedCornerShape(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tpl.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = c.textPrimary)
                                        Text("Currently in: ${tpl.category}", style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = c.primaryContainer,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clickable(enabled = !isBusy) { onMoveTemplate(tpl.id, category.id) }
                                    ) {
                                        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                                            Text("Assign", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = c.onPrimaryContainer)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                GradientButton(text = "Done", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
