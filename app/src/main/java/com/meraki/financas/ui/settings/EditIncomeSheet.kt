package com.meraki.financas.ui.settings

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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.meraki.financas.R
import com.meraki.financas.data.local.entity.IncomeSourceEntity
import com.meraki.financas.domain.model.BillingCycleMode
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.util.BillingCycleCalculator
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.ui.components.BillingCycleSelectorCard
import com.meraki.financas.ui.components.CurrencyInputField
import com.meraki.financas.ui.components.MerakiButtonVariant
import com.meraki.financas.ui.components.MerakiCard
import com.meraki.financas.ui.components.MerakiHighlightCard
import com.meraki.financas.ui.components.MerakiPillButton
import com.meraki.financas.ui.onboarding.IncomeDraft
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditIncomeSheet(
    initialSources: List<IncomeSourceEntity>,
    initialCycleMode: BillingCycleMode,
    initialCycleStartDay: Int,
    initialCycleBusinessDay: Int,
    currency: SupportedCurrency = SupportedCurrency.BRL,
    today: LocalDate = LocalDate.now(),
    onSave: (
        drafts: List<IncomeDraft>,
        cycleMode: BillingCycleMode,
        cycleStartDay: Int,
        cycleBusinessDay: Int
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val defaultSalaryName = stringResource(R.string.onboarding_default_salary_name)
    val defaultExtraName = stringResource(R.string.edit_income_extra_default)
    var nextId by remember { mutableIntStateOf(initialSources.size + 2) }
    var drafts by remember(initialSources) {
        mutableStateOf(
            if (initialSources.isNotEmpty()) {
                initialSources.mapIndexed { index, src ->
                    IncomeDraft(localId = index + 1, name = src.name, amountCents = src.amountCents)
                }
            } else {
                listOf(IncomeDraft(localId = 1, name = defaultSalaryName, amountCents = 0L))
            }
        )
    }
    var cycleMode by remember(initialCycleMode) { mutableStateOf(initialCycleMode) }
    var cycleDay by remember(initialCycleStartDay) {
        mutableIntStateOf(
            initialCycleStartDay.coerceIn(
                BillingCycleCalculator.MIN_FIXED_DAY,
                BillingCycleCalculator.MAX_FIXED_DAY
            )
        )
    }
    var cycleBusinessDay by remember(initialCycleBusinessDay) {
        mutableIntStateOf(
            initialCycleBusinessDay.coerceIn(
                BillingCycleCalculator.MIN_BUSINESS_DAY,
                BillingCycleCalculator.MAX_BUSINESS_DAY
            )
        )
    }

    val totalCents = drafts.sumOf { it.amountCents.coerceAtLeast(0L) }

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
                text = stringResource(R.string.settings_income_cycle_title),
                style = MaterialTheme.typography.titleLarge,
                color = MerakiTextPrimary
            )

            MerakiHighlightCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = stringResource(R.string.edit_income_total_active),
                    style = MaterialTheme.typography.labelSmall,
                    color = MerakiAcidLime
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = CurrencyFormatter.formatCents(totalCents, currency),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MerakiTextPrimary
                )
            }

            drafts.forEach { draft ->
                MerakiCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.edit_income_source_header),
                            style = MaterialTheme.typography.labelSmall,
                            color = MerakiTextSecondary
                        )
                        if (drafts.size > 1) {
                            IconButton(
                                onClick = { drafts = drafts.filterNot { it.localId == draft.localId } },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.onboarding_remove_source),
                                    tint = MerakiTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = draft.name,
                        onValueChange = { updatedName ->
                            drafts = drafts.map {
                                if (it.localId == draft.localId) it.copy(name = updatedName) else it
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.edit_income_name_label)) },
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
                    Spacer(modifier = Modifier.height(8.dp))
                    CurrencyInputField(
                        amountCents = draft.amountCents,
                        onAmountCentsChange = { updatedCents ->
                            drafts = drafts.map {
                                if (it.localId == draft.localId) it.copy(amountCents = updatedCents) else it
                            }
                        },
                        currency = currency,
                        label = stringResource(R.string.onboarding_monthly_value_label)
                    )
                }
            }

            MerakiPillButton(
                text = stringResource(R.string.onboarding_add_income_source),
                onClick = {
                    drafts = drafts + IncomeDraft(
                        localId = nextId++,
                        name = defaultExtraName,
                        amountCents = 0L
                    )
                },
                variant = MerakiButtonVariant.Secondary,
                leadingIcon = Icons.Rounded.Add,
                modifier = Modifier.fillMaxWidth()
            )

            BillingCycleSelectorCard(
                mode = cycleMode,
                fixedDay = cycleDay,
                businessDay = cycleBusinessDay,
                onModeChange = { cycleMode = it },
                onFixedDayChange = { cycleDay = it },
                onBusinessDayChange = { cycleBusinessDay = it },
                today = today
            )

            MerakiPillButton(
                text = stringResource(R.string.common_save_changes),
                enabled = totalCents > 0L,
                onClick = { onSave(drafts, cycleMode, cycleDay, cycleBusinessDay) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
