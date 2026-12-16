package io.github.turhe123.simplesubscriptionlist

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LogicTest {
    private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).toEpochDay()
    private fun sub(price: Long, p: Period, id: Long = 1, name: String = "X", next: Long = 0) =
        Subscription(id, name, price, p, next)

    @Test fun parsePrice_accepts_valid() {
        assertEquals(1000L, SubLogic.parsePrice("10"))
        assertEquals(999L, SubLogic.parsePrice(" 9.99 "))
        assertEquals(950L, SubLogic.parsePrice("9.5"))
        assertEquals(50L, SubLogic.parsePrice(".5"))
        assertEquals(99_999_900L, SubLogic.parsePrice("999999"))
    }

    @Test fun parsePrice_rejects_bad_input() {
        for (bad in listOf("", "  ", "0", "0.00", "-5", "abc", "1e3", "9.999", "1000000", "999999.01", ".", "1,5", "99999999999999999999", "+3")) {
            assertNull("'$bad'", SubLogic.parsePrice(bad))
        }
    }

    @Test fun cleanName_trims_and_limits() {
        assertEquals("Music", SubLogic.cleanName("  Music "))
        assertNull(SubLogic.cleanName("   "))
        assertNull(SubLogic.cleanName(""))
        assertEquals("a".repeat(40), SubLogic.cleanName("a".repeat(40)))
        assertNull(SubLogic.cleanName("a".repeat(41)))
        assertEquals("a b", SubLogic.cleanName("a\tb"))
    }

    @Test fun monthly_equivalents() {
        assertEquals(0, BigDecimal("10.00").compareTo(SubLogic.monthlyEquivalent(sub(1000, Period.MONTHLY))))
        assertEquals(0, BigDecimal("2.00").compareTo(SubLogic.monthlyEquivalent(sub(2400, Period.YEARLY))))
        assertEquals(0, BigDecimal("4.333333").compareTo(SubLogic.monthlyEquivalent(sub(100, Period.WEEKLY)).setScale(6, java.math.RoundingMode.DOWN)))
    }

    @Test fun totals_add_up() {
        val list = listOf(sub(1000, Period.MONTHLY), sub(2400, Period.YEARLY, id = 2))
        assertEquals("12.00", SubLogic.formatMoney(SubLogic.monthlyTotal(list), ""))
        assertEquals("144.00", SubLogic.formatMoney(SubLogic.yearlyTotal(list), ""))
        assertEquals("0.00", SubLogic.formatMoney(SubLogic.monthlyTotal(emptyList()), ""))
    }

    @Test fun formatting_rounds_half_up() {
        assertEquals("\$0.01", SubLogic.formatMoney(BigDecimal("0.005"), "\$"))
        assertEquals("0.00", SubLogic.formatMoney(BigDecimal("0.004"), ""))
        assertEquals("€9.99", SubLogic.formatCents(999, "€"))
        assertEquals("\$1,000.00".replace(",", ""), SubLogic.formatCents(100000, "\$"))
    }

    @Test fun rollForward_by_period() {
        val today = day(2026, 3, 10)
        assertEquals(day(2026, 3, 10), SubLogic.rollForward(day(2026, 3, 10), Period.MONTHLY, today))
        assertEquals(day(2026, 4, 5), SubLogic.rollForward(day(2026, 1, 5), Period.MONTHLY, today))
        assertEquals(day(2026, 3, 12), SubLogic.rollForward(day(2026, 2, 5), Period.WEEKLY, today))
        assertEquals(day(2027, 1, 20), SubLogic.rollForward(day(2024, 1, 20), Period.YEARLY, today))
        assertEquals(day(2026, 6, 1), SubLogic.rollForward(day(2026, 6, 1), Period.WEEKLY, today))
    }

    @Test fun rollForward_weekly_keeps_weekday() {
        val today = day(2026, 3, 10)
        val rolled = SubLogic.rollForward(day(2026, 1, 1), Period.WEEKLY, today)
        assertEquals(true, rolled >= today && rolled < today + 7 && (rolled - day(2026, 1, 1)) % 7 == 0L)
    }

    @Test fun rollForward_month_end_keeps_anchor() {
        assertEquals(day(2026, 2, 28), SubLogic.rollForward(day(2025, 12, 31), Period.MONTHLY, day(2026, 2, 1)))
        assertEquals(day(2026, 3, 31), SubLogic.rollForward(day(2025, 12, 31), Period.MONTHLY, day(2026, 3, 1)))
    }

    @Test fun renewsText_variants() {
        assertEquals("Renews today", SubLogic.renewsText(100, 100))
        assertEquals("Renews tomorrow", SubLogic.renewsText(101, 100))
        assertEquals("Renews in 5 days", SubLogic.renewsText(105, 100))
    }

    @Test fun sort_uses_rolled_dates() {
        val today = day(2026, 3, 10)
        val a = sub(100, Period.MONTHLY, id = 1, name = "A", next = day(2026, 3, 20))
        val b = sub(100, Period.MONTHLY, id = 2, name = "B", next = day(2026, 1, 12)) // rolls to Mar 12
        assertEquals(listOf(2L, 1L), SubLogic.sortedByNext(listOf(a, b), today).map { it.id })
    }

    @Test fun encode_decode_roundtrip_and_garbage() {
        val list = listOf(sub(999, Period.WEEKLY, id = 7, name = "Odd|name;x", next = 20000))
        assertEquals(list, SubLogic.decode(SubLogic.encode(list)))
        assertEquals(emptyList<Subscription>(), SubLogic.decode(""))
        assertEquals(emptyList<Subscription>(), SubLogic.decode("garbage\n1\t2"))
    }

    @Test fun cleanSymbol_limits() {
        assertEquals("\$", SubLogic.cleanSymbol(""))
        assertEquals("€", SubLogic.cleanSymbol(" € "))
        assertEquals("ABCD", SubLogic.cleanSymbol("ABCDEFG"))
    }
}
