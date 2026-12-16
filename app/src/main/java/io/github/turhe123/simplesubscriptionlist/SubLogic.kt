package io.github.turhe123.simplesubscriptionlist

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

enum class Period(val label: String, val unit: String) {
    WEEKLY("Weekly", "week"),
    MONTHLY("Monthly", "month"),
    YEARLY("Yearly", "year"),
}

/** [priceCents] is the price in hundredths; [nextDay] is a date as days since 1970-01-01. */
data class Subscription(
    val id: Long,
    val name: String,
    val priceCents: Long,
    val period: Period,
    val nextDay: Long,
)

object SubLogic {
    const val MAX_NAME = 40
    const val MAX_PRICE_CENTS = 99_999_900L

    private val PRICE_PATTERN = Regex("""\d*(\.\d{0,2})?""")
    private val TWELVE = BigDecimal(12)

    /** Price text to cents, or null unless it is above 0, at most 999999 and has up to two decimals. */
    fun parsePrice(text: String): Long? {
        val t = text.trim()
        if (t.isEmpty() || t.none { it.isDigit() } || !PRICE_PATTERN.matches(t)) return null
        val cents = BigDecimal(if (t.startsWith(".")) "0$t" else t).movePointRight(2)
        return if (cents.signum() > 0 && cents <= BigDecimal(MAX_PRICE_CENTS)) cents.toLong() else null
    }

    /** Trimmed name with control characters turned into spaces, or null if empty or too long. */
    fun cleanName(text: String): String? {
        val t = text.map { if (it.isISOControl()) ' ' else it }.joinToString("").trim()
        return if (t.isEmpty() || t.length > MAX_NAME) null else t
    }

    fun monthlyEquivalent(sub: Subscription): BigDecimal {
        val price = BigDecimal(sub.priceCents).movePointLeft(2)
        return when (sub.period) {
            Period.MONTHLY -> price
            Period.WEEKLY -> price.multiply(BigDecimal(52)).divide(TWELVE, 10, RoundingMode.HALF_UP)
            Period.YEARLY -> price.divide(TWELVE, 10, RoundingMode.HALF_UP)
        }
    }

    fun monthlyTotal(subs: List<Subscription>): BigDecimal =
        subs.fold(BigDecimal.ZERO) { acc, s -> acc + monthlyEquivalent(s) }

    fun yearlyTotal(subs: List<Subscription>): BigDecimal = monthlyTotal(subs).multiply(TWELVE)

    fun formatMoney(amount: BigDecimal, symbol: String): String =
        symbol + amount.setScale(2, RoundingMode.HALF_UP).toPlainString()

    fun formatCents(cents: Long, symbol: String): String =
        formatMoney(BigDecimal(cents).movePointLeft(2), symbol)

    /** First billing date on or after [today], stepping from [day] by the billing period. */
    fun rollForward(day: Long, period: Period, today: Long): Long {
        if (day >= today) return day
        if (period == Period.WEEKLY) return day + ((today - day + 6) / 7) * 7
        val start = LocalDate.ofEpochDay(day)
        var n = 1L
        while (true) {
            val d = if (period == Period.MONTHLY) start.plusMonths(n) else start.plusYears(n)
            if (d.toEpochDay() >= today) return d.toEpochDay()
            n++
        }
    }

    fun renewsText(nextDay: Long, today: Long): String = when (val d = nextDay - today) {
        0L -> "Renews today"
        1L -> "Renews tomorrow"
        else -> "Renews in $d days"
    }

    fun sortedByNext(subs: List<Subscription>, today: Long): List<Subscription> =
        subs.sortedWith(compareBy({ rollForward(it.nextDay, it.period, today) }, { it.name.lowercase() }, { it.id }))

    fun encode(subs: List<Subscription>): String = subs.joinToString("\n") {
        listOf(it.id, it.priceCents, it.period.name, it.nextDay, it.name).joinToString("\t")
    }

    fun decode(text: String): List<Subscription> = text.lines().mapNotNull { line ->
        val f = line.split("\t", limit = 5)
        if (f.size != 5) return@mapNotNull null
        val period = Period.values().firstOrNull { it.name == f[2] } ?: return@mapNotNull null
        val name = cleanName(f[4])
        val id = f[0].toLongOrNull()
        val cents = f[1].toLongOrNull()
        val next = f[3].toLongOrNull()
        if (name == null || id == null || cents == null || next == null) null
        else Subscription(id, name, cents, period, next)
    }

    /** Currency symbol of one to four characters; falls back to a dollar sign. */
    fun cleanSymbol(text: String): String = text.trim().take(4).ifEmpty { "$" }
}
