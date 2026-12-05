package com.meraki.financas.domain.model

enum class BankCategory(val labelPtBr: String) {
    DIGITAL("Bancos Digitais"),
    TRADITIONAL("Bancos Tradicionais"),
    WALLET("Carteiras e Pagamentos"),
    INTERNATIONAL("Global / Internacional")
}

data class SupportedBankApp(
    val id: String,
    val displayName: String,
    val category: BankCategory,
    val packages: Set<String>
)

object SupportedBankCatalog {

    const val GOOGLE_WALLET_PACKAGE = "com.google.android.apps.walletnfcrel"
    const val SAMSUNG_WALLET_PACKAGE = "com.samsung.android.spay"

    private val PACKAGE_NAME_REGEX = Regex("""^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+$""")

    val ALL: List<SupportedBankApp> = listOf(
        // Bancos Digitais
        SupportedBankApp(
            id = "nubank",
            displayName = "Nubank",
            category = BankCategory.DIGITAL,
            packages = setOf("com.nu.production")
        ),
        SupportedBankApp(
            id = "inter",
            displayName = "Banco Inter",
            category = BankCategory.DIGITAL,
            packages = setOf("br.com.intermedium")
        ),
        SupportedBankApp(
            id = "c6bank",
            displayName = "C6 Bank",
            category = BankCategory.DIGITAL,
            packages = setOf("com.c6bank.app")
        ),
        SupportedBankApp(
            id = "btg",
            displayName = "BTG Pactual",
            category = BankCategory.DIGITAL,
            packages = setOf("com.btgpactual.pactualdigital", "com.btg.pactual.banking")
        ),
        SupportedBankApp(
            id = "xp",
            displayName = "XP Investimentos",
            category = BankCategory.DIGITAL,
            packages = setOf("br.com.xp.carteira", "com.xpi.investor")
        ),
        SupportedBankApp(
            id = "neon",
            displayName = "Neon",
            category = BankCategory.DIGITAL,
            packages = setOf("br.com.neon")
        ),
        SupportedBankApp(
            id = "next",
            displayName = "Next",
            category = BankCategory.DIGITAL,
            packages = setOf("br.com.bradesco.next")
        ),
        SupportedBankApp(
            id = "willbank",
            displayName = "Will Bank",
            category = BankCategory.DIGITAL,
            packages = setOf("br.com.willbank")
        ),
        SupportedBankApp(
            id = "pagbank",
            displayName = "PagBank",
            category = BankCategory.DIGITAL,
            packages = setOf("br.com.uol.ps.myaccount")
        ),
        // Bancos Tradicionais
        SupportedBankApp(
            id = "itau",
            displayName = "Itaú / Itaucard / Personnalité",
            category = BankCategory.TRADITIONAL,
            packages = setOf("com.itau", "com.itaucard.activity", "com.itau.pers", "com.itau.empresas")
        ),
        SupportedBankApp(
            id = "bb",
            displayName = "Banco do Brasil / Ourocard",
            category = BankCategory.TRADITIONAL,
            packages = setOf("br.com.bb.android", "br.com.bb.ourocard")
        ),
        SupportedBankApp(
            id = "bradesco",
            displayName = "Bradesco / Cartões",
            category = BankCategory.TRADITIONAL,
            packages = setOf("com.bradesco", "br.com.bradesco.cartoes")
        ),
        SupportedBankApp(
            id = "santander",
            displayName = "Santander / Way",
            category = BankCategory.TRADITIONAL,
            packages = setOf("com.santander.app", "com.santander.way")
        ),
        SupportedBankApp(
            id = "caixa",
            displayName = "Caixa Econômica",
            category = BankCategory.TRADITIONAL,
            packages = setOf("br.com.gabba.Caixa", "br.com.caixa.cartoes")
        ),
        SupportedBankApp(
            id = "sicredi",
            displayName = "Sicredi",
            category = BankCategory.TRADITIONAL,
            packages = setOf("br.com.sicredi.app", "br.com.sicredi.associado")
        ),
        SupportedBankApp(
            id = "sicoob",
            displayName = "Sicoob",
            category = BankCategory.TRADITIONAL,
            packages = setOf("br.com.sicoobnet")
        ),
        SupportedBankApp(
            id = "banrisul",
            displayName = "Banrisul",
            category = BankCategory.TRADITIONAL,
            packages = setOf("br.com.banrisul")
        ),
        // Carteiras e Pagamentos
        SupportedBankApp(
            id = "picpay",
            displayName = "PicPay",
            category = BankCategory.WALLET,
            packages = setOf("com.picpay")
        ),
        SupportedBankApp(
            id = "mercadopago",
            displayName = "Mercado Pago",
            category = BankCategory.WALLET,
            packages = setOf("com.mercadopago.wallet")
        ),
        SupportedBankApp(
            id = "google_wallet",
            displayName = "Google Wallet",
            category = BankCategory.WALLET,
            packages = setOf(GOOGLE_WALLET_PACKAGE)
        ),
        SupportedBankApp(
            id = "samsung_wallet",
            displayName = "Samsung Wallet",
            category = BankCategory.WALLET,
            packages = setOf(SAMSUNG_WALLET_PACKAGE)
        ),
        // Global / Internacional
        SupportedBankApp(
            id = "wise",
            displayName = "Wise",
            category = BankCategory.INTERNATIONAL,
            packages = setOf("com.transferwise.android")
        ),
        SupportedBankApp(
            id = "revolut",
            displayName = "Revolut",
            category = BankCategory.INTERNATIONAL,
            packages = setOf("com.revolut.revolut")
        ),
        SupportedBankApp(
            id = "paypal",
            displayName = "PayPal",
            category = BankCategory.INTERNATIONAL,
            packages = setOf("com.paypal.android.p2pmobile")
        ),
        SupportedBankApp(
            id = "n26",
            displayName = "N26",
            category = BankCategory.INTERNATIONAL,
            packages = setOf("de.number26.android")
        ),
        SupportedBankApp(
            id = "monzo",
            displayName = "Monzo",
            category = BankCategory.INTERNATIONAL,
            packages = setOf("co.uk.getmondo")
        ),
        SupportedBankApp(
            id = "chase",
            displayName = "Chase",
            category = BankCategory.INTERNATIONAL,
            packages = setOf("com.chase.sig.android")
        ),
        SupportedBankApp(
            id = "bofa",
            displayName = "Bank of America",
            category = BankCategory.INTERNATIONAL,
            packages = setOf("com.infonow.bofa")
        ),
        SupportedBankApp(
            id = "citi",
            displayName = "Citi",
            category = BankCategory.INTERNATIONAL,
            packages = setOf("com.citi.citimobile")
        )
    )

    private val byPackage: Map<String, SupportedBankApp> = buildMap {
        ALL.forEach { bank ->
            bank.packages.forEach { pkg ->
                put(pkg, bank)
            }
        }
    }

    val WALLET_PACKAGES: Set<String> = setOf(GOOGLE_WALLET_PACKAGE, SAMSUNG_WALLET_PACKAGE)

    fun findByPackage(packageName: String?): SupportedBankApp? {
        if (packageName.isNullOrBlank()) return null
        return byPackage[packageName.trim()]
    }

    fun displayNameFor(packageName: String?): String? {
        if (packageName.isNullOrBlank()) return null
        val trimmed = packageName.trim()
        return byPackage[trimmed]?.displayName ?: trimmed
    }

    fun isWalletPackage(packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        return packageName.trim() in WALLET_PACKAGES
    }

    fun isValidPackageName(packageName: String): Boolean {
        val trimmed = packageName.trim()
        return trimmed.isNotEmpty() && PACKAGE_NAME_REGEX.matches(trimmed)
    }
}
