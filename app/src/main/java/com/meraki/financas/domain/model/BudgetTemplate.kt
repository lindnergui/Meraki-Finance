package com.meraki.financas.domain.model

/**
 * Definição de uma categoria dentro de um modelo pré-configurado de orçamento.
 */
import java.util.Locale

data class BudgetTemplateCategory(
    val name: String,
    val percentage: Int,
    val type: CategoryType,
    val iconKey: String,
    val colorHex: String? = null,
    val subcategories: List<String> = listOf("Outros")
)

/**
 * Modelo completo de orçamento pessoal somando exatamente 100%.
 */
data class BudgetTemplate(
    val id: String,
    val shortLabel: String,
    val title: String,
    val description: String,
    val categories: List<BudgetTemplateCategory>
)

object BudgetTemplates {

    val MERAKI_DEFAULT = BudgetTemplate(
        id = "meraki_default",
        shortLabel = "Meraki",
        title = "Meraki Padrão (9/9/32/50)",
        description = "Modelo original Meraki com custos fixos enxutos e prioridade máxima em metas e liberdade financeira.",
        categories = listOf(
            BudgetTemplateCategory(
                name = "Custos Fixos",
                percentage = 9,
                type = CategoryType.EXPENSE,
                iconKey = "home",
                colorHex = null,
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
            ),
            BudgetTemplateCategory(
                name = "Conforto",
                percentage = 9,
                type = CategoryType.EXPENSE,
                iconKey = "weekend",
                colorHex = null,
                subcategories = listOf(
                    "Diarista",
                    "Assinaturas",
                    "Mantimentos Supérfluos",
                    "Restaurantes / Lazer",
                    "Viagens",
                    "Compras",
                    "Outros"
                )
            ),
            BudgetTemplateCategory(
                name = "Metas",
                percentage = 32,
                type = CategoryType.GOAL,
                iconKey = "flag",
                colorHex = null,
                subcategories = listOf("Investimentos para Metas de Vida")
            ),
            BudgetTemplateCategory(
                name = "Liberdade Financeira",
                percentage = 50,
                type = CategoryType.GOAL,
                iconKey = "trending_up",
                colorHex = null,
                subcategories = listOf("Investimentos na Liberdade Financeira")
            )
        )
    )

    val CLASSIC_50_30_20 = BudgetTemplate(
        id = "classic_50_30_20",
        shortLabel = "50/30/20",
        title = "Clássico 50 / 30 / 20",
        description = "Divisão equilibrada entre despesas essenciais, estilo de vida e formação de reservas.",
        categories = listOf(
            BudgetTemplateCategory(
                name = "Essenciais",
                percentage = 50,
                type = CategoryType.EXPENSE,
                iconKey = "home",
                colorHex = "#8FA842",
                subcategories = listOf(
                    "Moradia",
                    "Mercado",
                    "Transporte",
                    "Saúde",
                    "Contas Fixas",
                    "Outros"
                )
            ),
            BudgetTemplateCategory(
                name = "Estilo de Vida",
                percentage = 30,
                type = CategoryType.EXPENSE,
                iconKey = "weekend",
                colorHex = "#F5B841",
                subcategories = listOf(
                    "Restaurantes",
                    "Lazer",
                    "Assinaturas",
                    "Compras",
                    "Viagens",
                    "Outros"
                )
            ),
            BudgetTemplateCategory(
                name = "Reservas & Investimentos",
                percentage = 20,
                type = CategoryType.GOAL,
                iconKey = "savings",
                colorHex = "#D9FF66",
                subcategories = listOf(
                    "Reserva de Emergência",
                    "Investimentos",
                    "Objetivos de Longo Prazo"
                )
            )
        )
    )

    val RESERVE_FOCUS = BudgetTemplate(
        id = "reserve_focus",
        shortLabel = "55/15/30",
        title = "Foco em Reserva (55/15/30)",
        description = "Acelera reserva e quitação mantendo essenciais cobertos e lazer controlado.",
        categories = listOf(
            BudgetTemplateCategory(
                name = "Custos Essenciais",
                percentage = 55,
                type = CategoryType.EXPENSE,
                iconKey = "home",
                colorHex = "#4DD0E1",
                subcategories = listOf(
                    "Moradia",
                    "Alimentação Básica",
                    "Transporte",
                    "Saúde",
                    "Educação",
                    "Outros"
                )
            ),
            BudgetTemplateCategory(
                name = "Lazer & Extras",
                percentage = 15,
                type = CategoryType.EXPENSE,
                iconKey = "shopping_bag",
                colorHex = "#A78BFA",
                subcategories = listOf(
                    "Lazer",
                    "Assinaturas",
                    "Compras",
                    "Outros"
                )
            ),
            BudgetTemplateCategory(
                name = "Reserva & Quitação",
                percentage = 30,
                type = CategoryType.GOAL,
                iconKey = "trending_up",
                colorHex = "#D9FF66",
                subcategories = listOf(
                    "Reserva de Segurança",
                    "Quitação de Dívidas",
                    "Aportes"
                )
            )
        )
    )

    val ALL: List<BudgetTemplate> = listOf(
        MERAKI_DEFAULT,
        CLASSIC_50_30_20,
        RESERVE_FOCUS
    )

    fun allForLocale(locale: Locale = Locale.getDefault()): List<BudgetTemplate> =
        if (AppLanguage.isPortuguese(locale)) {
            ALL
        } else {
            ALL_EN
        }

    fun defaultTemplate(locale: Locale = Locale.getDefault()): BudgetTemplate =
        if (AppLanguage.isPortuguese(locale)) {
            MERAKI_DEFAULT
        } else {
            MERAKI_DEFAULT_EN
        }

    fun findById(
        id: String,
        locale: Locale = Locale.getDefault()
    ): BudgetTemplate {
        val candidates = allForLocale(locale)
        return candidates.firstOrNull { it.id == id } ?: defaultTemplate(locale)
    }

    val MERAKI_DEFAULT_EN = BudgetTemplate(
        id = "meraki_default",
        shortLabel = "Meraki",
        title = "Meraki Default (9/9/32/50)",
        description = "Original Meraki structure keeping fixed costs lean with priority on goals and financial freedom.",
        categories = listOf(
            BudgetTemplateCategory(
                name = "Fixed Costs",
                percentage = 9,
                type = CategoryType.EXPENSE,
                iconKey = "home",
                colorHex = null,
                subcategories = listOf(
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
            ),
            BudgetTemplateCategory(
                name = "Comfort",
                percentage = 9,
                type = CategoryType.EXPENSE,
                iconKey = "weekend",
                colorHex = null,
                subcategories = listOf(
                    "Cleaning Help",
                    "Subscriptions",
                    "Discretionary Groceries",
                    "Dining & Leisure",
                    "Travel",
                    "Shopping",
                    "Other"
                )
            ),
            BudgetTemplateCategory(
                name = "Goals",
                percentage = 32,
                type = CategoryType.GOAL,
                iconKey = "flag",
                colorHex = null,
                subcategories = listOf("Investments for Life Goals")
            ),
            BudgetTemplateCategory(
                name = "Financial Freedom",
                percentage = 50,
                type = CategoryType.GOAL,
                iconKey = "trending_up",
                colorHex = null,
                subcategories = listOf("Financial Freedom Investments")
            )
        )
    )

    val CLASSIC_50_30_20_EN = BudgetTemplate(
        id = "classic_50_30_20",
        shortLabel = "50/30/20",
        title = "Classic 50 / 30 / 20",
        description = "Balanced split across essentials, lifestyle, and long-term reserves.",
        categories = listOf(
            BudgetTemplateCategory(
                name = "Essentials",
                percentage = 50,
                type = CategoryType.EXPENSE,
                iconKey = "home",
                colorHex = "#8FA842",
                subcategories = listOf(
                    "Housing",
                    "Groceries",
                    "Transit",
                    "Healthcare",
                    "Utility Bills",
                    "Other"
                )
            ),
            BudgetTemplateCategory(
                name = "Lifestyle",
                percentage = 30,
                type = CategoryType.EXPENSE,
                iconKey = "weekend",
                colorHex = "#F5B841",
                subcategories = listOf(
                    "Dining Out",
                    "Leisure",
                    "Subscriptions",
                    "Shopping",
                    "Travel",
                    "Other"
                )
            ),
            BudgetTemplateCategory(
                name = "Savings & Investing",
                percentage = 20,
                type = CategoryType.GOAL,
                iconKey = "savings",
                colorHex = "#D9FF66",
                subcategories = listOf(
                    "Emergency Fund",
                    "Investments",
                    "Long-Term Goals"
                )
            )
        )
    )

    val RESERVE_FOCUS_EN = BudgetTemplate(
        id = "reserve_focus",
        shortLabel = "55/15/30",
        title = "Savings Focus (55/15/30)",
        description = "Accelerates savings and debt payoff while keeping essentials covered and discretionary spend controlled.",
        categories = listOf(
            BudgetTemplateCategory(
                name = "Essential Costs",
                percentage = 55,
                type = CategoryType.EXPENSE,
                iconKey = "home",
                colorHex = "#4DD0E1",
                subcategories = listOf(
                    "Housing",
                    "Basic Groceries",
                    "Transit",
                    "Healthcare",
                    "Education",
                    "Other"
                )
            ),
            BudgetTemplateCategory(
                name = "Leisure & Extras",
                percentage = 15,
                type = CategoryType.EXPENSE,
                iconKey = "shopping_bag",
                colorHex = "#A78BFA",
                subcategories = listOf(
                    "Leisure",
                    "Subscriptions",
                    "Shopping",
                    "Other"
                )
            ),
            BudgetTemplateCategory(
                name = "Reserve & Debt Payoff",
                percentage = 30,
                type = CategoryType.GOAL,
                iconKey = "trending_up",
                colorHex = "#D9FF66",
                subcategories = listOf(
                    "Safety Reserve",
                    "Debt Payoff",
                    "Investments"
                )
            )
        )
    )

    val ALL_EN: List<BudgetTemplate> = listOf(
        MERAKI_DEFAULT_EN,
        CLASSIC_50_30_20_EN,
        RESERVE_FOCUS_EN
    )
}
