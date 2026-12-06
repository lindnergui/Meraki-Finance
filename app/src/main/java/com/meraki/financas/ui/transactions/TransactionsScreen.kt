package com.meraki.financas.ui.transactions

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meraki.financas.R
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.usecase.EnrichedTransaction
import com.meraki.financas.domain.usecase.TransactionOriginFilter
import com.meraki.financas.domain.usecase.TransactionPeriodFilter
import com.meraki.financas.domain.usecase.TransactionSortOrder
import com.meraki.financas.domain.util.BillingCycleCalculator
import com.meraki.financas.ui.components.CategoryIconMapper
import com.meraki.financas.ui.components.MaskedAmountText
import com.meraki.financas.ui.components.MerakiButtonVariant
import com.meraki.financas.ui.components.MerakiCard
import com.meraki.financas.ui.components.MerakiHighlightCard
import com.meraki.financas.ui.components.MerakiPillButton
import com.meraki.financas.ui.components.horizontalFadingEdge
import com.meraki.financas.ui.pending.PendingViewModel
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiAlertCritical
import com.meraki.financas.ui.theme.MerakiAlertWarning
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import com.meraki.financas.ui.util.AppLanguageManager
import com.meraki.financas.ui.util.labelRes
import org.koin.androidx.compose.koinViewModel
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

@Composable
fun TransactionsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TransactionsViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var lastEvent by remember { mutableStateOf<TransactionsEvent.ShowSnackbar?>(null) }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val activeLocale = remember(context) { AppLanguageManager.resolveActiveLocale(context) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is TransactionsEvent.ShowSnackbar -> {
                    lastEvent = event
                    snackbarHostState.showSnackbar(
                        message = event.message.asString(context),
                        duration = SnackbarDuration.Short
                    )
                }
            }
        }
    }

    val periodListState = rememberLazyListState()
    val categoryListState = rememberLazyListState()
    val originSortListState = rememberLazyListState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val result = uiState.result
        if (uiState.isLoading || result == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MerakiAcidLime)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.common_back),
                                    tint = MerakiTextPrimary
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.transactions_title),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MerakiTextPrimary
                                )
                                Text(
                                    text = stringResource(
                                        R.string.transactions_subtitle,
                                        result.currentCycleLabel
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MerakiTextSecondary
                                )
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = uiState.filter.query,
                        onValueChange = viewModel::updateQuery,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.transactions_search_placeholder)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MerakiAcidLime
                            )
                        },
                        trailingIcon = {
                            if (uiState.filter.query.isNotEmpty()) {
                                IconButton(onClick = { viewModel.updateQuery("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.transactions_clear_search),
                                        tint = MerakiTextSecondary
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        ),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MerakiSurfaceElevated,
                            unfocusedContainerColor = MerakiSurfaceElevated,
                            focusedBorderColor = MerakiAcidLime,
                            unfocusedBorderColor = MerakiBorder,
                            focusedTextColor = MerakiTextPrimary,
                            unfocusedTextColor = MerakiTextPrimary,
                            focusedPlaceholderColor = MerakiTextSecondary.copy(alpha = 0.7f),
                            unfocusedPlaceholderColor = MerakiTextSecondary.copy(alpha = 0.7f),
                            cursorColor = MerakiAcidLime
                        )
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LazyRow(
                            state = periodListState,
                            modifier = Modifier.horizontalFadingEdge(periodListState),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(TransactionPeriodFilter.entries, key = { it.name }) { period ->
                                LedgerFilterChip(
                                    label = stringResource(period.labelRes()),
                                    isSelected = uiState.filter.period == period,
                                    onClick = { viewModel.selectPeriod(period) }
                                )
                            }
                        }

                        LazyRow(
                            state = categoryListState,
                            modifier = Modifier.horizontalFadingEdge(categoryListState),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item(key = "cat_all") {
                                LedgerFilterChip(
                                    label = stringResource(R.string.transactions_all_categories),
                                    isSelected = uiState.filter.categoryId == null,
                                    onClick = { viewModel.selectCategory(null) }
                                )
                            }
                            items(result.categoriesWithSubcategories, key = { "cat_${it.category.id}" }) { catGroup ->
                                LedgerFilterChip(
                                    label = catGroup.category.name,
                                    isSelected = uiState.filter.categoryId == catGroup.category.id,
                                    onClick = { viewModel.selectCategory(catGroup.category.id) }
                                )
                            }
                        }

                        LazyRow(
                            state = originSortListState,
                            modifier = Modifier.horizontalFadingEdge(originSortListState),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(TransactionOriginFilter.entries, key = { "orig_${it.name}" }) { origin ->
                                LedgerFilterChip(
                                    label = stringResource(origin.labelRes()),
                                    isSelected = uiState.filter.origin == origin,
                                    onClick = { viewModel.selectOrigin(origin) }
                                )
                            }
                            items(TransactionSortOrder.entries, key = { "sort_${it.name}" }) { order ->
                                LedgerFilterChip(
                                    label = stringResource(order.labelRes()),
                                    isSelected = uiState.filter.sortOrder == order,
                                    onClick = { viewModel.selectSortOrder(order) }
                                )
                            }
                        }
                    }
                }

                item {
                    MerakiHighlightCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (result.totalCount == 1) {
                                        stringResource(R.string.transactions_count_one)
                                    } else {
                                        stringResource(R.string.transactions_count_many, result.totalCount)
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MerakiTextPrimary
                                )
                                Text(
                                    text = stringResource(R.string.transactions_filtered_total),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MerakiTextSecondary
                                )
                            }
                            MaskedAmountText(
                                amountCents = result.totalAmountCents,
                                hideValues = uiState.hideValues,
                                currency = uiState.currency,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MerakiAcidLime,
                                contentAlignment = Alignment.CenterEnd
                            )
                        }
                    }
                }

                if (result.items.isEmpty()) {
                    item {
                        MerakiCard(contentPadding = PaddingValues(24.dp)) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = stringResource(R.string.transactions_empty_filtered_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MerakiTextPrimary
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.transactions_empty_filtered_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MerakiTextSecondary
                                )
                                if (uiState.hasActiveFilters) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    MerakiPillButton(
                                        text = stringResource(R.string.transactions_clear_filters),
                                        variant = MerakiButtonVariant.Secondary,
                                        onClick = viewModel::clearFilters
                                    )
                                }
                            }
                        }
                    }
                } else if (uiState.filter.sortOrder == TransactionSortOrder.NEWEST_FIRST) {
                    result.dateGroups.forEach { group ->
                        item(key = "header_${group.date}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = group.headerLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MerakiAcidLime
                                )
                                MaskedAmountText(
                                    amountCents = group.totalCents,
                                    hideValues = uiState.hideValues,
                                    currency = uiState.currency,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MerakiTextSecondary,
                                    contentAlignment = Alignment.CenterEnd
                                )
                            }
                        }

                        items(group.items, key = { "tx_${it.transaction.id}" }) { item ->
                            LedgerTransactionRow(
                                item = item,
                                hideValues = uiState.hideValues,
                                currency = uiState.currency,
                                formattedTime = formatLedgerTime(item.transaction.timestamp),
                                activeLocale = activeLocale,
                                onClick = { viewModel.openEditSheet(item.transaction.id) }
                            )
                        }
                    }
                } else {
                    items(result.items, key = { "tx_${it.transaction.id}" }) { item ->
                        LedgerTransactionRow(
                            item = item,
                            hideValues = uiState.hideValues,
                            currency = uiState.currency,
                            formattedTime = formatLedgerDateTime(item.transaction.timestamp, activeLocale),
                            activeLocale = activeLocale,
                            onClick = { viewModel.openEditSheet(item.transaction.id) }
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) { data ->
            val accentColor = when {
                lastEvent?.isCritical == true -> MerakiAlertCritical
                lastEvent?.isWarning == true -> MerakiAlertWarning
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

    val categoriesWithSubs = uiState.result?.categoriesWithSubcategories.orEmpty()

    uiState.selectedForEdit?.let { item ->
        val suggestedKw = remember(item.transaction.id, item.transaction.merchantName) {
            viewModel.suggestKeyword(item.transaction.merchantName)
        }
        EditTransactionSheet(
            transaction = item.transaction,
            categoriesWithSubcategories = categoriesWithSubs,
            hideValues = uiState.hideValues,
            currency = uiState.currency,
            suggestedKeyword = suggestedKw,
            hasExactKeywordRule = viewModel.isExactKeywordSaved(suggestedKw),
            onSave = { txId, amountCents, merchantName, categoryId, subcategoryId, timestamp, notes ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.saveEditedTransaction(
                    transactionId = txId,
                    amountCents = amountCents,
                    merchantName = merchantName,
                    categoryId = categoryId,
                    subcategoryId = subcategoryId,
                    timestamp = timestamp,
                    notes = notes
                )
            },
            onOpenSplit = viewModel::openSplitFromEdit,
            onCreateAutoRule = viewModel::createAutoRule,
            onDelete = viewModel::deleteTransaction,
            onDeleteFutureInstallments = viewModel::deleteInstallmentsFrom,
            onDismiss = viewModel::closeEditSheet
        )
    }

    uiState.selectedForSplit?.let { item ->
        SplitTransactionSheet(
            totalAmountCents = item.transaction.amountCents,
            merchantName = item.transaction.merchantName,
            categoriesWithSubcategories = categoriesWithSubs,
            initialCategoryId = item.transaction.categoryId,
            initialSubcategoryId = item.transaction.subcategoryId,
            hideValues = uiState.hideValues,
            currency = uiState.currency,
            onConfirmSplit = { parts ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.confirmSplit(parts)
            },
            onDismiss = viewModel::closeSplitSheet
        )
    }
}

@Composable
private fun LedgerFilterChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isSelected) MerakiAcidLime else MerakiSurfaceElevated,
        border = if (isSelected) null else BorderStroke(1.dp, MerakiBorder)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (isSelected) MerakiOnAcidLime else MerakiTextPrimary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun LedgerTransactionRow(
    item: EnrichedTransaction,
    hideValues: Boolean,
    currency: SupportedCurrency,
    formattedTime: String,
    activeLocale: Locale,
    onClick: () -> Unit
) {
    val accentColor = CategoryIconMapper.accentColorFor(item.categoryColorHex)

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
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CategoryIconMapper.iconFor(item.categoryIconKey),
                        contentDescription = null,
                        tint = accentColor,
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
                        if (item.transaction.splitGroupId != null) {
                            Surface(
                                shape = CircleShape,
                                color = MerakiAcidLime.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = stringResource(R.string.dashboard_split_badge),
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
                    val originSuffix = if (item.transaction.origin == TransactionOrigin.NOTIFICATION) {
                        " · ${PendingViewModel.bankDisplayName(item.transaction.sourcePackage, activeLocale)}"
                    } else {
                        ""
                    }

                    Text(
                        text = "$categoryLabel · $formattedTime$originSuffix",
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

private fun formatLedgerTime(epochMillis: Long): String {
    val dateTime = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
    return "%02d:%02d".format(Locale.US, dateTime.hour, dateTime.minute)
}

private fun formatLedgerDateTime(epochMillis: Long, locale: Locale): String {
    val dateTime = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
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
