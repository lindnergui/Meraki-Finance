package com.meraki.financas.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.util.BillingCycleCalculator
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.domain.util.InstallmentAmountMode
import com.meraki.financas.domain.util.InstallmentCalculator
import com.meraki.financas.ui.components.CategoryIconMapper
import com.meraki.financas.ui.components.CurrencyInputField
import com.meraki.financas.ui.components.MerakiPillButton
import com.meraki.financas.ui.components.horizontalFadingEdge
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import com.meraki.financas.ui.util.AppLanguageManager
import com.meraki.financas.ui.util.findFallbackSubcategoryId
import com.meraki.financas.ui.util.formatShortChipDate
import com.meraki.financas.ui.util.labelRes
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTransactionSheet(
    categoriesWithSubcategories: List<CategoryWithSubcategories>,
    currency: SupportedCurrency = SupportedCurrency.BRL,
    onSave: (
        amountCents: Long,
        merchantName: String,
        categoryId: Long,
        subcategoryId: Long?,
        timestamp: Long,
        notes: String?,
        installmentCount: Int,
        installmentMode: InstallmentAmountMode
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    fun clearKeyboard() {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    var amountCents by remember { mutableLongStateOf(0L) }
    var merchantName by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var isInstallment by remember { mutableStateOf(false) }
    var installmentCount by remember { mutableIntStateOf(2) }
    var installmentMode by remember { mutableStateOf(InstallmentAmountMode.TOTAL_AMOUNT) }

    var selectedCategoryId by remember(categoriesWithSubcategories) {
        mutableStateOf(categoriesWithSubcategories.firstOrNull()?.category?.id)
    }

    val selectedCategoryGroup = categoriesWithSubcategories.firstOrNull {
        it.category.id == selectedCategoryId
    } ?: categoriesWithSubcategories.firstOrNull()

    val sortedSubcategories = remember(selectedCategoryGroup) {
        selectedCategoryGroup?.subcategories?.sortedBy { it.displayOrder }.orEmpty()
    }

    var selectedSubcategoryId by remember { mutableStateOf<Long?>(null) }

    val categoryListState = rememberLazyListState()
    val subcategoryListState = rememberLazyListState()

    LaunchedEffect(selectedCategoryGroup?.category?.id) {
        selectedSubcategoryId = sortedSubcategories.findFallbackSubcategoryId()
    }

    val context = LocalContext.current
    val activeLocale = remember(context) { AppLanguageManager.resolveActiveLocale(context) }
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
                text = stringResource(R.string.add_tx_title),
                style = MaterialTheme.typography.titleLarge,
                color = MerakiTextPrimary
            )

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
                placeholder = { Text(stringResource(R.string.add_tx_where_placeholder)) },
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
                    focusedPlaceholderColor = MerakiTextSecondary.copy(alpha = 0.6f),
                    unfocusedPlaceholderColor = MerakiTextSecondary.copy(alpha = 0.6f),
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
                    items(categoriesWithSubcategories, key = { "add_cat_${it.category.id}" }) { item ->
                        val isSelected = item.category.id == selectedCategoryGroup?.category?.id
                        SelectablePillChip(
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
                        items(sortedSubcategories, key = { "add_sub_${it.id}" }) { sub ->
                            val isSelected = sub.id == selectedSubcategoryId
                            SelectablePillChip(
                                label = sub.name,
                                isSelected = isSelected,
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
                    SelectablePillChip(
                        label = stringResource(R.string.common_today),
                        isSelected = isToday,
                        onClick = {
                            clearKeyboard()
                            selectedDate = today
                        }
                    )
                    SelectablePillChip(
                        label = stringResource(R.string.common_yesterday),
                        isSelected = isYesterday,
                        onClick = {
                            clearKeyboard()
                            selectedDate = yesterday
                        }
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    SelectablePillChip(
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
                    text = formatPickerDateLabel(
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

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MerakiSurfaceElevated,
                border = BorderStroke(1.dp, MerakiBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.add_tx_installments_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MerakiTextPrimary
                            )
                            Text(
                                text = stringResource(R.string.add_tx_installments_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MerakiTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = isInstallment,
                            onCheckedChange = { isInstallment = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MerakiOnAcidLime,
                                checkedTrackColor = MerakiAcidLime,
                                uncheckedThumbColor = MerakiTextSecondary,
                                uncheckedTrackColor = MerakiSurface,
                                uncheckedBorderColor = MerakiBorder
                            )
                        )
                    }

                    if (isInstallment) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf(2, 3, 4, 6, 10, 12)) { presetCount ->
                                SelectablePillChip(
                                    label = "${presetCount}x",
                                    isSelected = installmentCount == presetCount,
                                    onClick = {
                                        clearKeyboard()
                                        installmentCount = presetCount
                                    }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.add_tx_installments_custom_label,
                                    InstallmentCalculator.MAX_INSTALLMENTS
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MerakiTextSecondary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    onClick = { if (installmentCount > 2) installmentCount-- },
                                    shape = CircleShape,
                                    color = MerakiSurface,
                                    border = BorderStroke(1.dp, MerakiBorder),
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.Remove,
                                            contentDescription = stringResource(R.string.add_tx_decrease_installments),
                                            tint = MerakiTextPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${installmentCount}x",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MerakiAcidLime
                                )
                                Surface(
                                    onClick = {
                                        if (installmentCount < InstallmentCalculator.MAX_INSTALLMENTS) {
                                            installmentCount++
                                        }
                                    },
                                    shape = CircleShape,
                                    color = MerakiSurface,
                                    border = BorderStroke(1.dp, MerakiBorder),
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = stringResource(R.string.add_tx_increase_installments),
                                            tint = MerakiTextPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InstallmentAmountMode.entries.forEach { mode ->
                                SelectablePillChip(
                                    label = stringResource(mode.labelRes()),
                                    isSelected = installmentMode == mode,
                                    onClick = {
                                        clearKeyboard()
                                        installmentMode = mode
                                    }
                                )
                            }
                        }

                        if (amountCents > 0L) {
                            val plan = remember(amountCents, installmentCount, installmentMode, selectedDate) {
                                InstallmentCalculator.generatePlan(
                                    baseAmountCents = amountCents,
                                    totalInstallments = installmentCount,
                                    mode = installmentMode,
                                    firstTimestampMillis = selectedDate
                                        .atStartOfDay(ZoneId.systemDefault())
                                        .toInstant()
                                        .toEpochMilli()
                                )
                            }
                            val firstSlice = plan.firstOrNull()?.amountCents ?: 0L
                            val totalPlanned = plan.sumOf { it.amountCents }
                            Text(
                                text = stringResource(
                                    R.string.add_tx_installment_preview_single,
                                    installmentCount,
                                    CurrencyFormatter.formatCents(firstSlice, currency),
                                    CurrencyFormatter.formatCents(totalPlanned, currency)
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = MerakiAcidLime
                            )
                        }
                    }
                }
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
                keyboardActions = KeyboardActions(
                    onDone = { clearKeyboard() }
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

            Spacer(modifier = Modifier.height(4.dp))

            val canSave = amountCents > 0L &&
                merchantName.isNotBlank() &&
                selectedCategoryGroup != null

            MerakiPillButton(
                text = stringResource(R.string.add_tx_save_cta),
                enabled = canSave,
                onClick = {
                    val categoryId = selectedCategoryGroup?.category?.id ?: return@MerakiPillButton
                    clearKeyboard()
                    val timestamp = if (selectedDate == LocalDate.now()) {
                        System.currentTimeMillis()
                    } else {
                        selectedDate
                            .atTime(LocalTime.now())
                            .atZone(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
                    }
                    onSave(
                        amountCents,
                        merchantName,
                        categoryId,
                        selectedSubcategoryId,
                        timestamp,
                        notes.takeIf { it.isNotBlank() },
                        if (isInstallment) installmentCount else 1,
                        installmentMode
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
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
}

@Composable
private fun SelectablePillChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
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

private fun formatPickerDateLabel(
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
