package com.meraki.financas.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meraki.financas.R
import com.meraki.financas.data.local.entity.SubcategoryEntity
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.ui.components.CategoryIconMapper
import com.meraki.financas.ui.components.MerakiPillButton
import com.meraki.financas.ui.components.horizontalFadingEdge
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiAlertCritical
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import com.meraki.financas.ui.util.AppLanguageManager
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryEditorSheet(
    editorState: CategoryEditorState,
    existingSubcategories: List<SubcategoryEntity>,
    canDeleteCategory: Boolean,
    onSave: (
        categoryId: Long?,
        name: String,
        type: CategoryType,
        iconKey: String,
        colorHex: String?,
        initialPercentage: Int,
        initialSubcategories: List<String>
    ) -> Unit,
    onAddExistingSubcategory: (String) -> Unit,
    onRenameExistingSubcategory: (Long, String) -> Unit,
    onDeleteExistingSubcategory: (Long) -> Unit,
    onRequestDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isCreating = editorState.categoryId == null

    fun clearKeyboard() {
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    var name by remember(editorState) { mutableStateOf(editorState.name) }
    var selectedType by remember(editorState) { mutableStateOf(editorState.type) }
    var selectedIconKey by remember(editorState) { mutableStateOf(editorState.iconKey) }
    var selectedColorHex by remember(editorState) { mutableStateOf(editorState.colorHex) }
    var initialPercentage by remember(editorState) { mutableIntStateOf(editorState.initialPercentage) }

    var newSubcategoryText by remember { mutableStateOf("") }
    val context = LocalContext.current
    val defaultOtherLabel = remember(context) {
        if (AppLanguage.isPortuguese(AppLanguageManager.resolveActiveLocale(context))) "Outros" else "Other"
    }
    val draftSubcategories = remember(editorState, defaultOtherLabel) {
        mutableStateListOf(defaultOtherLabel)
    }
    var subcategoryToRename by remember { mutableStateOf<SubcategoryEntity?>(null) }

    val colorListState = rememberLazyListState()
    val effectiveAccentColor = CategoryIconMapper.accentColorFor(selectedColorHex)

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
                text = stringResource(
                    if (isCreating) R.string.category_editor_new_title else R.string.category_editor_edit_title
                ),
                style = MaterialTheme.typography.titleLarge,
                color = MerakiTextPrimary
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(stringResource(R.string.category_editor_name_label)) },
                placeholder = { Text(stringResource(R.string.category_editor_name_placeholder)) },
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Done,
                    capitalization = KeyboardCapitalization.Words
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

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.category_editor_rule_type),
                    style = MaterialTheme.typography.labelMedium,
                    color = MerakiTextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TypeChoiceChip(
                        label = stringResource(R.string.common_cap_full_label),
                        subtitle = stringResource(R.string.category_editor_cap_subtitle),
                        isSelected = selectedType == CategoryType.EXPENSE,
                        onClick = {
                            clearKeyboard()
                            selectedType = CategoryType.EXPENSE
                        },
                        modifier = Modifier.weight(1f)
                    )
                    TypeChoiceChip(
                        label = stringResource(R.string.common_goal_full_label),
                        subtitle = stringResource(R.string.category_editor_goal_subtitle),
                        isSelected = selectedType == CategoryType.GOAL,
                        onClick = {
                            clearKeyboard()
                            selectedType = CategoryType.GOAL
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (isCreating) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.category_editor_allocation_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MerakiTextSecondary
                        )
                        Text(
                            text = "$initialPercentage%",
                            style = MaterialTheme.typography.titleMedium,
                            color = MerakiAcidLime
                        )
                    }
                    Slider(
                        value = initialPercentage.toFloat(),
                        onValueChange = { value ->
                            initialPercentage = value.roundToInt().coerceIn(0, 80)
                        },
                        valueRange = 0f..80f,
                        colors = SliderDefaults.colors(
                            thumbColor = MerakiAcidLime,
                            activeTrackColor = MerakiAcidLime,
                            inactiveTrackColor = MerakiSurfaceElevated
                        )
                    )
                    Text(
                        text = stringResource(R.string.category_editor_rebalance_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MerakiTextSecondary
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.category_editor_color_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MerakiTextSecondary
                )
                LazyRow(
                    state = colorListState,
                    modifier = Modifier.horizontalFadingEdge(colorListState),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        val isDefault = selectedColorHex == null
                        Surface(
                            onClick = {
                                clearKeyboard()
                                selectedColorHex = null
                            },
                            shape = CircleShape,
                            color = if (isDefault) MerakiAcidLime else MerakiSurfaceElevated,
                            border = if (isDefault) null else BorderStroke(1.dp, MerakiBorder)
                        ) {
                            Text(
                                text = stringResource(R.string.category_editor_color_default),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isDefault) MerakiOnAcidLime else MerakiTextPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }

                    items(CategoryIconMapper.CURATED_COLOR_HEXES) { hex ->
                        val colorValue = CategoryIconMapper.parseHexColor(hex) ?: MerakiAcidLime
                        val isSelected = selectedColorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colorValue)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(2.5.dp, MerakiTextPrimary, CircleShape)
                                    } else {
                                        Modifier.border(1.dp, MerakiBorder, CircleShape)
                                    }
                                )
                                .clickable {
                                    clearKeyboard()
                                    selectedColorHex = hex
                                }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.category_editor_icon_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MerakiTextSecondary
                )
                val rows = remember { CategoryIconMapper.SELECTABLE_ICONS.chunked(4) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { iconOption ->
                                val isSelected = selectedIconKey == iconOption.key
                                val iconLabel = stringResource(iconOption.labelRes)
                                Surface(
                                    onClick = {
                                        clearKeyboard()
                                        selectedIconKey = iconOption.key
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) {
                                        effectiveAccentColor.copy(alpha = 0.16f)
                                    } else {
                                        MerakiSurfaceElevated
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) effectiveAccentColor else MerakiBorder
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = iconOption.icon,
                                            contentDescription = iconLabel,
                                            tint = if (isSelected) effectiveAccentColor else MerakiTextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = iconLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) MerakiTextPrimary else MerakiTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MerakiBorder)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.category_editor_subcategories_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = MerakiTextPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newSubcategoryText,
                        onValueChange = { newSubcategoryText = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text(stringResource(R.string.category_editor_new_sub_label)) },
                        placeholder = { Text(stringResource(R.string.category_editor_new_sub_placeholder)) },
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Done,
                            capitalization = KeyboardCapitalization.Words
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val clean = newSubcategoryText.trim()
                                if (clean.isNotEmpty()) {
                                    if (isCreating) {
                                        if (draftSubcategories.none { it.equals(clean, ignoreCase = true) }) {
                                            draftSubcategories.add(clean)
                                        }
                                    } else {
                                        onAddExistingSubcategory(clean)
                                    }
                                    newSubcategoryText = ""
                                }
                                clearKeyboard()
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

                    Surface(
                        onClick = {
                            val clean = newSubcategoryText.trim()
                            if (clean.isNotEmpty()) {
                                if (isCreating) {
                                    if (draftSubcategories.none { it.equals(clean, ignoreCase = true) }) {
                                        draftSubcategories.add(clean)
                                    }
                                } else {
                                    onAddExistingSubcategory(clean)
                                }
                                newSubcategoryText = ""
                            }
                        },
                        enabled = newSubcategoryText.isNotBlank(),
                        shape = CircleShape,
                        color = if (newSubcategoryText.isNotBlank()) MerakiAcidLime else MerakiSurfaceElevated,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.category_editor_add_sub_desc),
                                tint = if (newSubcategoryText.isNotBlank()) {
                                    MerakiOnAcidLime
                                } else {
                                    MerakiTextSecondary
                                }
                            )
                        }
                    }
                }

                if (isCreating) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(draftSubcategories) { subName ->
                            Surface(
                                shape = CircleShape,
                                color = MerakiSurfaceElevated,
                                border = BorderStroke(1.dp, MerakiBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = subName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MerakiTextPrimary
                                    )
                                    if (draftSubcategories.size > 1) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.common_remove),
                                            tint = MerakiTextSecondary,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable { draftSubcategories.remove(subName) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else if (existingSubcategories.isEmpty()) {
                    Text(
                        text = stringResource(R.string.category_editor_empty_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MerakiTextSecondary
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        existingSubcategories.forEach { sub ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MerakiSurfaceElevated,
                                border = BorderStroke(1.dp, MerakiBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = sub.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MerakiTextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row {
                                        IconButton(
                                            onClick = { subcategoryToRename = sub },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = stringResource(R.string.category_editor_rename_sub_desc),
                                                tint = MerakiTextSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteExistingSubcategory(sub.id) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = stringResource(R.string.category_editor_delete_sub_desc),
                                                tint = MerakiAlertCritical,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            MerakiPillButton(
                text = stringResource(
                    if (isCreating) R.string.category_editor_create_cta else R.string.common_save_changes
                ),
                enabled = name.isNotBlank(),
                onClick = {
                    clearKeyboard()
                    onSave(
                        editorState.categoryId,
                        name,
                        selectedType,
                        selectedIconKey,
                        selectedColorHex,
                        initialPercentage,
                        draftSubcategories.toList()
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (!isCreating && canDeleteCategory) {
                TextButton(
                    onClick = onRequestDelete,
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
                        text = stringResource(R.string.category_editor_delete_category_cta),
                        color = MerakiAlertCritical
                    )
                }
            }
        }
    }

    subcategoryToRename?.let { targetSub ->
        var renamedText by remember(targetSub.id) { mutableStateOf(targetSub.name) }
        AlertDialog(
            onDismissRequest = { subcategoryToRename = null },
            containerColor = MerakiSurface,
            titleContentColor = MerakiTextPrimary,
            textContentColor = MerakiTextSecondary,
            title = {
                Text(
                    text = stringResource(R.string.category_editor_rename_sub_title),
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                OutlinedTextField(
                    value = renamedText,
                    onValueChange = { renamedText = it },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MerakiSurfaceElevated,
                        unfocusedContainerColor = MerakiSurfaceElevated,
                        focusedBorderColor = MerakiAcidLime,
                        unfocusedBorderColor = MerakiBorder,
                        focusedTextColor = MerakiTextPrimary,
                        unfocusedTextColor = MerakiTextPrimary,
                        cursorColor = MerakiAcidLime
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renamedText.isNotBlank()) {
                            onRenameExistingSubcategory(targetSub.id, renamedText)
                            subcategoryToRename = null
                        }
                    }
                ) {
                    Text(stringResource(R.string.common_save), color = MerakiAcidLime)
                }
            },
            dismissButton = {
                TextButton(onClick = { subcategoryToRename = null }) {
                    Text(stringResource(R.string.common_cancel), color = MerakiTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun TypeChoiceChip(
    label: String,
    subtitle: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MerakiAcidLime.copy(alpha = 0.14f) else MerakiSurfaceElevated,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MerakiAcidLime else MerakiBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (isSelected) MerakiAcidLime else MerakiTextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MerakiTextSecondary
            )
        }
    }
}
