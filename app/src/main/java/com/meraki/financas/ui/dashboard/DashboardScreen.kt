package com.meraki.financas.ui.dashboard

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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.CategoryBudgetSummary
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.ui.components.BudgetProgressBar
import com.meraki.financas.ui.components.CategoryIconMapper
import com.meraki.financas.ui.components.MerakiCard
import com.meraki.financas.ui.components.MerakiHighlightCard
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
import org.koin.androidx.compose.koinViewModel
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

private val SHORT_MONTHS_PT_BR = listOf(
    "jan", "fev", "mar", "abr", "mai", "jun",
    "jul", "ago", "set", "out", "nov", "dez"
)

@Composable
fun DashboardScreen(
    contentPadding: PaddingValues,
    onOpenPending: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var lastSnackbarStyle by remember { mutableStateOf<DashboardEvent.ShowSnackbar?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is DashboardEvent.ShowSnackbar -> {
                    lastSnackbarStyle = event
                    snackbarHostState.showSnackbar(
                        message = event.message,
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
                item {
                    DashboardHeader(
                        periodLabel = overview.period.labelPtBr,
                        canGoNextMonth = uiState.canGoNextMonth,
                        onPreviousMonth = viewModel::previousMonth,
                        onNextMonth = viewModel::nextMonth
                    )
                }

                item {
                    HeroBalanceSection(
                        remainingCents = overview.remainingCents,
                        overallUsagePercent = overview.overallUsagePercent
                    )
                }

                item {
                    SummaryCardsRow(
                        totalIncomeCents = overview.totalIncomeCents,
                        totalSpentCents = overview.totalSpentCents
                    )
                }

                if (overview.pendingCount > 0) {
                    item {
                        PendingBanner(
                            pendingCount = overview.pendingCount,
                            onClick = onOpenPending
                        )
                    }
                }

                item {
                    Text(
                        text = "Seu Orçamento",
                        style = MaterialTheme.typography.titleMedium,
                        color = MerakiTextPrimary
                    )
                }

                items(overview.categories, key = { it.category.id }) { categorySummary ->
                    CategoryBudgetCard(
                        summary = categorySummary,
                        onClick = { viewModel.openCategoryDetail(categorySummary.category.id) }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Últimos lançamentos",
                        style = MaterialTheme.typography.titleMedium,
                        color = MerakiTextPrimary
                    )
                }

                if (uiState.recentTransactions.isEmpty()) {
                    item {
                        MerakiCard(contentPadding = PaddingValues(20.dp)) {
                            Text(
                                text = "Nenhum lançamento neste ciclo ainda",
                                style = MaterialTheme.typography.titleSmall,
                                color = MerakiTextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Toque em \"+ Novo gasto\" abaixo para registrar seu primeiro lançamento manual.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MerakiTextSecondary
                            )
                        }
                    }
                } else {
                    items(uiState.recentTransactions, key = { it.transaction.id }) { item ->
                        RecentTransactionRow(
                            item = item,
                            formattedDate = formatTransactionDateTime(item.transaction.timestamp),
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
                text = "Novo gasto",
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

    uiState.selectedCategoryDetail?.let { detailState ->
        CategoryDetailSheet(
            detailState = detailState,
            formatDateTime = ::formatTransactionDateTime,
            onDeleteTransaction = viewModel::deleteTransaction,
            onDismiss = viewModel::closeCategoryDetail
        )
    }

    if (uiState.isAddTransactionSheetVisible) {
        AddTransactionSheet(
            categoriesWithSubcategories = uiState.categoriesWithSubcategories,
            onSave = viewModel::addManualTransaction,
            onDismiss = viewModel::closeAddTransactionSheet
        )
    }

    uiState.selectedTransactionForDetail?.let { txItem ->
        TransactionActionDialog(
            item = txItem,
            formattedDate = formatTransactionDateTime(txItem.transaction.timestamp),
            onDelete = { viewModel.deleteTransaction(txItem.transaction.id) },
            onDismiss = viewModel::closeTransactionDetail
        )
    }
}

@Composable
private fun DashboardHeader(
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
            text = "meraki",
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = MerakiAcidLime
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
private fun HeroBalanceSection(
    remainingCents: Long,
    overallUsagePercent: Double
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Saldo disponível no mês",
            style = MaterialTheme.typography.bodyMedium,
            color = MerakiTextSecondary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = CurrencyFormatter.formatCents(remainingCents),
            style = MaterialTheme.typography.displayLarge.copy(
                fontSize = 40.sp,
                lineHeight = 46.sp
            ),
            color = if (remainingCents < 0L) MerakiAlertCritical else MerakiTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${CurrencyFormatter.formatPercentage(overallUsagePercent)} do orçamento utilizado",
            style = MaterialTheme.typography.labelMedium,
            color = MerakiTextSecondary
        )
    }
}

@Composable
private fun SummaryCardsRow(
    totalIncomeCents: Long,
    totalSpentCents: Long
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
                text = "Orçado",
                style = MaterialTheme.typography.labelMedium,
                color = MerakiTextSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = CurrencyFormatter.formatCents(totalIncomeCents),
                style = MaterialTheme.typography.titleMedium,
                color = MerakiTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
                text = "Utilizado",
                style = MaterialTheme.typography.labelMedium,
                color = MerakiTextSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = CurrencyFormatter.formatCents(totalSpentCents),
                style = MaterialTheme.typography.titleMedium,
                color = MerakiTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
                        "1 gasto aguardando categorização"
                    } else {
                        "$pendingCount gastos aguardando categorização"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MerakiAcidLime
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Ir para Pendentes",
                tint = MerakiAcidLime
            )
        }
    }
}

@Composable
private fun CategoryBudgetCard(
    summary: CategoryBudgetSummary,
    onClick: () -> Unit
) {
    val isGoal = summary.category.type == CategoryType.GOAL
    val statusColor = when (summary.alertLevel) {
        BudgetAlertLevel.EXCEEDED_100 -> MerakiAlertCritical
        BudgetAlertLevel.WARNING_80 -> MerakiAlertWarning
        BudgetAlertLevel.GOAL_REACHED -> MerakiAcidLime
        BudgetAlertLevel.NORMAL -> MerakiTextSecondary
    }
    val rightStatusText = when {
        isGoal && summary.alertLevel == BudgetAlertLevel.GOAL_REACHED -> "Meta atingida"
        isGoal -> "Faltam ${CurrencyFormatter.formatCents(summary.remainingCents.coerceAtLeast(0L))}"
        summary.remainingCents < 0L -> "Estourou ${CurrencyFormatter.formatCents(-summary.remainingCents)}"
        else -> "Restam ${CurrencyFormatter.formatCents(summary.remainingCents)}"
    }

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
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MerakiSurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CategoryIconMapper.iconFor(summary.category.iconKey),
                        contentDescription = null,
                        tint = MerakiAcidLime,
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
                    text = if (isGoal) "Meta" else "Teto",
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
            Text(
                text = "${CurrencyFormatter.formatCents(summary.spentCents)} de ${CurrencyFormatter.formatCents(summary.allocatedCents)}",
                style = MaterialTheme.typography.bodySmall,
                color = MerakiTextPrimary
            )
            Text(
                text = rightStatusText,
                style = MaterialTheme.typography.labelMedium,
                color = statusColor
            )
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
                modifier = Modifier.weight(1f)
            )
            Text(
                text = CurrencyFormatter.formatPercentage(summary.usagePercent),
                style = MaterialTheme.typography.labelMedium,
                color = if (summary.alertLevel == BudgetAlertLevel.NORMAL) MerakiTextSecondary else statusColor
            )
        }
    }
}

@Composable
private fun RecentTransactionRow(
    item: DashboardTransactionItem,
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
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MerakiSurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CategoryIconMapper.iconFor(item.categoryIconKey),
                        contentDescription = null,
                        tint = MerakiAcidLime,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.transaction.merchantName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MerakiTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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

            Text(
                text = CurrencyFormatter.formatCents(item.transaction.amountCents),
                style = MaterialTheme.typography.titleSmall,
                color = MerakiTextPrimary
            )
        }
    }
}

@Composable
private fun TransactionActionDialog(
    item: DashboardTransactionItem,
    formattedDate: String,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete) {
        DeleteTransactionDialog(
            merchantName = item.transaction.merchantName,
            amountCents = item.transaction.amountCents,
            onConfirm = onDelete,
            onDismiss = { confirmDelete = false }
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = MerakiSurface,
            titleContentColor = MerakiTextPrimary,
            textContentColor = MerakiTextSecondary,
            title = {
                Text(
                    text = item.transaction.merchantName,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = CurrencyFormatter.formatCents(item.transaction.amountCents),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MerakiAcidLime
                    )
                    Text(
                        text = buildString {
                            append(item.categoryName)
                            if (!item.subcategoryName.isNullOrBlank()) {
                                append(" · ")
                                append(item.subcategoryName)
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MerakiTextPrimary
                    )
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.bodySmall,
                        color = MerakiTextSecondary
                    )
                    if (!item.transaction.notes.isNullOrBlank()) {
                        Text(
                            text = "Obs.: ${item.transaction.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MerakiTextSecondary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = true }) {
                    Text("Excluir", color = MerakiAlertCritical)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Fechar", color = MerakiTextSecondary)
                }
            }
        )
    }
}

private fun formatTransactionDateTime(epochMillis: Long): String {
    val dateTime = Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
    val monthLabel = SHORT_MONTHS_PT_BR[dateTime.monthValue - 1]
    return "%02d %s · %02d:%02d".format(
        Locale.US,
        dateTime.dayOfMonth,
        monthLabel,
        dateTime.hour,
        dateTime.minute
    )
}
