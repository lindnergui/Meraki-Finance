package com.meraki.financas.ui.transactions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.meraki.financas.R
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.usecase.SplitPartInput
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.ui.components.CategoryIconMapper
import com.meraki.financas.ui.components.CurrencyInputField
import com.meraki.financas.ui.components.MerakiButtonVariant
import com.meraki.financas.ui.components.MerakiCard
import com.meraki.financas.ui.components.MerakiHighlightCard
import com.meraki.financas.ui.components.MerakiPillButton
import com.meraki.financas.ui.components.horizontalFadingEdge
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiAlertCritical
import com.meraki.financas.ui.theme.MerakiAlertWarning
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import com.meraki.financas.ui.util.findFallbackSubcategoryId

private data class SplitRowDraft(
    val localId: Int,
    val categoryId: Long,
    val subcategoryId: Long?,
    val amountCents: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitTransactionSheet(
    totalAmountCents: Long,
    merchantName: String,
    categoriesWithSubcategories: List<CategoryWithSubcategories>,
    initialCategoryId: Long?,
    initialSubcategoryId: Long?,
    hideValues: Boolean = false,
    currency: SupportedCurrency = SupportedCurrency.BRL,
    onConfirmSplit: (List<SplitPartInput>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    fun clearKeyboard() {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    fun defaultSubcategoryFor(categoryId: Long): Long? {
        val subs = categoriesWithSubcategories
            .firstOrNull { it.category.id == categoryId }
            ?.subcategories
            ?.sortedBy { it.displayOrder }
            .orEmpty()
        return subs.findFallbackSubcategoryId()
    }

    val firstCatId = initialCategoryId?.takeIf { id ->
        categoriesWithSubcategories.any { it.category.id == id }
    } ?: categoriesWithSubcategories.firstOrNull()?.category?.id ?: 0L

    val secondCatId = categoriesWithSubcategories
        .firstOrNull { it.category.id != firstCatId }?.category?.id
        ?: firstCatId

    var nextLocalId by remember(totalAmountCents, merchantName) { mutableIntStateOf(3) }
    val rows = remember(totalAmountCents, merchantName, categoriesWithSubcategories) {
        val firstPartAmount = if (totalAmountCents >= 2L) totalAmountCents / 2L else 0L
        mutableStateListOf(
            SplitRowDraft(
                localId = 1,
                categoryId = firstCatId,
                subcategoryId = initialSubcategoryId ?: defaultSubcategoryFor(firstCatId),
                amountCents = firstPartAmount
            ),
            SplitRowDraft(
                localId = 2,
                categoryId = secondCatId,
                subcategoryId = defaultSubcategoryFor(secondCatId),
                amountCents = 0L
            )
        )
    }

    val allocatedSum = rows.sumOf { it.amountCents }
    val remainingCents = totalAmountCents - allocatedSum
    val statusColor = when {
        remainingCents == 0L -> MerakiAcidLime
        remainingCents > 0L -> MerakiAlertWarning
        else -> MerakiAlertCritical
    }
    val statusLabel = when {
        remainingCents == 0L -> stringResource(R.string.split_tx_balanced)
        remainingCents > 0L -> stringResource(
            R.string.split_tx_remaining,
            CurrencyFormatter.formatOrMask(remainingCents, hideValues, currency)
        )
        else -> stringResource(
            R.string.split_tx_exceeded,
            CurrencyFormatter.formatOrMask(-remainingCents, hideValues, currency)
        )
    }

    val canConfirm = rows.size >= 2 &&
        totalAmountCents > 0L &&
        remainingCents == 0L &&
        rows.all { it.amountCents > 0L && it.categoryId > 0L }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.split_tx_title),
                style = MaterialTheme.typography.titleLarge,
                color = MerakiTextPrimary
            )

            MerakiHighlightCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = merchantName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MerakiTextPrimary
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = CurrencyFormatter.formatOrMask(totalAmountCents, hideValues, currency),
                        style = MaterialTheme.typography.titleLarge,
                        color = MerakiAcidLime
                    )
                }
            }

            rows.forEachIndexed { index, row ->
                val catListState = rememberLazyListState()
                val subListState = rememberLazyListState()
                val categoryGroup = categoriesWithSubcategories.firstOrNull {
                    it.category.id == row.categoryId
                } ?: categoriesWithSubcategories.firstOrNull()
                val sortedSubs = categoryGroup?.subcategories?.sortedBy { it.displayOrder }.orEmpty()

                MerakiCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.split_tx_part_title, index + 1),
                            style = MaterialTheme.typography.labelLarge,
                            color = MerakiAcidLime
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (index == rows.lastIndex && remainingCents > 0L) {
                                TextButton(
                                    onClick = {
                                        clearKeyboard()
                                        if (index in rows.indices) {
                                            rows[index] = row.copy(
                                                amountCents = row.amountCents + remainingCents
                                            )
                                        }
                                    }
                                ) {
                                    Text(
                                        text = stringResource(R.string.split_tx_fill_remaining),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MerakiAcidLime
                                    )
                                }
                            }
                            if (rows.size > 2) {
                                IconButton(
                                    onClick = { if (index in rows.indices) rows.removeAt(index) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.split_tx_remove_part),
                                        tint = MerakiTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    CurrencyInputField(
                        amountCents = row.amountCents,
                        onAmountCentsChange = { newValue ->
                            if (index in rows.indices) {
                                rows[index] = rows[index].copy(amountCents = newValue)
                            }
                        },
                        currency = currency,
                        label = stringResource(R.string.split_tx_part_amount_label, index + 1)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyRow(
                        state = catListState,
                        modifier = Modifier.horizontalFadingEdge(catListState),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(categoriesWithSubcategories, key = { "split_cat_${it.category.id}" }) { catGroup ->
                            val isSelected = catGroup.category.id == row.categoryId
                            Surface(
                                onClick = {
                                    clearKeyboard()
                                    val newCatId = catGroup.category.id
                                    if (index in rows.indices) {
                                        rows[index] = rows[index].copy(
                                            categoryId = newCatId,
                                            subcategoryId = defaultSubcategoryFor(newCatId)
                                        )
                                    }
                                },
                                shape = CircleShape,
                                color = if (isSelected) MerakiAcidLime else MerakiSurfaceElevated,
                                border = if (isSelected) null else BorderStroke(1.dp, MerakiBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = CategoryIconMapper.iconFor(catGroup.category.iconKey),
                                        contentDescription = null,
                                        tint = if (isSelected) {
                                            MerakiOnAcidLime
                                        } else {
                                            CategoryIconMapper.accentColorFor(catGroup.category.colorHex)
                                        },
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = catGroup.category.name,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) MerakiOnAcidLime else MerakiTextPrimary
                                    )
                                }
                            }
                        }
                    }

                    if (sortedSubs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            state = subListState,
                            modifier = Modifier.horizontalFadingEdge(subListState),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(sortedSubs, key = { "split_sub_${it.id}" }) { sub ->
                                val isSelected = sub.id == row.subcategoryId
                                Surface(
                                    onClick = {
                                        clearKeyboard()
                                        if (index in rows.indices) {
                                            rows[index] = rows[index].copy(subcategoryId = sub.id)
                                        }
                                    },
                                    shape = CircleShape,
                                    color = if (isSelected) MerakiAcidLime else MerakiSurfaceElevated,
                                    border = if (isSelected) null else BorderStroke(1.dp, MerakiBorder)
                                ) {
                                    Text(
                                        text = sub.name,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) MerakiOnAcidLime else MerakiTextPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            MerakiPillButton(
                text = stringResource(R.string.split_tx_add_part),
                variant = MerakiButtonVariant.Secondary,
                leadingIcon = Icons.Rounded.Add,
                onClick = {
                    clearKeyboard()
                    val fallbackCatId = categoriesWithSubcategories.firstOrNull()?.category?.id ?: 0L
                    rows.add(
                        SplitRowDraft(
                            localId = nextLocalId++,
                            categoryId = fallbackCatId,
                            subcategoryId = defaultSubcategoryFor(fallbackCatId),
                            amountCents = 0L
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )

            MerakiPillButton(
                text = stringResource(R.string.split_tx_confirm_cta, rows.size),
                enabled = canConfirm,
                onClick = {
                    clearKeyboard()
                    onConfirmSplit(
                        rows.map { row ->
                            SplitPartInput(
                                categoryId = row.categoryId,
                                subcategoryId = row.subcategoryId,
                                amountCents = row.amountCents
                            )
                        }
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
