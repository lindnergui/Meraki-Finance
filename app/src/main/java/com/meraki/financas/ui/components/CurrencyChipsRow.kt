package com.meraki.financas.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary

/**
 * Chips compactos de seleção rápida para moeda (BRL, USD, EUR, GBP).
 */
@Composable
fun CurrencyChipsRow(
    selectedCurrency: SupportedCurrency,
    onSelectCurrency: (SupportedCurrency) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(SupportedCurrency.entries, key = { it.code }) { currency ->
            val isSelected = currency == selectedCurrency
            Surface(
                onClick = { onSelectCurrency(currency) },
                shape = CircleShape,
                color = if (isSelected) MerakiAcidLime else MerakiSurfaceElevated,
                border = if (isSelected) null else BorderStroke(1.dp, MerakiBorder)
            ) {
                Text(
                    text = currency.shortChipLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (isSelected) MerakiOnAcidLime else MerakiTextPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}
