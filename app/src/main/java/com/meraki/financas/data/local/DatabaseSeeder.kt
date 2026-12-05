package com.meraki.financas.data.local

import androidx.room.withTransaction
import com.meraki.financas.data.local.dao.CategoryDao
import com.meraki.financas.data.local.dao.KeywordRuleDao
import com.meraki.financas.data.local.entity.CategoryEntity
import com.meraki.financas.data.local.entity.KeywordRuleEntity
import com.meraki.financas.data.local.entity.SubcategoryEntity
import com.meraki.financas.domain.model.CategoryType
import com.meraki.financas.domain.util.TextNormalizer
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Popula o banco local de forma idempotente com a estrutura padrão do orçamento Meraki
 * e um conjunto inicial de regras de palavras-chave editáveis.
 */
class DatabaseSeeder(
    private val database: AppDatabase,
    private val categoryDao: CategoryDao,
    private val keywordRuleDao: KeywordRuleDao
) {
    private val seedMutex = Mutex()

    suspend fun seedIfEmpty() {
        seedMutex.withLock {
            if (categoryDao.count() > 0) return

            database.withTransaction {
                if (categoryDao.count() > 0) return@withTransaction

                val fixedId = insertCategoryWithSubcategories(
                    name = "Custos Fixos",
                    percentage = 9,
                    type = CategoryType.EXPENSE,
                    iconKey = "home",
                    displayOrder = 0,
                    subcategories = listOf(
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
                )

                val comfortId = insertCategoryWithSubcategories(
                    name = "Conforto",
                    percentage = 9,
                    type = CategoryType.EXPENSE,
                    iconKey = "weekend",
                    displayOrder = 1,
                    subcategories = listOf(
                        "Diarista",
                        "Assinaturas",
                        "Mantimentos Supérfluos",
                        "Restaurantes / Lazer",
                        "Viagens",
                        "Compras",
                        "Outros"
                    )
                )

                insertCategoryWithSubcategories(
                    name = "Metas",
                    percentage = 32,
                    type = CategoryType.GOAL,
                    iconKey = "flag",
                    displayOrder = 2,
                    subcategories = listOf("Investimentos para Metas de Vida")
                )

                insertCategoryWithSubcategories(
                    name = "Liberdade Financeira",
                    percentage = 50,
                    type = CategoryType.GOAL,
                    iconKey = "trending_up",
                    displayOrder = 3,
                    subcategories = listOf("Investimentos na Liberdade Financeira")
                )

                seedInitialKeywords(
                    fixedCategoryId = fixedId.categoryId,
                    transportSubcategoryId = fixedId.subcategoryIdsByName["Transporte"],
                    comfortCategoryId = comfortId.categoryId,
                    subscriptionsSubcategoryId = comfortId.subcategoryIdsByName["Assinaturas"],
                    leisureSubcategoryId = comfortId.subcategoryIdsByName["Restaurantes / Lazer"]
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
