package com.meraki.financas.ui.components

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.meraki.financas.R
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiAlertCritical
import com.meraki.financas.ui.theme.MerakiAlertWarning
import com.meraki.financas.ui.theme.MerakiOliveGreen

data class SelectableCategoryIcon(
    val key: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector
)

/**
 * Mapeia chaves semânticas (`iconKey`) e cores curadas (`colorHex`) para o tema Meraki Dark.
 */
object CategoryIconMapper {

    val SELECTABLE_ICONS: List<SelectableCategoryIcon> = listOf(
        SelectableCategoryIcon("home", R.string.icon_home, Icons.Rounded.Home),
        SelectableCategoryIcon("weekend", R.string.icon_weekend, Icons.Rounded.Weekend),
        SelectableCategoryIcon("flag", R.string.icon_flag, Icons.Rounded.Flag),
        SelectableCategoryIcon("trending_up", R.string.icon_trending_up, Icons.AutoMirrored.Rounded.TrendingUp),
        SelectableCategoryIcon("restaurant", R.string.icon_restaurant, Icons.Rounded.Restaurant),
        SelectableCategoryIcon("directions_car", R.string.icon_car, Icons.Rounded.DirectionsCar),
        SelectableCategoryIcon("shopping_bag", R.string.icon_shopping, Icons.Rounded.ShoppingBag),
        SelectableCategoryIcon("health", R.string.icon_health, Icons.Rounded.MedicalServices),
        SelectableCategoryIcon("school", R.string.icon_school, Icons.Rounded.School),
        SelectableCategoryIcon("subscriptions", R.string.icon_subscriptions, Icons.Rounded.Subscriptions),
        SelectableCategoryIcon("flight", R.string.icon_flight, Icons.Rounded.Flight),
        SelectableCategoryIcon("pets", R.string.icon_pets, Icons.Rounded.Pets),
        SelectableCategoryIcon("savings", R.string.icon_savings, Icons.Rounded.Savings),
        SelectableCategoryIcon("work", R.string.icon_work, Icons.Rounded.Work),
        SelectableCategoryIcon("bolt", R.string.icon_bolt, Icons.Rounded.Bolt),
        SelectableCategoryIcon("category", R.string.icon_category, Icons.Rounded.Category)
    )

    val CURATED_COLOR_HEXES: List<String> = listOf(
        "#D9FF66",
        "#8FA842",
        "#F5B841",
        "#4DD0E1",
        "#A78BFA",
        "#FF8A65",
        "#69F0AE",
        "#F48FB1"
    )

    val DEFAULT_CHART_PALETTE: List<Color> = listOf(
        MerakiAcidLime,
        MerakiAlertWarning,
        MerakiOliveGreen,
        Color(0xFF4DD0E1),
        Color(0xFFA78BFA),
        MerakiAlertCritical
    )

    fun iconFor(iconKey: String): ImageVector = when (iconKey.trim().lowercase()) {
        "home" -> Icons.Rounded.Home
        "weekend" -> Icons.Rounded.Weekend
        "flag" -> Icons.Rounded.Flag
        "trending_up" -> Icons.AutoMirrored.Rounded.TrendingUp
        "shopping_bag" -> Icons.Rounded.ShoppingBag
        "restaurant" -> Icons.Rounded.Restaurant
        "directions_car" -> Icons.Rounded.DirectionsCar
        "health" -> Icons.Rounded.MedicalServices
        "favorite" -> Icons.Rounded.Favorite
        "school" -> Icons.Rounded.School
        "subscriptions" -> Icons.Rounded.Subscriptions
        "flight" -> Icons.Rounded.Flight
        "pets" -> Icons.Rounded.Pets
        "savings" -> Icons.Rounded.Savings
        "work" -> Icons.Rounded.Work
        "bolt" -> Icons.Rounded.Bolt
        else -> Icons.Rounded.Category
    }

    fun parseHexColor(hex: String?): Color? {
        val cleaned = hex?.trim()?.removePrefix("#").orEmpty()
        if (cleaned.length != 6 && cleaned.length != 8) return null
        val parsed = cleaned.toLongOrNull(16) ?: return null
        val argb = if (cleaned.length == 6) {
            0xFF000000L or parsed
        } else {
            parsed
        }
        return Color(argb.toInt())
    }

    fun accentColorFor(
        colorHex: String?,
        fallback: Color = MerakiAcidLime
    ): Color = parseHexColor(colorHex) ?: fallback

    fun chartColorFor(
        colorHex: String?,
        fallbackIndex: Int
    ): Color = parseHexColor(colorHex)
        ?: DEFAULT_CHART_PALETTE[fallbackIndex.mod(DEFAULT_CHART_PALETTE.size)]
}
