package com.example.data

import android.content.Context
import com.example.R
import com.example.model.SavingsCategory
import com.example.model.SavingsTransaction
import com.example.model.TransactionType
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SavingsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Silakan masuk dengan Google terlebih dahulu.")

    private fun transactionsCollection(uid: String) =
        db.collection("users").document(uid).collection("transactions")

    fun observeTransactions(userId: String): Flow<List<SavingsTransaction>> = flow {
        require(userId.isNotBlank()) { "User ID kosong" }
        val path = "users/$userId/transactions"
        emitAll(
            transactionsCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavingsTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(
                        compareByDescending<SavingsTransaction> { it.effectiveSortMillis }
                            .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addTransaction(
        expectedUserId: String,
        category: SavingsCategory,
        type: TransactionType,
        amount: Long,
        note: String,
        transactionDateMillis: Long,
    ): Result<Unit> {
        var docPath = "users/$expectedUserId/transactions"
        return try {
            val uid = requireUserId()
            check(uid == expectedUserId) { "Akun pengguna berubah; silakan muat ulang." }
            validateTransactionInput(amount, note, transactionDateMillis)

            val docRef = transactionsCollection(uid).document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "category" to category.name,
                "type" to type.name,
                "amount" to amount,
                "note" to note.trim(),
                "transactionDateMillis" to transactionDateMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addTransfer(
        expectedUserId: String,
        fromCategory: SavingsCategory,
        toCategory: SavingsCategory,
        amount: Long,
        note: String,
        transactionDateMillis: Long,
    ): Result<Unit> {
        var batchPath = "users/$expectedUserId/transactions"
        return try {
            val uid = requireUserId()
            check(uid == expectedUserId) { "Akun pengguna berubah; silakan muat ulang." }
            require(fromCategory != toCategory) { "Kategori asal dan tujuan tidak boleh sama." }
            validateTransactionInput(amount, note, transactionDateMillis)

            val groupId = "grp_" + UUID.randomUUID().toString().replace("-", "").take(16)
            val col = transactionsCollection(uid)
            val outRef = col.document()
            val inRef = col.document()
            batchPath = "${outRef.path} & ${inRef.path}"

            val cleanNote = note.trim()
            val outNote = if (cleanNote.isNotEmpty()) {
                "Pindah ke ${toCategory.shortName}: $cleanNote".take(MAX_NOTE_LENGTH)
            } else {
                "Pindah saldo ke ${toCategory.shortName}"
            }
            val inNote = if (cleanNote.isNotEmpty()) {
                "Dari ${fromCategory.shortName}: $cleanNote".take(MAX_NOTE_LENGTH)
            } else {
                "Terima saldo dari ${fromCategory.shortName}"
            }

            val batch = db.batch()
            batch.set(
                outRef,
                mapOf(
                    "userId" to uid,
                    "category" to fromCategory.name,
                    "type" to TransactionType.OUT.name,
                    "amount" to amount,
                    "note" to outNote,
                    "transactionDateMillis" to transactionDateMillis,
                    "transferGroupId" to groupId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                inRef,
                mapOf(
                    "userId" to uid,
                    "category" to toCategory.name,
                    "type" to TransactionType.IN.name,
                    "amount" to amount,
                    "note" to inNote,
                    "transactionDateMillis" to transactionDateMillis,
                    "transferGroupId" to groupId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, batchPath)
            Result.failure(e)
        }
    }

    suspend fun updateTransaction(
        expectedUserId: String,
        transactionId: String,
        category: SavingsCategory,
        type: TransactionType,
        amount: Long,
        note: String,
        transactionDateMillis: Long,
    ): Result<Unit> {
        var docPath = "users/$expectedUserId/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            check(uid == expectedUserId) { "Akun pengguna berubah; silakan muat ulang." }
            require(transactionId.isNotBlank()) { "ID transaksi kosong." }
            validateTransactionInput(amount, note, transactionDateMillis)

            val docRef = transactionsCollection(uid).document(transactionId)
            docPath = docRef.path

            docRef.update(
                mapOf(
                    "category" to category.name,
                    "type" to type.name,
                    "amount" to amount,
                    "note" to note.trim(),
                    "transactionDateMillis" to transactionDateMillis,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(
        expectedUserId: String,
        transactionId: String,
    ): Result<Unit> {
        var docPath = "users/$expectedUserId/transactions/$transactionId"
        return try {
            val uid = requireUserId()
            check(uid == expectedUserId) { "Akun pengguna berubah; silakan muat ulang." }
            require(transactionId.isNotBlank()) { "ID transaksi kosong." }

            val docRef = transactionsCollection(uid).document(transactionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun validateTransactionInput(
        amount: Long,
        note: String,
        transactionDateMillis: Long,
    ) {
        require(amount in 1L..MAX_AMOUNT) {
            "Nominal harus di antara Rp 1 hingga Rp 100.000.000.000."
        }
        require(note.trim().length <= MAX_NOTE_LENGTH) {
            "Catatan maksimal $MAX_NOTE_LENGTH karakter."
        }
        require(transactionDateMillis in MIN_DATE_MILLIS..MAX_DATE_MILLIS) {
            "Tanggal transaksi tidak valid."
        }
    }

    companion object {
        const val MAX_AMOUNT = 100_000_000_000L
        const val MAX_NOTE_LENGTH = 200
        const val MIN_DATE_MILLIS = 946_684_800_000L // 2000-01-01
        const val MAX_DATE_MILLIS = 4_102_444_800_000L // 2100-01-01
    }
}
