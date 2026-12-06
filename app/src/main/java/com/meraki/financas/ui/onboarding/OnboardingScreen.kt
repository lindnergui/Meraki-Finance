package com.meraki.financas.ui.onboarding

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meraki.financas.R
import com.meraki.financas.data.preferences.BudgetPreferences
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.BankCategory
import com.meraki.financas.domain.model.BillingCycleMode
import com.meraki.financas.domain.model.BudgetTemplate
import com.meraki.financas.domain.model.BudgetTemplates
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.usecase.ObserveMonthlyBudgetUseCase
import com.meraki.financas.domain.util.CurrencyFormatter
import com.meraki.financas.ui.components.BillingCycleSelectorCard
import com.meraki.financas.ui.components.CategoryIconMapper
import com.meraki.financas.ui.components.CurrencyChipsRow
import com.meraki.financas.ui.components.CurrencyInputField
import com.meraki.financas.ui.components.LanguagePickerDialog
import com.meraki.financas.ui.components.MerakiBackground
import com.meraki.financas.ui.components.MerakiButtonVariant
import com.meraki.financas.ui.components.MerakiCard
import com.meraki.financas.ui.components.MerakiHighlightCard
import com.meraki.financas.ui.components.MerakiMonogramLogo
import com.meraki.financas.ui.components.MerakiPillButton
import com.meraki.financas.ui.components.NotificationPermissionDisclosureDialog
import com.meraki.financas.ui.components.UserAvatarBadge
import com.meraki.financas.ui.components.horizontalFadingEdge
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiAlertCritical
import com.meraki.financas.ui.theme.MerakiAlertWarning
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiOnAcidLime
import com.meraki.financas.ui.theme.MerakiSurface
import com.meraki.financas.ui.util.AppLanguageManager
import com.meraki.financas.ui.util.labelRes
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import org.koin.androidx.compose.koinViewModel
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TOTAL_ONBOARDING_STEPS = 3

@Composable
fun OnboardingScreen(
    onOnboardingFinished: () -> Unit,
    viewModel: OnboardingViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showNotificationDisclosure by remember { mutableStateOf(false) }
    val currentLanguage = remember(context) { AppLanguageManager.currentLanguage(context) }

    fun refreshNotificationAccess() {
        val granted = NotificationManagerCompat
            .getEnabledListenerPackages(context)
            .contains(context.packageName)
        viewModel.updateNotificationPermissionStatus(granted)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refreshNotificationAccess()
    }

    BackHandler(enabled = uiState.currentStep > 0) {
        viewModel.previousStep()
    }

    MerakiBackground {
        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MerakiAcidLime)
            }
            return@MerakiBackground
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            OnboardingTopProgress(
                currentStep = uiState.currentStep,
                currentLanguage = currentLanguage,
                onBackClick = { viewModel.previousStep() },
                onLanguageClick = { showLanguageDialog = true }
            )

            Spacer(modifier = Modifier.height(16.dp))

            AnimatedContent(
                targetState = uiState.currentStep,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    val forward = targetState >= initialState
                    val slideIn = slideInHorizontally(animationSpec = tween(280)) { width ->
                        if (forward) width / 3 else -width / 3
                    } + fadeIn(animationSpec = tween(220))
                    val slideOut = slideOutHorizontally(animationSpec = tween(240)) { width ->
                        if (forward) -width / 3 else width / 3
                    } + fadeOut(animationSpec = tween(180))
                    slideIn togetherWith slideOut
                },
                label = "OnboardingStepTransition"
            ) { step ->
                when (step) {
                    0 -> IncomeStepContent(
                        uiState = uiState,
                        onUserNameChange = viewModel::updateUserName,
                        onSelectCurrency = viewModel::selectCurrency,
                        onAddSource = viewModel::addIncomeDraft,
                        onRemoveSource = viewModel::removeIncomeDraft,
                        onNameChange = viewModel::updateIncomeName,
                        onAmountChange = viewModel::updateIncomeAmount,
                        onBillingModeChange = viewModel::updateBillingCycleMode,
                        onBillingDayChange = viewModel::updateBillingCycleStartDay,
                        onBillingBusinessDayChange = viewModel::updateBillingCycleBusinessDay
                    )

                    1 -> AllocationStepContent(
                        uiState = uiState,
                        onSelectTemplate = viewModel::selectTemplate,
                        onPercentageChange = viewModel::updateCategoryPercentage,
                        onStepPercentage = viewModel::stepCategoryPercentage
                    )

                    else -> NotificationPermissionStepContent(
                        uiState = uiState,
                        onToggleBankPackages = viewModel::toggleBankPackages,
                        onOpenSettings = { showNotificationDisclosure = true }
                    )
                }
            }

            if (uiState.errorMessage != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = uiState.errorMessage?.asString().orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MerakiAlertCritical
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (uiState.currentStep) {
                0 -> {
                    MerakiPillButton(
                        text = stringResource(R.string.common_continue),
                        onClick = viewModel::nextStep,
                        enabled = uiState.canProceedStep1,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                1 -> {
                    MerakiPillButton(
                        text = stringResource(R.string.common_continue),
                        onClick = viewModel::nextStep,
                        enabled = uiState.canProceedStep2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                else -> {
                    MerakiPillButton(
                        text = stringResource(
                            if (uiState.isSaving) R.string.onboarding_finish_saving
                            else R.string.onboarding_finish_cta
                        ),
                        onClick = { viewModel.completeOnboarding(onOnboardingFinished) },
                        enabled = !uiState.isSaving,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            selectedLanguage = currentLanguage,
            onSelectLanguage = { selected ->
                showLanguageDialog = false
                AppLanguageManager.setLanguage(context, selected)
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    if (showNotificationDisclosure) {
        NotificationPermissionDisclosureDialog(
            onConfirmContinue = {
                showNotificationDisclosure = false
                val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            },
            onDismiss = { showNotificationDisclosure = false }
        )
    }
}

@Composable
private fun OnboardingTopProgress(
    currentStep: Int,
    currentLanguage: AppLanguage,
    onBackClick: () -> Unit,
    onLanguageClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (currentStep > 0) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            tint = MerakiTextPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                MerakiMonogramLogo(modifier = Modifier.size(28.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.onboarding_brand_mark),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MerakiAcidLime
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onLanguageClick,
                    shape = CircleShape,
                    color = MerakiSurfaceElevated,
                    border = BorderStroke(1.dp, MerakiBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = stringResource(R.string.language_onboarding_content_desc),
                            tint = MerakiAcidLime,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = currentLanguage.shortCode,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MerakiTextPrimary
                        )
                    }
                }
                Text(
                    text = stringResource(
                        R.string.onboarding_step_indicator,
                        currentStep + 1,
                        TOTAL_ONBOARDING_STEPS
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MerakiTextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            repeat(TOTAL_ONBOARDING_STEPS) { index ->
                val isActive = index <= currentStep
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(if (isActive) MerakiAcidLime else MerakiSurfaceElevated)
                )
            }
        }
    }
}

@Composable
private fun IncomeStepContent(
    uiState: OnboardingUiState,
    onUserNameChange: (String) -> Unit,
    onSelectCurrency: (SupportedCurrency) -> Unit,
    onAddSource: () -> Unit,
    onRemoveSource: (Int) -> Unit,
    onNameChange: (Int, String) -> Unit,
    onAmountChange: (Int, Long) -> Unit,
    onBillingModeChange: (BillingCycleMode) -> Unit,
    onBillingDayChange: (Int) -> Unit,
    onBillingBusinessDayChange: (Int) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = stringResource(R.string.onboarding_income_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MerakiTextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.onboarding_income_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MerakiTextSecondary
                )
            }
        }

        item {
            MerakiCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UserAvatarBadge(
                        userName = uiState.userName,
                        badgeKey = BudgetPreferences.AVATAR_BADGE_INITIALS,
                        size = 44.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = uiState.userName,
                            onValueChange = onUserNameChange,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text(stringResource(R.string.onboarding_name_label)) },
                            placeholder = { Text(stringResource(R.string.onboarding_name_placeholder)) },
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
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.onboarding_name_supporting),
                            style = MaterialTheme.typography.labelSmall,
                            color = MerakiTextSecondary
                        )
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.currency_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MerakiTextSecondary
                )
                CurrencyChipsRow(
                    selectedCurrency = uiState.currency,
                    onSelectCurrency = onSelectCurrency
                )
            }
        }

        item {
            MerakiHighlightCard {
                Text(
                    text = stringResource(R.string.onboarding_total_income_caption),
                    style = MaterialTheme.typography.labelMedium,
                    color = MerakiAcidLime
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = CurrencyFormatter.formatCents(uiState.totalIncomeCents, uiState.currency),
                    style = MaterialTheme.typography.displayMedium,
                    color = MerakiTextPrimary
                )
            }
        }

        items(uiState.incomeDrafts, key = { "income_${it.localId}" }) { draft ->
            MerakiCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_income_source_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MerakiTextSecondary
                    )
                    if (uiState.incomeDrafts.size > 1) {
                        IconButton(
                            onClick = { onRemoveSource(draft.localId) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.onboarding_remove_source),
                                tint = MerakiTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { onNameChange(draft.localId, it) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.onboarding_income_name_label)) },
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
                CurrencyInputField(
                    amountCents = draft.amountCents,
                    onAmountCentsChange = { onAmountChange(draft.localId, it) },
                    currency = uiState.currency,
                    label = stringResource(R.string.onboarding_monthly_value_label)
                )
            }
        }

        item {
            MerakiPillButton(
                text = stringResource(R.string.onboarding_add_income_source),
                onClick = onAddSource,
                variant = MerakiButtonVariant.Secondary,
                leadingIcon = Icons.Rounded.Add,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            BillingCycleSelectorCard(
                mode = uiState.billingCycleMode,
                fixedDay = uiState.billingCycleStartDay,
                businessDay = uiState.billingCycleBusinessDay,
                onModeChange = onBillingModeChange,
                onFixedDayChange = onBillingDayChange,
                onBusinessDayChange = onBillingBusinessDayChange,
                today = uiState.currentDate
            )
        }
    }
}

@Composable
private fun AllocationStepContent(
    uiState: OnboardingUiState,
    onSelectTemplate: (BudgetTemplate) -> Unit,
    onPercentageChange: (Long, Int) -> Unit,
    onStepPercentage: (Long, Int) -> Unit
) {
    val isExact = uiState.totalPercentage == 100
    val context = LocalContext.current
    val activeLocale = remember(context) { AppLanguageManager.resolveActiveLocale(context) }
    val localizedTemplates = remember(activeLocale) { BudgetTemplates.allForLocale(activeLocale) }
    val haptic = LocalHapticFeedback.current
    val templateListState = rememberLazyListState()
    var previousTotal by remember { mutableIntStateOf(uiState.totalPercentage) }
    LaunchedEffect(uiState.totalPercentage) {
        if (uiState.totalPercentage == 100 && previousTotal != 100) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        previousTotal = uiState.totalPercentage
    }
    val delta = uiState.percentageDelta
    val statusText = when {
        isExact -> stringResource(R.string.onboarding_allocation_exact)
        delta > 0 -> stringResource(R.string.onboarding_allocation_missing, uiState.totalPercentage, delta)
        else -> stringResource(R.string.onboarding_allocation_excess, uiState.totalPercentage, abs(delta))
    }
    val statusColor = if (isExact) MerakiAcidLime else MerakiAlertCritical

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.onboarding_budget_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MerakiTextPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.onboarding_budget_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MerakiTextSecondary
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            state = templateListState,
            modifier = Modifier.horizontalFadingEdge(templateListState),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(localizedTemplates, key = { "tpl_${it.id}" }) { template ->
                val isSelected = uiState.selectedTemplateId == template.id
                Surface(
                    onClick = { onSelectTemplate(template) },
                    shape = CircleShape,
                    color = if (isSelected) MerakiAcidLime else MerakiSurfaceElevated,
                    border = if (isSelected) null else BorderStroke(1.dp, MerakiBorder)
                ) {
                    Text(
                        text = template.shortLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSelected) MerakiOnAcidLime else MerakiTextPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = statusColor.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleSmall,
                    color = statusColor
                )
                Text(
                    text = CurrencyFormatter.formatCents(uiState.totalIncomeCents, uiState.currency),
                    style = MaterialTheme.typography.labelMedium,
                    color = MerakiTextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(uiState.categoryDrafts, key = { "cat_draft_${it.categoryId}" }) { category ->
                val allocatedCents = ObserveMonthlyBudgetUseCase.calculateAllocatedCents(
                    totalIncomeCents = uiState.totalIncomeCents,
                    percentage = category.percentage
                )
                val isGoal = category.type == CategoryType.GOAL
                val badgeText = stringResource(
                    if (isGoal) R.string.common_goal_full_label else R.string.common_cap_full_label
                )
                val badgeColor = if (isGoal) MerakiAcidLime else MerakiTextSecondary

                MerakiCard(contentPadding = PaddingValues(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MerakiSurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = CategoryIconMapper.iconFor(category.iconKey),
                                    contentDescription = null,
                                    tint = CategoryIconMapper.accentColorFor(category.colorHex),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = category.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MerakiTextPrimary
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = badgeColor.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = badgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${category.percentage}%",
                                style = MaterialTheme.typography.titleLarge,
                                color = MerakiAcidLime
                            )
                            Text(
                                text = CurrencyFormatter.formatCents(allocatedCents, uiState.currency),
                                style = MaterialTheme.typography.labelMedium,
                                color = MerakiTextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SmallStepIconButton(
                            icon = Icons.Rounded.Remove,
                            contentDescription = stringResource(R.string.onboarding_decrease_percent),
                            enabled = category.percentage > 0,
                            onClick = { onStepPercentage(category.categoryId, -1) }
                        )
                        Slider(
                            value = category.percentage.toFloat(),
                            onValueChange = { value ->
                                onPercentageChange(category.categoryId, value.roundToInt())
                            },
                            valueRange = 0f..100f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = MerakiAcidLime,
                                activeTrackColor = MerakiAcidLime,
                                inactiveTrackColor = MerakiSurfaceElevated
                            )
                        )
                        SmallStepIconButton(
                            icon = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.onboarding_increase_percent),
                            enabled = category.percentage < 100,
                            onClick = { onStepPercentage(category.categoryId, 1) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationPermissionStepContent(
    uiState: OnboardingUiState,
    onToggleBankPackages: (Set<String>) -> Unit,
    onOpenSettings: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = stringResource(R.string.onboarding_notifications_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MerakiTextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.onboarding_notifications_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MerakiTextSecondary
                )
            }
        }

        item {
            val statusGranted = uiState.isNotificationAccessGranted
            val statusColor = if (statusGranted) MerakiAcidLime else MerakiAlertWarning
            MerakiCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(statusColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (statusGranted) Icons.Rounded.CheckCircle else Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = statusColor
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                if (statusGranted) R.string.onboarding_permission_active
                                else R.string.onboarding_permission_pending
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = statusColor
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                if (statusGranted) R.string.onboarding_permission_active_desc
                                else R.string.onboarding_permission_pending_desc
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MerakiTextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                MerakiPillButton(
                    text = stringResource(
                        if (statusGranted) R.string.onboarding_permission_review_cta
                        else R.string.onboarding_permission_grant_cta
                    ),
                    onClick = onOpenSettings,
                    variant = MerakiButtonVariant.Secondary,
                    leadingIcon = Icons.Rounded.Shield,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item {
            Text(
                text = stringResource(R.string.onboarding_monitored_apps_title),
                style = MaterialTheme.typography.titleSmall,
                color = MerakiTextPrimary
            )
        }

        BankCategory.entries.forEach { bankCategory ->
            val groupOptions = OnboardingUiState.BANK_OPTIONS.filter { it.category == bankCategory }
            if (groupOptions.isNotEmpty()) {
                item(key = "header_${bankCategory.name}") {
                    Text(
                        text = stringResource(bankCategory.labelRes()),
                        style = MaterialTheme.typography.labelMedium,
                        color = MerakiAcidLime,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(groupOptions, key = { "bank_${it.id}" }) { option ->
                    val enabled = option.packages.any { it in uiState.monitoredPackages }
                    MerakiCard(
                        onClick = { onToggleBankPackages(option.packages) },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MerakiTextPrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(
                                        R.string.onboarding_bank_subtitle,
                                        stringResource(bankCategory.labelRes()),
                                        option.packageSummary
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MerakiTextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Switch(
                                checked = enabled,
                                onCheckedChange = { onToggleBankPackages(option.packages) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MerakiOnAcidLime,
                                    checkedTrackColor = MerakiAcidLime,
                                    uncheckedThumbColor = MerakiTextSecondary,
                                    uncheckedTrackColor = MerakiSurfaceElevated,
                                    uncheckedBorderColor = MerakiBorder
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallStepIconButton(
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
        modifier = Modifier.size(36.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) MerakiTextPrimary else MerakiTextSecondary.copy(alpha = 0.4f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
