package com.example

import com.example.data.repository.DraftInvoiceItem
import com.example.util.PersianDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProteinSamaUnitTest {

    @Test
    fun `jalali and gregorian round-trip conversion is exact`() {
        val sampleGregorian = listOf(
            Triple(2025, 3, 21), // 1404/01/01 Nowruz
            Triple(2026, 12, 26),
            Triple(2024, 2, 29), // leap day
            Triple(2027, 1, 1)
        )
        for ((gy, gm, gd) in sampleGregorian) {
            val j = PersianDate.gregorianToJalali(gy, gm, gd)
            val back = PersianDate.jalaliToGregorian(j.year, j.month, j.day)
            assertEquals("Round-trip mismatch for $gy-$gm-$gd -> $j", Triple(gy, gm, gd), back)
        }
        val nowruz = PersianDate.gregorianToJalali(2025, 3, 21)
        assertEquals("1404/01/01", nowruz.formatSlash())
    }

    @Test
    fun `persian number parsing and formatting handles mixed digits and decimals`() {
        assertEquals(14_500_000L, PersianDate.parseLongSmart("۱۴٬۵۰۰٬۰۰۰"))
        assertEquals(12.5, PersianDate.parseDoubleSmart("۱۲٫۵"), 0.0001)
        assertEquals("۱٬۲۵۰٬۰۰۰ تومان", PersianDate.formatToman(1_250_000L))
        assertEquals("۱۲.۵ کیلوگرم", PersianDate.formatKgWithUnit(12.5))
        assertEquals("-۴ کیلوگرم", PersianDate.formatKgWithUnit(-4.0))
        assertEquals("۲۰.۰۰", PersianDate.formatKgInvoice(20.0))
        assertEquals("۱۲.۳۷۵", PersianDate.formatKgInvoice(12.375))
    }

    @Test
    fun `number to persian words formats invoice amounts accurately`() {
        assertEquals("صفر تومان", PersianDate.numberToPersianWords(0L))
        assertEquals("پانزده میلیون تومان", PersianDate.numberToPersianWords(15_000_000L))
        assertTrue(PersianDate.numberToPersianWords(1_250_500L).contains("میلیون"))
    }

    @Test
    fun `draft invoice line item total matches weight times price`() {
        val item1 = DraftInvoiceItem(1L, "مرغ کامل", 80.0, 96_000L)
        val item2 = DraftInvoiceItem(2L, "فیله مرغ", 34.2, 195_000L)
        assertEquals(7_680_000L, item1.lineTotal)
        assertEquals(6_669_000L, item2.lineTotal)
        assertEquals(14_349_000L, item1.lineTotal + item2.lineTotal)
    }
}
