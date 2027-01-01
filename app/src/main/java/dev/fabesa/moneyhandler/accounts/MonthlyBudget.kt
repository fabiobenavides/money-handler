package dev.fabesa.moneyhandler.accounts

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth
import java.text.NumberFormat
import java.util.Locale

/** Money is represented in the account's minor units; never aggregate currencies. */
data class MonthlyBudget(val month: YearMonth, val targetMinor: Long) {
    init { require(targetMinor > 0) }
}

enum class BudgetLevel { GREEN, ORANGE, RED }

data class BudgetProgress(val budget: MonthlyBudget, val spentMinor: BigInteger) {
    init { require(spentMinor.signum() >= 0) }
    private val target = BigInteger.valueOf(budget.targetMinor)
    private val hundred = BigInteger.valueOf(100)
    private val scaledSpent = spentMinor.multiply(hundred)

    // Exact comparisons, not rounded display percentages or floating point.
    val level: BudgetLevel get() = when {
        scaledSpent < target.multiply(BigInteger.valueOf(30)) -> BudgetLevel.GREEN
        scaledSpent < target.multiply(BigInteger.valueOf(80)) -> BudgetLevel.ORANGE
        else -> BudgetLevel.RED
    }
    val percentage: BigInteger get() = scaledSpent.divide(target)
    val remainingMinor: BigInteger get() = target.subtract(spentMinor).max(BigInteger.ZERO)
    val excessMinor: BigInteger get() = spentMinor.subtract(target).max(BigInteger.ZERO)
    val progress: Float get() = if (spentMinor >= target) 1f else
        BigDecimal(spentMinor).divide(BigDecimal(target), 8, RoundingMode.DOWN).toFloat()

    fun formattedPercentage(locale: Locale): String =
        NumberFormat.getIntegerInstance(locale).format(percentage) + "%"

    companion object {
        fun forMovements(budget: MonthlyBudget?, asOf: LocalDate, movements: List<AccountMovement>): BudgetProgress? {
            if (budget == null || budget.month != YearMonth.from(asOf)) return null
            val spent = movements.asSequence().filter {
                it.kind == MovementKind.DEBIT && countsOn(it.date, asOf)
            }.fold(BigInteger.ZERO) { sum, movement -> sum.add(BigInteger.valueOf(movement.amountMinor)) }
            return BudgetProgress(budget, spent)
        }

        internal fun countsOn(date: LocalDate, asOf: LocalDate): Boolean =
            YearMonth.from(date) == YearMonth.from(asOf) && !date.isAfter(asOf)
    }
}
