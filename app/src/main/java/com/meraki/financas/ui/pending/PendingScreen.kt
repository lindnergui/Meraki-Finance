package com.meraki.financas.ui.pending

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meraki.financas.R
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.util.BillingCycleCalculator
import com.meraki.financas.ui.components.MaskedAmountText
import com.meraki.financas.ui.components.MerakiButtonVariant
import com.meraki.financas.ui.components.MerakiCard
import com.meraki.financas.ui.components.MerakiPillButton
import com.meraki.financas.ui.components.NotificationPermissionDisclosureDialog
import com.meraki.financas.ui.transactions.SplitTransactionSheet
import com.meraki.financas.ui.theme.MerakiAcidLime
import com.meraki.financas.ui.theme.MerakiAlertCritical
import com.meraki.financas.ui.theme.MerakiAlertWarning
import com.meraki.financas.ui.theme.MerakiBorder
import com.meraki.financas.ui.theme.MerakiSurfaceElevated
import com.meraki.financas.ui.theme.MerakiTextPrimary
import com.meraki.financas.ui.theme.MerakiTextSecondary
import com.meraki.financas.ui.util.AppLanguageManager
import org.koin.androidx.compose.koinViewModel
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

@Composable
fun PendingScreen(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    viewModel: PendingViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activeLocale = remember(context) { AppLanguageManager.resolveActiveLocale(context) }
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    var lastSnackbarStyle by remember { mutableStateOf<PendingEvent.ShowSnackbar?>(null) }
    var showNotificationDisclosure by remember { mutableStateOf(false) }

    fun refreshAccessStatus() {
        val granted = NotificationManagerCompat
            .getEnabledListenerPackages(context)
            .contains(context.packageName)
        viewModel.updateNotificationAccess(granted)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refreshAccessStatus()
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is PendingEvent.ShowSnackbar -> {
                    lastSnackbarStyle = event
                    val actionLabel = if (event.undoTransactionId != null) {
                        context.getString(R.string.common_undo)
                    } else {
                        null
                    }
                    val result = snackbarHostState.showSnackbar(
                        message = event.message.asString(context),
                        actionLabel = actionLabel,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed && event.undoTransactionId != null) {
                        viewModel.undoDismiss(event.undoTransactionId)
                    }
                }
            }
        }
    }

    val bottomClearance = contentPadding.calculateBottomPadding()
    val listPadding = PaddingValues(
        start = 20.dp,
        end = 20.dp,
        top = contentPadding.calculateTopPadding(),
        bottom = bottomClearance + 24.dp
    )

    Box(modifier = modifier.fillMaxSize()) {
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
                contentPadding = listPadding,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    PendingHeader(pendingCount = uiState.pendingCount)
                }

                if (!uiState.isNotificationAccessGranted) {
                    item {
                        NotificationAccessBanner(
                            onEnableClick = { showNotificationDisclosure = true }
                        )
                    }
                }

                if (uiState.items.isEmpty()) {
                    item {
                        EmptyPendingCard()
                    }
                } else {
                    items(uiState.items, key = { "pending_tx_${it.transaction.id}" }) { item ->
                        PendingTransactionCard(
                            item = item,
                            hideValues = uiState.hideValues,
                            currency = uiState.currency,
                            formattedDate = formatPendingDateTime(item.transaction.timestamp, activeLocale),
                            onCategorize = { viewModel.openCategorizeSheet(item.transaction.id) },
                            onDismiss = { viewModel.dismissPending(item.transaction.id) }
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = bottomClearance + 8.dp)
        ) { data ->
            val accentColor = when {
                lastSnackbarStyle?.isCritical == true -> MerakiAlertCritical
                lastSnackbarStyle?.isWarning == true -> MerakiAlertWarning
                else -> MerakiAcidLime
            }
            Snackbar(
                shape = RoundedCornerShape(16.dp),
                containerColor = MerakiSurfaceElevated,
                contentColor = MerakiTextPrimary,
                action = data.visuals.actionLabel?.let { label ->
                    {
                        TextButton(onClick = { data.performAction() }) {
                            Text(label, color = MerakiAcidLime)
                        }
                    }
                }
            ) {
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = accentColor
                )
            }
        }
    }

    uiState.selectedForSplit?.let { item ->
        SplitTransactionSheet(
            totalAmountCents = item.transaction.amountCents,
            merchantName = item.transaction.merchantName,
            categoriesWithSubcategories = uiState.categoriesWithSubcategories,
            initialCategoryId = item.transaction.categoryId,
            initialSubcategoryId = item.transaction.subcategoryId,
            hideValues = uiState.hideValues,
            currency = uiState.currency,
            onConfirmSplit = { parts ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.splitPendingTransaction(item = item, parts = parts)
            },
            onDismiss = viewModel::closeSplitSheet
        )
    } ?: uiState.selectedForCategorization?.let { item ->
        CategorizePendingSheet(
            item = item,
            hideValues = uiState.hideValues,
            currency = uiState.currency,
            categoriesWithSubcategories = uiState.categoriesWithSubcategories,
            onConfirm = { categoryId, subcategoryId, saveAsRule, keyword, applyToExisting, installmentCount, installmentMode ->
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                viewModel.categorizePending(
                    item = item,
                    categoryId = categoryId,
                    subcategoryId = subcategoryId,
                    saveAsRule = saveAsRule,
                    keyword = keyword,
                    applyToExistingPending = applyToExisting,
                    installmentCount = installmentCount,
                    installmentMode = installmentMode
                )
            },
            onSplitClick = { viewModel.openSplitForPending(item.transaction.id) },
            onDismiss = viewModel::closeCategorizeSheet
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
private fun PendingHeader(
    pendingCount: Int
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.pending_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MerakiTextPrimary
        )
        Text(
            text = when (pendingCount) {
                0 -> stringResource(R.string.pending_count_zero)
                1 -> stringResource(R.string.pending_count_one)
                else -> stringResource(R.string.pending_count_many, pendingCount)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MerakiTextSecondary
        )
    }
}

@Composable
private fun NotificationAccessBanner(
    onEnableClick: () -> Unit
) {
    MerakiCard(contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MerakiAlertWarning.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsOff,
                        contentDescription = null,
                        tint = MerakiAlertWarning,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.pending_listener_off_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MerakiAlertWarning
                    )
                    Text(
                        text = stringResource(R.string.pending_listener_off_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MerakiTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            TextButton(onClick = onEnableClick) {
                Text(
                    text = stringResource(R.string.pending_listener_off_cta),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MerakiAcidLime
                )
            }
        }
    }
}

@Composable
private fun EmptyPendingCard() {
    MerakiCard(contentPadding = PaddingValues(24.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MerakiAcidLime.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MerakiAcidLime,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.pending_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = MerakiTextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.pending_empty_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MerakiTextSecondary
            )
        }
    }
}

@Composable
private fun PendingTransactionCard(
    item: PendingTransactionItem,
    hideValues: Boolean,
    currency: SupportedCurrency,
    formattedDate: String,
    onCategorize: () -> Unit,
    onDismiss: () -> Unit
) {
    MerakiCard(contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MerakiSurfaceElevated,
                    border = BorderStroke(1.dp, MerakiBorder)
                ) {
                    Text(
                        text = item.bankLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MerakiAcidLime,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                if (item.detectedInstallments != null && item.detectedInstallments > 1) {
                    Surface(
                        shape = CircleShape,
                        color = MerakiAcidLime.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = stringResource(R.string.pending_installment_badge, item.detectedInstallments),
                            style = MaterialTheme.typography.labelSmall,
                            color = MerakiAcidLime,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Text(
                text = formattedDate,
                style = MaterialTheme.typography.labelSmall,
                color = MerakiTextSecondary
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.transaction.merchantName,
                style = MaterialTheme.typography.titleMedium,
                color = MerakiTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            MaskedAmountText(
                amountCents = item.transaction.amountCents,
                hideValues = hideValues,
                currency = currency,
                style = MaterialTheme.typography.titleLarge,
                color = MerakiTextPrimary,
                contentAlignment = Alignment.CenterEnd
            )
        }

        if (!item.transaction.rawNotificationText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = item.transaction.rawNotificationText,
                style = MaterialTheme.typography.bodySmall,
                color = MerakiTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MerakiPillButton(
                text = stringResource(R.string.pending_categorize_cta),
                onClick = onCategorize,
                variant = MerakiButtonVariant.Primary,
                modifier = Modifier.weight(1f)
            )
            MerakiPillButton(
                text = stringResource(R.string.pending_dismiss_cta),
                onClick = onDismiss,
                variant = MerakiButtonVariant.Secondary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun formatPendingDateTime(epochMillis: Long, locale: Locale): String {
    val dateTime = Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
    val isPt = AppLanguage.isPortuguese(locale)
    val monthLabel = BillingCycleCalculator.formatShortMonth(
        monthNumber = dateTime.monthValue,
        locale = locale,
        capitalized = !isPt
    )
    return if (isPt) {
        "%02d %s · %02d:%02d".format(
            Locale.US,
            dateTime.dayOfMonth,
            monthLabel,
            dateTime.hour,
            dateTime.minute
        )
    } else {
        "%s %02d · %02d:%02d".format(
            Locale.US,
            monthLabel,
            dateTime.dayOfMonth,
            dateTime.hour,
            dateTime.minute
        )
    }
}
