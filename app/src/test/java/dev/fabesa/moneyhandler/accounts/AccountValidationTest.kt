package dev.fabesa.moneyhandler.accounts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class AccountValidationTest {
    @Test fun acceptsExactAmountsAndZero() {
        assertEquals(0L, AccountValidation.openingBalance("0"))
        assertEquals(123456L, AccountValidation.openingBalance("1234,56"))
        assertEquals(123450L, AccountValidation.openingBalance("1234.5"))
        assertEquals(-125L, AccountValidation.openingBalance("-1.25"))
        assertEquals(9223372036854775807L, AccountValidation.openingBalance("92233720368547758.07"))
        assertEquals(Long.MIN_VALUE, AccountValidation.openingBalance("-92233720368547758.08"))
    }

    @Test fun rejectsInvalidPrecisionGroupingAndOverflow() {
        listOf("", "1,234.56", "1.234,56", "1.234", "1e3", "NaN", "1 000", "--2",
            "92233720368547758.08", "-92233720368547758.09", "0.001").forEach {
            assertNull(it, AccountValidation.openingBalance(it))
        }
    }

    @Test fun validatesNames() {
        assertEquals("Ahorros", AccountValidation.name("  Ahorros "))
        assertNull(AccountValidation.name(" "))
        assertNull(AccountValidation.name("x".repeat(81)))
        assertNull(AccountValidation.name("a\nb"))
    }

    @Test fun preservesCurrencyAndMinorUnitsWhenFormatting() {
        assertEquals("CRC 1,234.56", AccountValidation.format(123456L, AccountCurrency.CRC, Locale.US))
        assertEquals("USD -1.25", AccountValidation.format(-125L, AccountCurrency.USD, Locale.US))
        assertEquals("USD 0.01", AccountValidation.format(1L, AccountCurrency.USD, Locale.US))
    }
}
