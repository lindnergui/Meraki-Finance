package com.meraki.financas.ui.pending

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
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.meraki.financas.R
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.domain.util.InstallmentAmountMode
import com.meraki.financas.domain.util.InstallmentCalculator
import com.meraki.financas.ui.components.CategoryIconMapper
import com.meraki.financas.ui.components.MerakiButtonVariant
import com.meraki.financas.ui.components.MerakiPillButton
import com.meraki.financas.ui.components.horizontalFadingEdge
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import com.meraki.financas.ui.util.findFallbackSubcategoryId
import com.meraki.financas.ui.util.labelRes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategorizePendingSheet(
    item: PendingTransactionItem,
    hideValues: Boolean = false,
    currency: SupportedCurrency = SupportedCurrency.BRL,
    categoriesWithSubcategories: List<CategoryWithSubcategories>,
    onConfirm: (
        categoryId: Long,
        subcategoryId: Long?,
        saveAsRule: Boolean,
        keyword: String,
        applyToExistingPending: Boolean,
        installmentCount: Int,
        installmentMode: InstallmentAmountMode
    ) -> Unit,
    onSplitClick: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    fun clearKeyboard() {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    val categoryListState = rememberLazyListState()
    val subcategoryListState = rememberLazyListState()

    var selectedCategoryId by remember(item.transaction.id, categoriesWithSubcategories) {
        mutableStateOf(categoriesWithSubcategories.firstOrNull()?.category?.id)
    }
    val selectedCategoryGroup = categoriesWithSubcategories.firstOrNull {
        it.category.id == selectedCategoryId
    } ?: categoriesWithSubcategories.firstOrNull()

    val sortedSubcategories = remember(selectedCategoryGroup) {
        selectedCategoryGroup?.subcategories?.sortedBy { it.displayOrder }.orEmpty()
    }
    var selectedSubcategoryId by remember(item.transaction.id) {
        mutableStateOf<Long?>(null)
    }

    LaunchedEffect(selectedCategoryGroup?.category?.id) {
        selectedSubcategoryId = sortedSubcategories.findFallbackSubcategoryId()
    }

    var saveAsRule by remember(item.transaction.id) { mutableStateOf(true) }
    var keyword by remember(item.transaction.id) { mutableStateOf(item.suggestedKeyword) }
    var applyToExistingPending by remember(item.transaction.id) { mutableStateOf(true) }
    var isInstallment by remember(item.transaction.id) {
        mutableStateOf((item.detectedInstallments ?: 1) > 1)
    }
    var installmentCount by remember(item.transaction.id) {
        mutableIntStateOf((item.detectedInstallments ?: 2).coerceIn(2, InstallmentCalculator.MAX_INSTALLMENTS))
    }
    var installmentMode by remember(item.transaction.id) {
        mutableStateOf(
            if (item.amountIsPerInstallment) {
                InstallmentAmountMode.PER_INSTALLMENT
            } else {
                InstallmentAmountMode.TOTAL_AMOUNT
            }
        )
    }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.bankLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MerakiAcidLime
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.transaction.merchantName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MerakiTextPrimary
                    )
                }
                Text(
                    text = CurrencyFormatter.formatOrMask(item.transaction.amountCents, hideValues, currency),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MerakiAcidLime
                )
            }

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
                    items(categoriesWithSubcategories, key = { "pend_cat_${it.category.id}" }) { group ->
                        val isSelected = group.category.id == selectedCategoryGroup?.category?.id
                        PendingChoiceChip(
                            label = group.category.name,
                            isSelected = isSelected,
                            leadingIcon = CategoryIconMapper.iconFor(group.category.iconKey),
                            onClick = {
                                clearKeyboard()
                                selectedCategoryId = group.category.id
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
                        items(sortedSubcategories, key = { "pend_sub_${it.id}" }) { sub ->
                            PendingChoiceChip(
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
                                text = stringResource(R.string.categorize_always_auto_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MerakiTextPrimary
                            )
                            Text(
                                text = stringResource(R.string.categorize_always_auto_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MerakiTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = saveAsRule,
                            onCheckedChange = { saveAsRule = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MerakiOnAcidLime,
                                checkedTrackColor = MerakiAcidLime,
                                uncheckedThumbColor = MerakiTextSecondary,
                                uncheckedTrackColor = MerakiSurface,
                                uncheckedBorderColor = MerakiBorder
                            )
                        )
                    }

                    if (saveAsRule) {
                        OutlinedTextField(
                            value = keyword,
                            onValueChange = { keyword = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text(stringResource(R.string.categorize_keyword_label)) },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { clearKeyboard() }),
                            supportingText = {
                                Text(
                                    text = stringResource(R.string.categorize_keyword_hint),
                                    color = MerakiTextSecondary
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MerakiSurface,
                                unfocusedContainerColor = MerakiSurface,
                                focusedBorderColor = MerakiAcidLime,
                                unfocusedBorderColor = MerakiBorder,
                                focusedTextColor = MerakiTextPrimary,
                                unfocusedTextColor = MerakiTextPrimary,
                                focusedLabelColor = MerakiAcidLime,
                                unfocusedLabelColor = MerakiTextSecondary,
                                cursorColor = MerakiAcidLime
                            )
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.categorize_apply_similar_title),
                                style = MaterialTheme.typography.bodySmall,
                                color = MerakiTextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = applyToExistingPending,
                                onCheckedChange = { applyToExistingPending = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MerakiOnAcidLime,
                                    checkedTrackColor = MerakiAcidLime,
                                    uncheckedThumbColor = MerakiTextSecondary,
                                    uncheckedTrackColor = MerakiSurface,
                                    uncheckedBorderColor = MerakiBorder
                                )
                            )
                        }
                    }
                }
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
                                text = if (item.detectedInstallments != null) {
                                    stringResource(
                                        R.string.categorize_installments_detected,
                                        item.detectedInstallments
                                    )
                                } else {
                                    stringResource(R.string.categorize_installments_projection)
                                },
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.categorize_installments_label),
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
                                            contentDescription = stringResource(R.string.categorize_fewer_installments),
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
                                            contentDescription = stringResource(R.string.categorize_more_installments),
                                            tint = MerakiTextPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            InstallmentAmountMode.entries.forEach { mode ->
                                PendingChoiceChip(
                                    label = stringResource(mode.labelRes()),
                                    isSelected = installmentMode == mode,
                                    onClick = { installmentMode = mode }
                                )
                            }
                        }

                        val previewPlan = remember(item.transaction.amountCents, installmentCount, installmentMode, item.transaction.timestamp) {
                            InstallmentCalculator.generatePlan(
                                baseAmountCents = item.transaction.amountCents.coerceAtLeast(1L),
                                totalInstallments = installmentCount,
                                mode = installmentMode,
                                firstTimestampMillis = item.transaction.timestamp
                            )
                        }
                        val firstSlice = previewPlan.firstOrNull()?.amountCents ?: 0L
                        val totalPlanned = previewPlan.sumOf { it.amountCents }
                        Text(
                            text = stringResource(
                                R.string.categorize_installment_preview,
                                installmentCount,
                                CurrencyFormatter.formatOrMask(firstSlice, hideValues, currency),
                                CurrencyFormatter.formatOrMask(totalPlanned, hideValues, currency)
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MerakiAcidLime
                        )
                    }
                }
            }

            val canConfirm = selectedCategoryGroup != null &&
                (!saveAsRule || keyword.isNotBlank())

            MerakiPillButton(
                text = stringResource(R.string.categorize_confirm_save),
                enabled = canConfirm,
                onClick = {
                    val catId = selectedCategoryGroup?.category?.id ?: return@MerakiPillButton
                    clearKeyboard()
                    onConfirm(
                        catId,
                        selectedSubcategoryId,
                        saveAsRule,
                        keyword,
                        applyToExistingPending,
                        if (isInstallment) installmentCount else 1,
                        installmentMode
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )

            MerakiPillButton(
                text = stringResource(R.string.categorize_split_cta),
                variant = MerakiButtonVariant.Secondary,
                leadingIcon = Icons.AutoMirrored.Rounded.CallSplit,
                onClick = {
                    clearKeyboard()
                    onSplitClick()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun PendingChoiceChip(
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
