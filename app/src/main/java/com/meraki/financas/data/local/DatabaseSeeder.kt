package com.meraki.financas.data.local

import androidx.room.withTransaction
import com.meraki.financas.data.local.dao.CategoryDao
import com.meraki.financas.data.local.dao.KeywordRuleDao
import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.local.entity.KeywordRuleEntity
import com.meraki.financas.data.local.entity.SubcategoryEntity
import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.util.TextNormalizer
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale

/**
 * Popula o banco local de forma idempotente com a estrutura padrão do orçamento Meraki
 * e um conjunto inicial de regras de palavras-chave editáveis.
 */
class DatabaseSeeder(
    private val database: AppDatabase,
    private val categoryDao: CategoryDao,
    private val keywordRuleDao: KeywordRuleDao,
    private val localeProvider: () -> Locale = { Locale.getDefault() }
) {
    private val seedMutex = Mutex()

    suspend fun seedIfEmpty() {
        seedMutex.withLock {
            if (categoryDao.count() > 0) return

            database.withTransaction {
                if (categoryDao.count() > 0) return@withTransaction

                val isPt = AppLanguage.isPortuguese(localeProvider())

                val transportKey = if (isPt) "Transporte" else "Transit"
                val subscriptionsKey = if (isPt) "Assinaturas" else "Subscriptions"
                val leisureKey = if (isPt) "Restaurantes / Lazer" else "Dining & Leisure"

                val fixedId = insertCategoryWithSubcategories(
                    name = if (isPt) "Custos Fixos" else "Fixed Costs",
                    percentage = 9,
                    type = CategoryType.EXPENSE,
                    iconKey = "home",
                    displayOrder = 0,
                    subcategories = if (isPt) {
                        listOf(
                            "Aluguel",
                            "Educação",
                            "Impostos",
                            "Mantimentos Básicos",
                            "Planos de Saúde",
                            "Roupas Normais",
                            "Seguro de Vida",
                            "Transporte",
                            "Outros"
                        )
                    } else {
                        listOf(
                            "Rent",
                            "Education",
                            "Taxes",
                            "Essential Groceries",
                            "Health Insurance",
                            "Everyday Clothing",
                            "Life Insurance",
                            "Transit",
                            "Other"
                        )
                    }
                )

                val comfortId = insertCategoryWithSubcategories(
                    name = if (isPt) "Conforto" else "Comfort",
                    percentage = 9,
                    type = CategoryType.EXPENSE,
                    iconKey = "weekend",
                    displayOrder = 1,
                    subcategories = if (isPt) {
                        listOf(
                            "Diarista",
                            "Assinaturas",
                            "Mantimentos Supérfluos",
                            "Restaurantes / Lazer",
                            "Viagens",
                            "Compras",
                            "Outros"
                        )
                    } else {
                        listOf(
                            "Cleaning Help",
                            "Subscriptions",
                            "Discretionary Groceries",
                            "Dining & Leisure",
                            "Travel",
                            "Shopping",
                            "Other"
                        )
                    }
                )

                insertCategoryWithSubcategories(
                    name = if (isPt) "Metas" else "Goals",
                    percentage = 32,
                    type = CategoryType.GOAL,
                    iconKey = "flag",
                    displayOrder = 2,
                    subcategories = listOf(
                        if (isPt) "Investimentos para Metas de Vida" else "Investments for Life Goals"
                    )
                )

                insertCategoryWithSubcategories(
                    name = if (isPt) "Liberdade Financeira" else "Financial Freedom",
                    percentage = 50,
                    type = CategoryType.GOAL,
                    iconKey = "trending_up",
                    displayOrder = 3,
                    subcategories = listOf(
                        if (isPt) "Investimentos na Liberdade Financeira" else "Financial Freedom Investments"
                    )
                )

                seedInitialKeywords(
                    fixedCategoryId = fixedId.categoryId,
                    transportSubcategoryId = fixedId.subcategoryIdsByName[transportKey],
                    comfortCategoryId = comfortId.categoryId,
                    subscriptionsSubcategoryId = comfortId.subcategoryIdsByName[subscriptionsKey],
                    leisureSubcategoryId = comfortId.subcategoryIdsByName[leisureKey]
                )
            }
        }
    }

    private suspend fun insertCategoryWithSubcategories(
        name: String,
        percentage: Int,
        type: CategoryType,
        iconKey: String,
        displayOrder: Int,
        subcategories: List<String>
    ): SeededCategoryResult {
        val categoryId = categoryDao.insertCategory(
            CategoryEntity(
                name = name,
                percentage = percentage,
                type = type,
                iconKey = iconKey,
                displayOrder = displayOrder
            )
        )
        val subcategoryIds = mutableMapOf<String, Long>()
        subcategories.forEachIndexed { index, subName ->
            val subId = categoryDao.insertSubcategory(
                SubcategoryEntity(
                    categoryId = categoryId,
                    name = subName,
                    displayOrder = index
                )
            )
            subcategoryIds[subName] = subId
        }
        return SeededCategoryResult(categoryId = categoryId, subcategoryIdsByName = subcategoryIds)
    }

    private suspend fun seedInitialKeywords(
        fixedCategoryId: Long,
        transportSubcategoryId: Long?,
        comfortCategoryId: Long,
        subscriptionsSubcategoryId: Long?,
        leisureSubcategoryId: Long?
    ) {
        val initialRules = listOf(
            Triple("uber", fixedCategoryId, transportSubcategoryId),
            Triple("99app", fixedCategoryId, transportSubcategoryId),
            Triple("uber eats", comfortCategoryId, leisureSubcategoryId),
            Triple("ifood", comfortCategoryId, leisureSubcategoryId),
            Triple("netflix", comfortCategoryId, subscriptionsSubcategoryId),
            Triple("spotify", comfortCategoryId, subscriptionsSubcategoryId)
        )

        initialRules.forEach { (rawKeyword, categoryId, subcategoryId) ->
            keywordRuleDao.upsert(
                KeywordRuleEntity(
                    keyword = TextNormalizer.normalize(rawKeyword),
                    categoryId = categoryId,
                    subcategoryId = subcategoryId
                )
            )
        }
    }

    private data class SeededCategoryResult(
        val categoryId: Long,
        val subcategoryIdsByName: Map<String, Long>
    )
}
