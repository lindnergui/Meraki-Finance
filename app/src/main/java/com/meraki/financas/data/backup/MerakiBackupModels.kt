package com.meraki.financas.data.backup

import com.meraki.financas.data.preferences.BudgetPreferences
import kotlinx.serialization.Serializable

@Serializable
data class BackupPreferencesDto(
    val onboardingCompleted: Boolean,
    val billingCycleStartDay: Int,
    val alertsEnabled: Boolean,
    val warningThresholdPercent: Int,
    val monitoredPackages: List<String>,
    val userName: String = "",
    val userAvatarBadge: String = BudgetPreferences.AVATAR_BADGE_INITIALS,
    val hideValues: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val lockTimeoutSeconds: Int = 0,
    val blockScreenshots: Boolean = false
)

@Serializable
data class BackupIncomeSourceDto(
    val id: Long,
    val name: String,
    val amountCents: Long,
    val isActive: Boolean,
    val createdAt: Long
)

@Serializable
data class BackupCategoryDto(
    val id: Long,
    val name: String,
    val percentage: Int,
    val type: String,
    val iconKey: String,
    val displayOrder: Int,
    val colorHex: String? = null
)

@Serializable
data class BackupSubcategoryDto(
    val id: Long,
    val categoryId: Long,
    val name: String,
    val displayOrder: Int
)

@Serializable
data class BackupKeywordRuleDto(
    val id: Long,
    val keyword: String,
    val categoryId: Long,
    val subcategoryId: Long? = null,
    val matchCount: Int = 0,
    val createdAt: Long
)

@Serializable
data class BackupTransactionDto(
    val id: Long,
    val amountCents: Long,
    val merchantName: String,
    val rawNotificationText: String? = null,
    val sourcePackage: String? = null,
    val categoryId: Long? = null,
    val subcategoryId: Long? = null,
    val status: String,
    val origin: String,
    val timestamp: Long,
    val dedupHash: String? = null,
    val notes: String? = null,
    val splitGroupId: String? = null
)

@Serializable
data class MerakiBackupSnapshot(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long,
    val preferences: BackupPreferencesDto,
    val incomeSources: List<BackupIncomeSourceDto>,
    val categories: List<BackupCategoryDto>,
    val subcategories: List<BackupSubcategoryDto>,
    val keywordRules: List<BackupKeywordRuleDto>,
    val transactions: List<BackupTransactionDto>
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        val SUPPORTED_SCHEMA_VERSIONS = 1..2
    }
}

data class BackupRestoreSummary(
    val categoriesCount: Int,
    val incomeSourcesCount: Int,
    val keywordRulesCount: Int,
    val transactionsCount: Int
)
