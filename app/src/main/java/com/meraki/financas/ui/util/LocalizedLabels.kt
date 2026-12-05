package com.meraki.financas.ui.util

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.meraki.financas.R
import com.meraki.financas.data.local.entity.SubcategoryEntity
import com.meraki.financas.domain.diagnostics.DiagnosticStatus
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.BankCategory
import com.meraki.financas.domain.model.BillingCycleMode
import com.meraki.financas.domain.model.SupportedCurrency
import com.meraki.financas.domain.usecase.TransactionOriginFilter
import com.meraki.financas.domain.usecase.TransactionPeriodFilter
import com.meraki.financas.domain.usecase.TransactionSortOrder
import com.meraki.financas.domain.util.InstallmentAmountMode
import java.util.Locale

@StringRes
fun SupportedCurrency.labelRes(): Int = when (this) {
    SupportedCurrency.BRL -> R.string.currency_brl_label
    SupportedCurrency.USD -> R.string.currency_usd_label
    SupportedCurrency.EUR -> R.string.currency_eur_label
    SupportedCurrency.GBP -> R.string.currency_gbp_label
}

@StringRes
fun BankCategory.labelRes(): Int = when (this) {
    BankCategory.DIGITAL -> R.string.bank_category_digital
    BankCategory.TRADITIONAL -> R.string.bank_category_traditional
    BankCategory.WALLET -> R.string.bank_category_wallet
    BankCategory.INTERNATIONAL -> R.string.bank_category_international
}

@StringRes
fun BillingCycleMode.labelRes(): Int = when (this) {
    BillingCycleMode.FIXED_DAY -> R.string.billing_cycle_mode_fixed
    BillingCycleMode.NTH_BUSINESS_DAY -> R.string.billing_cycle_mode_business_day
    BillingCycleMode.LAST_BUSINESS_DAY -> R.string.billing_cycle_mode_last_business
}

@StringRes
fun TransactionPeriodFilter.labelRes(): Int = when (this) {
    TransactionPeriodFilter.CURRENT_CYCLE -> R.string.filter_period_current_cycle
    TransactionPeriodFilter.LAST_30_DAYS -> R.string.filter_period_last_30
    TransactionPeriodFilter.LAST_90_DAYS -> R.string.filter_period_last_90
    TransactionPeriodFilter.ALL -> R.string.filter_period_all
}

@StringRes
fun TransactionOriginFilter.labelRes(): Int = when (this) {
    TransactionOriginFilter.ALL -> R.string.filter_origin_all
    TransactionOriginFilter.NOTIFICATION -> R.string.filter_origin_notifications
    TransactionOriginFilter.MANUAL -> R.string.filter_origin_manual
}

@StringRes
fun TransactionSortOrder.labelRes(): Int = when (this) {
    TransactionSortOrder.NEWEST_FIRST -> R.string.sort_newest_first
    TransactionSortOrder.HIGHEST_AMOUNT -> R.string.sort_highest_amount
    TransactionSortOrder.LOWEST_AMOUNT -> R.string.sort_lowest_amount
}

@StringRes
fun InstallmentAmountMode.labelRes(): Int = when (this) {
    InstallmentAmountMode.TOTAL_AMOUNT -> R.string.installment_mode_total
    InstallmentAmountMode.PER_INSTALLMENT -> R.string.installment_mode_per_installment
}

@StringRes
fun DiagnosticStatus.labelRes(): Int = when (this) {
    DiagnosticStatus.PARSED_CONFIRMED -> R.string.diagnostic_status_parsed_confirmed
    DiagnosticStatus.PARSED_PENDING -> R.string.diagnostic_status_parsed_pending
    DiagnosticStatus.SKIPPED_DUPLICATE -> R.string.diagnostic_status_skipped_duplicate
    DiagnosticStatus.REJECTED_NOISE_OR_UNPARSED -> R.string.diagnostic_status_rejected_noise
}

@StringRes
fun AppLanguage.labelRes(): Int = when (this) {
    AppLanguage.SYSTEM -> R.string.language_system
    AppLanguage.PT_BR -> R.string.language_pt_br
    AppLanguage.EN -> R.string.language_en
}

@Composable
fun formatBusinessDayBadge(businessDay: Int): String {
    val mod100 = businessDay % 100
    val resId = if (mod100 in 11..13) {
        R.string.billing_cycle_preview_ordinal_en_th
    } else {
        when (businessDay % 10) {
            1 -> R.string.billing_cycle_preview_ordinal_en_st
            2 -> R.string.billing_cycle_preview_ordinal_en_nd
            3 -> R.string.billing_cycle_preview_ordinal_en_rd
            else -> R.string.billing_cycle_preview_ordinal_en_th
        }
    }
    return stringResource(resId, businessDay)
}

@Composable
fun formatDaysCount(days: Int): String =
    if (days == 1) {
        stringResource(R.string.common_day_single)
    } else {
        stringResource(R.string.common_days_plural, days)
    }

@Composable
fun formatShortChipDate(day: Int, month: Int): String {
    val context = androidx.compose.ui.platform.LocalContext.current
    val locale = AppLanguageManager.resolveActiveLocale(context)
    val monthText = com.meraki.financas.domain.util.BillingCycleCalculator.formatShortMonth(
        monthNumber = month,
        locale = locale,
        capitalized = !AppLanguage.isPortuguese(locale)
    )
    return if (AppLanguage.isPortuguese(locale)) {
        "%02d %s".format(Locale.US, day, monthText)
    } else {
        "%s %02d".format(Locale.US, monthText, day)
    }
}

fun formatCycleSummary(
    context: Context,
    mode: BillingCycleMode,
    fixedDay: Int,
    businessDay: Int
): String =
    com.meraki.financas.domain.util.BillingCycleCalculator.formatCycleRuleSummary(
        mode = mode,
        fixedDay = fixedDay,
        businessDay = businessDay,
        locale = AppLanguageManager.resolveActiveLocale(context)
    )

fun List<SubcategoryEntity>.findFallbackSubcategoryId(): Long? =
    firstOrNull {
        it.name.equals("Outros", ignoreCase = true) ||
            it.name.equals("Other", ignoreCase = true)
    }?.id ?: firstOrNull()?.id
