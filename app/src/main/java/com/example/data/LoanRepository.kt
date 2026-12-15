package com.example.data

import androidx.room.withTransaction
import com.example.domain.LoanCalculator
import com.example.domain.LoanCalculator.roundCents
import kotlinx.coroutines.flow.Flow

class LoanRepository(
    private val database: LoanDatabase,
    private val dao: LoanDao = database.loanDao()
) {
    fun observeAllLoansWithPayments(): Flow<List<LoanWithPayments>> =
        dao.observeAllLoansWithPayments()

    fun observeLoanWithPayments(loanId: Long): Flow<LoanWithPayments?> =
        dao.observeLoanWithPayments(loanId)

    suspend fun getLoanById(loanId: Long): LoanEntity? = dao.getLoanById(loanId)

    suspend fun saveLoan(loan: LoanEntity): Long {
        val now = System.currentTimeMillis()
        return if (loan.id == 0L) {
            dao.insertLoan(loan.copy(createdAtMillis = now, updatedAtMillis = now))
        } else {
            dao.updateLoan(loan.copy(updatedAtMillis = now))
            loan.id
        }
    }

    suspend fun deleteLoan(loanId: Long) {
        dao.deleteLoanById(loanId)
    }

    suspend fun recordPayment(
        loanId: Long,
        amount: Double,
        paymentDateMillis: Long,
        note: String
    ) {
        database.withTransaction {
            val loan = dao.getLoanById(loanId) ?: return@withTransaction
            val split = LoanCalculator.splitPayment(
                remainingBalance = loan.remainingBalance,
                annualRatePercent = loan.annualInterestRate,
                frequency = loan.paymentFrequency,
                paymentAmount = amount
            )

            dao.insertPayment(
                LoanPaymentEntity(
                    loanId = loanId,
                    amount = split.paymentAmount,
                    principalPaid = split.principalPaid,
                    interestPaid = split.interestPaid,
                    paymentDateMillis = paymentDateMillis,
                    note = note.trim()
                )
            )

            val paidOffNow = split.newRemainingBalance <= 0.01
            val nextDue = if (paidOffNow) {
                loan.nextDueDateMillis
            } else {
                LoanCalculator.advanceDueDate(loan.nextDueDateMillis, loan.paymentFrequency)
            }

            dao.updateLoan(
                loan.copy(
                    remainingBalance = split.newRemainingBalance,
                    nextDueDateMillis = nextDue,
                    isPaidOff = paidOffNow,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun deletePayment(payment: LoanPaymentEntity) {
        database.withTransaction {
            val loan = dao.getLoanById(payment.loanId) ?: return@withTransaction
            dao.deletePayment(payment)
            val restoredBalance = (loan.remainingBalance + payment.principalPaid)
                .coerceAtMost(loan.principalAmount)
                .roundCents()
            dao.updateLoan(
                loan.copy(
                    remainingBalance = restoredBalance,
                    isPaidOff = restoredBalance <= 0.01,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun markLoanPaidOff(loanId: Long) {
        database.withTransaction {
            val loan = dao.getLoanById(loanId) ?: return@withTransaction
            dao.updateLoan(
                loan.copy(
                    remainingBalance = 0.0,
                    isPaidOff = true,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun reopenLoan(loanId: Long) {
        database.withTransaction {
            val loan = dao.getLoanById(loanId) ?: return@withTransaction
            val fallbackBalance = if (loan.remainingBalance <= 0.01) loan.principalAmount else loan.remainingBalance
            dao.updateLoan(
                loan.copy(
                    remainingBalance = fallbackBalance.roundCents(),
                    isPaidOff = false,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }
}
