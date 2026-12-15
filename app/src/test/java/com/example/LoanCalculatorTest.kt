package com.example

import com.example.data.LoanCategory
import com.example.data.LoanDirection
import com.example.data.LoanEntity
import com.example.data.PaymentFrequency
import com.example.domain.LoanCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoanCalculatorTest {

    @Test
    fun zeroAprMonthlyInstallment_dividesEvenly() {
        val installment = LoanCalculator.calculateInstallment(
            principal = 1200.0,
            annualRatePercent = 0.0,
            termMonths = 12,
            frequency = PaymentFrequency.MONTHLY
        )
        assertEquals(100.0, installment, 0.01)
    }

    @Test
    fun interestBearingMonthlyInstallment_matchesStandardAnnuity() {
        val installment = LoanCalculator.calculateInstallment(
            principal = 10000.0,
            annualRatePercent = 6.0,
            termMonths = 36,
            frequency = PaymentFrequency.MONTHLY
        )
        assertEquals(304.22, installment, 0.05)
    }

    @Test
    fun splitPayment_allocatesInterestThenPrincipal() {
        val split = LoanCalculator.splitPayment(
            remainingBalance = 12000.0,
            annualRatePercent = 6.0,
            frequency = PaymentFrequency.MONTHLY,
            paymentAmount = 500.0
        )
        assertEquals(60.0, split.interestPaid, 0.01)
        assertEquals(440.0, split.principalPaid, 0.01)
        assertEquals(11560.0, split.newRemainingBalance, 0.01)
    }

    @Test
    fun payoffSimulation_savesInterestAndMonths() {
        val now = 1765776000000L
        val loan = LoanEntity(
            id = 1L,
            title = "Auto Loan",
            counterparty = "Credit Union",
            direction = LoanDirection.BORROWED,
            category = LoanCategory.AUTO,
            principalAmount = 15000.0,
            remainingBalance = 15000.0,
            annualInterestRate = 7.5,
            termMonths = 48,
            paymentFrequency = PaymentFrequency.MONTHLY,
            startDateMillis = now,
            nextDueDateMillis = now
        )
        val sim = LoanCalculator.simulatePayoff(loan, extraMonthlyPayment = 150.0)
        assertTrue(sim.monthsSaved > 10)
        assertTrue(sim.interestSaved > 500.0)
        assertTrue(sim.acceleratedPeriods < sim.baselinePeriods)
    }
}
