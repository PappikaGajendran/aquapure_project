package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.remote.ExternalIntegrationsService
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.model.CartItem
import com.example.domain.model.NotificationType
import com.example.domain.model.OrderLineItem
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.OrderType
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PaymentStatus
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

class OrderRepository(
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
            ?: throw IllegalStateException("User must be signed in with Google before accessing orders.")

    fun generateOrderId(): String {
        val datePart = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val suffix = Random.nextInt(1000, 9999)
        return "AQP-$datePart-$suffix"
    }

    fun observeUserOrders(userId: String): Flow<List<OrderRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Order UID mismatch" }
        val path = "orders"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        OrderRecord::class.java,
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

    suspend fun placeOrder(
        orderNumber: String,
        orderType: OrderType,
        customerName: String,
        customerEmail: String,
        customerPhone: String,
        deliveryAddress: String,
        latitude: Double,
        longitude: Double,
        cartItems: List<CartItem>,
        subtotal: Double,
        discountAmount: Double,
        deliveryFee: Double,
        totalAmount: Double,
        paymentMethod: PaymentMethod,
        paymentStatus: PaymentStatus,
        razorpayPaymentId: String? = null,
        razorpayOrderId: String? = null
    ): Result<OrderRecord> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "orders/$orderNumber"
        return try {
            val cleanOrderNumber = orderNumber.trim()
            val cleanName = customerName.trim()
            val cleanEmail = customerEmail.trim()
            val cleanPhone = customerPhone.trim()
            val cleanAddress = deliveryAddress.trim()

            require(cleanOrderNumber.length in 6..64 && ORDER_ID_REGEX.matches(cleanOrderNumber)) {
                "Invalid order ID format"
            }
            require(cartItems.isNotEmpty()) { "Cart cannot be empty" }
            require(cartItems.size <= 50) { "Maximum 50 unique products allowed per order" }
            require(cartItems.all { it.product.id.isNotBlank() && it.quantity >= 1 && it.unitPrice > 0.0 }) {
                "Cart contains an invalid item quantity or price"
            }
            val computedItemCount = cartItems.sumOf { it.quantity }.toLong()
            require(computedItemCount in 1L..10000L) { "Order item count must be between 1 and 10,000" }
            FormValidators.validateFullName(cleanName)?.let { throw IllegalArgumentException(it) }
            FormValidators.validateEmail(cleanEmail)?.let { throw IllegalArgumentException(it) }
            FormValidators.validatePhone(cleanPhone, required = true)?.let { throw IllegalArgumentException(it) }
            require(cleanPhone.length <= 24) { "Mobile number cannot exceed 24 characters" }
            FormValidators.validateDeliveryAddress(cleanAddress)?.let { throw IllegalArgumentException(it) }
            require(latitude.isFinite() && latitude in -90.0..90.0) { "Invalid delivery latitude" }
            require(longitude.isFinite() && longitude in -180.0..180.0) { "Invalid delivery longitude" }
            require(subtotal > 0.0 && discountAmount in 0.0..subtotal && deliveryFee >= 0.0 && totalAmount >= 0.0) {
                "Invalid order pricing totals"
            }
            require(abs((subtotal - discountAmount + deliveryFee) - totalAmount) <= 0.01) {
                "Order total does not match subtotal, discount, and delivery charges"
            }
            require(orderType != OrderType.CUSTOMER || paymentMethod != PaymentMethod.DEALER_INVOICE) {
                "Dealer Invoice is not available for customer orders"
            }
            require(paymentMethod == PaymentMethod.RAZORPAY_TEST || paymentStatus == PaymentStatus.PENDING) {
                "Non-online orders must start with PENDING payment status"
            }
            require(
                paymentMethod != PaymentMethod.RAZORPAY_TEST ||
                    paymentStatus != PaymentStatus.PAID ||
                    (!razorpayPaymentId.isNullOrBlank() && razorpayPaymentId.trim().length >= 4)
            ) {
                "Missing Razorpay payment ID for paid online order"
            }

            val lineMaps = cartItems.map { item ->
                OrderLineItem(
                    productId = item.product.id,
                    name = item.product.name,
                    sku = item.product.sku,
                    qty = item.quantity.toLong(),
                    unitPrice = item.unitPrice
                ).toMap()
            }

            // Trigger real EmailJS and TextBee SMS integrations (honest status when unconfigured)
            val summaryText = "Order $orderNumber placed for INR ${totalAmount.toInt()}. Status: PLACED."
            val emailResult = ExternalIntegrationsService.sendEmailNotification(
                toEmail = customerEmail,
                toName = customerName,
                subject = "AquaPure Order Confirmation #$orderNumber",
                message = "$summaryText Delivery: $deliveryAddress",
                referenceId = orderNumber
            )
            val smsResult = ExternalIntegrationsService.sendSmsNotification(
                phoneNumber = customerPhone,
                message = "AquaPure: $summaryText"
            )

            val order = OrderRecord(
                id = cleanOrderNumber,
                userId = uid,
                orderNumber = cleanOrderNumber,
                orderType = orderType.name,
                customerName = cleanName,
                customerEmail = cleanEmail,
                customerPhone = cleanPhone,
                deliveryAddress = cleanAddress,
                latitude = latitude,
                longitude = longitude,
                items = lineMaps,
                itemCount = computedItemCount,
                subtotal = subtotal,
                discountAmount = discountAmount,
                deliveryFee = deliveryFee,
                totalAmount = totalAmount,
                paymentMethod = paymentMethod.name,
                paymentStatus = paymentStatus.name,
                razorpayPaymentId = razorpayPaymentId?.trim()?.takeIf { it.isNotBlank() },
                razorpayOrderId = razorpayOrderId?.trim()?.takeIf { it.isNotBlank() },
                orderStatus = OrderStatus.PLACED.name,
                emailStatus = emailResult.statusLabel,
                smsStatus = smsResult.statusLabel
            )

            db.collection("orders").document(cleanOrderNumber)
                .set(order.toCreateMap())
                .await()

            // Notification failure must not turn a saved order into a failed order (prevents duplicate retries)
            customerRepository.addNotification(
                userId = uid,
                title = "Order Placed (Pending) • $cleanOrderNumber",
                body = "$computedItemCount item(s) • ₹${totalAmount.toInt()} • ${paymentStatus.name}",
                type = if (paymentStatus == PaymentStatus.PAID) NotificationType.PAYMENT else NotificationType.ORDER,
                referenceId = cleanOrderNumber
            )

            Result.success(order)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelOrder(orderNumber: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanOrderNumber = orderNumber.trim()
        val path = "orders/$cleanOrderNumber"
        return try {
            require(cleanOrderNumber.isNotBlank() && ORDER_ID_REGEX.matches(cleanOrderNumber)) {
                "Invalid order ID"
            }
            db.collection("orders").document(cleanOrderNumber)
                .update(
                    mapOf(
                        "orderStatus" to OrderStatus.CANCELLED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            customerRepository.addNotification(
                userId = uid,
                title = "Order Cancelled • $cleanOrderNumber",
                body = "Your order $cleanOrderNumber has been cancelled.",
                type = NotificationType.ORDER,
                referenceId = cleanOrderNumber
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private companion object {
        val ORDER_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
    }
}
