package com.meraki.financas.ui.analytics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meraki.financas.domain.model.FutureInstallmentMonth
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.ui.components.CategoryIconMapper
import com.meraki.financas.ui.components.MaskedAmountText
import com.meraki.financas.ui.components.MerakiCard
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import org.koin.androidx.compose.koinViewModel

@Composable
fun AnalyticsScreen(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    viewModel: AnalyticsViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val overview = uiState.overview

    if (uiState.isLoading || overview == null) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MerakiAcidLime)
        }
        return
    }

    val listPadding = PaddingValues(
        start = 20.dp,
        end = 20.dp,
        top = contentPadding.calculateTopPadding(),
        bottom = contentPadding.calculateBottomPadding() + 24.dp
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = listPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            AnalyticsHeader(
                periodLabel = overview.monthlyOverview.period.labelPtBr,
                canGoNextMonth = uiState.canGoNextMonth,
                onPreviousMonth = viewModel::previousMonth,
                onNextMonth = viewModel::nextMonth
            )
        }

        item {
            MerakiCard {
                Text(
                    text = "Meta vs. Realizado",
                    style = MaterialTheme.typography.titleMedium,
                    color = MerakiTextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Comparativo por categoria entre teto/meta e valor utilizado",
                    style = MaterialTheme.typography.bodySmall,
                    color = MerakiTextSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))
                BudgetVsActualChart(
                    categories = overview.monthlyOverview.categories,
                    hideValues = uiState.hideValues
                )
            }
        }

        item {
            MerakiCard {
                Text(
                    text = "Distribuição do Mês",
                    style = MaterialTheme.typography.titleMedium,
                    color = MerakiTextPrimary
                )
                Spacer(modifier = Modifier.height(16.dp))
                CategoryDonutChart(
                    categories = overview.monthlyOverview.categories,
                    totalSpentCents = overview.monthlyOverview.totalSpentCents,
                    hideValues = uiState.hideValues
                )
            }
        }

        item {
            MerakiCard {
                Text(
                    text = "Evolução nos Últimos 6 Meses",
                    style = MaterialTheme.typography.titleMedium,
                    color = MerakiTextPrimary
                )
                Spacer(modifier = Modifier.height(14.dp))
                SixMonthHistoryChart(
                    history = overview.monthlyHistory,
                    selectedIndex = uiState.selectedHistoryIndex,
                    hideValues = uiState.hideValues,
                    onSelectIndex = viewModel::selectHistoryIndex
                )
            }
        }

        item {
            MerakiCard {
                Text(
                    text = "Onde o dinheiro foi",
                    style = MaterialTheme.typography.titleMedium,
                    color = MerakiTextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))

                BreakdownTabToggle(
                    selectedTab = uiState.selectedBreakdownTab,
                    onSelectTab = viewModel::selectBreakdownTab
                )

                Spacer(modifier = Modifier.height(14.dp))

                when (uiState.selectedBreakdownTab) {
                    BreakdownTab.SUBCATEGORIES -> {
                        if (overview.topSubcategories.isEmpty()) {
                            EmptyBreakdownMessage()
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                overview.topSubcategories.forEach { item ->
                                    RankedSpendRow(
                                        title = item.subcategoryName,
                                        subtitle = item.categoryName,
                                        amountCents = item.spentCents,
                                        sharePercent = item.sharePercent,
                                        iconKey = item.categoryIconKey,
                                        hideValues = uiState.hideValues
                                    )
                                }
                            }
                        }
                    }

                    BreakdownTab.MERCHANTS -> {
                        if (overview.topMerchants.isEmpty()) {
                            EmptyBreakdownMessage()
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                overview.topMerchants.forEach { item ->
                                    RankedSpendRow(
                                        title = item.merchantName,
                                        subtitle = "${item.transactionCount} lançamento(s)",
                                        amountCents = item.spentCents,
                                        sharePercent = item.sharePercent,
                                        iconKey = null,
                                        hideValues = uiState.hideValues
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            FutureInstallmentsCard(
                items = overview.futureInstallments,
                hideValues = uiState.hideValues
            )
        }
    }
}

@Composable
private fun FutureInstallmentsCard(
    items: List<FutureInstallmentMonth>,
    hideValues: Boolean
) {
    MerakiCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Parcelas Futuras",
                    style = MaterialTheme.typography.titleMedium,
                    color = MerakiTextPrimary
                )
                Text(
                    text = "Compromissos já parcelados nos próximos 6 ciclos",
                    style = MaterialTheme.typography.bodySmall,
                    color = MerakiTextSecondary
                )
            }
            if (items.isNotEmpty()) {
                val totalFutureCents = items.sumOf { it.totalCents }
                MaskedAmountText(
                    amountCents = totalFutureCents,
                    hideValues = hideValues,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MerakiAcidLime,
                    contentAlignment = Alignment.CenterEnd
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (items.isEmpty()) {
            Text(
                text = "Nenhuma parcela futura prevista nos próximos 6 ciclos.",
                style = MaterialTheme.typography.bodySmall,
                color = MerakiTextSecondary
            )
        } else {
            val maxMonthCents = items.maxOf { it.totalCents }.coerceAtLeast(1L)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items.forEach { month ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = month.period.labelPtBr,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MerakiTextPrimary
                                )
                                Text(
                                    text = "${month.installmentsCount} parcela(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MerakiTextSecondary
                                )
                            }
                            MaskedAmountText(
                                amountCents = month.totalCents,
                                hideValues = hideValues,
                                style = MaterialTheme.typography.titleSmall,
                                color = MerakiTextPrimary,
                                contentAlignment = Alignment.CenterEnd
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(MerakiSurfaceElevated)
                        ) {
                            val fraction = (month.totalCents.toFloat() / maxMonthCents.toFloat())
                                .coerceIn(0.06f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(MerakiAcidLime)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsHeader(
    periodLabel: String,
    canGoNextMonth: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Análises",
            style = MaterialTheme.typography.headlineMedium,
            color = MerakiTextPrimary
        )

        Surface(
            shape = CircleShape,
            color = MerakiSurface,
            border = BorderStroke(1.dp, MerakiBorder)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                IconButton(
                    onClick = onPreviousMonth,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Mês anterior",
                        tint = MerakiTextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = periodLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MerakiTextPrimary,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                IconButton(
                    onClick = onNextMonth,
                    enabled = canGoNextMonth,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Próximo mês",
                        tint = if (canGoNextMonth) MerakiTextPrimary else MerakiTextSecondary.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BreakdownTabToggle(
    selectedTab: BreakdownTab,
    onSelectTab: (BreakdownTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MerakiSurfaceElevated)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        BreakdownTabButton(
            label = "Subcategorias",
            isSelected = selectedTab == BreakdownTab.SUBCATEGORIES,
            onClick = { onSelectTab(BreakdownTab.SUBCATEGORIES) },
            modifier = Modifier.weight(1f)
        )
        BreakdownTabButton(
            label = "Estabelecimentos",
            isSelected = selectedTab == BreakdownTab.MERCHANTS,
            onClick = { onSelectTab(BreakdownTab.MERCHANTS) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun BreakdownTabButton(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = if (isSelected) MerakiAcidLime else MerakiSurfaceElevated
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (isSelected) MerakiOnAcidLime else MerakiTextSecondary
            )
        }
    }
}

@Composable
private fun RankedSpendRow(
    title: String,
    subtitle: String,
    amountCents: Long,
    sharePercent: Double,
    iconKey: String?,
    hideValues: Boolean
) {
    val fraction = (sharePercent.toFloat() / 100f).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (iconKey != null) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(MerakiSurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = CategoryIconMapper.iconFor(iconKey),
                            contentDescription = null,
                            tint = MerakiAcidLime,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MerakiTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$subtitle · ${CurrencyFormatter.formatPercentage(sharePercent)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MerakiTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            MaskedAmountText(
                amountCents = amountCents,
                hideValues = hideValues,
                style = MaterialTheme.typography.titleSmall,
                color = MerakiAcidLime,
                contentAlignment = Alignment.CenterEnd
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(MerakiSurfaceElevated)
        ) {
            if (fraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(MerakiAcidLime)
                )
            }
        }
    }
}

@Composable
private fun EmptyBreakdownMessage() {
    Text(
        text = "Nenhum lançamento confirmado neste ciclo ainda.",
        style = MaterialTheme.typography.bodySmall,
        color = MerakiTextSecondary
    )
}
