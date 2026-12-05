package com.meraki.financas.domain.parser

import com.meraki.financas.domain.util.TextNormalizer

data class RawNotificationInput(
    val packageName: String,
    val title: String,
    val text: String,
    val bigText: String?,
    val timestamp: Long
)

data class ParsedNotification(
    val amountCents: Long,
    val merchantName: String,
    val suggestedKeyword: String,
    val rawText: String,
    val dedupHash: String
)

/**
 * Parser puro em Kotlin (sem dependências Android) para notificações do Nubank, Itaú e Google Wallet.
 */
class NotificationParser {

    fun parse(input: RawNotificationInput): ParsedNotification? {
        val effectiveBody = input.bigText?.takeIf { it.isNotBlank() } ?: input.text
        val rawText = listOf(input.title.trim(), effectiveBody.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" - ")
        if (rawText.isBlank()) return null

        val normalizedAll = TextNormalizer.normalize(rawText)
        if (IGNORED_TERMS.any { term -> normalizedAll.contains(term) }) {
            return null
        }

        val amountCents = extractAmountCents(rawText) ?: return null
        if (amountCents <= 0L) return null

        val isWallet = input.packageName == GOOGLE_WALLET_PACKAGE
        if (isWallet) {
            if (input.title.isBlank()) return null
        } else {
            val hasOutgoingIndicator = OUTGOING_INDICATORS.any { indicator ->
                normalizedAll.contains(indicator)
            }
            if (!hasOutgoingIndicator) return null
        }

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
            dedupHash = dedupHash
        )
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

    private fun extractAmountCents(text: String): Long? {
        val match = BRL_AMOUNT_REGEX.find(text) ?: return null
        val digitsOnly = match.groupValues[1]
            .replace(".", "")
            .replace(",", "")
        return digitsOnly.toLongOrNull()
    }

    private fun extractMerchantName(
        title: String,
        body: String,
        isWallet: Boolean
    ): String {
        if (isWallet && title.isNotBlank()) {
            val normalizedTitle = TextNormalizer.normalize(title)
            if (normalizedTitle !in GENERIC_WALLET_TITLES) {
                return cleanTrailingPunctuation(title)
            }
        }

        val searchTargets = listOf(body, title).filter { it.isNotBlank() }

        for (target in searchTargets) {
            EM_MERCHANT_REGEX.find(target)?.let { match ->
                val cleaned = cleanMerchantSuffixes(match.groupValues[1])
                if (cleaned.isNotBlank()) return cleaned
            }
        }

        for (target in searchTargets) {
            PARA_MERCHANT_REGEX.find(target)?.let { match ->
                val cleaned = cleanMerchantSuffixes(match.groupValues[1])
                if (cleaned.isNotBlank()) return cleaned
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
        private const val GOOGLE_WALLET_PACKAGE = "com.google.android.apps.walletnfcrel"
        private const val DEDUP_MERCHANT_PREFIX_LENGTH = 24
        private const val FALLBACK_MERCHANT = "Estabelecimento não identificado"

        private val BRL_AMOUNT_REGEX = Regex("""R\$\s?(\d{1,3}(?:\.\d{3})*,\d{2}|\d+,\d{2})""")
        private val EM_MERCHANT_REGEX = Regex(
            """\bem\s+(?!R\$|\d{2}/\d{2})(.+)""",
            RegexOption.IGNORE_CASE
        )
        private val PARA_MERCHANT_REGEX = Regex(
            """\bpara\s+(?!o\s+cart[aã]o\b|a\s+conta\b|sua\s+conta\b)(.+)""",
            RegexOption.IGNORE_CASE
        )
        private val BANK_SUFFIX_REGEX = Regex(
            """\s+(?:para\s+o\s+cart[aã]o|no\s+cart[aã]o|com\s+o\s+cart[aã]o|do\s+cart[aã]o|cart[aã]o\s+(?:com\s+)?final|no\s+valor\s+de|com\s+final|final\s+\d{4}|[àa]s\s+\d{1,2}[:h]\d{2}|em\s+\d{2}/\d{2}|no\s+dia\s+\d{2}/\d{2}|pelo\s+app)\b.*""",
            RegexOption.IGNORE_CASE
        )
        private val GATEWAY_PREFIX_REGEX = Regex(
            """^(?:pagseguro|mercpago|mercadopago|picpay|sumup|stone|cielo|rede|pag|mp|pg|ec|ifd)\s*\*\s*"""
        )
        private val SEPARATOR_REGEX = Regex("""[*_\-/,.;:]+""")
        private val WHITESPACE_REGEX = Regex("""\s+""")

        private val TRAILING_NOISE_TOKENS = setOf(
            "ltda", "sa", "me", "epp", "eireli", "br", "brasil"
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
            "promocao"
        )

        private val OUTGOING_INDICATORS = listOf(
            "compra",
            "aprovada",
            "gastou",
            "pix enviado",
            "transferencia enviada",
            "enviou um pix",
            "enviou",
            "enviado",
            "pagamento",
            "voce pagou",
            "pagou",
            "debito",
            "credito",
            "saque",
            "cartao"
        )

        private val GENERIC_WALLET_TITLES = setOf(
            "google wallet",
            "carteira",
            "carteira do google",
            "google pay",
            "pagamento"
        )

        private val GENERIC_BANK_TITLES = setOf(
            "nubank",
            "nu",
            "itau",
            "itau cartoes",
            "itau personnalite",
            "compra aprovada",
            "compra no credito",
            "compra no debito",
            "pix enviado",
            "transferencia enviada",
            "pagamento efetuado",
            "notificacao"
        )
    }
}
