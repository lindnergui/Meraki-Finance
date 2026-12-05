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
import androidx.compose.ui.unit.dp
import com.meraki.financas.domain.model.BudgetAlertLevel
import com.meraki.financas.domain.model.CategoryType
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryDetailSheet(
    detailState: CategoryDetailSheetState,
    hideValues: Boolean,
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
        val statusColor = when (summary.alertLevel) {
            BudgetAlertLevel.EXCEEDED_100 -> MerakiAlertCritical
            BudgetAlertLevel.WARNING_80 -> MerakiAlertWarning
            BudgetAlertLevel.GOAL_REACHED -> MerakiAcidLime
            BudgetAlertLevel.NORMAL -> MerakiTextSecondary
        }
        val statusLabel = when {
            summary.category.type == CategoryType.GOAL &&
                summary.alertLevel == BudgetAlertLevel.GOAL_REACHED -> "Meta atingida"
            summary.category.type == CategoryType.GOAL ->
                "Faltam ${CurrencyFormatter.formatOrMask(summary.remainingCents.coerceAtLeast(0L), hideValues)}"
            summary.remainingCents < 0L ->
                "Estourou ${CurrencyFormatter.formatOrMask(-summary.remainingCents, hideValues)}"
            else ->
                "Restam ${CurrencyFormatter.formatOrMask(summary.remainingCents, hideValues)}"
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
                                text = if (summary.category.type == CategoryType.GOAL) {
                                    "Meta de aporte • ${summary.category.percentage}%"
                                } else {
                                    "Teto de gasto • ${summary.category.percentage}%"
                                },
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
                            text = CurrencyFormatter.formatPercentage(summary.usagePercent),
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
                            text = "${CurrencyFormatter.formatOrMask(summary.spentCents, hideValues)} de ${CurrencyFormatter.formatOrMask(summary.allocatedCents, hideValues)}",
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
                        text = "Por subcategoria",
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
                                        text = "${sub.transactionCount} lançamento(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MerakiTextSecondary
                                    )
                                }
                                MaskedAmountText(
                                    amountCents = sub.totalCents,
                                    hideValues = hideValues,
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
                    text = "Lançamentos no ciclo",
                    style = MaterialTheme.typography.titleSmall,
                    color = MerakiTextPrimary
                )
            }

            if (detailState.transactions.isEmpty()) {
                item {
                    MerakiCard(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = "Nenhum lançamento confirmado nesta categoria neste ciclo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MerakiTextSecondary
                        )
                    }
                }
            } else {
                items(detailState.transactions, key = { it.transaction.id }) { item ->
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
                                        contentDescription = "Excluir lançamento",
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
    installmentNumber: Int? = null,
    installmentTotal: Int? = null,
    onConfirm: () -> Unit,
    onDeleteFutureInstallments: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val isInstallmentDelete = onDeleteFutureInstallments != null &&
        installmentNumber != null &&
        installmentTotal != null &&
        installmentTotal > 1

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MerakiSurface,
        titleContentColor = MerakiTextPrimary,
        textContentColor = MerakiTextSecondary,
        title = {
            Text(
                text = if (isInstallmentDelete) {
                    "Excluir parcela $installmentNumber/$installmentTotal?"
                } else {
                    "Excluir lançamento?"
                },
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = if (isInstallmentDelete) {
                    "Deseja excluir somente a parcela $installmentNumber/$installmentTotal de \"$merchantName\" (${CurrencyFormatter.formatOrMask(amountCents, hideValues)}) ou também todas as próximas parcelas?"
                } else {
                    "Deseja remover \"$merchantName\" (${CurrencyFormatter.formatOrMask(amountCents, hideValues)}) deste ciclo?"
                },
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            if (isInstallmentDelete) {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = onConfirm) {
                        Text(
                            text = "Excluir só esta parcela",
                            color = MerakiAcidLime
                        )
                    }
                    TextButton(onClick = { onDeleteFutureInstallments?.invoke() }) {
                        Text(
                            text = "Excluir esta e as próximas",
                            color = MerakiAlertCritical
                        )
                    }
                }
            } else {
                TextButton(onClick = onConfirm) {
                    Text(
                        text = "Excluir",
                        color = MerakiAlertCritical
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cancelar",
                    color = MerakiTextSecondary
                )
            }
        }
    )
}
