package dev.fabesa.moneyhandler.accounts

import java.math.BigDecimal
import java.math.BigInteger
import java.text.NumberFormat
import java.util.Locale

enum class Bank { BANCO_POPULAR }
enum class AccountCurrency { CRC, USD }

data class BankAccount(
    val id: String,
    val name: String,
    val bank: Bank,
    val currency: AccountCurrency,
    val openingBalanceMinor: Long
)

object AccountValidation {
    private val amountPattern = Regex("-?[0-9]{1,17}([.,][0-9]{1,2})?")

    fun name(input: String): String? = input.trim().takeIf {
        it.length in 1..80 && it.none(Char::isISOControl)
    }

    // Both currencies have two minor-unit digits. Reject grouping and rounding.
    fun openingBalance(input: String): Long? {
        val raw = input.trim()
        if (!amountPattern.matches(raw)) return null
        return try {
            BigDecimal(raw.replace(',', '.')).movePointRight(2).longValueExact()
        } catch (_: ArithmeticException) {
            null
        }
    }

    fun format(minor: Long, currency: AccountCurrency, locale: Locale): String =
        format(BigInteger.valueOf(minor), currency, locale)

    fun format(minor: BigInteger, currency: AccountCurrency, locale: Locale): String {
        val formatter = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return "${currency.name} ${formatter.format(BigDecimal(minor, 2))}"
    }
}
