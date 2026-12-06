package com.meraki.financas.ui.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.meraki.financas.R
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.TransactionEntity
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.model.TransactionOrigin
import com.meraki.financas.domain.util.BillingCycleCalculator
import com.meraki.financas.ui.components.CategoryIconMapper
import com.meraki.financas.ui.components.CurrencyInputField
import com.meraki.financas.ui.components.MerakiButtonVariant
import com.meraki.financas.ui.components.MerakiPillButton
import com.meraki.financas.ui.components.horizontalFadingEdge
import com.meraki.financas.ui.dashboard.DeleteTransactionDialog
import com.meraki.financas.ui.pending.PendingViewModel
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiAlertCritical
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import com.meraki.financas.ui.util.AppLanguageManager
import com.meraki.financas.ui.util.findFallbackSubcategoryId
import com.meraki.financas.ui.util.formatShortChipDate
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTransactionSheet(
    transaction: TransactionEntity,
    categoriesWithSubcategories: List<CategoryWithSubcategories>,
    hideValues: Boolean,
    currency: SupportedCurrency = SupportedCurrency.BRL,
    suggestedKeyword: String,
    hasExactKeywordRule: Boolean,
    onSave: (
        transactionId: Long,
        amountCents: Long,
        merchantName: String,
        categoryId: Long,
        subcategoryId: Long?,
        timestamp: Long,
        notes: String?
    ) -> Unit,
    onOpenSplit: () -> Unit,
    onCreateAutoRule: (rawKeyword: String, categoryId: Long, subcategoryId: Long?) -> Unit,
    onDelete: (Long) -> Unit,
    onDeleteFutureInstallments: (groupId: String, fromInstallmentNumber: Int) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    fun clearKeyboard() {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    val originalDateTime = remember(transaction.id, transaction.timestamp) {
        Instant.ofEpochMilli(transaction.timestamp).atZone(ZoneId.systemDefault())
    }

    var amountCents by remember(transaction.id) { mutableLongStateOf(transaction.amountCents) }
    var merchantName by remember(transaction.id) { mutableStateOf(transaction.merchantName) }
    var notes by remember(transaction.id) { mutableStateOf(transaction.notes.orEmpty()) }
    var selectedDate by remember(transaction.id) { mutableStateOf(originalDateTime.toLocalDate()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    var selectedCategoryId by remember(transaction.id, categoriesWithSubcategories) {
        mutableStateOf(
            transaction.categoryId?.takeIf { id ->
                categoriesWithSubcategories.any { it.category.id == id }
            } ?: categoriesWithSubcategories.firstOrNull()?.category?.id
        )
    }

    val selectedCategoryGroup = categoriesWithSubcategories.firstOrNull {
        it.category.id == selectedCategoryId
    } ?: categoriesWithSubcategories.firstOrNull()

    val sortedSubcategories = remember(selectedCategoryGroup) {
        selectedCategoryGroup?.subcategories?.sortedBy { it.displayOrder }.orEmpty()
    }

    var selectedSubcategoryId by remember(transaction.id) {
        mutableStateOf(transaction.subcategoryId)
    }

    LaunchedEffect(selectedCategoryGroup?.category?.id) {
        val currentIsValid = sortedSubcategories.any { it.id == selectedSubcategoryId }
        if (!currentIsValid) {
            selectedSubcategoryId = sortedSubcategories.findFallbackSubcategoryId()
        }
    }

    val context = LocalContext.current
    val activeLocale = remember(context) { AppLanguageManager.resolveActiveLocale(context) }
    val categoryListState = rememberLazyListState()
    val subcategoryListState = rememberLazyListState()

    val today = LocalDate.now()
    val yesterday = today.minusDays(1)
    val isToday = selectedDate == today
    val isYesterday = selectedDate == yesterday

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MerakiSurface,
        contentColor = MerakiTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.edit_tx_title),
                style = MaterialTheme.typography.titleLarge,
                color = MerakiTextPrimary
            )

            val hasOriginMeta = transaction.origin == TransactionOrigin.NOTIFICATION ||
                transaction.splitGroupId != null ||
                (transaction.installmentNumber != null && transaction.installmentTotal != null && transaction.installmentTotal > 1) ||
                transaction.recurringExpenseId != null
            if (hasOriginMeta) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (transaction.origin == TransactionOrigin.NOTIFICATION) {
                        Surface(
                            shape = CircleShape,
                            color = MerakiSurfaceElevated,
                            border = BorderStroke(1.dp, MerakiBorder)
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.transactions_captured_via,
                                    PendingViewModel.bankDisplayName(transaction.sourcePackage, activeLocale)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MerakiTextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (transaction.splitGroupId != null) {
                        Surface(
                            shape = CircleShape,
                            color = MerakiAcidLime.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = stringResource(R.string.dashboard_split_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MerakiAcidLime,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (transaction.installmentNumber != null &&
                        transaction.installmentTotal != null &&
                        transaction.installmentTotal > 1
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MerakiAcidLime.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.transactions_installment_badge,
                                    transaction.installmentNumber,
                                    transaction.installmentTotal
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MerakiAcidLime,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (transaction.recurringExpenseId != null) {
                        Surface(
                            shape = CircleShape,
                            color = MerakiSurfaceElevated,
                            border = BorderStroke(1.dp, MerakiBorder)
                        ) {
                            Text(
                                text = stringResource(R.string.transactions_recurring_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = MerakiTextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            CurrencyInputField(
                amountCents = amountCents,
                onAmountCentsChange = { amountCents = it },
                currency = currency,
                label = stringResource(R.string.common_amount),
                isHero = true
            )

            OutlinedTextField(
                value = merchantName,
                onValueChange = { merchantName = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.add_tx_where_label)) },
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Next,
                    capitalization = KeyboardCapitalization.Sentences
                ),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MerakiSurfaceElevated,
                    unfocusedContainerColor = MerakiSurfaceElevated,
                    focusedBorderColor = MerakiAcidLime,
                    unfocusedBorderColor = MerakiBorder,
                    focusedTextColor = MerakiTextPrimary,
                    unfocusedTextColor = MerakiTextPrimary,
                    focusedLabelColor = MerakiAcidLime,
                    unfocusedLabelColor = MerakiTextSecondary,
                    cursorColor = MerakiAcidLime
                )
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.common_category),
                    style = MaterialTheme.typography.labelMedium,
                    color = MerakiTextSecondary
                )
                LazyRow(
                    state = categoryListState,
                    modifier = Modifier.horizontalFadingEdge(categoryListState),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categoriesWithSubcategories, key = { "edit_cat_${it.category.id}" }) { item ->
                        val isSelected = item.category.id == selectedCategoryGroup?.category?.id
                        EditChoiceChip(
                            label = item.category.name,
                            isSelected = isSelected,
                            leadingIcon = CategoryIconMapper.iconFor(item.category.iconKey),
                            onClick = {
                                clearKeyboard()
                                selectedCategoryId = item.category.id
                            }
                        )
                    }
                }
            }

            if (sortedSubcategories.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.common_subcategory),
                        style = MaterialTheme.typography.labelMedium,
                        color = MerakiTextSecondary
                    )
                    LazyRow(
                        state = subcategoryListState,
                        modifier = Modifier.horizontalFadingEdge(subcategoryListState),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sortedSubcategories, key = { "edit_sub_${it.id}" }) { sub ->
                            EditChoiceChip(
                                label = sub.name,
                                isSelected = sub.id == selectedSubcategoryId,
                                onClick = {
                                    clearKeyboard()
                                    selectedSubcategoryId = sub.id
                                }
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.common_date),
                    style = MaterialTheme.typography.labelMedium,
                    color = MerakiTextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EditChoiceChip(
                        label = stringResource(R.string.common_today),
                        isSelected = isToday,
                        onClick = {
                            clearKeyboard()
                            selectedDate = today
                        }
                    )
                    EditChoiceChip(
                        label = stringResource(R.string.common_yesterday),
                        isSelected = isYesterday,
                        onClick = {
                            clearKeyboard()
                            selectedDate = yesterday
                        }
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    EditChoiceChip(
                        label = if (!isToday && !isYesterday) {
                            formatShortChipDate(selectedDate.dayOfMonth, selectedDate.monthValue)
                        } else {
                            stringResource(R.string.common_other_date)
                        },
                        isSelected = !isToday && !isYesterday,
                        leadingIcon = Icons.Rounded.CalendarToday,
                        onClick = {
                            clearKeyboard()
                            showDatePicker = true
                        }
                    )
                }
                Text(
                    text = formatEditDateLabel(
                        date = selectedDate,
                        today = today,
                        yesterday = yesterday,
                        todayLabel = stringResource(R.string.common_today),
                        yesterdayLabel = stringResource(R.string.common_yesterday),
                        locale = activeLocale
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MerakiTextSecondary
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.common_notes_optional)) },
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Done,
                    capitalization = KeyboardCapitalization.Sentences
                ),
                keyboardActions = KeyboardActions(onDone = { clearKeyboard() }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MerakiSurfaceElevated,
                    unfocusedContainerColor = MerakiSurfaceElevated,
                    focusedBorderColor = MerakiAcidLime,
                    unfocusedBorderColor = MerakiBorder,
                    focusedTextColor = MerakiTextPrimary,
                    unfocusedTextColor = MerakiTextPrimary,
                    focusedLabelColor = MerakiAcidLime,
                    unfocusedLabelColor = MerakiTextSecondary,
                    cursorColor = MerakiAcidLime
                )
            )

            val canSave = amountCents > 0L &&
                merchantName.isNotBlank() &&
                selectedCategoryGroup != null

            MerakiPillButton(
                text = stringResource(R.string.common_save_changes),
                enabled = canSave,
                onClick = {
                    val categoryId = selectedCategoryGroup?.category?.id ?: return@MerakiPillButton
                    clearKeyboard()
                    val preservedTime: LocalTime = originalDateTime.toLocalTime()
                    val updatedTimestamp = if (selectedDate == originalDateTime.toLocalDate()) {
                        transaction.timestamp
                    } else {
                        selectedDate
                            .atTime(preservedTime)
                            .atZone(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
                    }
                    onSave(
                        transaction.id,
                        amountCents,
                        merchantName,
                        categoryId,
                        selectedSubcategoryId,
                        updatedTimestamp,
                        notes.takeIf { it.isNotBlank() }
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )

            MerakiPillButton(
                text = stringResource(R.string.edit_tx_split_cta),
                variant = MerakiButtonVariant.Secondary,
                leadingIcon = Icons.AutoMirrored.Rounded.CallSplit,
                onClick = {
                    clearKeyboard()
                    onOpenSplit()
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (!hasExactKeywordRule && suggestedKeyword.isNotBlank() && selectedCategoryGroup != null) {
                MerakiPillButton(
                    text = stringResource(R.string.edit_tx_create_rule_cta, suggestedKeyword),
                    variant = MerakiButtonVariant.Secondary,
                    leadingIcon = Icons.Rounded.AutoAwesome,
                    onClick = {
                        clearKeyboard()
                        onCreateAutoRule(
                            suggestedKeyword,
                            selectedCategoryGroup.category.id,
                            selectedSubcategoryId
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            TextButton(
                onClick = { confirmDelete = true },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MerakiAlertCritical,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.edit_tx_delete_cta),
                    color = MerakiAlertCritical
                )
            }
        }
    }

    if (showDatePicker) {
        val initialMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            colors = DatePickerDefaults.colors(containerColor = MerakiSurface),
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            selectedDate = Instant.ofEpochMilli(utcMillis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.common_confirm), color = MerakiAcidLime)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.common_cancel), color = MerakiTextSecondary)
                }
            }
        ) {
            DatePicker(
                state = datePickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = MerakiSurface,
                    titleContentColor = MerakiTextPrimary,
                    headlineContentColor = MerakiTextPrimary,
                    weekdayContentColor = MerakiTextSecondary,
                    dayContentColor = MerakiTextPrimary,
                    selectedDayContainerColor = MerakiAcidLime,
                    selectedDayContentColor = MerakiOnAcidLime,
                    todayContentColor = MerakiAcidLime,
                    todayDateBorderColor = MerakiAcidLime
                )
            )
        }
    }

    if (confirmDelete) {
        val groupId = transaction.installmentGroupId
        val number = transaction.installmentNumber
        DeleteTransactionDialog(
            merchantName = transaction.merchantName,
            amountCents = transaction.amountCents,
            hideValues = hideValues,
            currency = currency,
            installmentNumber = transaction.installmentNumber,
            installmentTotal = transaction.installmentTotal,
            onConfirm = {
                confirmDelete = false
                onDelete(transaction.id)
            },
            onDeleteFutureInstallments = if (groupId != null && number != null) {
                {
                    confirmDelete = false
                    onDeleteFutureInstallments(groupId, number)
                }
            } else {
                null
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun EditChoiceChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    leadingIcon: ImageVector? = null
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isSelected) MerakiAcidLime else MerakiSurfaceElevated,
        border = if (isSelected) null else BorderStroke(1.dp, MerakiBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (isSelected) MerakiOnAcidLime else MerakiAcidLime,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (isSelected) MerakiOnAcidLime else MerakiTextPrimary
            )
        }
    }
}

private fun formatEditDateLabel(
    date: LocalDate,
    today: LocalDate,
    yesterday: LocalDate,
    todayLabel: String,
    yesterdayLabel: String,
    locale: Locale
): String {
    val isPt = AppLanguage.isPortuguese(locale)
    val shortMonth = BillingCycleCalculator.formatShortMonth(
        monthNumber = date.monthValue,
        locale = locale,
        capitalized = !isPt
    )
    val formatted = if (isPt) {
        "%02d %s %04d".format(Locale.US, date.dayOfMonth, shortMonth, date.year)
    } else {
        "%s %02d, %04d".format(Locale.US, shortMonth, date.dayOfMonth, date.year)
    }
    return when (date) {
        today -> "$todayLabel · $formatted"
        yesterday -> "$yesterdayLabel · $formatted"
        else -> formatted
    }
}
