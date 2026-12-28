package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SavingsCategory(
    val displayName: String,
    val shortName: String,
    val subtitle: String,
    val separateBalance: Boolean,
) {
    MBAH_KASMINI(
        displayName = "UANG MBAH KASMINI",
        shortName = "Mbah Kasmini",
        subtitle = "Titipan & tabungan Mbah Kasmini",
        separateBalance = false,
    ),
    ROHMAN(
        displayName = "UANG ROHMAN",
        shortName = "Rohman",
        subtitle = "Tabungan pribadi Rohman",
        separateBalance = false,
    ),
    DALAM_ATM(
        displayName = "UANG DALAM ATM",
        shortName = "Dalam ATM",
        subtitle = "Saldo tersimpan di rekening ATM",
        separateBalance = false,
    ),
    LUAR_ATM(
        displayName = "UANG DI LUAR ATM",
        shortName = "Luar ATM",
        subtitle = "Uang tunai pegangan (saldo terpisah sendiri)",
        separateBalance = true,
    );

    companion object {
        val groupedCategories: List<SavingsCategory> = entries.filter { !it.separateBalance }
        val separateCategories: List<SavingsCategory> = entries.filter { it.separateBalance }

        fun fromRaw(raw: String?): SavingsCategory =
            entries.firstOrNull { it.name == raw } ?: ROHMAN
    }
}

enum class TransactionType(val label: String, val sign: String) {
    IN("Setoran Masuk", "+"),
    OUT("Penarikan Keluar", "-");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name == raw } ?: IN
    }
}

@Keep
@IgnoreExtraProperties
data class SavingsTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = SavingsCategory.ROHMAN.name,
    val type: String = TransactionType.IN.name,
    val amount: Long = 0L,
    val note: String = "",
    val transactionDateMillis: Long = System.currentTimeMillis(),
    val transferGroupId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val categoryEnum: SavingsCategory
        get() = SavingsCategory.fromRaw(category)

    val typeEnum: TransactionType
        get() = TransactionType.fromRaw(type)

    val signedAmount: Long
        get() = if (typeEnum == TransactionType.IN) amount else -amount

    val effectiveSortMillis: Long
        get() = if (transactionDateMillis > 0L) transactionDateMillis
        else (createdAt?.toDate()?.time ?: 0L)
}

data class CategorySummary(
    val category: SavingsCategory,
    val balance: Long,
    val totalIn: Long,
    val totalOut: Long,
    val transactionCount: Int,
)

data class SavingsSummary(
    val groupedTotal: Long = 0L,
    val groupedTotalIn: Long = 0L,
    val groupedTotalOut: Long = 0L,
    val separateOutsideAtmBalance: Long = 0L,
    val separateOutsideAtmIn: Long = 0L,
    val separateOutsideAtmOut: Long = 0L,
    val combinedReferenceTotal: Long = 0L,
    val categorySummaries: Map<SavingsCategory, CategorySummary> = SavingsCategory.entries.associateWith {
        CategorySummary(it, 0L, 0L, 0L, 0)
    },
    val totalTransactions: Int = 0,
) {
    companion object {
        fun fromTransactions(transactions: List<SavingsTransaction>): SavingsSummary {
            val summaries = SavingsCategory.entries.associateWith { category ->
                val catTx = transactions.filter { it.categoryEnum == category }
                val totalIn = catTx.filter { it.typeEnum == TransactionType.IN }.sumOf { it.amount }
                val totalOut = catTx.filter { it.typeEnum == TransactionType.OUT }.sumOf { it.amount }
                CategorySummary(
                    category = category,
                    balance = totalIn - totalOut,
                    totalIn = totalIn,
                    totalOut = totalOut,
                    transactionCount = catTx.size,
                )
            }

            val grouped = SavingsCategory.groupedCategories.mapNotNull { summaries[it] }
            val outsideAtm = summaries[SavingsCategory.LUAR_ATM]
                ?: CategorySummary(SavingsCategory.LUAR_ATM, 0L, 0L, 0L, 0)

            val groupedTotal = grouped.sumOf { it.balance }
            return SavingsSummary(
                groupedTotal = groupedTotal,
                groupedTotalIn = grouped.sumOf { it.totalIn },
                groupedTotalOut = grouped.sumOf { it.totalOut },
                separateOutsideAtmBalance = outsideAtm.balance,
                separateOutsideAtmIn = outsideAtm.totalIn,
                separateOutsideAtmOut = outsideAtm.totalOut,
                combinedReferenceTotal = groupedTotal + outsideAtm.balance,
                categorySummaries = summaries,
                totalTransactions = transactions.size,
            )
        }
    }
}

object LedgerFormatters {
    private val idLocale = Locale.forLanguageTag("id-ID")
    private val rupiahFormatter = NumberFormat.getNumberInstance(idLocale).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }
    private val fullDateFormat = SimpleDateFormat("dd MMM yyyy", idLocale)
    private val dayHeaderFormat = SimpleDateFormat("EEEE, dd MMMM yyyy", idLocale)
    private val shortTimeFormat = SimpleDateFormat("HH:mm", idLocale)

    fun formatRupiah(amount: Long, showPlusSign: Boolean = false): String {
        val absFormatted = rupiahFormatter.format(kotlin.math.abs(amount))
        return when {
            amount < 0L -> "- Rp $absFormatted"
            showPlusSign && amount > 0L -> "+ Rp $absFormatted"
            else -> "Rp $absFormatted"
        }
    }

    fun formatNumberDots(digitsOnly: String): String {
        val parsed = digitsOnly.filter { it.isDigit() }.toLongOrNull() ?: return ""
        return rupiahFormatter.format(parsed)
    }

    fun parseAmountDigits(input: String): Long? {
        val digits = input.filter { it.isDigit() }
        if (digits.isEmpty()) return null
        return digits.toLongOrNull()
    }

    fun formatShortDate(millis: Long): String = fullDateFormat.format(Date(millis))

    fun formatDayHeader(millis: Long): String = dayHeaderFormat.format(Date(millis))

    fun formatTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return ""
        return shortTimeFormat.format(date)
    }
}
