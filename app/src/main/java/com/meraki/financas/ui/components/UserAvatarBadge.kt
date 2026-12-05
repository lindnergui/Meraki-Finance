package com.meraki.financas.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.domain.util.GreetingFormatter
import com.meraki.financas.ui.theme.MerakiAcidLime

private val AvatarBackgroundColor = Color(0xFF1F2418)

/**
 * Avatar circular compacto usado no Onboarding, Dashboard e Ajustes.
 */
@Composable
fun UserAvatarBadge(
    userName: String,
    badgeKey: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    onClick: (() -> Unit)? = null
) {
    val content: @Composable () -> Unit = {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            when (badgeKey) {
                BudgetPreferences.AVATAR_BADGE_MONOGRAM -> {
                    MerakiMonogramLogo(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding((size.value * 0.16f).dp)
                    )
                }

                BudgetPreferences.AVATAR_BADGE_LEAF -> {
                    Icon(
                        imageVector = Icons.Rounded.Eco,
                        contentDescription = null,
                        tint = MerakiAcidLime,
                        modifier = Modifier.size((size.value * 0.52f).dp)
                    )
                }

                BudgetPreferences.AVATAR_BADGE_BOLT -> {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = MerakiAcidLime,
                        modifier = Modifier.size((size.value * 0.54f).dp)
                    )
                }

                BudgetPreferences.AVATAR_BADGE_STAR -> {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MerakiAcidLime,
                        modifier = Modifier.size((size.value * 0.50f).dp)
                    )
                }

                else -> {
                    val initials = GreetingFormatter.extractUserInitials(userName)
                    val fontSizeSp = (size.value * if (initials.length > 1) 0.36f else 0.42f).sp
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = fontSizeSp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MerakiAcidLime
                    )
                }
            }
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.size(size),
            shape = CircleShape,
            color = AvatarBackgroundColor,
            border = BorderStroke(1.dp, MerakiAcidLime.copy(alpha = 0.40f)),
            content = content
        )
    } else {
        Surface(
            modifier = modifier.size(size),
            shape = CircleShape,
            color = AvatarBackgroundColor,
            border = BorderStroke(1.dp, MerakiAcidLime.copy(alpha = 0.40f)),
            content = content
        )
    }
}
