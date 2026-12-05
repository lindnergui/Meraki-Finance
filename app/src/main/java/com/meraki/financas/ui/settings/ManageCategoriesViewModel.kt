package com.meraki.financas.ui.settings

import com.meraki.financas.R
import com.meraki.financas.ui.util.UiText

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.local.entity.CategoryWithSubcategories
import com.meraki.financas.data.repository.BudgetRepository
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.ui.widget.MerakiWidgetUpdater
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CategoryEditorState(
    val categoryId: Long? = null,
    val name: String = "",
    val type: CategoryType = CategoryType.EXPENSE,
    val iconKey: String = "category",
    val colorHex: String? = null,
    val initialPercentage: Int = 10
)

data class DeleteCategoryConfirmation(
    val category: CategoryEntity,
    val linkedTransactionCount: Int,
    val availableTargets: List<CategoryEntity>
)

sealed interface ManageCategoriesEvent {
    data class ShowSnackbar(
        val message: UiText,
        val isError: Boolean = false
    ) : ManageCategoriesEvent
}

data class ManageCategoriesUiState(
    val isLoading: Boolean = true,
    val categories: List<CategoryWithSubcategories> = emptyList(),
    val editorState: CategoryEditorState? = null,
    val deleteConfirmation: DeleteCategoryConfirmation? = null
) {
    val activeEditingCategory: CategoryWithSubcategories?
        get() = editorState?.categoryId?.let { id ->
            categories.firstOrNull { it.category.id == id }
        }

    val totalPercentage: Int
        get() = categories.sumOf { it.category.percentage }
}

private data class ManageCategoriesLocalState(
    val editorState: CategoryEditorState? = null,
    val deleteConfirmation: DeleteCategoryConfirmation? = null
)

class ManageCategoriesViewModel(
    private val budgetRepository: BudgetRepository,
    private val widgetUpdater: MerakiWidgetUpdater = MerakiWidgetUpdater()
) : ViewModel() {

    private val localState = MutableStateFlow(ManageCategoriesLocalState())

    private val _events = Channel<ManageCategoriesEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<ManageCategoriesUiState> = combine(
        budgetRepository.observeCategoriesWithSubcategories(),
        localState
    ) { categories, local ->
        ManageCategoriesUiState(
            isLoading = false,
            categories = categories,
            editorState = local.editorState,
            deleteConfirmation = local.deleteConfirmation
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ManageCategoriesUiState(isLoading = true)
    )

    fun openCreateEditor() {
        localState.value = localState.value.copy(
            editorState = CategoryEditorState(
                categoryId = null,
                name = "",
                type = CategoryType.EXPENSE,
                iconKey = "category",
                colorHex = "#4DD0E1",
                initialPercentage = 10
            )
        )
    }

    fun openEditEditor(item: CategoryWithSubcategories) {
        localState.value = localState.value.copy(
            editorState = CategoryEditorState(
                categoryId = item.category.id,
                name = item.category.name,
                type = item.category.type,
                iconKey = item.category.iconKey,
                colorHex = item.category.colorHex,
                initialPercentage = item.category.percentage
            )
        )
    }

    fun closeEditor() {
        localState.value = localState.value.copy(editorState = null)
    }

    fun saveCategory(
        categoryId: Long?,
        name: String,
        type: CategoryType,
        iconKey: String,
        colorHex: String?,
        initialPercentage: Int,
        initialSubcategories: List<String>
    ) {
        viewModelScope.launch {
            val result: Result<Any> = if (categoryId == null) {
                budgetRepository.createCategoryWithSubcategories(
                    name = name,
                    type = type,
                    iconKey = iconKey,
                    colorHex = colorHex,
                    initialPercentage = initialPercentage,
                    initialSubcategories = initialSubcategories
                )
            } else {
                budgetRepository.updateCategoryMetadata(
                    categoryId = categoryId,
                    name = name,
                    type = type,
                    iconKey = iconKey,
                    colorHex = colorHex
                )
            }

            result.onSuccess {
                widgetUpdater.requestUpdateAll()
                closeEditor()
                val msg = if (categoryId == null) {
                    UiText.StringResource(R.string.manage_categories_msg_created, name.trim())
                } else {
                    UiText.StringResource(R.string.manage_categories_msg_updated)
                }
                _events.send(ManageCategoriesEvent.ShowSnackbar(msg))
            }.onFailure { error ->
                val msg = error.message?.takeIf { it.isNotBlank() }?.let(UiText::DynamicString)
                    ?: UiText.StringResource(R.string.manage_categories_msg_save_error)
                _events.send(
                    ManageCategoriesEvent.ShowSnackbar(
                        message = msg,
                        isError = true
                    )
                )
            }
        }
    }

    fun moveCategoryUp(categoryId: Long) {
        viewModelScope.launch {
            budgetRepository.moveCategory(categoryId = categoryId, moveUp = true)
            widgetUpdater.requestUpdateAll()
        }
    }

    fun moveCategoryDown(categoryId: Long) {
        viewModelScope.launch {
            budgetRepository.moveCategory(categoryId = categoryId, moveUp = false)
            widgetUpdater.requestUpdateAll()
        }
    }

    fun addSubcategory(categoryId: Long, name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                budgetRepository.addSubcategory(categoryId = categoryId, name = clean)
            }.onSuccess {
                _events.send(
                    ManageCategoriesEvent.ShowSnackbar(
                        UiText.StringResource(R.string.manage_categories_msg_sub_added, clean)
                    )
                )
            }.onFailure { error ->
                val msg = error.message?.takeIf { it.isNotBlank() }?.let(UiText::DynamicString)
                    ?: UiText.StringResource(R.string.manage_categories_msg_sub_add_error)
                _events.send(
                    ManageCategoriesEvent.ShowSnackbar(
                        msg,
                        isError = true
                    )
                )
            }
        }
    }

    fun renameSubcategory(subcategoryId: Long, newName: String) {
        viewModelScope.launch {
            budgetRepository.renameSubcategory(subcategoryId = subcategoryId, newName = newName)
                .onSuccess {
                    _events.send(
                        ManageCategoriesEvent.ShowSnackbar(
                            UiText.StringResource(R.string.manage_categories_msg_sub_renamed)
                        )
                    )
                }
                .onFailure { error ->
                    val msg = error.message?.takeIf { it.isNotBlank() }?.let(UiText::DynamicString)
                        ?: UiText.StringResource(R.string.manage_categories_msg_sub_rename_error)
                    _events.send(
                        ManageCategoriesEvent.ShowSnackbar(
                            msg,
                            isError = true
                        )
                    )
                }
        }
    }

    fun deleteSubcategory(subcategoryId: Long) {
        viewModelScope.launch {
            budgetRepository.deleteSubcategory(subcategoryId)
            _events.send(
                ManageCategoriesEvent.ShowSnackbar(
                    UiText.StringResource(R.string.manage_categories_msg_sub_removed)
                )
            )
        }
    }

    fun requestDeleteCategory(category: CategoryEntity) {
        val allCategories = uiState.value.categories.map { it.category }
        if (allCategories.size <= 1) {
            viewModelScope.launch {
                _events.send(
                    ManageCategoriesEvent.ShowSnackbar(
                        UiText.StringResource(R.string.manage_categories_msg_min_one),
                        isError = true
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            val linkedCount = budgetRepository.countTransactionsForCategory(category.id)
            val targets = allCategories.filterNot { it.id == category.id }
            localState.value = localState.value.copy(
                deleteConfirmation = DeleteCategoryConfirmation(
                    category = category,
                    linkedTransactionCount = linkedCount,
                    availableTargets = targets
                )
            )
        }
    }

    fun dismissDeleteConfirmation() {
        localState.value = localState.value.copy(deleteConfirmation = null)
    }

    fun confirmDeleteCategory(reassignToCategoryId: Long?) {
        val confirmation = localState.value.deleteConfirmation ?: return
        viewModelScope.launch {
            budgetRepository.deleteCategory(
                categoryId = confirmation.category.id,
                reassignToCategoryId = reassignToCategoryId
            ).onSuccess {
                widgetUpdater.requestUpdateAll()
                localState.value = localState.value.copy(
                    deleteConfirmation = null,
                    editorState = null
                )
                _events.send(
                    ManageCategoriesEvent.ShowSnackbar(
                        UiText.StringResource(R.string.manage_categories_msg_deleted)
                    )
                )
            }.onFailure { error ->
                val msg = error.message?.takeIf { it.isNotBlank() }?.let(UiText::DynamicString)
                    ?: UiText.StringResource(R.string.manage_categories_msg_delete_error)
                _events.send(
                    ManageCategoriesEvent.ShowSnackbar(
                        msg,
                        isError = true
                    )
                )
            }
        }
    }
}
