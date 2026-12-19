package com.example

import com.example.data.repository.AQUAPURE_ADMIN_EMAIL
import com.example.data.repository.isAdminEmailVerified
import com.example.data.seed.CatalogSeedData
import com.example.domain.model.CartItem
import com.example.domain.model.CustomerCartEntry
import com.example.domain.model.CustomerProfile
import com.example.domain.model.DealerApplication
import com.example.domain.model.DealerCartEntry
import com.example.domain.model.DealerStatus
import com.example.domain.model.DealerSubmissionOutcome
import com.example.domain.model.OrderLineItem
import com.example.domain.model.OrderPricingCalculator
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.OrderType
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PaymentStatus
import com.example.domain.model.ProductCategory
import com.example.domain.validation.FormValidators
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AquaPureUnitTests {

    @Test
    fun registrationLoginAndProfileFormValidationWorks() {
        // Full Name validation
        assertEquals("Full name is required.", FormValidators.validateFullName("   "))
        assertEquals("Name must be at least 2 characters.", FormValidators.validateFullName("A"))
        assertNull(FormValidators.validateFullName("Rohan Verma"))

        // Email validation (registration, login, forgot password)
        assertEquals("Email address is required.", FormValidators.validateEmail(""))
        assertEquals("Enter a valid email address.", FormValidators.validateEmail("bad-email@"))
        assertNull(FormValidators.validateEmail("rohan.verma@aquapure.in"))

        // Password validation
        assertEquals("Password is required.", FormValidators.validatePassword(""))
        assertEquals("Password must be at least 8 characters.", FormValidators.validatePassword("Aqu123"))
        assertEquals(
            "Password must contain at least one letter and one number.",
            FormValidators.validatePassword("onlyletters")
        )
        assertNull(FormValidators.validatePassword("AquaPure2026"))

        // Phone validation
        assertEquals("Mobile number is required.", FormValidators.validatePhone("", required = true))
        assertNull(FormValidators.validatePhone("", required = false))
        assertEquals(
            "Enter a valid 10 to 15 digit mobile number.",
            FormValidators.validatePhone("98765", required = true)
        )
        assertNull(FormValidators.validatePhone("+91 9876543210", required = true))

        // Address validation
        assertNotNull(FormValidators.validateAddress("ab", "Mumbai", "400001"))
        assertNotNull(FormValidators.validateAddress("42 Marine Drive", "M", "400001"))
        assertNull(FormValidators.validateAddress("42 Marine Drive", "Mumbai", "400001"))
    }

    @Test
    fun customerProfileCreateMapMatchesFirestoreSchemaAndRules() {
        val profile = CustomerProfile(
            id = "uid_alice_01",
            userId = "uid_alice_01",
            fullName = "Alice Sharma",
            email = "alice@aquapure.in",
            phone = "9988776655",
            referralCode = "AQUAALICE",
            referralCredits = 0L
        )
        val payload = profile.toCreateMap()
        assertEquals("uid_alice_01", payload["userId"])
        assertEquals("Alice Sharma", payload["fullName"])
        assertEquals("alice@aquapure.in", payload["email"])
        assertEquals("9988776655", payload["phone"])
        assertEquals("AQUAALICE", payload["referralCode"])
        assertEquals(0L, payload["referralCredits"])
        assertTrue(payload.containsKey("createdAt"))
        assertTrue(payload.containsKey("updatedAt"))
        assertFalse("DocumentId must not be written inside Firestore map", payload.containsKey("id"))
    }

    @Test
    fun productCatalogHas56ProductsAcross8CategoriesWithValidPricesAndStock() {
        val products = CatalogSeedData.allProducts
        val dealerPricing = CatalogSeedData.allDealerPricing

        assertTrue("Expected at least 50 products", products.size >= 50)
        assertEquals(56, products.size)

        ProductCategory.entries.forEach { category ->
            val items = products.filter { it.category == category.displayName }
            assertEquals("Expected 7 items in ${category.displayName}", 7, items.size)
        }

        products.forEach { product ->
            assertTrue(product.id.isNotBlank())
            assertTrue(product.name.isNotBlank())
            assertTrue(product.sku.startsWith("AQP-"))
            assertTrue(product.description.length >= 10)
            assertTrue(product.imageKey.startsWith("ic_prod_"))
            assertTrue(product.customerPrice > 0.0)
            assertTrue(product.stockQuantity > 0L)

            val dp = dealerPricing[product.id]
            assertNotNull("Missing dealer pricing for ${product.id}", dp)
            assertTrue(
                "Wholesale price must be lower than customer price for ${product.id}",
                dp!!.wholesalePrice < product.customerPrice
            )
        }
    }

    @Test
    fun productSearchCategoryFilteringAndDetailCartLineTotalsWork() {
        val products = CatalogSeedData.allProducts

        // Search by name
        val glacier = FormValidators.filterCatalogProducts(products, "Glacier")
        assertEquals(1, glacier.size)
        assertEquals("AQP-PUR-001", glacier.first().sku)

        // Search by SKU
        val membraneBySku = FormValidators.filterCatalogProducts(products, "AQP-MEM-001")
        assertEquals(1, membraneBySku.size)
        assertEquals("RO Membranes", membraneBySku.first().category)

        // Filter by category + search query combined
        val alkalineCartridges = FormValidators.filterCatalogProducts(
            products = products,
            query = "Alkaline",
            category = ProductCategory.FILTER_CARTRIDGES
        )
        assertTrue(alkalineCartridges.isNotEmpty())
        assertTrue(alkalineCartridges.all { it.category == ProductCategory.FILTER_CARTRIDGES.displayName })

        // Verify featured and best sellers flags are populated for Home screen
        assertTrue(products.any { it.featured })
        assertTrue(products.any { it.bestSeller })
        assertTrue(products.any { it.recentlyAdded })
        assertTrue(products.any { it.recommended })

        // Cart quantity & price calculation
        val target = glacier.first()
        val item = CartItem(product = target, quantity = 2, unitPrice = target.customerPrice)
        assertEquals(target.customerPrice * 2.0, item.lineTotal, 0.01)
    }

    @Test
    fun orderPricingCalculatorComputesSubtotalDiscountDeliveryAndTotalAccurately() {
        val products = CatalogSeedData.allProducts
        val lowPricedProduct = products.first { it.customerPrice < 2000.0 }
        val midPricedProduct = products.first { it.customerPrice in 2000.0..10000.0 }
        val highPricedProduct = products.first { it.customerPrice >= 15000.0 }

        // 1. Empty cart
        val emptyPricing = OrderPricingCalculator.calculate(emptyList(), OrderType.CUSTOMER)
        assertEquals(0, emptyPricing.itemCount)
        assertEquals(0.0, emptyPricing.subtotal, 0.01)
        assertEquals(0.0, emptyPricing.deliveryFee, 0.01)
        assertEquals(0.0, emptyPricing.totalAmount, 0.01)

        // 2. Cart under ₹2000 charges ₹99 delivery
        val lowCart = listOf(CartItem(lowPricedProduct, quantity = 1, unitPrice = lowPricedProduct.customerPrice))
        val lowPricing = OrderPricingCalculator.calculate(lowCart, OrderType.CUSTOMER)
        assertEquals(lowPricedProduct.customerPrice, lowPricing.subtotal, 0.01)
        assertEquals(0.0, lowPricing.discountAmount, 0.01)
        assertEquals(99.0, lowPricing.deliveryFee, 0.01)
        assertEquals(lowPricedProduct.customerPrice + 99.0, lowPricing.totalAmount, 0.01)

        // 3. Cart >= ₹2000 and < ₹15000 gets free delivery, no discount
        val midQty = kotlin.math.ceil(2000.0 / midPricedProduct.customerPrice).toInt().coerceAtLeast(1)
        val midCart = listOf(CartItem(midPricedProduct, quantity = midQty, unitPrice = midPricedProduct.customerPrice))
        val midPricing = OrderPricingCalculator.calculate(midCart, OrderType.CUSTOMER)
        if (midPricing.subtotal < 15000.0) {
            assertEquals(0.0, midPricing.deliveryFee, 0.01)
            assertEquals(0.0, midPricing.discountAmount, 0.01)
            assertEquals(midPricing.subtotal, midPricing.totalAmount, 0.01)
        }

        // 4. Cart >= ₹15000 gets free delivery AND ₹500 instant savings
        val highCart = listOf(CartItem(highPricedProduct, quantity = 1, unitPrice = highPricedProduct.customerPrice))
        val highPricing = OrderPricingCalculator.calculate(highCart, OrderType.CUSTOMER)
        assertEquals(500.0, highPricing.discountAmount, 0.01)
        assertEquals(0.0, highPricing.deliveryFee, 0.01)
        assertEquals(highPricedProduct.customerPrice - 500.0, highPricing.totalAmount, 0.01)
    }

    @Test
    fun customerCartEntryMapsMatchFirestoreRulesSchema() {
        val entry = CustomerCartEntry(
            id = "aqp_pur_001",
            userId = "cust_alice",
            productId = "aqp_pur_001",
            productName = "AquaPure Glacier RO+UV+UF Pro",
            sku = "AQP-PUR-001",
            category = "Water Purifiers",
            imageKey = "ic_prod_ro_wall",
            imageUrl = null,
            unitPrice = 16999.0,
            quantity = 3L
        )
        val createMap = entry.toCreateMap()
        assertEquals("cust_alice", createMap["userId"])
        assertEquals("aqp_pur_001", createMap["productId"])
        assertEquals(3L, createMap["quantity"])
        assertTrue(createMap.containsKey("createdAt"))
        assertTrue(createMap.containsKey("updatedAt"))
        assertFalse(createMap.containsKey("id"))
        assertFalse("Null imageUrl should be omitted", createMap.containsKey("imageUrl"))

        val updateMap = entry.toUpdateMap()
        assertFalse(updateMap.containsKey("userId"))
        assertFalse(updateMap.containsKey("productId"))
        assertFalse(updateMap.containsKey("createdAt"))
        assertTrue(updateMap.containsKey("updatedAt"))
        assertEquals(3L, updateMap["quantity"])
    }

    @Test
    fun orderRecordUniqueIdAndStatusTrackingProgressionWork() {
        val datePart = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val orderId = "AQP-$datePart-4821"
        assertTrue(Regex("^AQP-\\d{8}-\\d{4}$").matches(orderId))

        val lineItem = OrderLineItem(
            productId = "aqp_pur_001",
            name = "AquaPure Glacier RO+UV+UF Pro",
            sku = "AQP-PUR-001",
            qty = 2L,
            unitPrice = 16999.0
        )
        val subtotal = 33998.0
        val record = OrderRecord(
            id = orderId,
            userId = "cust_alice",
            orderNumber = orderId,
            orderType = OrderType.CUSTOMER.name,
            customerName = "Alice Sharma",
            customerEmail = "alice@aquapure.in",
            customerPhone = "9876543210",
            deliveryAddress = "42 Marine Drive, Mumbai 400001",
            latitude = 18.9432,
            longitude = 72.8235,
            items = listOf(lineItem.toMap()),
            itemCount = 2L,
            subtotal = subtotal,
            discountAmount = 500.0,
            deliveryFee = 0.0,
            totalAmount = 33498.0,
            paymentMethod = PaymentMethod.CASH_ON_DELIVERY.name,
            paymentStatus = PaymentStatus.PENDING.name,
            orderStatus = OrderStatus.PLACED.name,
            emailStatus = "EmailJS not configured (add keys in Secrets)",
            smsStatus = "TextBee SMS not configured"
        )
        val createMap = record.toCreateMap()
        assertEquals(orderId, createMap["orderNumber"])
        assertEquals("PLACED", createMap["orderStatus"])
        assertEquals("CASH_ON_DELIVERY", createMap["paymentMethod"])
        assertEquals("PENDING", createMap["paymentStatus"])
        assertFalse(createMap.containsKey("id"))
        assertFalse(createMap.containsKey("razorpayPaymentId"))
        assertFalse(createMap.containsKey("razorpayOrderId"))

        // Order tracking labels and step progression
        assertEquals("Pending", OrderStatus.PLACED.label)
        assertEquals("Confirmed", OrderStatus.CONFIRMED.label)
        assertEquals("Shipped", OrderStatus.SHIPPED.label)
        assertEquals("Delivered", OrderStatus.DELIVERED.label)
        assertEquals("Cancelled", OrderStatus.CANCELLED.label)

        assertEquals(0, OrderPricingCalculator.trackingStepIndex(OrderStatus.PLACED))
        assertEquals(1, OrderPricingCalculator.trackingStepIndex(OrderStatus.CONFIRMED))
        assertEquals(2, OrderPricingCalculator.trackingStepIndex(OrderStatus.PACKED))
        assertEquals(2, OrderPricingCalculator.trackingStepIndex(OrderStatus.SHIPPED))
        assertEquals(3, OrderPricingCalculator.trackingStepIndex(OrderStatus.DELIVERED))
        assertEquals(-1, OrderPricingCalculator.trackingStepIndex(OrderStatus.CANCELLED))
    }

    @Test
    fun dealerRegistrationValidationAndRoleGatingWork() {
        assertNotNull(
            FormValidators.validateDealerRegistration(
                businessName = "A",
                ownerName = "Vikram Patel",
                phone = "9876543210",
                gstNumber = "27AABCU9603R1ZM",
                city = "Mumbai",
                address = "Plot 14, MIDC Andheri"
            )
        )
        assertNotNull(
            FormValidators.validateDealerRegistration(
                businessName = "Patel Hydro Distributors",
                ownerName = "Vikram Patel",
                phone = "98765",
                gstNumber = "27AABCU9603R1ZM",
                city = "Mumbai",
                address = "Plot 14, MIDC Andheri"
            )
        )
        assertNotNull(
            FormValidators.validateDealerRegistration(
                businessName = "Patel Hydro Distributors",
                ownerName = "Vikram Patel",
                phone = "9876543210",
                gstNumber = "123",
                city = "Mumbai",
                address = "Plot 14, MIDC Andheri"
            )
        )
        // Invalid GST characters
        assertNotNull(
            FormValidators.validateDealerRegistration(
                businessName = "Patel Hydro Distributors",
                ownerName = "Vikram Patel",
                phone = "9876543210",
                gstNumber = "27 AAB@123",
                city = "Mumbai",
                address = "Plot 14, MIDC Andheri East"
            )
        )
        // Max-length parity with Firestore rules
        assertNotNull(
            FormValidators.validateDealerRegistration(
                businessName = "B".repeat(141),
                ownerName = "Vikram Patel",
                phone = "9876543210",
                gstNumber = "27AABCU9603R1ZM",
                city = "Mumbai",
                address = "Plot 14, MIDC Andheri East"
            )
        )
        assertNotNull(
            FormValidators.validateDealerRegistration(
                businessName = "Patel Hydro Distributors",
                ownerName = "Vikram Patel",
                phone = "1".repeat(25),
                gstNumber = "27AABCU9603R1ZM",
                city = "Mumbai",
                address = "Plot 14, MIDC Andheri East"
            )
        )
        assertNotNull(
            FormValidators.validateDealerRegistration(
                businessName = "Patel Hydro Distributors",
                ownerName = "Vikram Patel",
                phone = "9876543210",
                gstNumber = "27AABCU9603R1ZM",
                city = "C".repeat(81),
                address = "Plot 14, MIDC Andheri East"
            )
        )
        assertNotNull(
            FormValidators.validateDealerRegistration(
                businessName = "Patel Hydro Distributors",
                ownerName = "Vikram Patel",
                phone = "9876543210",
                gstNumber = "27AABCU9603R1ZM",
                city = "Mumbai",
                address = "A".repeat(301)
            )
        )
        // Valid standard GSTIN and hyphenated tax ID
        assertNull(
            FormValidators.validateDealerRegistration(
                businessName = "Patel Hydro Distributors",
                ownerName = "Vikram Patel",
                phone = "9876543210",
                gstNumber = "27AABCU9603R1ZM",
                city = "Mumbai",
                address = "Plot 14, MIDC Andheri East"
            )
        )
        assertNull(
            FormValidators.validateDealerRegistration(
                businessName = "Patel Hydro Distributors",
                ownerName = "Vikram Patel",
                phone = "9876543210",
                gstNumber = "TAX-99881",
                city = "Mumbai",
                address = "Plot 14, MIDC Andheri East"
            )
        )

        val pendingDealer = DealerApplication(
            id = "uid_dealer_1",
            userId = "uid_dealer_1",
            role = "DEALER",
            businessName = "  Patel Hydro Distributors  ",
            ownerName = "  Vikram Patel  ",
            email = "  dealer@patelhydro.in  ",
            phone = "  9876543210  ",
            gstNumber = "  27aabcu9603r1zm  ",
            city = "  Mumbai  ",
            address = "  Plot 14, MIDC Andheri East  ",
            status = DealerStatus.PENDING.name
        )
        val createMap = pendingDealer.toCreateMap()
        assertEquals("uid_dealer_1", createMap["userId"])
        assertEquals("DEALER", createMap["role"])
        assertEquals("PENDING", createMap["status"])
        assertEquals("Patel Hydro Distributors", createMap["businessName"])
        assertEquals("Vikram Patel", createMap["ownerName"])
        assertEquals("dealer@patelhydro.in", createMap["email"])
        assertEquals("9876543210", createMap["phone"])
        assertEquals("27AABCU9603R1ZM", createMap["gstNumber"])
        assertEquals("Mumbai", createMap["city"])
        assertEquals("Plot 14, MIDC Andheri East", createMap["address"])
        assertFalse(createMap.containsKey("id"))
        assertFalse("Pending dealer must not unlock wholesale", pendingDealer.isApprovedDealer)

        val rejectedDealer = pendingDealer.copy(status = DealerStatus.REJECTED.name)
        assertFalse(rejectedDealer.isApprovedDealer)

        val mismatchedRole = pendingDealer.copy(status = DealerStatus.APPROVED.name, role = "CUSTOMER")
        assertFalse(mismatchedRole.isApprovedDealer)

        val approvedDealer = pendingDealer.copy(status = DealerStatus.APPROVED.name, role = "DEALER")
        assertTrue(approvedDealer.isApprovedDealer)

        assertEquals(
            listOf(
                DealerSubmissionOutcome.CREATED,
                DealerSubmissionOutcome.UPDATED,
                DealerSubmissionOutcome.ALREADY_PENDING,
                DealerSubmissionOutcome.ALREADY_APPROVED,
                DealerSubmissionOutcome.ALREADY_REJECTED
            ),
            DealerSubmissionOutcome.entries
        )
    }

    @Test
    fun dealerWholesalePricingAndTierDiscountsApplyAccurately() {
        val products = CatalogSeedData.allProducts
        val pricingMap = CatalogSeedData.allDealerPricing
        products.forEach { product ->
            val dp = pricingMap[product.id]!!
            assertTrue(dp.wholesalePrice < product.customerPrice)
            assertTrue(dp.minBulkQty >= 1L)
            assertTrue(dp.bulkTierQty >= dp.minBulkQty)
            assertEquals(dp.wholesalePrice, dp.effectiveUnitPrice(dp.minBulkQty.toInt()), 0.01)
            val expectedTierPrice = dp.wholesalePrice * (1.0 - dp.bulkTierDiscountPercent / 100.0)
            assertEquals(expectedTierPrice, dp.effectiveUnitPrice(dp.bulkTierQty.toInt()), 0.01)
        }
    }

    @Test
    fun dealerCartEntryMapsEnforceMoqAndFirestoreRulesSchema() {
        val entry = DealerCartEntry(
            id = "aqp_pur_001",
            userId = "uid_dealer_1",
            productId = "aqp_pur_001",
            productName = "AquaPure Glacier RO+UV+UF Pro",
            sku = "AQP-PUR-001",
            category = "Water Purifiers",
            imageKey = "ic_prod_ro_wall",
            imageUrl = null,
            wholesalePrice = 11500.0,
            minBulkQty = 5L,
            bulkTierQty = 15L,
            bulkTierDiscountPercent = 8.0,
            quantity = 2L // intentionally below MOQ 5 to verify clamp
        )
        val createMap = entry.toCreateMap()
        assertEquals("uid_dealer_1", createMap["userId"])
        assertEquals("aqp_pur_001", createMap["productId"])
        assertEquals(5L, createMap["quantity"]) // clamped to MOQ
        assertEquals(5L, createMap["minBulkQty"])
        assertEquals(11500.0, createMap["wholesalePrice"])
        assertFalse(createMap.containsKey("id"))
        assertFalse(createMap.containsKey("imageUrl"))
        assertTrue(createMap.containsKey("createdAt"))
        assertTrue(createMap.containsKey("updatedAt"))

        val tierEntry = entry.copy(quantity = 15L)
        val updateMap = tierEntry.toUpdateMap()
        assertFalse(updateMap.containsKey("userId"))
        assertFalse(updateMap.containsKey("productId"))
        assertFalse(updateMap.containsKey("createdAt"))
        assertTrue(updateMap.containsKey("updatedAt"))
        assertEquals(15L, updateMap["quantity"])
        assertEquals(11500.0 * 0.92, tierEntry.effectiveUnitPrice(15), 0.01)
    }

    @Test
    fun dealerBulkOrderPricingAndOrderHistoryFilteringWork() {
        val purifier = CatalogSeedData.allProducts.first()
        val dp = CatalogSeedData.allDealerPricing[purifier.id]!!
        val bulkCart = listOf(
            CartItem(
                product = purifier,
                quantity = dp.minBulkQty.toInt(),
                unitPrice = dp.effectiveUnitPrice(dp.minBulkQty.toInt()),
                isWholesale = true,
                minOrderQty = dp.minBulkQty.toInt()
            )
        )
        val pricing = OrderPricingCalculator.calculate(bulkCart, OrderType.DEALER)
        assertEquals(dp.minBulkQty.toInt(), pricing.itemCount)
        assertEquals(0.0, pricing.deliveryFee, 0.01)
        assertEquals(0.0, pricing.discountAmount, 0.01)
        assertEquals(dp.wholesalePrice * dp.minBulkQty, pricing.totalAmount, 0.01)

        val customerOrder = OrderRecord(orderNumber = "AQP-20261218-1001", orderType = OrderType.CUSTOMER.name)
        val dealerOrder = OrderRecord(orderNumber = "AQP-20261218-2002", orderType = OrderType.DEALER.name)
        val dealerOnly = listOf(customerOrder, dealerOrder).filter { it.orderTypeEnum == OrderType.DEALER }
        assertEquals(1, dealerOnly.size)
        assertEquals("AQP-20261218-2002", dealerOnly.first().orderNumber)
    }

    @Test
    fun customerShoppingAddressValidationRoundingAndCatalogUniquenessWork() {
        // Unique product IDs and SKUs across the 56-product catalog
        val products = CatalogSeedData.allProducts
        assertEquals(products.size, products.map { it.id }.toSet().size)
        assertEquals(products.size, products.map { it.sku }.toSet().size)
        assertTrue(products.all { it.inStock && it.customerPrice > 0.0 })

        // Saved address max-length parity with Firestore isValidAddress
        assertNotNull(FormValidators.validateAddress("A".repeat(301), "Mumbai", "400001"))
        assertNotNull(FormValidators.validateAddress("42 Marine Drive", "C".repeat(81), "400001"))
        assertNotNull(FormValidators.validateAddress("42 Marine Drive", "Mumbai", "1".repeat(17)))
        assertNull(FormValidators.validateAddress("42 Marine Drive", "Mumbai", "400001"))

        // Checkout delivery address validation parity with Firestore isValidOrder
        assertNotNull(FormValidators.validateDeliveryAddress("ab"))
        assertNotNull(FormValidators.validateDeliveryAddress("A".repeat(401)))
        assertNull(FormValidators.validateDeliveryAddress("42 Marine Drive, Mumbai 400001"))

        // Pricing rounding avoids floating-point drift (e.g. 0.1 + 0.2 style decimals)
        val fractionalProd = products.first().copy(customerPrice = 19.99)
        val items = listOf(CartItem(fractionalProd, quantity = 3, unitPrice = 19.99))
        val summary = OrderPricingCalculator.calculate(items, OrderType.CUSTOMER)
        assertEquals(59.97, summary.subtotal, 0.0001)
        assertEquals(99.0, summary.deliveryFee, 0.0001)
        assertEquals(158.97, summary.totalAmount, 0.0001)
        assertEquals(summary.subtotal - summary.discountAmount + summary.deliveryFee, summary.totalAmount, 0.0001)

        // OrderRecord.toCreateMap() trims whitespace cleanly
        val record = OrderRecord(
            userId = "cust_alice",
            orderNumber = "  AQP-20261218-4455  ",
            customerName = "  Alice Sharma  ",
            customerEmail = "  alice@aquapure.in  ",
            customerPhone = "  9876543210  ",
            deliveryAddress = "  42 Marine Drive, Mumbai 400001  ",
            items = listOf(OrderLineItem("aqp_pur_001", "Purifier", "AQP-PUR-001", 1, 16999.0).toMap()),
            itemCount = 1L,
            subtotal = 16999.0,
            discountAmount = 500.0,
            deliveryFee = 0.0,
            totalAmount = 16499.0
        )
        val createMap = record.toCreateMap()
        assertEquals("AQP-20261218-4455", createMap["orderNumber"])
        assertEquals("Alice Sharma", createMap["customerName"])
        assertEquals("alice@aquapure.in", createMap["customerEmail"])
        assertEquals("9876543210", createMap["customerPhone"])
        assertEquals("42 Marine Drive, Mumbai 400001", createMap["deliveryAddress"])
    }

    @Test
    fun adminRoleVerificationRejectsUnverifiedAndNonAdminEmails() {
        assertTrue(isAdminEmailVerified(AQUAPURE_ADMIN_EMAIL, isEmailVerified = true))
        assertTrue(isAdminEmailVerified("  PAPPIPAPPIKA@GMAIL.COM  ", isEmailVerified = true))
        assertFalse(isAdminEmailVerified(AQUAPURE_ADMIN_EMAIL, isEmailVerified = false))
        assertFalse(isAdminEmailVerified("customer@example.com", isEmailVerified = true))
        assertFalse(isAdminEmailVerified("dealer@example.com", isEmailVerified = true))
        assertFalse(isAdminEmailVerified(null, isEmailVerified = true))
        assertFalse(isAdminEmailVerified("", isEmailVerified = true))
    }
}

