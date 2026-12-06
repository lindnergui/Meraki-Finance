package com.meraki.financas.ui.analytics

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meraki.financas.R
import com.meraki.financas.domain.model.FutureInstallmentMonth
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.ui.components.CategoryIconMapper
import com.meraki.financas.ui.components.MaskedAmountText
import com.meraki.financas.ui.components.MerakiCard
import com.meraki.financas.ui.security.AppLockManager
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiAlertCritical
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import com.meraki.financas.ui.util.AppLanguageManager
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun AnalyticsScreen(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    viewModel: AnalyticsViewModel = koinViewModel(),
    appLockManager: AppLockManager = koinInject()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var lastEvent by remember { mutableStateOf<AnalyticsEvent.ShowSnackbar?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is AnalyticsEvent.ShowSnackbar -> {
                    lastEvent = event
                    snackbarHostState.showSnackbar(
                        message = event.message.asString(context),
                        duration = SnackbarDuration.Short
                    )
                }
            }
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.exportSelectedCyclePdfToUri(uri, context.contentResolver)
        }
    }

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

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = listPadding,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                AnalyticsHeader(
                    periodLabel = overview.monthlyOverview.period.label,
                    periodRangeLabel = overview.monthlyOverview.period.rangeLabel,
                    canGoNextMonth = uiState.canGoNextMonth,
                    isExportingPdf = uiState.isExportingPdf,
                    onPreviousMonth = viewModel::previousMonth,
                    onNextMonth = viewModel::nextMonth,
                    onExportPdf = {
                        if (!uiState.isExportingPdf) {
                            appLockManager.suppressNextBackgroundLock()
                            exportPdfLauncher.launch(viewModel.suggestedPdfFileName())
                        }
                    }
                )
            }

        item {
            MerakiCard {
                Text(
                    text = stringResource(R.string.analytics_target_vs_actual_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MerakiTextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                val pace = overview.monthlyOverview.cyclePace
                val paceSubtitle = if (pace.isCurrentCycle) {
                    stringResource(
                        R.string.analytics_pace_subtitle,
                        pace.daysElapsed,
                        pace.totalDays,
                        pace.elapsedPercent
                    )
                } else {
                    stringResource(R.string.analytics_target_vs_actual_subtitle)
                }
                Text(
                    text = paceSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MerakiTextSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))
                BudgetVsActualChart(
                    categories = overview.monthlyOverview.categories,
                    cyclePace = pace,
                    hideValues = uiState.hideValues,
                    currency = uiState.currency
                )
            }
        }

        item {
            MerakiCard {
                Text(
                    text = stringResource(R.string.analytics_donut_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MerakiTextPrimary
                )
                Spacer(modifier = Modifier.height(16.dp))
                CategoryDonutChart(
                    categories = overview.monthlyOverview.categories,
                    totalSpentCents = overview.monthlyOverview.totalSpentCents,
                    hideValues = uiState.hideValues,
                    currency = uiState.currency
                )
            }
        }

        item {
            MerakiCard {
                Text(
                    text = stringResource(R.string.analytics_history_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MerakiTextPrimary
                )
                Spacer(modifier = Modifier.height(14.dp))
                SixMonthHistoryChart(
                    history = overview.monthlyHistory,
                    selectedIndex = uiState.selectedHistoryIndex,
                    hideValues = uiState.hideValues,
                    currency = uiState.currency,
                    onSelectIndex = viewModel::selectHistoryIndex
                )
            }
        }

        item {
            MerakiCard {
                Text(
                    text = stringResource(R.string.analytics_where_money_went),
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
                                        hideValues = uiState.hideValues,
                                        currency = uiState.currency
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
                                        subtitle = stringResource(R.string.category_detail_tx_count, item.transactionCount),
                                        amountCents = item.spentCents,
                                        sharePercent = item.sharePercent,
                                        iconKey = null,
                                        hideValues = uiState.hideValues,
                                        currency = uiState.currency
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
                hideValues = uiState.hideValues,
                currency = uiState.currency
            )
        }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = contentPadding.calculateBottomPadding() + 8.dp, start = 16.dp, end = 16.dp)
        ) { data ->
            Snackbar(
                containerColor = MerakiSurfaceElevated,
                contentColor = if (lastEvent?.isError == true) MerakiAlertCritical else MerakiTextPrimary
            ) {
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (lastEvent?.isError == true) MerakiAlertCritical else MerakiAcidLime
                )
            }
        }
    }
}

@Composable
private fun FutureInstallmentsCard(
    items: List<FutureInstallmentMonth>,
    hideValues: Boolean,
    currency: SupportedCurrency
) {
    MerakiCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.analytics_future_installments_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MerakiTextPrimary
                )
                Text(
                    text = stringResource(R.string.analytics_future_installments_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MerakiTextSecondary
                )
            }
            if (items.isNotEmpty()) {
                val totalFutureCents = items.sumOf { it.totalCents }
                MaskedAmountText(
                    amountCents = totalFutureCents,
                    hideValues = hideValues,
                    currency = currency,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MerakiAcidLime,
                    contentAlignment = Alignment.CenterEnd
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (items.isEmpty()) {
            Text(
                text = stringResource(R.string.analytics_future_installments_empty),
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
                                    text = month.period.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MerakiTextPrimary
                                )
                                Text(
                                    text = stringResource(R.string.analytics_installments_count, month.installmentsCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MerakiTextSecondary
                                )
                            }
                            MaskedAmountText(
                                amountCents = month.totalCents,
                                hideValues = hideValues,
                                currency = currency,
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
                            val rawFraction = month.totalCents.toFloat() / maxMonthCents.toFloat()
                            val fraction = if (rawFraction.isFinite()) rawFraction.coerceIn(0.06f, 1f) else 0f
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
    periodRangeLabel: String,
    canGoNextMonth: Boolean,
    isExportingPdf: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onExportPdf: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.analytics_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MerakiTextPrimary
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MerakiSurface,
                border = BorderStroke(1.dp, MerakiBorder)
            ) {
                IconButton(
                    onClick = onExportPdf,
                    enabled = !isExportingPdf,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = stringResource(R.string.analytics_export_pdf_desc),
                        tint = if (isExportingPdf) MerakiTextSecondary else MerakiAcidLime,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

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
                            contentDescription = stringResource(R.string.common_previous_month),
                            tint = MerakiTextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    ) {
                        Text(
                            text = periodLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MerakiTextPrimary
                        )
                        Text(
                            text = periodRangeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MerakiTextSecondary
                        )
                    }
                    IconButton(
                        onClick = onNextMonth,
                        enabled = canGoNextMonth,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.common_next_month),
                            tint = if (canGoNextMonth) MerakiTextPrimary else MerakiTextSecondary.copy(alpha = 0.35f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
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
            label = stringResource(R.string.analytics_tab_subcategories),
            isSelected = selectedTab == BreakdownTab.SUBCATEGORIES,
            onClick = { onSelectTab(BreakdownTab.SUBCATEGORIES) },
            modifier = Modifier.weight(1f)
        )
        BreakdownTabButton(
            label = stringResource(R.string.analytics_tab_merchants),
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
    hideValues: Boolean,
    currency: SupportedCurrency
) {
    val rawFraction = sharePercent.toFloat() / 100f
    val fraction = if (rawFraction.isFinite()) rawFraction.coerceIn(0f, 1f) else 0f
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
                    val activeLocale = AppLanguageManager.resolveActiveLocale(LocalContext.current)
                    Text(
                        text = "$subtitle · ${CurrencyFormatter.formatPercentage(sharePercent, locale = activeLocale)}",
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
                currency = currency,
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
        text = stringResource(R.string.analytics_empty_cycle_transactions),
        style = MaterialTheme.typography.bodySmall,
        color = MerakiTextSecondary
    )
}
