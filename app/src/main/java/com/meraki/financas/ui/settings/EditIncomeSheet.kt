package com.meraki.financas.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import com.meraki.financas.data.local.entity.IncomeSourceEntity
import com.meraki.financas.domain.util.CurrencyFormatter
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditIncomeSheet(
    initialSources: List<IncomeSourceEntity>,
    initialCycleStartDay: Int,
    onSave: (drafts: List<IncomeDraft>, cycleStartDay: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nextId by remember { mutableIntStateOf(initialSources.size + 2) }
    var drafts by remember(initialSources) {
        mutableStateOf(
            if (initialSources.isNotEmpty()) {
                initialSources.mapIndexed { index, src ->
                    IncomeDraft(localId = index + 1, name = src.name, amountCents = src.amountCents)
                }
            } else {
                listOf(IncomeDraft(localId = 1, name = "Salário", amountCents = 0L))
            }
        )
    }
    var cycleDay by remember(initialCycleStartDay) {
        mutableIntStateOf(initialCycleStartDay.coerceIn(1, 28))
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
                .imePadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Renda Mensal & Ciclo",
                style = MaterialTheme.typography.titleLarge,
                color = MerakiTextPrimary
            )

            MerakiHighlightCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "RENDA TOTAL ATIVA",
                    style = MaterialTheme.typography.labelSmall,
                    color = MerakiAcidLime
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = CurrencyFormatter.formatCents(totalCents),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MerakiTextPrimary
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(drafts, key = { it.localId }) { draft ->
                    MerakiCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Fonte de entrada",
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
                                        contentDescription = "Remover fonte",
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
                            label = { Text("Nome") },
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
                            label = "Valor mensal"
                        )
                    }
                }
            }

            MerakiPillButton(
                text = "Adicionar outra fonte",
                onClick = {
                    drafts = drafts + IncomeDraft(
                        localId = nextId++,
                        name = "Extra",
                        amountCents = 0L
                    )
                },
                variant = MerakiButtonVariant.Secondary,
                leadingIcon = Icons.Rounded.Add,
                modifier = Modifier.fillMaxWidth()
            )

            MerakiCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Início do ciclo mensal",
                        style = MaterialTheme.typography.titleSmall,
                        color = MerakiTextPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CycleStepButton(
                            icon = Icons.Rounded.Remove,
                            contentDescription = "Diminuir dia",
                            enabled = cycleDay > 1,
                            onClick = { cycleDay -= 1 }
                        )
                        Text(
                            text = "Dia $cycleDay",
                            style = MaterialTheme.typography.titleSmall,
                            color = MerakiAcidLime
                        )
                        CycleStepButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = "Aumentar dia",
                            enabled = cycleDay < 28,
                            onClick = { cycleDay += 1 }
                        )
                    }
                }
            }

            MerakiPillButton(
                text = "Salvar alterações",
                enabled = totalCents > 0L,
                onClick = { onSave(drafts, cycleDay) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CycleStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = MerakiSurfaceElevated,
        border = BorderStroke(1.dp, MerakiBorder),
        modifier = Modifier.size(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) MerakiTextPrimary else MerakiTextSecondary.copy(alpha = 0.4f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
