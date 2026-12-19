package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.round

enum class OrderType {
    CUSTOMER,
    DEALER;

    companion object {
        fun fromRaw(raw: String?): OrderType = entries.firstOrNull { it.name == raw } ?: CUSTOMER
    }
}

enum class PaymentMethod(val label: String) {
    RAZORPAY_TEST("Razorpay (Test Mode)"),
    CASH_ON_DELIVERY("Cash on Delivery"),
    DEALER_INVOICE("Dealer Net-15 Invoice");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH_ON_DELIVERY
    }
}

enum class PaymentStatus {
    PENDING,
    PAID,
    FAILED;

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class OrderStatus(val label: String) {
    PLACED("Pending"),
    CONFIRMED("Confirmed"),
    PACKED("Packed"),
    SHIPPED("Shipped"),
    DELIVERED("Delivered"),
    CANCELLED("Cancelled"),
    REJECTED("Rejected");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name == raw } ?: PLACED
    }
}

data class CartPricingSummary(
    val itemCount: Int,
    val subtotal: Double,
    val discountAmount: Double,
    val deliveryFee: Double,
    val totalAmount: Double
)

object OrderPricingCalculator {
    const val FREE_DELIVERY_THRESHOLD = 2000.0
    const val STANDARD_DELIVERY_FEE = 99.0
    const val INSTANT_DISCOUNT_THRESHOLD = 15000.0
    const val INSTANT_DISCOUNT_AMOUNT = 500.0

    private fun round2(value: Double): Double = round(value * 100.0) / 100.0

    fun calculate(items: List<CartItem>, orderType: OrderType = OrderType.CUSTOMER): CartPricingSummary {
        val subtotal = round2(items.sumOf { it.lineTotal })
        val itemCount = items.sumOf { it.quantity }
        val discount = if (orderType == OrderType.CUSTOMER && subtotal >= INSTANT_DISCOUNT_THRESHOLD) {
            INSTANT_DISCOUNT_AMOUNT
        } else {
            0.0
        }
        val deliveryFee = if (subtotal <= 0.0 || subtotal >= FREE_DELIVERY_THRESHOLD || orderType == OrderType.DEALER) {
            0.0
        } else {
            STANDARD_DELIVERY_FEE
        }
        val total = round2((subtotal - discount + deliveryFee).coerceAtLeast(0.0))
        return CartPricingSummary(
            itemCount = itemCount,
            subtotal = subtotal,
            discountAmount = discount,
            deliveryFee = deliveryFee,
            totalAmount = total
        )
    }

    fun trackingStepIndex(status: OrderStatus): Int = when (status) {
        OrderStatus.PLACED -> 0
        OrderStatus.CONFIRMED -> 1
        OrderStatus.PACKED, OrderStatus.SHIPPED -> 2
        OrderStatus.DELIVERED -> 3
        OrderStatus.CANCELLED, OrderStatus.REJECTED -> -1
    }
}

enum class ServiceStatus(val label: String) {
    REQUESTED("Requested"),
    ASSIGNED("Technician Assigned"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): ServiceStatus =
            entries.firstOrNull { it.name == raw } ?: REQUESTED
    }
}

data class OrderLineItem(
    val productId: String = "",
    val name: String = "",
    val sku: String = "",
    val qty: Long = 1L,
    val unitPrice: Double = 0.0
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "name" to name,
        "sku" to sku,
        "qty" to qty,
        "unitPrice" to unitPrice
    )

    companion object {
        fun fromMap(map: Map<String, Any?>): OrderLineItem = OrderLineItem(
            productId = map["productId"] as? String ?: "",
            name = map["name"] as? String ?: "",
            sku = map["sku"] as? String ?: "",
            qty = (map["qty"] as? Number)?.toLong() ?: 1L,
            unitPrice = (map["unitPrice"] as? Number)?.toDouble() ?: 0.0
        )
    }
}

@Keep
@IgnoreExtraProperties
data class OrderRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderNumber: String = "",
    val orderType: String = OrderType.CUSTOMER.name,
    val customerName: String = "",
    val customerEmail: String = "",
    val customerPhone: String = "",
    val deliveryAddress: String = "",
    val latitude: Double = 19.0760,
    val longitude: Double = 72.8777,
    val items: List<Map<String, Any?>> = emptyList(),
    val itemCount: Long = 0L,
    val subtotal: Double = 0.0,
    val discountAmount: Double = 0.0,
    val deliveryFee: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paymentMethod: String = PaymentMethod.CASH_ON_DELIVERY.name,
    val paymentStatus: String = PaymentStatus.PENDING.name,
    val razorpayPaymentId: String? = null,
    val razorpayOrderId: String? = null,
    val orderStatus: String = OrderStatus.PLACED.name,
    val emailStatus: String = "Not Configured",
    val smsStatus: String = "Not Configured",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val lineItems: List<OrderLineItem>
        get() = items.map { OrderLineItem.fromMap(it) }

    val orderStatusEnum: OrderStatus
        get() = OrderStatus.fromRaw(orderStatus)

    val paymentStatusEnum: PaymentStatus
        get() = PaymentStatus.fromRaw(paymentStatus)

    val paymentMethodEnum: PaymentMethod
        get() = PaymentMethod.fromRaw(paymentMethod)

    val orderTypeEnum: OrderType
        get() = OrderType.fromRaw(orderType)

    fun toCreateMap(): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to userId,
            "orderNumber" to orderNumber.trim().take(64),
            "orderType" to orderType,
            "customerName" to customerName.trim().take(100),
            "customerEmail" to customerEmail.trim().take(160),
            "customerPhone" to customerPhone.trim().take(24),
            "deliveryAddress" to deliveryAddress.trim().take(400),
            "latitude" to latitude,
            "longitude" to longitude,
            "items" to items,
            "itemCount" to itemCount,
            "subtotal" to subtotal,
            "discountAmount" to discountAmount,
            "deliveryFee" to deliveryFee,
            "totalAmount" to totalAmount,
            "paymentMethod" to paymentMethod,
            "paymentStatus" to paymentStatus,
            "razorpayPaymentId" to razorpayPaymentId?.takeIf { it.isNotBlank() }?.take(128),
            "razorpayOrderId" to razorpayOrderId?.takeIf { it.isNotBlank() }?.take(128),
            "orderStatus" to OrderStatus.PLACED.name,
            "emailStatus" to emailStatus.take(160),
            "smsStatus" to smsStatus.take(160),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class ServiceBooking(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookingCode: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerEmail: String = "",
    val serviceCategory: String = "",
    val purifierModel: String = "",
    val preferredDate: String = "",
    val address: String = "",
    val latitude: Double = 19.0760,
    val longitude: Double = 72.8777,
    val notes: String = "",
    val status: String = ServiceStatus.REQUESTED.name,
    val technicianName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: ServiceStatus
        get() = ServiceStatus.fromRaw(status)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "bookingCode" to bookingCode.take(64),
        "customerName" to customerName.take(100),
        "customerPhone" to customerPhone.take(24),
        "customerEmail" to customerEmail.take(160),
        "serviceCategory" to serviceCategory.take(80),
        "purifierModel" to purifierModel.take(120),
        "preferredDate" to preferredDate.take(40),
        "address" to address.take(300),
        "latitude" to latitude,
        "longitude" to longitude,
        "notes" to notes.take(500),
        "status" to ServiceStatus.REQUESTED.name,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CustomerCartEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val sku: String = "",
    val category: String = "",
    val imageKey: String = "ic_prod_ro_wall",
    val imageUrl: String? = null,
    val unitPrice: Double = 0.0,
    val quantity: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to userId,
            "productId" to productId,
            "productName" to productName.take(140),
            "sku" to sku.take(40),
            "category" to category.take(60),
            "imageKey" to imageKey.take(80),
            "imageUrl" to imageUrl?.takeIf { it.isNotBlank() }?.take(600),
            "unitPrice" to unitPrice,
            "quantity" to quantity.coerceIn(1L, 500L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }

    fun toUpdateMap(): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "productName" to productName.take(140),
            "sku" to sku.take(40),
            "category" to category.take(60),
            "imageKey" to imageKey.take(80),
            "imageUrl" to imageUrl?.takeIf { it.isNotBlank() }?.take(600),
            "unitPrice" to unitPrice,
            "quantity" to quantity.coerceIn(1L, 500L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

