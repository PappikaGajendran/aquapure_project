package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.model.DealerApplication
import com.example.domain.model.DealerCartEntry
import com.example.domain.model.DealerStatus
import com.example.domain.model.DealerSubmissionOutcome
import com.example.domain.validation.FormValidators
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

class DealerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing dealer portal.")

    fun observeDealerApplication(userId: String): Flow<DealerApplication?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Dealer UID mismatch" }
        val path = "dealers/$uid"
        emitAll(
            db.collection("dealers").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            DealerApplication::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun submitDealerApplication(
        businessName: String,
        ownerName: String,
        email: String,
        phone: String,
        gstNumber: String,
        city: String,
        address: String,
        allowUpdateExisting: Boolean = true
    ): Result<DealerSubmissionOutcome> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        val path = "dealers/$uid"
        return try {
            val resolvedEmail = email.trim().ifBlank { user.email.orEmpty().trim() }
            val emailError = FormValidators.validateEmail(resolvedEmail)
            require(emailError == null) {
                emailError ?: "A valid Google account email is required to register as a dealer."
            }

            val validationError = FormValidators.validateDealerRegistration(
                businessName = businessName,
                ownerName = ownerName,
                phone = phone,
                gstNumber = gstNumber,
                city = city,
                address = address
            )
            require(validationError == null) { validationError ?: "Invalid dealer details" }

            val cleanBusiness = businessName.trim()
            val cleanOwner = ownerName.trim()
            val cleanPhone = phone.trim()
            val cleanGst = gstNumber.trim().uppercase()
            val cleanCity = city.trim()
            val cleanAddress = address.trim()

            val docRef = db.collection("dealers").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val status = DealerStatus.fromRaw(existing.getString("status"))
                when {
                    status == DealerStatus.APPROVED -> {
                        Result.success(DealerSubmissionOutcome.ALREADY_APPROVED)
                    }
                    !allowUpdateExisting && status == DealerStatus.PENDING -> {
                        Result.success(DealerSubmissionOutcome.ALREADY_PENDING)
                    }
                    !allowUpdateExisting && status == DealerStatus.REJECTED -> {
                        Result.success(DealerSubmissionOutcome.ALREADY_REJECTED)
                    }
                    else -> {
                        docRef.update(
                            mapOf(
                                "role" to "DEALER",
                                "businessName" to cleanBusiness,
                                "ownerName" to cleanOwner,
                                "email" to resolvedEmail.take(160),
                                "phone" to cleanPhone,
                                "gstNumber" to cleanGst,
                                "city" to cleanCity,
                                "address" to cleanAddress,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        Result.success(DealerSubmissionOutcome.UPDATED)
                    }
                }
            } else {
                val app = DealerApplication(
                    id = uid,
                    userId = uid,
                    role = "DEALER",
                    businessName = cleanBusiness,
                    ownerName = cleanOwner,
                    email = resolvedEmail.take(160),
                    phone = cleanPhone,
                    gstNumber = cleanGst,
                    city = cleanCity,
                    address = cleanAddress,
                    status = DealerStatus.PENDING.name
                )
                docRef.set(app.toCreateMap()).await()
                Result.success(DealerSubmissionOutcome.CREATED)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Only succeeds when signed in as verified Admin email (enforced by Firestore rules).
     */
    suspend fun adminUpdateDealerStatus(
        dealerUserId: String,
        newStatus: DealerStatus,
        notes: String
    ): Result<Unit> {
        val path = "dealers/$dealerUserId"
        return try {
            val user = auth.currentUser ?: error("Sign in required")
            if (!isAdminUser(user)) {
                return Result.failure(SecurityException("Only Admin accounts can approve or reject dealers"))
            }
            db.collection("dealers").document(dealerUserId)
                .update(
                    mapOf(
                        "status" to newStatus.name,
                        "adminNotes" to notes.take(400),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeDealerCart(userId: String): Flow<List<DealerCartEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Dealer cart UID mismatch" }
        val path = "dealers/$uid/cart"
        emitAll(
            db.collection("dealers").document(uid).collection("cart")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        DealerCartEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertDealerCartItem(entry: DealerCartEntry): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val prodId = entry.productId.trim()
        val path = "dealers/$uid/cart/$prodId"
        return try {
            require(prodId.isNotBlank()) { "Product ID is required" }
            require(entry.quantity >= entry.minBulkQty) { "Minimum order quantity is ${entry.minBulkQty}" }
            require(entry.wholesalePrice > 0.0) { "Wholesale price must be positive" }
            val clean = entry.copy(id = prodId, userId = uid, productId = prodId)
            val docRef = db.collection("dealers").document(uid)
                .collection("cart").document(prodId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(clean.toUpdateMap()).await()
            } else {
                docRef.set(clean.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeDealerCartItem(productId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "dealers/$uid/cart/$productId"
        return try {
            db.collection("dealers").document(uid)
                .collection("cart").document(productId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearDealerCart(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "dealers/$uid/cart"
        return try {
            val snap = db.collection("dealers").document(uid)
                .collection("cart")
                .get()
                .await()
            if (!snap.isEmpty) {
                val batch = db.batch()
                snap.documents.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
