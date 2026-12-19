package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class DealerStatus {
    NONE,
    PENDING,
    APPROVED,
    REJECTED;

    companion object {
        fun fromRaw(raw: String?): DealerStatus =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class DealerSubmissionOutcome {
    CREATED,
    UPDATED,
    ALREADY_PENDING,
    ALREADY_APPROVED,
    ALREADY_REJECTED
}

enum class AuthEntryMode {
    CUSTOMER,
    DEALER_LOGIN,
    DEALER_REGISTER
}

data class PendingDealerRegistration(
    val businessName: String,
    val ownerName: String,
    val phone: String,
    val gstNumber: String,
    val city: String,
    val address: String
)

enum class NotificationType {
    ORDER,
    PAYMENT,
    DELIVERY,
    SERVICE,
    DEALER;

    companion object {
        fun fromRaw(raw: String?): NotificationType =
            entries.firstOrNull { it.name == raw } ?: ORDER
    }
}

@Keep
@IgnoreExtraProperties
data class CustomerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val photoUrl: String? = null,
    val referralCode: String = "",
    val referredBy: String? = null,
    val referralCredits: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "userId" to userId,
            "fullName" to fullName.take(100),
            "email" to email.take(160),
            "phone" to phone.take(24),
            "photoUrl" to photoUrl?.takeIf { it.isNotBlank() }?.take(600),
            "referralCode" to referralCode.take(24),
            "referredBy" to referredBy?.takeIf { it.isNotBlank() }?.take(24),
            "referralCredits" to referralCredits,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class CustomerAddress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "Home",
    val recipientName: String = "",
    val phone: String = "",
    val addressLine: String = "",
    val city: String = "",
    val pincode: String = "",
    val latitude: Double = 19.0760,
    val longitude: Double = 72.8777,
    val defaultAddress: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun formattedAddress(): String =
        listOf(addressLine, city, pincode).filter { it.isNotBlank() }.joinToString(", ")

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "label" to label.take(40),
        "recipientName" to recipientName.take(100),
        "phone" to phone.take(24),
        "addressLine" to addressLine.take(300),
        "city" to city.take(80),
        "pincode" to pincode.take(16),
        "latitude" to latitude,
        "longitude" to longitude,
        "defaultAddress" to defaultAddress,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class DealerApplication(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "DEALER",
    val businessName: String = "",
    val ownerName: String = "",
    val email: String = "",
    val phone: String = "",
    val gstNumber: String = "",
    val city: String = "",
    val address: String = "",
    val status: String = DealerStatus.PENDING.name,
    val adminNotes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val dealerStatus: DealerStatus
        get() = DealerStatus.fromRaw(status)

    val isApprovedDealer: Boolean
        get() = dealerStatus == DealerStatus.APPROVED && (role.isBlank() || role == "DEALER")

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "role" to "DEALER",
        "businessName" to businessName.trim().take(140),
        "ownerName" to ownerName.trim().take(100),
        "email" to email.trim().take(160),
        "phone" to phone.trim().take(24),
        "gstNumber" to gstNumber.trim().uppercase().take(32),
        "city" to city.trim().take(80),
        "address" to address.trim().take(300),
        "status" to DealerStatus.PENDING.name,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class DealerCartEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val sku: String = "",
    val category: String = "",
    val imageKey: String = "ic_prod_ro_wall",
    val imageUrl: String? = null,
    val wholesalePrice: Double = 0.0,
    val minBulkQty: Long = 5L,
    val bulkTierQty: Long = 15L,
    val bulkTierDiscountPercent: Double = 8.0,
    val quantity: Long = 5L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveUnitPrice(qty: Int = quantity.toInt()): Double {
        return if (qty >= bulkTierQty) {
            wholesalePrice * (1.0 - bulkTierDiscountPercent / 100.0)
        } else {
            wholesalePrice
        }
    }

    fun toCreateMap(): Map<String, Any> {
        val safeMin = minBulkQty.coerceIn(1L, 500L)
        val safeTier = bulkTierQty.coerceIn(safeMin, 1000L)
        val base = mutableMapOf<String, Any?>(
            "userId" to userId,
            "productId" to productId,
            "productName" to productName.take(140),
            "sku" to sku.take(40),
            "category" to category.take(60),
            "imageKey" to imageKey.take(80),
            "imageUrl" to imageUrl?.takeIf { it.isNotBlank() }?.take(600),
            "wholesalePrice" to wholesalePrice,
            "minBulkQty" to safeMin,
            "bulkTierQty" to safeTier,
            "bulkTierDiscountPercent" to bulkTierDiscountPercent.coerceIn(0.0, 50.0),
            "quantity" to quantity.coerceIn(safeMin, 2000L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }

    fun toUpdateMap(): Map<String, Any> {
        val safeMin = minBulkQty.coerceIn(1L, 500L)
        val safeTier = bulkTierQty.coerceIn(safeMin, 1000L)
        val base = mutableMapOf<String, Any?>(
            "productName" to productName.take(140),
            "sku" to sku.take(40),
            "category" to category.take(60),
            "imageKey" to imageKey.take(80),
            "imageUrl" to imageUrl?.takeIf { it.isNotBlank() }?.take(600),
            "wholesalePrice" to wholesalePrice,
            "minBulkQty" to safeMin,
            "bulkTierQty" to safeTier,
            "bulkTierDiscountPercent" to bulkTierDiscountPercent.coerceIn(0.0, 50.0),
            "quantity" to quantity.coerceIn(safeMin, 2000L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class CustomerNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val type: String = NotificationType.ORDER.name,
    val referenceId: String = "",
    val readFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val notificationType: NotificationType
        get() = NotificationType.fromRaw(type)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "title" to title.take(140),
        "body" to body.take(500),
        "type" to type,
        "referenceId" to referenceId.take(128),
        "readFlag" to readFlag,
        "createdAt" to FieldValue.serverTimestamp()
    )
}
