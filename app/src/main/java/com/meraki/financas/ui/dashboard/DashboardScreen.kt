package com.meraki.financas.ui.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meraki.financas.R
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.CategoryBudgetSummary
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.util.BillingCycleCalculator
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.domain.util.CyclePaceCalculator
import com.meraki.financas.domain.util.CyclePaceInfo
import com.meraki.financas.domain.util.GreetingFormatter
import com.meraki.financas.domain.util.SpendingPaceStatus
import com.meraki.financas.ui.components.BudgetProgressBar
import com.meraki.financas.ui.components.CategoryIconMapper
import com.meraki.financas.ui.components.MaskedAmountText
import com.meraki.financas.ui.components.MerakiCard
import com.meraki.financas.ui.components.MerakiHighlightCard
import com.meraki.financas.ui.components.UserAvatarBadge
import com.meraki.financas.ui.settings.EditProfileSheet
import com.meraki.financas.ui.transactions.EditTransactionSheet
import com.meraki.financas.ui.transactions.SplitTransactionSheet
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiAlertCritical
import com.meraki.financas.ui.theme.MerakiAlertWarning
import com.meraki.financas.ui.theme.MerakiBackground
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import com.meraki.financas.ui.util.AppLanguageManager
import com.meraki.financas.ui.util.formatDaysCount
import org.koin.androidx.compose.koinViewModel
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale

@Composable
fun DashboardScreen(
    contentPadding: PaddingValues,
    onOpenPending: () -> Unit,
    onOpenAllTransactions: () -> Unit,
    modifier: Modifier = Modifier,
    openAddTransactionTrigger: Int = 0,
    onOpenAddTransactionConsumed: () -> Unit = {},
    viewModel: DashboardViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var lastSnackbarStyle by remember { mutableStateOf<DashboardEvent.ShowSnackbar?>(null) }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val activeLocale = remember(context) { AppLanguageManager.resolveActiveLocale(context) }

    LaunchedEffect(openAddTransactionTrigger) {
        if (openAddTransactionTrigger > 0) {
            viewModel.openAddTransactionSheet()
            onOpenAddTransactionConsumed()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is DashboardEvent.ShowSnackbar -> {
                    lastSnackbarStyle = event
                    snackbarHostState.showSnackbar(
                        message = event.message.asString(context),
                        duration = SnackbarDuration.Short
                    )
                }
            }
        }
    }

    val bottomClearance = contentPadding.calculateBottomPadding()
    val listContentPadding = PaddingValues(
        start = 20.dp,
        end = 20.dp,
        top = contentPadding.calculateTopPadding(),
        bottom = bottomClearance + 96.dp
    )

    Box(modifier = modifier.fillMaxSize()) {
        val overview = uiState.overview
        if (uiState.isLoading || overview == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MerakiAcidLime)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = listContentPadding,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "header") {
                    DashboardHeader(
                        userName = uiState.userName,
                        userAvatarBadge = uiState.userAvatarBadge,
                        hideValues = uiState.hideValues,
                        periodLabel = overview.period.label,
                        periodRangeLabel = overview.period.rangeLabel,
                        activeLocale = activeLocale,
                        canGoNextMonth = uiState.canGoNextMonth,
                        onAvatarClick = viewModel::openEditProfileSheet,
                        onToggleHideValues = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.toggleHideValues()
                        },
                        onPreviousMonth = viewModel::previousMonth,
                        onNextMonth = viewModel::nextMonth
                    )
                }

                item(key = "hero_balance") {
                    HeroBalanceSection(
                        remainingCents = overview.remainingCents,
                        overallUsagePercent = overview.overallUsagePercent,
                        cyclePace = overview.cyclePace,
                        suggestedDailyExpenseCents = overview.suggestedDailyExpenseCents,
                        hideValues = uiState.hideValues,
                        currency = uiState.currency
                    )
                }

                item(key = "summary_cards") {
                    SummaryCardsRow(
                        totalIncomeCents = overview.totalIncomeCents,
                        totalSpentCents = overview.totalSpentCents,
                        hideValues = uiState.hideValues,
                        currency = uiState.currency
                    )
                }

                if (overview.pendingCount > 0) {
                    item(key = "pending_banner") {
                        PendingBanner(
                            pendingCount = overview.pendingCount,
                            onClick = onOpenPending
                        )
                    }
                }

                item(key = "budget_header") {
                    Text(
                        text = stringResource(R.string.dashboard_your_budget),
                        style = MaterialTheme.typography.titleMedium,
                        color = MerakiTextPrimary
                    )
                }

                items(overview.categories, key = { "cat_${it.category.id}" }) { categorySummary ->
                    CategoryBudgetCard(
                        summary = categorySummary,
                        cyclePace = overview.cyclePace,
                        hideValues = uiState.hideValues,
                        currency = uiState.currency,
                        activeLocale = activeLocale,
                        onClick = { viewModel.openCategoryDetail(categorySummary.category.id) }
                    )
                }

                item(key = "recent_header") {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.dashboard_recent_transactions),
                            style = MaterialTheme.typography.titleMedium,
                            color = MerakiTextPrimary
                        )
                        TextButton(onClick = onOpenAllTransactions) {
                            Text(
                                text = stringResource(R.string.dashboard_view_all),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MerakiAcidLime
                            )
                        }
                    }
                }

                if (uiState.recentTransactions.isEmpty()) {
                    item(key = "recent_empty") {
                        MerakiCard(contentPadding = PaddingValues(20.dp)) {
                            Text(
                                text = stringResource(R.string.dashboard_empty_transactions_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MerakiTextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.dashboard_empty_transactions_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MerakiTextSecondary
                            )
                        }
                    }
                } else {
                    items(uiState.recentTransactions, key = { "tx_${it.transaction.id}" }) { item ->
                        RecentTransactionRow(
                            item = item,
                            hideValues = uiState.hideValues,
                            currency = uiState.currency,
                            formattedDate = formatTransactionDateTime(item.transaction.timestamp, activeLocale),
                            onClick = { viewModel.openTransactionDetail(item.transaction.id) }
                        )
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = viewModel::openAddTransactionSheet,
            shape = CircleShape,
            containerColor = MerakiAcidLime,
            contentColor = MerakiOnAcidLime,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = 2.dp,
                pressedElevation = 4.dp
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = bottomClearance)
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.dashboard_fab_new_expense),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = bottomClearance + 76.dp)
        ) { data ->
            val accentColor = when {
                lastSnackbarStyle?.isCritical == true -> MerakiAlertCritical
                lastSnackbarStyle?.isWarning == true -> MerakiAlertWarning
                else -> MerakiAcidLime
            }
            Snackbar(
                shape = RoundedCornerShape(16.dp),
                containerColor = MerakiSurfaceElevated,
                contentColor = MerakiTextPrimary
            ) {
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = accentColor
                )
            }
        }
    }

    val splittingTx = uiState.selectedTransactionForSplit
    val editingTx = uiState.selectedTransactionForDetail

    if (splittingTx != null) {
        SplitTransactionSheet(
            totalAmountCents = splittingTx.transaction.amountCents,
            merchantName = splittingTx.transaction.merchantName,
            categoriesWithSubcategories = uiState.categoriesWithSubcategories,
            initialCategoryId = splittingTx.transaction.categoryId,
            initialSubcategoryId = splittingTx.transaction.subcategoryId,
            hideValues = uiState.hideValues,
            currency = uiState.currency,
            onConfirmSplit = { parts ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.confirmSplit(parts)
            },
            onDismiss = viewModel::closeSplitSheet
        )
    } else if (editingTx != null) {
        val suggestedKw = remember(editingTx.transaction.id, editingTx.transaction.merchantName) {
            viewModel.suggestKeyword(editingTx.transaction.merchantName)
        }
        EditTransactionSheet(
            transaction = editingTx.transaction,
            categoriesWithSubcategories = uiState.categoriesWithSubcategories,
            hideValues = uiState.hideValues,
            currency = uiState.currency,
            suggestedKeyword = suggestedKw,
            hasExactKeywordRule = viewModel.isExactKeywordSaved(suggestedKw),
            onSave = { txId, amountCents, merchantName, categoryId, subcategoryId, timestamp, notes ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.updateTransaction(
                    transactionId = txId,
                    amountCents = amountCents,
                    merchantName = merchantName,
                    categoryId = categoryId,
                    subcategoryId = subcategoryId,
                    timestamp = timestamp,
                    notes = notes
                )
            },
            onOpenSplit = viewModel::openSplitFromEditing,
            onCreateAutoRule = viewModel::createAutoRule,
            onDelete = viewModel::deleteTransaction,
            onDeleteFutureInstallments = viewModel::deleteInstallmentsFrom,
            onDismiss = viewModel::closeTransactionDetail
        )
    } else {
        uiState.selectedCategoryDetail?.let { detailState ->
            CategoryDetailSheet(
                detailState = detailState,
                hideValues = uiState.hideValues,
                currency = uiState.currency,
                formatDateTime = { ts -> formatTransactionDateTime(ts, activeLocale) },
                onTransactionClick = viewModel::openTransactionDetail,
                onDeleteTransaction = viewModel::deleteTransaction,
                onDeleteFutureInstallments = viewModel::deleteInstallmentsFrom,
                onDismiss = viewModel::closeCategoryDetail
            )
        }
    }

    if (uiState.isAddTransactionSheetVisible) {
        AddTransactionSheet(
            categoriesWithSubcategories = uiState.categoriesWithSubcategories,
            currency = uiState.currency,
            onSave = { amountCents, merchantName, categoryId, subcategoryId, timestamp, notes, installmentCount, installmentMode ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.addManualTransaction(
                    amountCents = amountCents,
                    merchantName = merchantName,
                    categoryId = categoryId,
                    subcategoryId = subcategoryId,
                    timestamp = timestamp,
                    notes = notes,
                    installmentCount = installmentCount,
                    installmentMode = installmentMode
                )
            },
            onDismiss = viewModel::closeAddTransactionSheet
        )
    }

    if (uiState.isEditProfileSheetVisible) {
        EditProfileSheet(
            initialUserName = uiState.userName,
            initialAvatarBadge = uiState.userAvatarBadge,
            onSave = viewModel::saveProfile,
            onDismiss = viewModel::closeEditProfileSheet
        )
    }
}

@Composable
private fun DashboardHeader(
    userName: String,
    userAvatarBadge: String,
    hideValues: Boolean,
    periodLabel: String,
    periodRangeLabel: String,
    activeLocale: Locale,
    canGoNextMonth: Boolean,
    onAvatarClick: () -> Unit,
    onToggleHideValues: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    val greeting = remember(userName, activeLocale) {
        GreetingFormatter.formatGreeting(LocalTime.now().hour, userName, activeLocale)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatarBadge(
                userName = userName,
                badgeKey = userAvatarBadge,
                size = 36.dp,
                onClick = onAvatarClick
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MerakiTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.dashboard_brand_title),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MerakiAcidLime
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onToggleHideValues,
                shape = CircleShape,
                color = MerakiSurface,
                border = BorderStroke(1.dp, MerakiBorder),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (hideValues) {
                            Icons.Rounded.VisibilityOff
                        } else {
                            Icons.Rounded.Visibility
                        },
                        contentDescription = stringResource(
                            if (hideValues) R.string.dashboard_show_values else R.string.dashboard_hide_values
                        ),
                        tint = if (hideValues) MerakiAcidLime else MerakiTextSecondary,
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
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = periodLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MerakiTextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = periodRangeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MerakiTextSecondary,
                            maxLines = 1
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
                            tint = if (canGoNextMonth) {
                                MerakiTextPrimary
                            } else {
                                MerakiTextSecondary.copy(alpha = 0.35f)
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroBalanceSection(
    remainingCents: Long,
    overallUsagePercent: Double,
    cyclePace: CyclePaceInfo,
    suggestedDailyExpenseCents: Long?,
    hideValues: Boolean,
    currency: SupportedCurrency
) {
    val activeLocale = AppLanguageManager.resolveActiveLocale(LocalContext.current)
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.dashboard_available_in_cycle),
            style = MaterialTheme.typography.bodyMedium,
            color = MerakiTextSecondary
        )
        Spacer(modifier = Modifier.height(6.dp))
        MaskedAmountText(
            amountCents = remainingCents,
            hideValues = hideValues,
            currency = currency,
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = 40.sp,
                lineHeight = 46.sp
            ),
            color = if (remainingCents < 0L) MerakiAlertCritical else MerakiTextPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(
                R.string.dashboard_budget_usage_subtitle,
                CurrencyFormatter.formatPercentage(overallUsagePercent, locale = activeLocale)
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MerakiTextSecondary
        )
        if (cyclePace.isCurrentCycle && suggestedDailyExpenseCents != null) {
            Spacer(modifier = Modifier.height(8.dp))
            val daysUntilNextText = formatDaysCount(cyclePace.daysUntilNextCycle)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MerakiSurface,
                border = BorderStroke(1.dp, MerakiBorder)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(
                                R.string.dashboard_pace_prefix,
                                cyclePace.daysElapsed,
                                cyclePace.totalDays
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MerakiTextSecondary
                        )
                        MaskedAmountText(
                            amountCents = suggestedDailyExpenseCents,
                            hideValues = hideValues,
                            currency = currency,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MerakiAcidLime
                        )
                        Text(
                            text = stringResource(R.string.dashboard_pace_per_day),
                            style = MaterialTheme.typography.labelSmall,
                            color = MerakiTextSecondary
                        )
                    }
                    if (cyclePace.daysUntilNextCycle > 0) {
                        Text(
                            text = stringResource(R.string.dashboard_next_cycle_in, daysUntilNextText),
                            style = MaterialTheme.typography.labelSmall,
                            color = MerakiTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCardsRow(
    totalIncomeCents: Long,
    totalSpentCents: Long,
    hideValues: Boolean,
    currency: SupportedCurrency
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MerakiCard(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MerakiAcidLime),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountBalanceWallet,
                    contentDescription = null,
                    tint = MerakiOnAcidLime,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.dashboard_budgeted),
                style = MaterialTheme.typography.labelMedium,
                color = MerakiTextSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            MaskedAmountText(
                amountCents = totalIncomeCents,
                hideValues = hideValues,
                currency = currency,
                style = MaterialTheme.typography.titleMedium,
                color = MerakiTextPrimary
            )
        }

        MerakiHighlightCard(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MerakiBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Payments,
                    contentDescription = null,
                    tint = MerakiAcidLime,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.dashboard_spent),
                style = MaterialTheme.typography.labelMedium,
                color = MerakiTextSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            MaskedAmountText(
                amountCents = totalSpentCents,
                hideValues = hideValues,
                currency = currency,
                style = MaterialTheme.typography.titleMedium,
                color = MerakiTextPrimary
            )
        }
    }
}

@Composable
private fun PendingBanner(
    pendingCount: Int,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MerakiAcidLime.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, MerakiAcidLime.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Inbox,
                    contentDescription = null,
                    tint = MerakiAcidLime,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (pendingCount == 1) {
                        stringResource(R.string.dashboard_pending_banner_one)
                    } else {
                        stringResource(R.string.dashboard_pending_banner_many, pendingCount)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MerakiAcidLime
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(R.string.dashboard_pending_banner_desc),
                tint = MerakiAcidLime
            )
        }
    }
}

@Composable
private fun CategoryBudgetCard(
    summary: CategoryBudgetSummary,
    cyclePace: CyclePaceInfo,
    hideValues: Boolean,
    currency: SupportedCurrency,
    activeLocale: Locale,
    onClick: () -> Unit
) {
    val isGoal = summary.category.type == CategoryType.GOAL
    val showPaceMarker = !isGoal && cyclePace.isCurrentCycle
    val paceStatus = CyclePaceCalculator.evaluateCategoryPace(
        usageRatio = summary.usageRatio,
        pace = cyclePace,
        type = summary.category.type
    )
    val showFastPaceWarning = paceStatus == SpendingPaceStatus.FAST_PACE &&
        summary.alertLevel != BudgetAlertLevel.EXCEEDED_100
    val statusColor = when (summary.alertLevel) {
        BudgetAlertLevel.EXCEEDED_100 -> MerakiAlertCritical
        BudgetAlertLevel.WARNING_80 -> MerakiAlertWarning
        BudgetAlertLevel.GOAL_REACHED -> MerakiAcidLime
        BudgetAlertLevel.NORMAL -> MerakiTextSecondary
    }
    val rightStatusText = when {
        isGoal && summary.alertLevel == BudgetAlertLevel.GOAL_REACHED ->
            stringResource(R.string.category_detail_status_goal_reached)
        isGoal -> stringResource(
            R.string.dashboard_status_goal_missing,
            CurrencyFormatter.formatOrMask(summary.remainingCents.coerceAtLeast(0L), hideValues, currency)
        )
        summary.remainingCents < 0L -> stringResource(
            R.string.dashboard_status_exceeded,
            CurrencyFormatter.formatOrMask(-summary.remainingCents, hideValues, currency)
        )
        else -> stringResource(
            R.string.dashboard_status_remaining,
            CurrencyFormatter.formatOrMask(summary.remainingCents, hideValues, currency)
        )
    }
    val progressValuesText = stringResource(
        R.string.dashboard_spent_of_allocated,
        CurrencyFormatter.formatOrMask(summary.spentCents, hideValues, currency),
        CurrencyFormatter.formatOrMask(summary.allocatedCents, hideValues, currency)
    )

    MerakiCard(
        onClick = onClick,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                val categoryAccent = CategoryIconMapper.accentColorFor(summary.category.colorHex)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(categoryAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CategoryIconMapper.iconFor(summary.category.iconKey),
                        contentDescription = null,
                        tint = categoryAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = summary.category.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MerakiTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = CircleShape,
                color = if (isGoal) MerakiAcidLime.copy(alpha = 0.14f) else MerakiSurfaceElevated
            ) {
                Text(
                    text = stringResource(if (isGoal) R.string.common_goal_badge else R.string.common_cap_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isGoal) MerakiAcidLime else MerakiTextSecondary,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedContent(
                targetState = progressValuesText,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                },
                label = "CategorySpentMask"
            ) { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MerakiTextPrimary
                )
            }
            AnimatedContent(
                targetState = rightStatusText,
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                },
                label = "CategoryRemainingMask"
            ) { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = statusColor
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BudgetProgressBar(
                progress = summary.usageRatio,
                categoryType = summary.category.type,
                paceRatio = if (showPaceMarker) cyclePace.elapsedRatio else null,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = CurrencyFormatter.formatPercentage(summary.usagePercent, locale = activeLocale),
                style = MaterialTheme.typography.labelMedium,
                color = if (summary.alertLevel == BudgetAlertLevel.NORMAL) MerakiTextSecondary else statusColor
            )
        }

        if (showFastPaceWarning) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.dashboard_pace_above_cycle, cyclePace.elapsedPercent),
                style = MaterialTheme.typography.labelSmall,
                color = MerakiAlertWarning
            )
        }
    }
}

@Composable
private fun RecentTransactionRow(
    item: DashboardTransactionItem,
    hideValues: Boolean,
    currency: SupportedCurrency,
    formattedDate: String,
    onClick: () -> Unit
) {
    MerakiCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                val txAccent = CategoryIconMapper.accentColorFor(item.categoryColorHex)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(txAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CategoryIconMapper.iconFor(item.categoryIconKey),
                        contentDescription = null,
                        tint = txAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.transaction.merchantName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MerakiTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.transaction.installmentNumber != null &&
                            item.transaction.installmentTotal != null &&
                            item.transaction.installmentTotal > 1
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MerakiAcidLime.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "${item.transaction.installmentNumber}/${item.transaction.installmentTotal}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MerakiAcidLime,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    val categoryLabel = if (!item.subcategoryName.isNullOrBlank()) {
                        "${item.subcategoryName} · ${item.categoryName}"
                    } else {
                        item.categoryName
                    }
                    Text(
                        text = "$categoryLabel · $formattedDate",
                        style = MaterialTheme.typography.bodySmall,
                        color = MerakiTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            MaskedAmountText(
                amountCents = item.transaction.amountCents,
                hideValues = hideValues,
                currency = currency,
                style = MaterialTheme.typography.titleSmall,
                color = MerakiTextPrimary,
                contentAlignment = Alignment.CenterEnd
            )
        }
    }
}

private fun formatTransactionDateTime(epochMillis: Long, locale: Locale): String {
    val dateTime = Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
    val isPt = AppLanguage.isPortuguese(locale)
    val monthLabel = BillingCycleCalculator.formatShortMonth(
        monthNumber = dateTime.monthValue,
        locale = locale,
        capitalized = !isPt
    )
    return if (isPt) {
        "%02d %s · %02d:%02d".format(
            Locale.US,
            dateTime.dayOfMonth,
            monthLabel,
            dateTime.hour,
            dateTime.minute
        )
    } else {
        "%s %02d · %02d:%02d".format(
            Locale.US,
            monthLabel,
            dateTime.dayOfMonth,
            dateTime.hour,
            dateTime.minute
        )
    }
}
