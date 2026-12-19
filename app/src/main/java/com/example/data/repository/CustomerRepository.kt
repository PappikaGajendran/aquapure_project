package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.model.CustomerAddress
import com.example.domain.model.CustomerCartEntry
import com.example.domain.model.CustomerNotification
import com.example.domain.model.CustomerProfile
import com.example.domain.model.NotificationType
import com.example.domain.validation.FormValidators
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CustomerRepository(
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
            ?: throw IllegalStateException("User must be signed in with Google before accessing profile.")

    suspend fun ensureCustomerProfile(): Result<CustomerProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "customers/$uid"
        return try {
            val docRef = db.collection("customers").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(
                    CustomerProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existing != null) return Result.success(existing)
            }
            val user = auth.currentUser!!
            val codeSuffix = uid.take(6).uppercase()
            val profile = CustomerProfile(
                id = uid,
                userId = uid,
                fullName = user.displayName?.takeIf { it.isNotBlank() } ?: "AquaPure Member",
                email = user.email?.takeIf { it.isNotBlank() } ?: "member@aquapure.app",
                phone = user.phoneNumber.orEmpty(),
                photoUrl = user.photoUrl?.toString(),
                referralCode = "AQUA$codeSuffix",
                referralCredits = 0L
            )
            docRef.set(profile.toCreateMap()).await()
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeProfile(userId: String): Flow<CustomerProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Profile mismatch" }
        val path = "customers/$uid"
        emitAll(
            db.collection("customers").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            CustomerProfile::class.java,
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

    suspend fun updateProfile(fullName: String, phone: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "customers/$uid"
        return try {
            require(fullName.isNotBlank()) { "Name cannot be empty" }
            val docRef = db.collection("customers").document(uid)
            docRef.update(
                mapOf(
                    "fullName" to fullName.trim().take(100),
                    "phone" to phone.trim().take(24),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAddresses(userId: String): Flow<List<CustomerAddress>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Address mismatch" }
        val path = "customers/$uid/addresses"
        emitAll(
            db.collection("customers").document(uid).collection("addresses")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CustomerAddress::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.defaultAddress }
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

    suspend fun saveAddress(address: CustomerAddress): Result<CustomerAddress> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val addrId = address.id.ifBlank { "addr_${UUID.randomUUID().toString().take(8)}" }
        val path = "customers/$uid/addresses/$addrId"
        return try {
            val cleanLabel = address.label.trim().ifBlank { "Home" }
            val cleanRecipient = address.recipientName.trim()
            val cleanPhone = address.phone.trim()
            val cleanLine = address.addressLine.trim()
            val cleanCity = address.city.trim()
            val cleanPin = address.pincode.trim()
            require(cleanLabel.length in 1..40) { "Address label must be between 1 and 40 characters" }
            FormValidators.validateFullName(cleanRecipient)?.let { throw IllegalArgumentException(it) }
            FormValidators.validatePhone(cleanPhone, required = true)?.let { throw IllegalArgumentException(it) }
            require(cleanPhone.length <= 24) { "Mobile number cannot exceed 24 characters" }
            FormValidators.validateAddress(cleanLine, cleanCity, cleanPin)?.let { throw IllegalArgumentException(it) }
            require(address.latitude.isFinite() && address.latitude in -90.0..90.0) { "Invalid latitude" }
            require(address.longitude.isFinite() && address.longitude in -180.0..180.0) { "Invalid longitude" }
            val clean = address.copy(
                id = addrId,
                userId = uid,
                label = cleanLabel,
                recipientName = cleanRecipient,
                phone = cleanPhone,
                addressLine = cleanLine,
                city = cleanCity,
                pincode = cleanPin
            )
            db.collection("customers").document(uid)
                .collection("addresses").document(addrId)
                .set(clean.toCreateMap())
                .await()
            Result.success(clean)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAddress(addressId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "customers/$uid/addresses/$addressId"
        return try {
            db.collection("customers").document(uid)
                .collection("addresses").document(addressId)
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

    fun observeNotifications(userId: String): Flow<List<CustomerNotification>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Notification mismatch" }
        val path = "customers/$uid/notifications"
        emitAll(
            db.collection("customers").document(uid).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CustomerNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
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

    suspend fun addNotification(
        userId: String,
        title: String,
        body: String,
        type: NotificationType,
        referenceId: String
    ): Result<Unit> {
        val notifId = "ntf_${UUID.randomUUID().toString().take(10)}"
        val path = "customers/$userId/notifications/$notifId"
        return try {
            val payload = CustomerNotification(
                id = notifId,
                userId = userId,
                title = title,
                body = body,
                type = type.name,
                referenceId = referenceId,
                readFlag = false
            ).toCreateMap()
            db.collection("customers").document(userId)
                .collection("notifications").document(notifId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "customers/$uid/notifications/$notificationId"
        return try {
            db.collection("customers").document(uid)
                .collection("notifications").document(notificationId)
                .update("readFlag", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeCart(userId: String): Flow<List<CustomerCartEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cart UID mismatch" }
        val path = "customers/$uid/cart"
        emitAll(
            db.collection("customers").document(uid).collection("cart")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CustomerCartEntry::class.java,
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

    suspend fun upsertCartItem(entry: CustomerCartEntry): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val prodId = entry.productId.trim()
        val path = "customers/$uid/cart/$prodId"
        return try {
            require(prodId.isNotBlank()) { "Product ID is required" }
            require(entry.quantity in 1L..500L) { "Quantity must be between 1 and 500" }
            require(entry.unitPrice > 0.0) { "Unit price must be positive" }
            val clean = entry.copy(id = prodId, userId = uid, productId = prodId)
            val docRef = db.collection("customers").document(uid)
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

    suspend fun removeCartItem(productId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "customers/$uid/cart/$productId"
        return try {
            db.collection("customers").document(uid)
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

    suspend fun clearCart(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "customers/$uid/cart"
        return try {
            val snap = db.collection("customers").document(uid)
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
