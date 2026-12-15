package com.example.domain

import com.example.data.LoanEntity
import com.example.data.PaymentFrequency
import java.util.Calendar
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class PaymentSplit(
    val paymentAmount: Double,
    val principalPaid: Double,
    val interestPaid: Double,
    val newRemainingBalance: Double
)

data class AmortizationRow(
    val periodNumber: Int,
    val dueDateMillis: Long,
    val paymentAmount: Double,
    val principalAmount: Double,
    val interestAmount: Double,
    val endingBalance: Double
)

data class PayoffSimulationResult(
    val baselinePeriods: Int,
    val acceleratedPeriods: Int,
    val monthsSaved: Int,
    val baselineTotalInterest: Double,
    val acceleratedTotalInterest: Double,
    val interestSaved: Double,
    val baselinePayoffDateMillis: Long,
    val projectedPayoffDateMillis: Long
)

object LoanCalculator {

    fun Double.roundCents(): Double = (this * 100.0).roundToLong() / 100.0

    fun totalPeriods(termMonths: Int, frequency: PaymentFrequency): Int {
        val safeMonths = termMonths.coerceAtLeast(1)
        return when (frequency) {
            PaymentFrequency.MONTHLY -> safeMonths
            PaymentFrequency.BIWEEKLY -> max(1, (safeMonths * 26.0 / 12.0).roundToInt())
            PaymentFrequency.WEEKLY -> max(1, (safeMonths * 52.0 / 12.0).roundToInt())
            PaymentFrequency.ONE_TIME -> 1
        }
    }

    fun calculateInstallment(
        principal: Double,
        annualRatePercent: Double,
        termMonths: Int,
        frequency: PaymentFrequency
    ): Double {
        if (principal <= 0.0) return 0.0
        val safeRate = annualRatePercent.coerceAtLeast(0.0)
        if (frequency == PaymentFrequency.ONE_TIME) {
            val years = termMonths.coerceAtLeast(1) / 12.0
            return (principal * (1.0 + (safeRate / 100.0) * years)).roundCents()
        }
        val n = totalPeriods(termMonths, frequency)
        val r = (safeRate / 100.0) / frequency.periodsPerYear
        if (r <= 0.0000001) {
            return (principal / n).roundCents()
        }
        val factor = (1.0 + r).pow(-n)
        return ((principal * r) / (1.0 - factor)).roundCents()
    }

    fun calculateScheduledInstallment(loan: LoanEntity): Double {
        if (loan.isPaidOff || loan.remainingBalance <= 0.0) return 0.0
        val scheduled = calculateInstallment(
            principal = loan.principalAmount,
            annualRatePercent = loan.annualInterestRate,
            termMonths = loan.termMonths,
            frequency = loan.paymentFrequency
        )
        return min(scheduled, payoffAmount(loan)).roundCents()
    }

    fun periodInterest(
        remainingBalance: Double,
        annualRatePercent: Double,
        frequency: PaymentFrequency
    ): Double {
        if (remainingBalance <= 0.0 || annualRatePercent <= 0.0) return 0.0
        val periods = if (frequency == PaymentFrequency.ONE_TIME) 12 else frequency.periodsPerYear
        return (remainingBalance * (annualRatePercent / 100.0) / periods).roundCents()
    }

    fun payoffAmount(loan: LoanEntity): Double {
        if (loan.remainingBalance <= 0.0) return 0.0
        val interest = periodInterest(loan.remainingBalance, loan.annualInterestRate, loan.paymentFrequency)
        return (loan.remainingBalance + interest).roundCents()
    }

    fun splitPayment(
        remainingBalance: Double,
        annualRatePercent: Double,
        frequency: PaymentFrequency,
        paymentAmount: Double
    ): PaymentSplit {
        val safePayment = paymentAmount.coerceAtLeast(0.0).roundCents()
        val accruedInterest = periodInterest(remainingBalance, annualRatePercent, frequency)
        val interestPaid = min(safePayment, accruedInterest).roundCents()
        val principalPaid = min(remainingBalance, (safePayment - interestPaid).coerceAtLeast(0.0)).roundCents()
        val newBalance = (remainingBalance - principalPaid).coerceAtLeast(0.0).roundCents()
        return PaymentSplit(
            paymentAmount = safePayment,
            principalPaid = principalPaid,
            interestPaid = interestPaid,
            newRemainingBalance = if (newBalance <= 0.01) 0.0 else newBalance
        )
    }

    fun advanceDueDate(currentDueMillis: Long, frequency: PaymentFrequency, steps: Int = 1): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = currentDueMillis }
        when (frequency) {
            PaymentFrequency.MONTHLY -> cal.add(Calendar.MONTH, steps)
            PaymentFrequency.BIWEEKLY -> cal.add(Calendar.DAY_OF_YEAR, 14 * steps)
            PaymentFrequency.WEEKLY -> cal.add(Calendar.DAY_OF_YEAR, 7 * steps)
            PaymentFrequency.ONE_TIME -> cal.add(Calendar.MONTH, steps)
        }
        return cal.timeInMillis
    }

    fun estimatedMonthlyPayment(loan: LoanEntity): Double {
        if (loan.isPaidOff || loan.remainingBalance <= 0.0) return 0.0
        val installment = calculateScheduledInstallment(loan)
        return when (loan.paymentFrequency) {
            PaymentFrequency.MONTHLY -> installment
            PaymentFrequency.BIWEEKLY -> (installment * 26.0 / 12.0).roundCents()
            PaymentFrequency.WEEKLY -> (installment * 52.0 / 12.0).roundCents()
            PaymentFrequency.ONE_TIME -> 0.0
        }
    }

    fun generateAmortizationSchedule(
        loan: LoanEntity,
        extraPaymentPerPeriod: Double = 0.0,
        maxPeriods: Int = 360
    ): List<AmortizationRow> {
        if (loan.isPaidOff || loan.remainingBalance <= 0.0) return emptyList()

        val baseInstallment = calculateInstallment(
            principal = loan.principalAmount,
            annualRatePercent = loan.annualInterestRate,
            termMonths = loan.termMonths,
            frequency = loan.paymentFrequency
        ).coerceAtLeast(1.0)

        var balance = loan.remainingBalance
        var dueDate = loan.nextDueDateMillis
        val rows = mutableListOf<AmortizationRow>()
        val targetPayment = (baseInstallment + extraPaymentPerPeriod.coerceAtLeast(0.0)).roundCents()

        for (period in 1..maxPeriods) {
            if (balance <= 0.01) break
            val interest = periodInterest(balance, loan.annualInterestRate, loan.paymentFrequency)
            val neededForPayoff = (balance + interest).roundCents()
            val actualPayment = min(targetPayment, neededForPayoff).roundCents()
            // Guard against negative amortization if user entered tiny payment
            val effectivePayment = if (actualPayment <= interest && balance > 0.0) {
                neededForPayoff
            } else {
                actualPayment
            }
            val principalPaid = min(balance, (effectivePayment - interest).coerceAtLeast(0.0)).roundCents()
            balance = (balance - principalPaid).coerceAtLeast(0.0).roundCents()
            if (balance <= 0.01) balance = 0.0

            rows.add(
                AmortizationRow(
                    periodNumber = period,
                    dueDateMillis = dueDate,
                    paymentAmount = effectivePayment,
                    principalAmount = principalPaid,
                    interestAmount = interest,
                    endingBalance = balance
                )
            )
            dueDate = advanceDueDate(dueDate, loan.paymentFrequency, 1)
        }
        return rows
    }

    fun simulatePayoff(loan: LoanEntity, extraMonthlyPayment: Double): PayoffSimulationResult {
        val baseline = generateAmortizationSchedule(loan, extraPaymentPerPeriod = 0.0)
        val extraPerPeriod = when (loan.paymentFrequency) {
            PaymentFrequency.MONTHLY -> extraMonthlyPayment
            PaymentFrequency.BIWEEKLY -> (extraMonthlyPayment * 12.0 / 26.0).roundCents()
            PaymentFrequency.WEEKLY -> (extraMonthlyPayment * 12.0 / 52.0).roundCents()
            PaymentFrequency.ONE_TIME -> extraMonthlyPayment
        }
        val accelerated = generateAmortizationSchedule(loan, extraPaymentPerPeriod = extraPerPeriod)

        val baselineInterest = baseline.sumOf { it.interestAmount }.roundCents()
        val acceleratedInterest = accelerated.sumOf { it.interestAmount }.roundCents()
        val periodsSaved = (baseline.size - accelerated.size).coerceAtLeast(0)
        val monthsSaved = when (loan.paymentFrequency) {
            PaymentFrequency.MONTHLY -> periodsSaved
            PaymentFrequency.BIWEEKLY -> (periodsSaved * 12.0 / 26.0).roundToInt()
            PaymentFrequency.WEEKLY -> (periodsSaved * 12.0 / 52.0).roundToInt()
            PaymentFrequency.ONE_TIME -> 0
        }

        val baselinePayoff = baseline.lastOrNull()?.dueDateMillis ?: loan.nextDueDateMillis
        val projectedPayoff = accelerated.lastOrNull()?.dueDateMillis ?: loan.nextDueDateMillis

        return PayoffSimulationResult(
            baselinePeriods = baseline.size,
            acceleratedPeriods = accelerated.size,
            monthsSaved = monthsSaved,
            baselineTotalInterest = baselineInterest,
            acceleratedTotalInterest = acceleratedInterest,
            interestSaved = (baselineInterest - acceleratedInterest).coerceAtLeast(0.0).roundCents(),
            baselinePayoffDateMillis = baselinePayoff,
            projectedPayoffDateMillis = projectedPayoff
        )
    }
}
