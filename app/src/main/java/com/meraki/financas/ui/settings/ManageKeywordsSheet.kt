package com.meraki.financas.ui.settings

import androidx.compose.ui.res.stringResource
import com.meraki.financas.R

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.domain.util.TextNormalizer
import com.meraki.financas.ui.components.MerakiButtonVariant
import com.meraki.financas.ui.components.MerakiCard
import com.meraki.financas.ui.components.MerakiPillButton
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageKeywordsSheet(
    rules: List<KeywordRuleItem>,
    categoriesWithSubcategories: List<CategoryWithSubcategories>,
    onAddRule: (keyword: String, categoryId: Long, subcategoryId: Long?) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var showAddForm by remember { mutableStateOf(false) }

    var newKeyword by remember { mutableStateOf("") }
    var selectedCategoryId by remember(categoriesWithSubcategories) {
        mutableStateOf(categoriesWithSubcategories.firstOrNull()?.category?.id)
    }
    val selectedGroup = categoriesWithSubcategories.firstOrNull {
        it.category.id == selectedCategoryId
    } ?: categoriesWithSubcategories.firstOrNull()
    val subcategories = remember(selectedGroup) {
        selectedGroup?.subcategories?.sortedBy { it.displayOrder }.orEmpty()
    }
    var selectedSubcategoryId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(selectedGroup?.category?.id) {
        selectedSubcategoryId = subcategories.firstOrNull()?.id
    }

    val normalizedQuery = remember(searchQuery) { TextNormalizer.normalize(searchQuery) }
    val filteredRules = remember(rules, normalizedQuery) {
        if (normalizedQuery.isEmpty()) {
            rules
        } else {
            rules.filter { item ->
                item.rule.keyword.contains(normalizedQuery) ||
                    TextNormalizer.normalize(item.categoryName).contains(normalizedQuery)
            }
        }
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
                .imePadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.keywords_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MerakiTextPrimary
                )
                Surface(
                    onClick = { showAddForm = !showAddForm },
                    shape = CircleShape,
                    color = if (showAddForm) MerakiSurfaceElevated else MerakiAcidLime
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = if (showAddForm) MerakiTextPrimary else MerakiOnAcidLime,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(
                                if (showAddForm) R.string.common_close else R.string.keywords_new_rule
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (showAddForm) MerakiTextPrimary else MerakiOnAcidLime
                        )
                    }
                }
            }

            if (showAddForm) {
                MerakiCard(contentPadding = PaddingValues(14.dp)) {
                    OutlinedTextField(
                        value = newKeyword,
                        onValueChange = { newKeyword = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.keywords_input_label)) },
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
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categoriesWithSubcategories, key = { "kw_cat_${it.category.id}" }) { group ->
                            KeywordChoiceChip(
                                label = group.category.name,
                                isSelected = group.category.id == selectedGroup?.category?.id,
                                onClick = { selectedCategoryId = group.category.id }
                            )
                        }
                    }
                    if (subcategories.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(subcategories, key = { "kw_sub_${it.id}" }) { sub ->
                                KeywordChoiceChip(
                                    label = sub.name,
                                    isSelected = sub.id == selectedSubcategoryId,
                                    onClick = { selectedSubcategoryId = sub.id }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    MerakiPillButton(
                        text = stringResource(R.string.keywords_save_rule),
                        enabled = newKeyword.isNotBlank() && selectedGroup != null,
                        variant = MerakiButtonVariant.Primary,
                        onClick = {
                            val catId = selectedGroup?.category?.id ?: return@MerakiPillButton
                            onAddRule(newKeyword, catId, selectedSubcategoryId)
                            newKeyword = ""
                            showAddForm = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MerakiTextSecondary
                    )
                },
                placeholder = { Text(stringResource(R.string.keywords_search_placeholder)) },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MerakiSurfaceElevated,
                    unfocusedContainerColor = MerakiSurfaceElevated,
                    focusedBorderColor = MerakiAcidLime,
                    unfocusedBorderColor = MerakiBorder,
                    focusedTextColor = MerakiTextPrimary,
                    unfocusedTextColor = MerakiTextPrimary,
                    focusedPlaceholderColor = MerakiTextSecondary,
                    unfocusedPlaceholderColor = MerakiTextSecondary,
                    cursorColor = MerakiAcidLime
                )
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filteredRules.isEmpty()) {
                    item {
                        MerakiCard(contentPadding = PaddingValues(16.dp)) {
                            Text(
                                text = stringResource(R.string.keywords_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MerakiTextSecondary
                            )
                        }
                    }
                } else {
                    items(filteredRules, key = { "kw_rule_${it.rule.id}" }) { item ->
                        MerakiCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.rule.keyword,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MerakiTextPrimary
                                    )
                                    val categoryPath = if (!item.subcategoryName.isNullOrBlank()) {
                                        "${item.categoryName} · ${item.subcategoryName}"
                                    } else {
                                        item.categoryName
                                    }
                                    Text(
                                        text = categoryPath,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MerakiTextSecondary
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MerakiSurfaceElevated,
                                        border = BorderStroke(1.dp, MerakiBorder)
                                    ) {
                                        Text(
                                            text = stringResource(
                                                R.string.keywords_match_count,
                                                item.rule.matchCount
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MerakiAcidLime,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteRule(item.rule.id) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.keywords_delete_rule_desc),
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
    }
}

@Composable
private fun KeywordChoiceChip(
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
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (isSelected) MerakiOnAcidLime else MerakiTextPrimary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}
