package com.example.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import androidx.room.TypeConverter

enum class LoanDirection(val label: String) {
    BORROWED("I Borrowed"),
    LENT("I Lent")
}

enum class LoanCategory(val label: String) {
    PERSONAL("Personal"),
    AUTO("Auto"),
    HOME("Home"),
    EDUCATION("Education"),
    BUSINESS("Business"),
    FRIENDS_FAMILY("Friends & Family"),
    OTHER("Other")
}

enum class PaymentFrequency(val label: String, val periodsPerYear: Int) {
    MONTHLY("Monthly", 12),
    BIWEEKLY("Bi-Weekly", 26),
    WEEKLY("Weekly", 52),
    ONE_TIME("One-Time", 1)
}

@Entity(tableName = "loans")
data class LoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val counterparty: String,
    val direction: LoanDirection,
    val category: LoanCategory,
    val principalAmount: Double,
    val remainingBalance: Double,
    val annualInterestRate: Double,
    val termMonths: Int,
    val paymentFrequency: PaymentFrequency,
    val startDateMillis: Long,
    val nextDueDateMillis: Long,
    val isPaidOff: Boolean = false,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "loan_payments",
    foreignKeys = [
        ForeignKey(
            entity = LoanEntity::class,
            parentColumns = ["id"],
            childColumns = ["loanId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["loanId"])]
)
data class LoanPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val loanId: Long,
    val amount: Double,
    val principalPaid: Double,
    val interestPaid: Double,
    val paymentDateMillis: Long,
    val note: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class LoanWithPayments(
    @Embedded val loan: LoanEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "loanId"
    )
    val payments: List<LoanPaymentEntity>
) {
    val sortedPayments: List<LoanPaymentEntity>
        get() = payments.sortedByDescending { it.paymentDateMillis }

    val totalPaid: Double
        get() = payments.sumOf { it.amount }

    val totalPrincipalPaid: Double
        get() = payments.sumOf { it.principalPaid }

    val totalInterestPaid: Double
        get() = payments.sumOf { it.interestPaid }
}

class LoanConverters {
    @TypeConverter
    fun fromDirection(value: LoanDirection): String = value.name

    @TypeConverter
    fun toDirection(value: String): LoanDirection =
        LoanDirection.entries.firstOrNull { it.name == value } ?: LoanDirection.BORROWED

    @TypeConverter
    fun fromCategory(value: LoanCategory): String = value.name

    @TypeConverter
    fun toCategory(value: String): LoanCategory =
        LoanCategory.entries.firstOrNull { it.name == value } ?: LoanCategory.PERSONAL

    @TypeConverter
    fun fromFrequency(value: PaymentFrequency): String = value.name

    @TypeConverter
    fun toFrequency(value: String): PaymentFrequency =
        PaymentFrequency.entries.firstOrNull { it.name == value } ?: PaymentFrequency.MONTHLY
}
