package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.remote.ExternalIntegrationsService
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.model.NotificationType
import com.example.domain.model.ServiceBooking
import com.example.domain.model.ServiceStatus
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class ServiceRepository(
    private val db: FirebaseFirestore,
    private val customerRepository: CustomerRepository,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        CustomerRepository(context)
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing service bookings.")

    fun generateBookingCode(): String {
        val datePart = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val suffix = Random.nextInt(100, 999)
        return "SRV-$datePart-$suffix"
    }

    fun observeUserBookings(userId: String): Flow<List<ServiceBooking>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Service UID mismatch" }
        val path = "serviceBookings"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ServiceBooking::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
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

    suspend fun createBooking(
        customerName: String,
        customerPhone: String,
        customerEmail: String,
        serviceCategory: String,
        purifierModel: String,
        preferredDate: String,
        address: String,
        latitude: Double,
        longitude: Double,
        notes: String
    ): Result<ServiceBooking> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val code = generateBookingCode()
        val path = "serviceBookings/$code"
        return try {
            require(customerName.isNotBlank()) { "Customer name is required" }
            require(customerPhone.trim().length >= 6) { "Phone number is required" }
            require(preferredDate.trim().length >= 4) { "Preferred service date is required" }
            require(address.trim().length >= 4) { "Service address is required" }

            val booking = ServiceBooking(
                id = code,
                userId = uid,
                bookingCode = code,
                customerName = customerName.trim(),
                customerPhone = customerPhone.trim(),
                customerEmail = customerEmail.trim(),
                serviceCategory = serviceCategory.trim(),
                purifierModel = purifierModel.trim(),
                preferredDate = preferredDate.trim(),
                address = address.trim(),
                latitude = latitude,
                longitude = longitude,
                notes = notes.trim(),
                status = ServiceStatus.REQUESTED.name
            )

            db.collection("serviceBookings").document(code)
                .set(booking.toCreateMap())
                .await()

            ExternalIntegrationsService.sendEmailNotification(
                toEmail = customerEmail,
                toName = customerName,
                subject = "AquaPure Service Booking #$code",
                message = "Service '$serviceCategory' scheduled for $preferredDate at $address.",
                referenceId = code
            )
            ExternalIntegrationsService.sendSmsNotification(
                phoneNumber = customerPhone,
                message = "AquaPure Service $code confirmed for $preferredDate."
            )

            customerRepository.addNotification(
                userId = uid,
                title = "Service Booked • $code",
                body = "$serviceCategory scheduled for $preferredDate",
                type = NotificationType.SERVICE,
                referenceId = code
            )

            Result.success(booking)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelBooking(bookingCode: String): Result<Unit> {
        val path = "serviceBookings/$bookingCode"
        return try {
            db.collection("serviceBookings").document(bookingCode)
                .update(
                    mapOf(
                        "status" to ServiceStatus.CANCELLED.name,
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
}
