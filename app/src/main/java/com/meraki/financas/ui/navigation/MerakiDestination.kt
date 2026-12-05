package com.meraki.financas.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import com.meraki.financas.R
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

@Serializable
data object OnboardingRoute

@Serializable
data object DashboardRoute

@Serializable
data object PendingRoute

@Serializable
data object AnalyticsRoute

@Serializable
data object SettingsRoute

@Serializable
data object ManageCategoriesRoute

@Serializable
data object TransactionsRoute

enum class MerakiTopLevelTab(
    @StringRes val labelRes: Int,
    val icon: ImageVector,
    val route: Any,
    val routeClass: KClass<*>
) {
    HOME(
        labelRes = R.string.nav_home,
        icon = Icons.Rounded.Home,
        route = DashboardRoute,
        routeClass = DashboardRoute::class
    ),
    PENDING(
        labelRes = R.string.nav_pending,
        icon = Icons.Rounded.Inbox,
        route = PendingRoute,
        routeClass = PendingRoute::class
    ),
    ANALYTICS(
        labelRes = R.string.nav_analytics,
        icon = Icons.Rounded.BarChart,
        route = AnalyticsRoute,
        routeClass = AnalyticsRoute::class
    ),
    SETTINGS(
        labelRes = R.string.nav_settings,
        icon = Icons.Rounded.Settings,
        route = SettingsRoute,
        routeClass = SettingsRoute::class
    )
}
