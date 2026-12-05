package com.meraki.financas.domain.parser

import com.meraki.financas.domain.model.SupportedBankCatalog
import com.meraki.financas.domain.util.TextNormalizer

data class RawNotificationInput(
    val packageName: String,
    val title: String,
    val text: String,
    val bigText: String?,
    val timestamp: Long
)

data class InstallmentHint(
    val totalInstallments: Int,
    val amountIsPerInstallment: Boolean
)

data class ParsedNotification(
    val amountCents: Long,
    val merchantName: String,
    val suggestedKeyword: String,
    val rawText: String,
    val dedupHash: String,
    val detectedInstallments: Int? = null,
    val amountIsPerInstallment: Boolean = false
)

/**
 * Parser puro em Kotlin (sem dependências Android) para notificações bancárias e carteiras
 * nacionais e internacionais (PT + EN, multi-moeda em centavos inteiros [Long]).
 */
class NotificationParser {

    fun parse(input: RawNotificationInput): ParsedNotification? {
        val effectiveBody = input.bigText?.takeIf { it.isNotBlank() } ?: input.text
        val rawText = listOf(input.title.trim(), effectiveBody.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" - ")
        if (rawText.isBlank()) return null

        val normalizedAll = TextNormalizer.normalize(rawText)
        if (IGNORED_TERMS.any { term -> normalizedAll.contains(term) } ||
            ENGLISH_IGNORED_REGEX.containsMatchIn(normalizedAll)
        ) {
            return null
        }

        val amountMatch = MULTI_CURRENCY_AMOUNT_REGEX.find(rawText) ?: return null
        val amountCents = parseMatchedAmountToCents(amountMatch) ?: return null
        if (amountCents <= 0L) return null

        val isWallet = SupportedBankCatalog.isWalletPackage(input.packageName)
        if (isWallet) {
            if (input.title.isBlank()) return null
        } else {
            val hasOutgoingIndicator =
                OUTGOING_INDICATORS.any { indicator -> normalizedAll.contains(indicator) } ||
                    ENGLISH_OUTGOING_REGEX.containsMatchIn(normalizedAll)
            if (!hasOutgoingIndicator) return null
        }

        val installmentHint = extractInstallmentHint(
            text = rawText,
            primaryAmountRange = amountMatch.range
        )

        val merchantName = extractMerchantName(
            title = input.title.trim(),
            body = effectiveBody.trim(),
            isWallet = isWallet
        )
        val suggestedKeyword = suggestKeyword(merchantName)
        val hashKey = suggestedKeyword
            .ifBlank { TextNormalizer.normalize(merchantName) }
            .take(DEDUP_MERCHANT_PREFIX_LENGTH)
        val dedupHash = "${amountCents}_$hashKey"

        return ParsedNotification(
            amountCents = amountCents,
            merchantName = merchantName,
            suggestedKeyword = suggestedKeyword,
            rawText = rawText,
            dedupHash = dedupHash,
            detectedInstallments = installmentHint?.totalInstallments,
            amountIsPerInstallment = installmentHint?.amountIsPerInstallment ?: false
        )
    }

    fun extractInstallmentHint(
        text: String,
        primaryAmountRange: IntRange? = MULTI_CURRENCY_AMOUNT_REGEX.find(text)?.range
    ): InstallmentHint? {
        if (text.isBlank()) return null

        val perInstallmentMatch = INSTALLMENT_WITH_PER_AMOUNT_REGEX.find(text)
        if (perInstallmentMatch != null) {
            val count = perInstallmentMatch.groupValues[1].toIntOrNull()
            if (count != null && count in MIN_INSTALLMENTS..MAX_INSTALLMENTS) {
                val perAmountRange = perInstallmentMatch.groups[2]?.range
                val primaryMatchesPerAmount = primaryAmountRange == null ||
                    perAmountRange == null ||
                    primaryAmountRange.first >= perInstallmentMatch.range.first
                return InstallmentHint(
                    totalInstallments = count,
                    amountIsPerInstallment = primaryMatchesPerAmount
                )
            }
        }

        val countMatch = INSTALLMENT_COUNT_REGEX.find(text)
        if (countMatch != null) {
            val count = countMatch.groupValues[1].toIntOrNull()
            if (count != null && count in MIN_INSTALLMENTS..MAX_INSTALLMENTS) {
                return InstallmentHint(
                    totalInstallments = count,
                    amountIsPerInstallment = false
                )
            }
        }

        return null
    }

    fun suggestKeyword(merchantName: String): String {
        var normalized = TextNormalizer.normalize(merchantName)
        if (normalized.isEmpty()) return ""

        normalized = GATEWAY_PREFIX_REGEX.replace(normalized, "")
        normalized = SEPARATOR_REGEX.replace(normalized, " ").trim()

        val tokens = normalized
            .split(WHITESPACE_REGEX)
            .filter { it.isNotBlank() }
            .toMutableList()

        // Remove tokens repetidos consecutivos (ex.: "ifood ifood" -> "ifood")
        val deduped = mutableListOf<String>()
        for (token in tokens) {
            if (deduped.lastOrNull() != token) {
                deduped.add(token)
            }
        }

        // Remove códigos numéricos ou sufixos societários/país isolados no final
        while (deduped.size > 1) {
            val last = deduped.last()
            val isTrailingNoise = last.all { it.isDigit() } || last in TRAILING_NOISE_TOKENS
            if (isTrailingNoise) {
                deduped.removeAt(deduped.lastIndex)
            } else {
                break
            }
        }

        return deduped.joinToString(" ")
    }

    private fun parseMatchedAmountToCents(match: MatchResult): Long? {
        val rawNumber = match.groupValues[1].ifEmpty { match.groupValues[2] }.trim()
        if (rawNumber.isEmpty()) return null

        val hasDecimalCents = DECIMAL_SUFFIX_REGEX.containsMatchIn(rawNumber)
        return if (hasDecimalCents) {
            rawNumber.replace(".", "").replace(",", "").toLongOrNull()
        } else {
            val wholeUnits = rawNumber.replace(".", "").replace(",", "").toLongOrNull() ?: return null
            if (wholeUnits > Long.MAX_VALUE / 100L) null else wholeUnits * 100L
        }
    }

    private fun extractMerchantName(
        title: String,
        body: String,
        isWallet: Boolean
    ): String {
        if (isWallet && title.isNotBlank()) {
            val normalizedTitle = TextNormalizer.normalize(title)
            if (normalizedTitle !in GENERIC_WALLET_TITLES) {
                return cleanMerchantSuffixes(title).ifBlank { cleanTrailingPunctuation(title) }
            }
        }

        val searchTargets = listOf(body, title).filter { it.isNotBlank() }

        for (pattern in MERCHANT_EXTRACTION_PATTERNS) {
            for (target in searchTargets) {
                pattern.find(target)?.let { match ->
                    val cleaned = cleanMerchantSuffixes(match.groupValues[1])
                    if (cleaned.isNotBlank()) return cleaned
                }
            }
        }

        if (title.isNotBlank()) {
            val normalizedTitle = TextNormalizer.normalize(title)
            if (normalizedTitle !in GENERIC_BANK_TITLES) {
                val cleanedTitle = cleanMerchantSuffixes(title)
                if (cleanedTitle.isNotBlank()) return cleanedTitle
            }
        }

        return FALLBACK_MERCHANT
    }

    private fun cleanMerchantSuffixes(rawCandidate: String): String {
        val withoutBoilerplate = BANK_SUFFIX_REGEX.replace(rawCandidate, "")
        return cleanTrailingPunctuation(withoutBoilerplate)
    }

    private fun cleanTrailingPunctuation(value: String): String {
        return value
            .trim()
            .trim('"', '\'', '.', ',', ';', ':', '-', '–', ' ')
    }

    companion object {
        private const val DEDUP_MERCHANT_PREFIX_LENGTH = 24
        private const val FALLBACK_MERCHANT = "Estabelecimento não identificado"
        private const val MIN_INSTALLMENTS = 2
        private const val MAX_INSTALLMENTS = 48

        private const val CURRENCY_PREFIX_PATTERN = """(?:R\$|US\$|\$|€|£|\b(?:BRL|USD|EUR|GBP)\b)"""
        private const val CURRENCY_SUFFIX_PATTERN = """(?:BRL|USD|EUR|GBP)\b"""
        private const val AMOUNT_NUMBER_PATTERN =
            """(?:\d{1,3}(?:[.,]\d{3})+[.,]\d{2}|\d+[.,]\d{2}|\d+(?![.,]\d))"""

        private val DECIMAL_SUFFIX_REGEX = Regex("""[.,]\d{2}$""")

        private val MULTI_CURRENCY_AMOUNT_REGEX = Regex(
            """(?:$CURRENCY_PREFIX_PATTERN\s*($AMOUNT_NUMBER_PATTERN)|($AMOUNT_NUMBER_PATTERN)\s+$CURRENCY_SUFFIX_PATTERN)""",
            RegexOption.IGNORE_CASE
        )

        private val INSTALLMENT_WITH_PER_AMOUNT_REGEX = Regex(
            """\b(\d{1,2})\s*x\s+(?:de|of)\s+$CURRENCY_PREFIX_PATTERN?\s*($AMOUNT_NUMBER_PATTERN)""",
            RegexOption.IGNORE_CASE
        )

        private val INSTALLMENT_COUNT_REGEX = Regex(
            """(?:\bem\s+|\bparcelad[ao]\s+(?:em\s+)?|\b)(\d{1,2})\s*(?:x(?![a-zA-Z0-9])|vezes\b|parcelas?\b)""",
            RegexOption.IGNORE_CASE
        )

        private val ESTABELECIMENTO_REGEX = Regex(
            """\b(?:no\s+)?estabelecimento\s*:?\s*(?!$CURRENCY_PREFIX_PATTERN)(.+)""",
            RegexOption.IGNORE_CASE
        )
        private val EM_MERCHANT_REGEX = Regex(
            """\bem\s+(?!$CURRENCY_PREFIX_PATTERN|\d{2}/\d{2}|\d{1,2}\s*(?:x(?![a-zA-Z0-9])|vezes\b|parcelas?\b)|seu\s+cart[aã]o\b|sua\s+conta\b|parcelas?\b)(.+)""",
            RegexOption.IGNORE_CASE
        )
        private val PARA_MERCHANT_REGEX = Regex(
            """\bpara\s+(?!$CURRENCY_PREFIX_PATTERN|o\s+cart[aã]o\b|a\s+conta\b|sua\s+conta\b)(.+)""",
            RegexOption.IGNORE_CASE
        )
        private val AT_MERCHANT_REGEX = Regex(
            """\bat\s+(?!$CURRENCY_PREFIX_PATTERN|your\s+card\b|the\s+atm\b|\d{1,2}[:.]\d{2})(.+)""",
            RegexOption.IGNORE_CASE
        )
        private val TO_MERCHANT_REGEX = Regex(
            """\bto\s+(?!$CURRENCY_PREFIX_PATTERN|your\s+(?:account|card)\b|confirm\b|view\b|verify\b|see\b)(.+)""",
            RegexOption.IGNORE_CASE
        )
        private val WITH_MERCHANT_REGEX = Regex(
            """\bwith\s+(?!$CURRENCY_PREFIX_PATTERN|your\s+card\b|card\b|ending\b|apple\s+pay\b|google\s+pay\b)(.+)""",
            RegexOption.IGNORE_CASE
        )
        private val ON_MERCHANT_REGEX = Regex(
            """\bon\s+(?!$CURRENCY_PREFIX_PATTERN|your\s+card\b|card\b|the\s+card\b|\d{1,2}[/-]\d{1,2}|(?:jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)\b|(?:mon|tue|wed|thu|fri|sat|sun)\b)(.+)""",
            RegexOption.IGNORE_CASE
        )

        private val MERCHANT_EXTRACTION_PATTERNS = listOf(
            ESTABELECIMENTO_REGEX,
            EM_MERCHANT_REGEX,
            PARA_MERCHANT_REGEX,
            AT_MERCHANT_REGEX,
            TO_MERCHANT_REGEX,
            WITH_MERCHANT_REGEX,
            ON_MERCHANT_REGEX
        )

        private val BANK_SUFFIX_REGEX = Regex(
            """(?:\s*,\s*|\s+)(?:(?:para\s+o\s+cart[aã]o|no\s+cart[aã]o|com\s+o\s+cart[aã]o|do\s+cart[aã]o|cart[aã]o\s+(?:com\s+)?final|no\s+valor\s+de|com\s+final|final\s+\d{4}|[àa]s\s+\d{1,2}[:h]\d{2}|em\s+\d{2}/\d{2}|no\s+dia\s+\d{2}/\d{2}|em\s+\d{1,2}\s*(?:x(?![a-zA-Z0-9])|vezes\b|parcelas?\b)|parcelad[ao]\s+em\s+\d{1,2}\s*(?:x(?![a-zA-Z0-9])|vezes\b|parcelas?\b)|aprovada|pelo\s+app|using\s+(?:your\s+)?card|with\s+(?:your\s+)?card|ending\s+in|on\s+your\s+card|on\s+card|on\s+\d{1,2}[/-]\d{1,2}|at\s+\d{1,2}[:.]\d{2})\b|(?:de\s+|for\s+|of\s+)?$CURRENCY_PREFIX_PATTERN\s?\d|\d+(?:[.,]\d+)?\s*$CURRENCY_SUFFIX_PATTERN|\d{1,2}\s*x\s+(?:de|of)\s+$CURRENCY_PREFIX_PATTERN?).*""",
            RegexOption.IGNORE_CASE
        )

        private val GATEWAY_PREFIX_REGEX = Regex(
            """^(?:pagseguro|mercpago|mercadopago|picpay|sumup|stone|cielo|rede|pag|mp|pg|ec|ifd)\s*\*\s*"""
        )
        private val SEPARATOR_REGEX = Regex("""[*_\-/,.;:]+""")
        private val WHITESPACE_REGEX = Regex("""\s+""")

        private val TRAILING_NOISE_TOKENS = setOf(
            "ltda", "sa", "me", "epp", "eireli", "br", "brasil", "llc", "inc", "ltd"
        )

        private val IGNORED_TERMS = listOf(
            "pix recebido",
            "transferencia recebida",
            "voce recebeu",
            "deposito recebido",
            "estorno",
            "reembolso",
            "fatura fechada",
            "fatura disponivel",
            "fatura vence",
            "limite aumentado",
            "limite disponivel",
            "rendeu",
            "cashback",
            "codigo de verificacao",
            "token",
            "oferta",
            "promocao",
            "compra negada",
            "compra recusada",
            "transacao negada",
            "transacao recusada",
            "compra cancelada",
            "saldo insuficiente"
        )

        private val ENGLISH_IGNORED_REGEX = Regex(
            """\b(?:you\s+received|received|direct\s+deposit|deposit|refunded|refund|reimbursement|statement\s+is\s+ready|statement\s+ready|bill\s+ready|verification\s+code|security\s+code|one[- ]time|otp|declined|failed|cancelled|canceled|limit\s+increased|promotion|offer)\b""",
            RegexOption.IGNORE_CASE
        )

        private val OUTGOING_INDICATORS = listOf(
            "compra",
            "aprovada",
            "gastou",
            "pix enviado",
            "transferencia enviada",
            "enviou um pix",
            "transferiu",
            "enviou",
            "enviado",
            "pagamento",
            "pagamento aprovado",
            "boleto pago",
            "debito automatico",
            "voce pagou",
            "pagou",
            "debito",
            "credito",
            "saque",
            "cartao",
            "pix realizado",
            "realizou um pix",
            "aproximacao"
        )

        private val ENGLISH_OUTGOING_REGEX = Regex(
            """\b(?:you\s+paid|you\s+sent|transfer\s+sent|spent|paid|purchase|approved|charged|payment|sent|transaction|debit|card|bought|withdrawal)\b""",
            RegexOption.IGNORE_CASE
        )

        private val GENERIC_WALLET_TITLES = setOf(
            "google wallet",
            "carteira",
            "carteira do google",
            "google pay",
            "samsung wallet",
            "samsung pay",
            "carteira samsung",
            "pagamento",
            "wallet"
        )

        private val GENERIC_BANK_TITLES = setOf(
            "nubank",
            "nu",
            "itau",
            "itau cartoes",
            "itau personnalite",
            "banco inter",
            "inter",
            "c6 bank",
            "c6",
            "banco do brasil",
            "bb",
            "ourocard",
            "bradesco",
            "bradesco cartoes",
            "santander",
            "santander way",
            "caixa",
            "caixa economica",
            "btg",
            "btg pactual",
            "xp",
            "xp investimentos",
            "neon",
            "next",
            "will bank",
            "pagbank",
            "pagseguro",
            "picpay",
            "mercado pago",
            "sicredi",
            "sicoob",
            "banrisul",
            "wise",
            "revolut",
            "paypal",
            "n26",
            "monzo",
            "chase",
            "bank of america",
            "bofa",
            "citi",
            "citibank",
            "compra aprovada",
            "compra no credito",
            "compra no debito",
            "pix enviado",
            "pix realizado",
            "transferencia enviada",
            "pagamento efetuado",
            "boleto pago",
            "notificacao",
            "card purchase",
            "payment sent",
            "purchase alert",
            "transaction alert",
            "spending alert"
        )
    }
}
