package com.styleoai.app.ui.screens.admin

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector

enum class AdminSection(
    val label: String,
    val shortLabel: String,
    val icon: ImageVector
) {
    DASHBOARD("Dashboard", "Home", Icons.Outlined.Dashboard),
    USERS("Users", "Users", Icons.Outlined.People),
    TEMPLATES("Templates", "Templates", Icons.Outlined.Style),
    CATEGORIES("Categories", "Categories", Icons.Outlined.Category),
    MODELS("AI Models", "Models", Icons.Outlined.Memory),
    GENERATIONS("Generations", "Jobs", Icons.Outlined.AutoAwesome),
    PLANS("Plans", "Plans", Icons.Outlined.WorkspacePremium),
    SUBSCRIPTIONS("Subscriptions", "Subs", Icons.Outlined.CardMembership),
    PAYMENTS("Payments", "Payments", Icons.Outlined.Payments),
    REFUNDS("Refunds", "Refunds", Icons.Outlined.CurrencyExchange),
    REPORTS("Reports", "Reports", Icons.Outlined.Assessment),
    SETTINGS("Settings", "Settings", Icons.Outlined.Settings),
    ACTIVITY_LOGS("Activity Logs", "Logs", Icons.Outlined.History)
}
