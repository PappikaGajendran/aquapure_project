package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ProductCategory(val displayName: String, val shortLabel: String) {
    WATER_PURIFIERS("Water Purifiers", "Purifiers"),
    WATER_DISPENSERS("Water Dispensers", "Dispensers"),
    WATER_PUMPS("Water Pumps", "Pumps"),
    WATER_FILTERS("Water Filters", "Filters"),
    RO_MEMBRANES("RO Membranes", "Membranes"),
    FILTER_CARTRIDGES("Filter Cartridges", "Cartridges"),
    SPARE_PARTS("Spare Parts", "Spares"),
    ACCESSORIES("Accessories", "Accessories");

    companion object {
        fun fromDisplayName(name: String): ProductCategory =
            entries.firstOrNull { it.displayName.equals(name, ignoreCase = true) } ?: WATER_PURIFIERS
    }
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val name: String = "",
    val sku: String = "",
    val description: String = "",
    val category: String = ProductCategory.WATER_PURIFIERS.displayName,
    val customerPrice: Double = 0.0,
    val stockQuantity: Long = 0L,
    val rating: Double = 4.5,
    val reviewCount: Long = 0L,
    val available: Boolean = true,
    val imageKey: String = "ic_prod_ro_wall",
    val imageUrl: String? = null,
    val stages: String = "",
    val capacity: String = "",
    val warrantyMonths: Long = 12L,
    val featured: Boolean = false,
    val bestSeller: Boolean = false,
    val recentlyAdded: Boolean = false,
    val recommended: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: ProductCategory
        get() = ProductCategory.fromDisplayName(category)

    val inStock: Boolean
        get() = available && stockQuantity > 0L

    fun toCreateMap(): Map<String, Any> {
        val base = mutableMapOf<String, Any?>(
            "name" to name.take(140),
            "sku" to sku.take(40),
            "description" to description.take(2000),
            "category" to category,
            "customerPrice" to customerPrice,
            "stockQuantity" to stockQuantity,
            "rating" to rating.coerceIn(0.0, 5.0),
            "reviewCount" to reviewCount,
            "available" to available,
            "imageKey" to imageKey.take(80),
            "imageUrl" to imageUrl?.takeIf { it.isNotBlank() }?.take(600),
            "stages" to stages.take(120),
            "capacity" to capacity.take(80),
            "warrantyMonths" to warrantyMonths,
            "featured" to featured,
            "bestSeller" to bestSeller,
            "recentlyAdded" to recentlyAdded,
            "recommended" to recommended,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return base.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class DealerProduct(
    @DocumentId val id: String = "",
    val productId: String = "",
    val sku: String = "",
    val wholesalePrice: Double = 0.0,
    val minBulkQty: Long = 5L,
    val bulkTierQty: Long = 15L,
    val bulkTierDiscountPercent: Double = 8.0,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveUnitPrice(quantity: Int): Double {
        return if (quantity >= bulkTierQty) {
            wholesalePrice * (1.0 - bulkTierDiscountPercent / 100.0)
        } else {
            wholesalePrice
        }
    }

    fun toWriteMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "sku" to sku,
        "wholesalePrice" to wholesalePrice,
        "minBulkQty" to minBulkQty,
        "bulkTierQty" to bulkTierQty,
        "bulkTierDiscountPercent" to bulkTierDiscountPercent,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

data class SeedProductEntry(
    val id: String,
    val product: Product,
    val dealerPricing: DealerProduct
)

data class CartItem(
    val product: Product,
    val quantity: Int,
    val unitPrice: Double,
    val isWholesale: Boolean = false,
    val minOrderQty: Int = 1
) {
    val lineTotal: Double
        get() = unitPrice * quantity
}
