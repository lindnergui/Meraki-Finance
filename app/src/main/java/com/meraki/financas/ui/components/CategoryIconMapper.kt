package com.meraki.financas.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Mapeia o identificador textual (`iconKey`) salvo no banco para um ícone Material Rounded.
 */
object CategoryIconMapper {

    fun iconFor(iconKey: String): ImageVector = when (iconKey.trim().lowercase()) {
        "home" -> Icons.Rounded.Home
        "weekend" -> Icons.Rounded.Weekend
        "flag" -> Icons.Rounded.Flag
        "trending_up" -> Icons.AutoMirrored.Rounded.TrendingUp
        "shopping_bag" -> Icons.Rounded.ShoppingBag
        "restaurant" -> Icons.Rounded.Restaurant
        "directions_car" -> Icons.Rounded.DirectionsCar
        "favorite" -> Icons.Rounded.Favorite
        "school" -> Icons.Rounded.School
        "savings" -> Icons.Rounded.Savings
        else -> Icons.Rounded.Category
    }
}
