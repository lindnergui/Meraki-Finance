package com.meraki.financas.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.local.entity.RecurringExpenseEntity
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.ui.components.CategoryIconMapper
import com.meraki.financas.ui.components.CurrencyInputField
import com.meraki.financas.ui.components.MerakiButtonVariant
import com.meraki.financas.ui.components.MerakiPillButton
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiAlertCritical
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageRecurringExpensesSheet(
    expenses: List<RecurringExpenseEntity>,
    categoriesWithSubcategories: List<CategoryWithSubcategories>,
    hideValues: Boolean,
    onSaveExpense: (
        existingId: Long?,
        name: String,
        amountCents: Long,
        categoryId: Long,
        subcategoryId: Long?,
        dayOfMonth: Int,
        notes: String?
    ) -> Unit,
    onToggleActive: (expenseId: Long, isActive: Boolean) -> Unit,
    onDeleteExpense: (expenseId: Long) -> Unit,
    onSyncDueNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val categoryMap = remember(categoriesWithSubcategories) {
        categoriesWithSubcategories.associateBy { it.category.id }
    }
    val subcategoryMap = remember(categoriesWithSubcategories) {
        categoriesWithSubcategories.flatMap { it.subcategories }.associateBy { it.id }
    }

    var isEditing by remember { mutableStateOf(false) }
    var editingTarget by remember { mutableStateOf<RecurringExpenseEntity?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MerakiSurface,
        contentColor = MerakiTextPrimary
    ) {
        if (isEditing) {
            RecurringExpenseEditorContent(
                initial = editingTarget,
                categoriesWithSubcategories = categoriesWithSubcategories,
                onSave = { name, amountCents, categoryId, subcategoryId, dayOfMonth, notes ->
                    onSaveExpense(
                        editingTarget?.id,
                        name,
                        amountCents,
                        categoryId,
                        subcategoryId,
                        dayOfMonth,
                        notes
                    )
                    isEditing = false
                    editingTarget = null
                },
                onCancel = {
                    isEditing = false
                    editingTarget = null
                }
            )
        } else {
            val activeTotalCents = expenses.filter { it.isActive }.sumOf { it.amountCents }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Despesas Fixas Recorrentes",
                            style = MaterialTheme.typography.titleLarge,
                            color = MerakiTextPrimary
                        )
                        Text(
                            text = "Total ativo: ${CurrencyFormatter.formatOrMask(activeTotalCents, hideValues)} / ciclo",
                            style = MaterialTheme.typography.bodySmall,
                            color = MerakiTextSecondary
                        )
                    }
                    TextButton(onClick = onSyncDueNow) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = null,
                            tint = MerakiAcidLime,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Verificar", color = MerakiAcidLime)
                    }
                }

                if (expenses.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MerakiSurfaceElevated,
                        border = BorderStroke(1.dp, MerakiBorder)
                    ) {
                        Text(
                            text = "Nenhuma despesa fixa cadastrada (ex.: aluguel, internet, condomínio). Ao adicionar, o app lança automaticamente uma única vez em cada ciclo no dia configurado.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MerakiTextSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(expenses, key = { it.id }) { expense ->
                            val categoryName = categoryMap[expense.categoryId]?.category?.name ?: "Categoria"
                            val subcategoryName = expense.subcategoryId?.let { subcategoryMap[it]?.name }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MerakiSurfaceElevated,
                                border = BorderStroke(1.dp, MerakiBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = expense.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MerakiTextPrimary
                                        )
                                        val catLabel = if (!subcategoryName.isNullOrBlank()) {
                                            "$subcategoryName · $categoryName"
                                        } else {
                                            categoryName
                                        }
                                        Text(
                                            text = "${CurrencyFormatter.formatOrMask(expense.amountCents, hideValues)} · Todo dia ${expense.dayOfMonth}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MerakiAcidLime
                                        )
                                        Text(
                                            text = catLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MerakiTextSecondary
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Switch(
                                            checked = expense.isActive,
                                            onCheckedChange = { checked ->
                                                onToggleActive(expense.id, checked)
                                            },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = MerakiOnAcidLime,
                                                checkedTrackColor = MerakiAcidLime,
                                                uncheckedThumbColor = MerakiTextSecondary,
                                                uncheckedTrackColor = MerakiSurface,
                                                uncheckedBorderColor = MerakiBorder
                                            )
                                        )
                                        IconButton(
                                            onClick = {
                                                editingTarget = expense
                                                isEditing = true
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Editar",
                                                tint = MerakiTextSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(onClick = { onDeleteExpense(expense.id) }) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Excluir",
                                                tint = MerakiAlertCritical,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                MerakiPillButton(
                    text = "Nova despesa fixa",
                    leadingIcon = Icons.Rounded.Add,
                    onClick = {
                        editingTarget = null
                        isEditing = true
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun RecurringExpenseEditorContent(
    initial: RecurringExpenseEntity?,
    categoriesWithSubcategories: List<CategoryWithSubcategories>,
    onSave: (
        name: String,
        amountCents: Long,
        categoryId: Long,
        subcategoryId: Long?,
        dayOfMonth: Int,
        notes: String?
    ) -> Unit,
    onCancel: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var amountCents by remember(initial?.id) { mutableLongStateOf(initial?.amountCents ?: 0L) }
    var dayOfMonth by remember(initial?.id) { mutableIntStateOf(initial?.dayOfMonth ?: 5) }
    var notes by remember(initial?.id) { mutableStateOf(initial?.notes.orEmpty()) }

    var selectedCategoryId by remember(initial?.id, categoriesWithSubcategories) {
        mutableStateOf(
            initial?.categoryId?.takeIf { id ->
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

    var selectedSubcategoryId by remember(initial?.id) {
        mutableStateOf(initial?.subcategoryId)
    }

    LaunchedEffect(selectedCategoryGroup?.category?.id) {
        if (sortedSubcategories.none { it.id == selectedSubcategoryId }) {
            selectedSubcategoryId = sortedSubcategories
                .firstOrNull { it.name.equals("Outros", ignoreCase = true) }?.id
                ?: sortedSubcategories.firstOrNull()?.id
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = if (initial == null) "Nova despesa fixa" else "Editar despesa fixa",
            style = MaterialTheme.typography.titleLarge,
            color = MerakiTextPrimary
        )

        CurrencyInputField(
            amountCents = amountCents,
            onAmountCentsChange = { amountCents = it },
            label = "Valor mensal",
            isHero = true
        )

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Nome da despesa") },
            placeholder = { Text("Ex.: Aluguel, Internet, Academia") },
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Dia do vencimento",
                    style = MaterialTheme.typography.titleSmall,
                    color = MerakiTextPrimary
                )
                Text(
                    text = "Lança todo dia $dayOfMonth de cada ciclo",
                    style = MaterialTheme.typography.bodySmall,
                    color = MerakiTextSecondary
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = { if (dayOfMonth > 1) dayOfMonth-- },
                    shape = CircleShape,
                    color = MerakiSurfaceElevated,
                    border = BorderStroke(1.dp, MerakiBorder),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Diminuir dia", tint = MerakiTextPrimary, modifier = Modifier.size(18.dp))
                    }
                }
                Text(
                    text = "Dia $dayOfMonth",
                    style = MaterialTheme.typography.titleSmall,
                    color = MerakiAcidLime
                )
                Surface(
                    onClick = { if (dayOfMonth < 31) dayOfMonth++ },
                    shape = CircleShape,
                    color = MerakiSurfaceElevated,
                    border = BorderStroke(1.dp, MerakiBorder),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, contentDescription = "Aumentar dia", tint = MerakiTextPrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Categoria",
                style = MaterialTheme.typography.labelMedium,
                color = MerakiTextSecondary
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categoriesWithSubcategories, key = { it.category.id }) { item ->
                    val isSelected = item.category.id == selectedCategoryGroup?.category?.id
                    Surface(
                        onClick = { selectedCategoryId = item.category.id },
                        shape = CircleShape,
                        color = if (isSelected) MerakiAcidLime else MerakiSurfaceElevated,
                        border = if (isSelected) null else BorderStroke(1.dp, MerakiBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = CategoryIconMapper.iconFor(item.category.iconKey),
                                contentDescription = null,
                                tint = if (isSelected) MerakiOnAcidLime else MerakiAcidLime,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = item.category.name,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (isSelected) MerakiOnAcidLime else MerakiTextPrimary
                            )
                        }
                    }
                }
            }
        }

        if (sortedSubcategories.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Subcategoria",
                    style = MaterialTheme.typography.labelMedium,
                    color = MerakiTextSecondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(sortedSubcategories, key = { it.id }) { sub ->
                        val isSelected = sub.id == selectedSubcategoryId
                        Surface(
                            onClick = { selectedSubcategoryId = sub.id },
                            shape = CircleShape,
                            color = if (isSelected) MerakiAcidLime else MerakiSurfaceElevated,
                            border = if (isSelected) null else BorderStroke(1.dp, MerakiBorder)
                        ) {
                            Text(
                                text = sub.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) MerakiOnAcidLime else MerakiTextPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Observação (opcional)") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = {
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
                focusedLabelColor = MerakiAcidLime,
                unfocusedLabelColor = MerakiTextSecondary,
                cursorColor = MerakiAcidLime
            )
        )

        val canSave = name.isNotBlank() && amountCents > 0L && selectedCategoryGroup != null
        MerakiPillButton(
            text = "Salvar despesa fixa",
            enabled = canSave,
            onClick = {
                val categoryId = selectedCategoryGroup?.category?.id ?: return@MerakiPillButton
                focusManager.clearFocus()
                keyboardController?.hide()
                onSave(
                    name.trim(),
                    amountCents,
                    categoryId,
                    selectedSubcategoryId,
                    dayOfMonth,
                    notes.trim().takeIf { it.isNotEmpty() }
                )
            },
            modifier = Modifier.fillMaxWidth()
        )

        MerakiPillButton(
            text = "Voltar",
            variant = MerakiButtonVariant.Secondary,
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
