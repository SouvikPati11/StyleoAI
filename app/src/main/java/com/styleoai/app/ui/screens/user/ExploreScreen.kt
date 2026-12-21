package com.styleoai.app.ui.screens.user

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.styleoai.app.model.StyleTemplate
import com.styleoai.app.ui.components.*
import com.styleoai.app.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    templates: List<StyleTemplate>,
    favoriteIds: Set<String>,
    onToggleFavorite: (String) -> Unit,
    onGenerateWithTemplate: (StyleTemplate) -> Unit
) {
    val c = StyleoTheme.colors
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var sortBy by remember { mutableStateOf("Trending") }
    var detailTemplate by remember { mutableStateOf<StyleTemplate?>(null) }

    val categories = remember(templates) {
        listOf("All", "Trending", "Favorites") + templates.map { it.category }.distinct().sorted()
    }
    val filtered = remember(templates, search, selectedCategory, sortBy, favoriteIds) {
        templates.filter { tpl ->
            val matchesQuery = search.isBlank() ||
                tpl.name.contains(search, true) ||
                tpl.category.contains(search, true) ||
                tpl.description.contains(search, true)
            val matchesCat = when (selectedCategory) {
                "All" -> true
                "Trending" -> tpl.trending
                "Favorites" -> favoriteIds.contains(tpl.id)
                else -> tpl.category.equals(selectedCategory, true)
            }
            matchesQuery && matchesCat
        }.let { list ->
            when (sortBy) {
                "Latest" -> list.sortedByDescending { it.updatedAt }
                "Lowest Cost" -> list.sortedBy { it.creditCost }
                else -> list.sortedWith(compareByDescending<StyleTemplate> { it.trending }.thenBy { it.sortOrder })
            }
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
            Text(
                "Explore",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                color = c.textPrimary
            )
            var sortMenu by remember { mutableStateOf(false) }
            Box {
                Surface(
                    onClick = { sortMenu = true },
                    shape = RoundedCornerShape(999.dp),
                    color = c.primaryContainer,
                    border = BorderStroke(1.dp, c.borderStrong),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("explore_sort_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Sort, contentDescription = "Sort", tint = c.primary, modifier = Modifier.size(16.dp))
                        Text(sortBy, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = c.onPrimaryContainer)
                    }
                }
                DropdownMenu(
                    expanded = sortMenu,
                    onDismissRequest = { sortMenu = false },
                    containerColor = c.cardElevated
                ) {
                    listOf("Trending", "Latest", "Lowest Cost").forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option, color = c.textPrimary) },
                            onClick = { sortBy = option; sortMenu = false }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search templates...", color = c.textTertiary) },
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
            modifier = Modifier.fillMaxWidth().testTag("explore_search_input")
        )

        Spacer(Modifier.height(12.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories) { cat ->
                val selected = selectedCategory == cat
                FilterChip(
                    selected = selected,
                    onClick = { selectedCategory = cat },
                    label = {
                        Text(
                            cat,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    },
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
                icon = Icons.Outlined.SearchOff,
                title = "No templates found",
                subtitle = "Try another category or clear your search filter."
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 104.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { tpl ->
                    TemplateCard(
                        template = tpl,
                        isFavorite = favoriteIds.contains(tpl.id),
                        onClick = { detailTemplate = tpl },
                        onToggleFavorite = { onToggleFavorite(tpl.id) },
                        imageHeight = 220.dp
                    )
                }
            }
        }
    }

    detailTemplate?.let { tpl ->
        ModalBottomSheet(
            onDismissRequest = { detailTemplate = null },
            containerColor = c.cardElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    StyleoImage(
                        uri = tpl.previewImageUri,
                        contentDescription = tpl.name,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(modifier = Modifier.align(Alignment.TopStart).padding(12.dp)) {
                        if (tpl.trending) {
                            FlameTrendingBadge()
                        } else {
                            StatusBadge(
                                text = "v${tpl.version} · ${tpl.generationType.label}",
                                color = Color.White,
                                containerColor = Color(0xCC161229)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tpl.name, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = c.textPrimary)
                        Text("${tpl.category} · ${tpl.aspectRatio} · ${tpl.resolution}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                    StatusBadge("${tpl.creditCost} Credits", c.warning, c.warningContainer)
                }
                Text(tpl.description, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                GradientButton(
                    text = "Generate with Template (${tpl.creditCost} cr)",
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = {
                        detailTemplate = null
                        onGenerateWithTemplate(tpl)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "template_detail_generate_button"
                )
            }
        }
    }
}
