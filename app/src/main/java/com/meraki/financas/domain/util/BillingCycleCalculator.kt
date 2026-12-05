package com.meraki.financas.domain.util

import com.meraki.financas.domain.model.AppLanguage
import com.meraki.financas.domain.model.BillingCycleMode
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

data class BillingCyclePeriod(
    val cycleKey: String,
    val startMillis: Long,
    val endMillis: Long,
    val labelPtBr: String,
    val startDate: LocalDate,
    val endDateInclusive: LocalDate,
    val rangeLabelPtBr: String,
    val label: String = labelPtBr,
    val rangeLabel: String = rangeLabelPtBr
)

/**
 * Calcula os limites exatos do ciclo financeiro mensal a partir de [BillingCycleMode]
 * (dia fixo, Xº dia útil ou último dia útil de segunda a sexta) e da data real do aparelho.
 */
object BillingCycleCalculator {

    const val DEFAULT_FIXED_DAY = 1
    const val MIN_FIXED_DAY = 1
    const val MAX_FIXED_DAY = 28

    const val DEFAULT_BUSINESS_DAY = 5
    const val MIN_BUSINESS_DAY = 1
    const val MAX_BUSINESS_DAY = 20

    private val monthNamesPtBr = listOf(
        "Janeiro",
        "Fevereiro",
        "Março",
        "Abril",
        "Maio",
        "Junho",
        "Julho",
        "Agosto",
        "Setembro",
        "Outubro",
        "Novembro",
        "Dezembro"
    )

    private val shortMonthsPtBr = listOf(
        "jan", "fev", "mar", "abr", "mai", "jun",
        "jul", "ago", "set", "out", "nov", "dez"
    )

    private val monthNamesEn = listOf(
        "January",
        "February",
        "March",
        "April",
        "May",
        "June",
        "July",
        "August",
        "September",
        "October",
        "November",
        "December"
    )

    private val shortMonthsEn = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    /**
     * Resolve a data exata em que o ciclo inicia dentro de [yearMonth].
     */
    fun resolveCycleStartDate(
        yearMonth: YearMonth,
        mode: BillingCycleMode,
        fixedDay: Int = DEFAULT_FIXED_DAY,
        businessDay: Int = DEFAULT_BUSINESS_DAY
    ): LocalDate {
        return when (mode) {
            BillingCycleMode.FIXED_DAY -> {
                val safeFixedDay = fixedDay.coerceIn(MIN_FIXED_DAY, MAX_FIXED_DAY)
                    .coerceAtMost(yearMonth.lengthOfMonth())
                yearMonth.atDay(safeFixedDay)
            }

            BillingCycleMode.NTH_BUSINESS_DAY -> {
                val targetOrdinal = businessDay.coerceIn(MIN_BUSINESS_DAY, MAX_BUSINESS_DAY)
                var count = 0
                var lastBusinessDate = yearMonth.atDay(1)
                for (day in 1..yearMonth.lengthOfMonth()) {
                    val candidate = yearMonth.atDay(day)
                    if (isBusinessDay(candidate)) {
                        count++
                        lastBusinessDate = candidate
                        if (count == targetOrdinal) {
                            return candidate
                        }
                    }
                }
                lastBusinessDate
            }

            BillingCycleMode.LAST_BUSINESS_DAY -> {
                var candidate = yearMonth.atEndOfMonth()
                while (!isBusinessDay(candidate)) {
                    candidate = candidate.minusDays(1)
                }
                candidate
            }
        }
    }

    /**
     * Determina o ciclo vigente para [referenceDate].
     */
    fun calculate(
        referenceDate: LocalDate,
        billingCycleStartDay: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
        mode: BillingCycleMode = BillingCycleMode.FIXED_DAY,
        businessDay: Int = DEFAULT_BUSINESS_DAY,
        locale: Locale = Locale.getDefault()
    ): BillingCyclePeriod {
        val currentMonth = YearMonth.from(referenceDate)
        val startOfCurrentMonth = resolveCycleStartDate(
            yearMonth = currentMonth,
            mode = mode,
            fixedDay = billingCycleStartDay,
            businessDay = businessDay
        )

        val (startDate, endDateExclusive) = if (referenceDate.isBefore(startOfCurrentMonth)) {
            val prevMonth = currentMonth.minusMonths(1)
            val prevStart = resolveCycleStartDate(
                yearMonth = prevMonth,
                mode = mode,
                fixedDay = billingCycleStartDay,
                businessDay = businessDay
            )
            prevStart to startOfCurrentMonth
        } else {
            val nextMonth = currentMonth.plusMonths(1)
            val nextStart = resolveCycleStartDate(
                yearMonth = nextMonth,
                mode = mode,
                fixedDay = billingCycleStartDay,
                businessDay = businessDay
            )
            startOfCurrentMonth to nextStart
        }

        return buildPeriod(
            startDate = startDate,
            endDateExclusive = endDateExclusive,
            zoneId = zoneId,
            locale = locale
        )
    }

    /**
     * Constrói diretamente o período iniciado em [yearMonth] segundo a regra do ciclo.
     */
    fun calculateForYearMonth(
        yearMonth: YearMonth,
        mode: BillingCycleMode = BillingCycleMode.FIXED_DAY,
        fixedDay: Int = DEFAULT_FIXED_DAY,
        businessDay: Int = DEFAULT_BUSINESS_DAY,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault()
    ): BillingCyclePeriod {
        val startDate = resolveCycleStartDate(
            yearMonth = yearMonth,
            mode = mode,
            fixedDay = fixedDay,
            businessDay = businessDay
        )
        val endDateExclusive = resolveCycleStartDate(
            yearMonth = yearMonth.plusMonths(1),
            mode = mode,
            fixedDay = fixedDay,
            businessDay = businessDay
        )
        return buildPeriod(
            startDate = startDate,
            endDateExclusive = endDateExclusive,
            zoneId = zoneId,
            locale = locale
        )
    }

    /**
     * Calcula o ciclo relativo ao ciclo ativo em [today] deslocado por [monthOffset] meses
     * (negativo para ciclos passados, positivo para projeções futuras) sem pular nem duplicar meses
     * em modos baseados em dias úteis.
     */
    fun calculateForOffset(
        today: LocalDate,
        monthOffset: Int,
        mode: BillingCycleMode = BillingCycleMode.FIXED_DAY,
        fixedDay: Int = DEFAULT_FIXED_DAY,
        businessDay: Int = DEFAULT_BUSINESS_DAY,
        zoneId: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault()
    ): BillingCyclePeriod {
        val activePeriod = calculate(
            referenceDate = today,
            billingCycleStartDay = fixedDay,
            zoneId = zoneId,
            mode = mode,
            businessDay = businessDay,
            locale = locale
        )
        if (monthOffset == 0) return activePeriod

        val baseYearMonth = YearMonth.from(activePeriod.startDate)
        return calculateForYearMonth(
            yearMonth = baseYearMonth.plusMonths(monthOffset.toLong()),
            mode = mode,
            fixedDay = fixedDay,
            businessDay = businessDay,
            zoneId = zoneId,
            locale = locale
        )
    }

    fun formatRangePtBr(startDate: LocalDate, endDateInclusive: LocalDate): String {
        val startMonth = shortMonthsPtBr[startDate.monthValue - 1]
        val endMonth = shortMonthsPtBr[endDateInclusive.monthValue - 1]
        return "%02d %s – %02d %s".format(
            Locale.US,
            startDate.dayOfMonth,
            startMonth,
            endDateInclusive.dayOfMonth,
            endMonth
        )
    }

    fun formatShortMonth(
        monthNumber: Int,
        locale: Locale = Locale.getDefault(),
        capitalized: Boolean = false
    ): String {
        val safeIdx = (monthNumber - 1).coerceIn(0, 11)
        return if (AppLanguage.isPortuguese(locale)) {
            val raw = shortMonthsPtBr[safeIdx]
            if (capitalized) raw.replaceFirstChar { it.uppercaseChar() } else raw
        } else {
            shortMonthsEn[safeIdx]
        }
    }

    fun formatRange(
        startDate: LocalDate,
        endDateInclusive: LocalDate,
        locale: Locale = Locale.getDefault()
    ): String {
        return if (AppLanguage.isPortuguese(locale)) {
            formatRangePtBr(startDate, endDateInclusive)
        } else {
            val startMonth = shortMonthsEn[startDate.monthValue - 1]
            val endMonth = shortMonthsEn[endDateInclusive.monthValue - 1]
            "%s %02d – %s %02d".format(
                Locale.US,
                startMonth,
                startDate.dayOfMonth,
                endMonth,
                endDateInclusive.dayOfMonth
            )
        }
    }

    fun formatCycleRuleSummary(
        mode: BillingCycleMode,
        fixedDay: Int,
        businessDay: Int,
        locale: Locale = Locale.getDefault()
    ): String {
        if (AppLanguage.isPortuguese(locale)) {
            return formatCycleRuleSummaryPtBr(mode, fixedDay, businessDay)
        }
        return when (mode) {
            BillingCycleMode.FIXED_DAY ->
                "Day ${fixedDay.coerceIn(MIN_FIXED_DAY, MAX_FIXED_DAY)}"
            BillingCycleMode.NTH_BUSINESS_DAY ->
                "${ordinalEn(businessDay.coerceIn(MIN_BUSINESS_DAY, MAX_BUSINESS_DAY))} business day"
            BillingCycleMode.LAST_BUSINESS_DAY ->
                "Last business day"
        }
    }

    fun formatCycleRuleSummaryPtBr(
        mode: BillingCycleMode,
        fixedDay: Int,
        businessDay: Int
    ): String = when (mode) {
        BillingCycleMode.FIXED_DAY -> "Dia ${fixedDay.coerceIn(MIN_FIXED_DAY, MAX_FIXED_DAY)}"
        BillingCycleMode.NTH_BUSINESS_DAY -> "${businessDay.coerceIn(MIN_BUSINESS_DAY, MAX_BUSINESS_DAY)}º dia útil"
        BillingCycleMode.LAST_BUSINESS_DAY -> "Último dia útil"
    }

    private fun ordinalEn(value: Int): String {
        if (value % 100 in 11..13) return "${value}th"
        return when (value % 10) {
            1 -> "${value}st"
            2 -> "${value}nd"
            3 -> "${value}rd"
            else -> "${value}th"
        }
    }

    private fun buildPeriod(
        startDate: LocalDate,
        endDateExclusive: LocalDate,
        zoneId: ZoneId,
        locale: Locale
    ): BillingCyclePeriod {
        val endDateInclusive = endDateExclusive.minusDays(1)
        val startMillis = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMillis = endDateExclusive.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val cycleKey = "%04d-%02d".format(Locale.US, startDate.year, startDate.monthValue)
        val labelPtBr = "${monthNamesPtBr[startDate.monthValue - 1]} ${startDate.year}"
        val rangeLabelPtBr = formatRangePtBr(startDate, endDateInclusive)
        val isPt = AppLanguage.isPortuguese(locale)
        val label = if (isPt) labelPtBr else "${monthNamesEn[startDate.monthValue - 1]} ${startDate.year}"
        val rangeLabel = if (isPt) rangeLabelPtBr else formatRange(startDate, endDateInclusive, locale)

        return BillingCyclePeriod(
            cycleKey = cycleKey,
            startMillis = startMillis,
            endMillis = endMillis,
            labelPtBr = labelPtBr,
            startDate = startDate,
            endDateInclusive = endDateInclusive,
            rangeLabelPtBr = rangeLabelPtBr,
            label = label,
            rangeLabel = rangeLabel
        )
    }

    private fun isBusinessDay(date: LocalDate): Boolean =
        date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY
}
