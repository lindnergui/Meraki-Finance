package com.meraki.financas.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.meraki.financas.R
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.ui.components.BudgetProgressBar
import com.meraki.financas.ui.components.CategoryIconMapper
import com.meraki.financas.ui.components.MaskedAmountText
import com.meraki.financas.ui.components.MerakiCard
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiAlertCritical
import com.meraki.financas.ui.theme.MerakiAlertWarning
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import com.meraki.financas.ui.util.AppLanguageManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryDetailSheet(
    detailState: CategoryDetailSheetState,
    hideValues: Boolean,
    currency: SupportedCurrency = SupportedCurrency.BRL,
    formatDateTime: (Long) -> String,
    onTransactionClick: (Long) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onDeleteFutureInstallments: (groupId: String, fromInstallmentNumber: Int) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var transactionPendingDelete by remember { mutableStateOf<DashboardTransactionItem?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MerakiSurface,
        contentColor = MerakiTextPrimary
    ) {
        val summary = detailState.summary
        val activeLocale = AppLanguageManager.resolveActiveLocale(LocalContext.current)
        val statusColor = when (summary.alertLevel) {
            BudgetAlertLevel.EXCEEDED_100 -> MerakiAlertCritical
            BudgetAlertLevel.WARNING_80 -> MerakiAlertWarning
            BudgetAlertLevel.GOAL_REACHED -> MerakiAcidLime
            BudgetAlertLevel.NORMAL -> MerakiTextSecondary
        }
        val statusLabel = when {
            summary.category.type == CategoryType.GOAL &&
                summary.alertLevel == BudgetAlertLevel.GOAL_REACHED ->
                stringResource(R.string.category_detail_status_goal_reached)
            summary.category.type == CategoryType.GOAL -> stringResource(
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

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                val headerAccent = CategoryIconMapper.accentColorFor(summary.category.colorHex)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(headerAccent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = CategoryIconMapper.iconFor(summary.category.iconKey),
                                contentDescription = null,
                                tint = headerAccent
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = summary.category.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = MerakiTextPrimary
                            )
                            Text(
                                text = stringResource(
                                    R.string.category_detail_header_subtitle,
                                    stringResource(
                                        if (summary.category.type == CategoryType.GOAL) {
                                            R.string.common_goal_full_label
                                        } else {
                                            R.string.common_cap_full_label
                                        }
                                    ),
                                    summary.category.percentage
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MerakiTextSecondary
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = statusColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = CurrencyFormatter.formatPercentage(summary.usagePercent, locale = activeLocale),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (statusColor == MerakiTextSecondary) MerakiAcidLime else statusColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            item {
                MerakiCard(contentPadding = PaddingValues(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(
                                R.string.dashboard_spent_of_allocated,
                                CurrencyFormatter.formatOrMask(summary.spentCents, hideValues, currency),
                                CurrencyFormatter.formatOrMask(summary.allocatedCents, hideValues, currency)
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = MerakiTextPrimary
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    BudgetProgressBar(
                        progress = summary.usageRatio,
                        categoryType = summary.category.type
                    )
                }
            }

            if (detailState.subcategoriesBreakdown.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.category_detail_by_subcategory),
                        style = MaterialTheme.typography.titleSmall,
                        color = MerakiTextPrimary
                    )
                }

                item {
                    MerakiCard(contentPadding = PaddingValues(16.dp)) {
                        detailState.subcategoriesBreakdown.forEachIndexed { index, sub ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = sub.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MerakiTextPrimary
                                    )
                                    Text(
                                        text = stringResource(R.string.category_detail_tx_count, sub.transactionCount),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MerakiTextSecondary
                                    )
                                }
                                MaskedAmountText(
                                    amountCents = sub.totalCents,
                                    hideValues = hideValues,
                                    currency = currency,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MerakiAcidLime,
                                    contentAlignment = Alignment.CenterEnd
                                )
                            }
                            if (index < detailState.subcategoriesBreakdown.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    color = MerakiBorder
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.category_detail_cycle_transactions),
                    style = MaterialTheme.typography.titleSmall,
                    color = MerakiTextPrimary
                )
            }

            if (detailState.transactions.isEmpty()) {
                item {
                    MerakiCard(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = stringResource(R.string.category_detail_empty_transactions),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MerakiTextSecondary
                        )
                    }
                }
            } else {
                items(detailState.transactions, key = { "detail_tx_${it.transaction.id}" }) { item ->
                    MerakiCard(
                        onClick = { onTransactionClick(item.transaction.id) },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = item.transaction.merchantName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MerakiTextPrimary,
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
                                val subtitle = buildString {
                                    if (!item.subcategoryName.isNullOrBlank()) {
                                        append(item.subcategoryName)
                                        append(" · ")
                                    }
                                    append(formatDateTime(item.transaction.timestamp))
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MerakiTextSecondary
                                )
                                if (!item.transaction.notes.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = item.transaction.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MerakiTextSecondary
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                MaskedAmountText(
                                    amountCents = item.transaction.amountCents,
                                    hideValues = hideValues,
                                    currency = currency,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MerakiTextPrimary,
                                    contentAlignment = Alignment.CenterEnd
                                )
                                IconButton(
                                    onClick = { transactionPendingDelete = item },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.category_detail_delete_tx_desc),
                                        tint = MerakiTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    transactionPendingDelete?.let { txItem ->
        val tx = txItem.transaction
        val groupId = tx.installmentGroupId
        val number = tx.installmentNumber
        DeleteTransactionDialog(
            merchantName = tx.merchantName,
            amountCents = tx.amountCents,
            hideValues = hideValues,
            currency = currency,
            installmentNumber = tx.installmentNumber,
            installmentTotal = tx.installmentTotal,
            onConfirm = {
                onDeleteTransaction(tx.id)
                transactionPendingDelete = null
            },
            onDeleteFutureInstallments = if (groupId != null && number != null) {
                {
                    onDeleteFutureInstallments(groupId, number)
                    transactionPendingDelete = null
                }
            } else {
                null
            },
            onDismiss = { transactionPendingDelete = null }
        )
    }
}

@Composable
fun DeleteTransactionDialog(
    merchantName: String,
    amountCents: Long,
    hideValues: Boolean = false,
    currency: SupportedCurrency = SupportedCurrency.BRL,
    installmentNumber: Int? = null,
    installmentTotal: Int? = null,
    onConfirm: () -> Unit,
    onDeleteFutureInstallments: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val instNum = installmentNumber
    val instTotal = installmentTotal
    val isInstallmentDelete = onDeleteFutureInstallments != null &&
        instNum != null &&
        instTotal != null &&
        instTotal > 1

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MerakiSurface,
        titleContentColor = MerakiTextPrimary,
        textContentColor = MerakiTextSecondary,
        title = {
            Text(
                text = if (isInstallmentDelete && instNum != null && instTotal != null) {
                    stringResource(
                        R.string.category_detail_delete_installment_title,
                        instNum,
                        instTotal
                    )
                } else {
                    stringResource(R.string.category_detail_delete_single_title)
                },
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            val formatted = CurrencyFormatter.formatOrMask(amountCents, hideValues, currency)
            Text(
                text = if (isInstallmentDelete) {
                    stringResource(
                        R.string.category_detail_delete_installment_message,
                        "$merchantName ($formatted)"
                    )
                } else {
                    stringResource(
                        R.string.category_detail_delete_single_message,
                        merchantName,
                        formatted
                    )
                },
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            if (isInstallmentDelete) {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = onConfirm) {
                        Text(
                            text = stringResource(R.string.category_detail_delete_only_this),
                            color = MerakiAcidLime
                        )
                    }
                    TextButton(onClick = { onDeleteFutureInstallments?.invoke() }) {
                        Text(
                            text = stringResource(R.string.category_detail_delete_this_and_next),
                            color = MerakiAlertCritical
                        )
                    }
                }
            } else {
                TextButton(onClick = onConfirm) {
                    Text(
                        text = stringResource(R.string.common_delete),
                        color = MerakiAlertCritical
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.common_cancel),
                    color = MerakiTextSecondary
                )
            }
        }
    )
}
