package com.meraki.financas.ui.settings

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.meraki.financas.R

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.ui.components.CategoryIconMapper
import com.meraki.financas.ui.components.MerakiCard
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiAlertCritical
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import org.koin.androidx.compose.koinViewModel

@Composable
fun ManageCategoriesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ManageCategoriesViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var lastEvent by remember { mutableStateOf<ManageCategoriesEvent.ShowSnackbar?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ManageCategoriesEvent.ShowSnackbar -> {
                    lastEvent = event
                    snackbarHostState.showSnackbar(
                        message = event.message.asString(context),
                        duration = SnackbarDuration.Short
                    )
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MerakiAcidLime)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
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
                                    text = stringResource(R.string.manage_categories_title),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MerakiTextPrimary
                                )
                                Text(
                                    text = stringResource(
                                        R.string.manage_categories_total_allocated,
                                        uiState.totalPercentage
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MerakiAcidLime
                                )
                            }
                        }

                        Surface(
                            onClick = viewModel::openCreateEditor,
                            shape = CircleShape,
                            color = MerakiAcidLime
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = MerakiOnAcidLime,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.manage_categories_new),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MerakiOnAcidLime
                                )
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = stringResource(R.string.manage_categories_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MerakiTextSecondary
                    )
                }

                itemsIndexed(
                    items = uiState.categories,
                    key = { _, item -> "manage_cat_${item.category.id}" }
                ) { index, item ->
                    ManageCategoryRowCard(
                        item = item,
                        canMoveUp = index > 0,
                        canMoveDown = index < uiState.categories.lastIndex,
                        onClick = { viewModel.openEditEditor(item) },
                        onMoveUp = { viewModel.moveCategoryUp(item.category.id) },
                        onMoveDown = { viewModel.moveCategoryDown(item.category.id) }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) { data ->
            Snackbar(
                shape = RoundedCornerShape(16.dp),
                containerColor = MerakiSurfaceElevated,
                contentColor = MerakiTextPrimary
            ) {
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (lastEvent?.isError == true) MerakiAlertCritical else MerakiAcidLime
                )
            }
        }
    }

    uiState.editorState?.let { editor ->
        val editingGroup = uiState.activeEditingCategory
        CategoryEditorSheet(
            editorState = editor,
            existingSubcategories = editingGroup?.subcategories.orEmpty().sortedBy { it.displayOrder },
            canDeleteCategory = uiState.categories.size > 1,
            onSave = viewModel::saveCategory,
            onAddExistingSubcategory = { subName ->
                editingGroup?.category?.id?.let { catId ->
                    viewModel.addSubcategory(catId, subName)
                }
            },
            onRenameExistingSubcategory = viewModel::renameSubcategory,
            onDeleteExistingSubcategory = viewModel::deleteSubcategory,
            onRequestDelete = {
                editingGroup?.category?.let(viewModel::requestDeleteCategory)
            },
            onDismiss = viewModel::closeEditor
        )
    }

    uiState.deleteConfirmation?.let { confirmation ->
        DeleteCategoryDialog(
            confirmation = confirmation,
            onConfirm = viewModel::confirmDeleteCategory,
            onDismiss = viewModel::dismissDeleteConfirmation
        )
    }
}

@Composable
private fun ManageCategoryRowCard(
    item: CategoryWithSubcategories,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
) {
    val category = item.category
    val accentColor = CategoryIconMapper.accentColorFor(category.colorHex)
    val isGoal = category.type == CategoryType.GOAL
    val subCount = item.subcategories.size

    MerakiCard(
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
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
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CategoryIconMapper.iconFor(category.iconKey),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = category.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MerakiTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = CircleShape,
                            color = if (isGoal) MerakiAcidLime.copy(alpha = 0.14f) else MerakiSurfaceElevated
                        ) {
                            Text(
                                text = stringResource(
                                    if (isGoal) R.string.common_goal_badge else R.string.common_cap_badge
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isGoal) MerakiAcidLime else MerakiTextSecondary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(
                            R.string.manage_categories_item_summary,
                            category.percentage,
                            subCount
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MerakiTextSecondary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onMoveUp,
                    enabled = canMoveUp,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.manage_categories_move_up),
                        tint = if (canMoveUp) MerakiTextPrimary else MerakiTextSecondary.copy(alpha = 0.3f)
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = canMoveDown,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.manage_categories_move_down),
                        tint = if (canMoveDown) MerakiTextPrimary else MerakiTextSecondary.copy(alpha = 0.3f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DeleteCategoryDialog(
    confirmation: DeleteCategoryConfirmation,
    onConfirm: (reassignToCategoryId: Long?) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTargetId by remember(confirmation) {
        mutableStateOf(confirmation.availableTargets.firstOrNull()?.id)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MerakiSurface,
        titleContentColor = MerakiTextPrimary,
        textContentColor = MerakiTextSecondary,
        title = {
            Text(
                text = stringResource(
                    R.string.manage_categories_delete_title,
                    confirmation.category.name
                ),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (confirmation.linkedTransactionCount > 0) {
                    Text(
                        text = stringResource(
                            R.string.manage_categories_delete_reassigned_msg,
                            confirmation.linkedTransactionCount
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(confirmation.availableTargets, key = { "target_cat_${it.id}" }) { target ->
                            val isSelected = target.id == selectedTargetId
                            Surface(
                                onClick = { selectedTargetId = target.id },
                                shape = CircleShape,
                                color = if (isSelected) MerakiAcidLime else MerakiSurfaceElevated,
                                border = if (isSelected) null else BorderStroke(1.dp, MerakiBorder)
                            ) {
                                Text(
                                    text = target.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) MerakiOnAcidLime else MerakiTextPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.manage_categories_delete_simple_msg),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selectedTargetId) },
                enabled = confirmation.linkedTransactionCount == 0 || selectedTargetId != null
            ) {
                Text(stringResource(R.string.common_delete), color = MerakiAlertCritical)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel), color = MerakiTextSecondary)
            }
        }
    )
}
