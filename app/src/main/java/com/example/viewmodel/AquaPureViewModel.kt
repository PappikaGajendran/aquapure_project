package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.ExternalIntegrationsService
import com.example.data.repository.isAdminEmailVerified
import com.example.data.repository.CatalogRepository
import com.example.data.repository.CustomerRepository
import com.example.data.repository.DealerRepository
import com.example.data.repository.OrderRepository
import com.example.data.repository.ServiceRepository
import com.example.data.seed.CatalogSeedData
import com.example.domain.model.CartItem
import com.example.domain.model.CustomerAddress
import com.example.domain.model.CustomerCartEntry
import com.example.domain.model.CustomerNotification
import com.example.domain.model.CustomerProfile
import com.example.domain.model.DealerApplication
import com.example.domain.model.DealerCartEntry
import com.example.domain.model.DealerProduct
import com.example.domain.model.DealerStatus
import com.example.domain.model.DealerSubmissionOutcome
import com.example.domain.model.OrderPricingCalculator
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderType
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PaymentStatus
import com.example.domain.model.Product
import com.example.domain.model.ProductCategory
import com.example.domain.model.ServiceBooking
import com.example.services.LocalNotificationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class AquaPureViewModel(
    private val appContext: Context,
    private val currentUserId: String,
    private val currentUserEmail: String,
    private val catalogRepository: CatalogRepository,
    private val customerRepository: CustomerRepository,
    private val dealerRepository: DealerRepository,
    private val orderRepository: OrderRepository,
    private val serviceRepository: ServiceRepository,
    private val currentUserEmailVerified: Boolean = false
) : ViewModel() {

    val isAdmin: Boolean = isAdminEmailVerified(currentUserEmail, currentUserEmailVerified)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<ProductCategory?>(null)
    val selectedCategory: StateFlow<ProductCategory?> = _selectedCategory.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _latestPlacedOrder = MutableStateFlow<OrderRecord?>(null)
    val latestPlacedOrder: StateFlow<OrderRecord?> = _latestPlacedOrder.asStateFlow()

    val productsState: StateFlow<UiState<List<Product>>> = catalogRepository.observeProducts()
        .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Error observing products", root)
            emit(UiState.Error(root.message ?: "Failed to load catalog"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val customerCart: StateFlow<List<CartItem>> = combine(
        customerRepository.observeCart(currentUserId),
        productsState
    ) { entries, prodState ->
        val liveProducts = (prodState as? UiState.Success)?.data.orEmpty()
        entries.map { entry ->
            val matchedProduct = liveProducts.firstOrNull { it.id == entry.productId }
                ?: CatalogSeedData.allProducts.firstOrNull { it.id == entry.productId }
                ?: Product(
                    id = entry.productId,
                    name = entry.productName,
                    sku = entry.sku,
                    category = entry.category,
                    customerPrice = entry.unitPrice,
                    stockQuantity = 100L,
                    available = true,
                    imageKey = entry.imageKey,
                    imageUrl = entry.imageUrl
                )
            val resolvedPrice = matchedProduct.customerPrice.takeIf { it > 0.0 } ?: entry.unitPrice
            CartItem(
                product = matchedProduct,
                quantity = entry.quantity.toInt().coerceAtLeast(1),
                unitPrice = resolvedPrice,
                isWholesale = false,
                minOrderQty = 1
            )
        }
    }
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing saved cart", fsErr ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val profileState: StateFlow<CustomerProfile?> = customerRepository.observeProfile(currentUserId)
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", fsErr ?: error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val addressesState: StateFlow<List<CustomerAddress>> = customerRepository.observeAddresses(currentUserId)
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing addresses", fsErr ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notificationsState: StateFlow<List<CustomerNotification>> =
        customerRepository.observeNotifications(currentUserId)
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing notifications", fsErr ?: error)
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val dealerApplicationState: StateFlow<UiState<DealerApplication?>> =
        dealerRepository.observeDealerApplication(currentUserId)
            .map<DealerApplication?, UiState<DealerApplication?>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "Error observing dealer status", root)
                emit(UiState.Error(root.message ?: "Failed to load dealer account"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val wholesalePricingState: StateFlow<Map<String, DealerProduct>> = dealerApplicationState
        .flatMapLatest { state ->
            val app = (state as? UiState.Success)?.data
            if (app?.isApprovedDealer == true) {
                catalogRepository.observeWholesalePricing()
            } else {
                flowOf(emptyMap())
            }
        }
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing wholesale pricing", fsErr ?: error)
            emit(emptyMap())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    @OptIn(ExperimentalCoroutinesApi::class)
    val dealerCart: StateFlow<List<CartItem>> = combine(
        dealerApplicationState.flatMapLatest { state ->
            val app = (state as? UiState.Success)?.data
            if (app?.isApprovedDealer == true) {
                dealerRepository.observeDealerCart(currentUserId)
            } else {
                flowOf(emptyList())
            }
        },
        productsState,
        wholesalePricingState
    ) { entries, prodState, wholesaleMap ->
        val liveProducts = (prodState as? UiState.Success)?.data.orEmpty()
        entries.map { entry ->
            val matchedProduct = liveProducts.firstOrNull { it.id == entry.productId }
                ?: CatalogSeedData.allProducts.firstOrNull { it.id == entry.productId }
                ?: Product(
                    id = entry.productId,
                    name = entry.productName,
                    sku = entry.sku,
                    category = entry.category,
                    customerPrice = entry.wholesalePrice * 1.35,
                    stockQuantity = 200L,
                    available = true,
                    imageKey = entry.imageKey,
                    imageUrl = entry.imageUrl
                )
            val dp = wholesaleMap[entry.productId]
            val qty = entry.quantity.toInt().coerceAtLeast(entry.minBulkQty.toInt())
            val unit = dp?.effectiveUnitPrice(qty) ?: entry.effectiveUnitPrice(qty)
            CartItem(
                product = matchedProduct,
                quantity = qty,
                unitPrice = unit,
                isWholesale = true,
                minOrderQty = (dp?.minBulkQty ?: entry.minBulkQty).toInt().coerceAtLeast(1)
            )
        }
    }
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing dealer bulk cart", fsErr ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val ordersState: StateFlow<UiState<List<OrderRecord>>> = orderRepository.observeUserOrders(currentUserId)
        .map<List<OrderRecord>, UiState<List<OrderRecord>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = unwrapFirestoreError(error)
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Error observing orders", root)
            emit(UiState.Error(root.message ?: "Failed to load orders"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val serviceBookingsState: StateFlow<UiState<List<ServiceBooking>>> =
        serviceRepository.observeUserBookings(currentUserId)
            .map<List<ServiceBooking>, UiState<List<ServiceBooking>>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
                val root = fsErr ?: error
                Log.w(TAG, "Error observing service bookings", root)
                emit(UiState.Error(root.message ?: "Failed to load service bookings"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    init {
        viewModelScope.launch {
            customerRepository.ensureCustomerProfile()
            if (isAdmin) {
                catalogRepository.seedCatalogIfAdmin()
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: ProductCategory?) {
        _selectedCategory.value = category
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showBanner(message: String) {
        _statusBanner.value = message
    }

    fun clearLatestPlacedOrder() {
        _latestPlacedOrder.value = null
    }

    // --- CUSTOMER CART (Persistent in Firestore per customer) ---
    fun addToCustomerCart(
        product: Product,
        quantity: Int = 1,
        onAdded: (() -> Unit)? = null
    ) {
        if (!product.inStock) {
            _statusBanner.value = "${product.name} is currently out of stock"
            return
        }
        val maxAllowed = product.stockQuantity.toInt().coerceIn(1, 500)
        val existingQty = customerCart.value.firstOrNull { it.product.id == product.id }?.quantity ?: 0
        if (existingQty >= maxAllowed) {
            _statusBanner.value = "Maximum available quantity ($maxAllowed) already in cart"
            onAdded?.invoke()
            return
        }
        val requestedQty = quantity.coerceAtLeast(1)
        val nextQty = (existingQty + requestedQty).coerceAtMost(maxAllowed)
        val entry = CustomerCartEntry(
            id = product.id,
            userId = currentUserId,
            productId = product.id,
            productName = product.name,
            sku = product.sku,
            category = product.category,
            imageKey = product.imageKey,
            imageUrl = product.imageUrl,
            unitPrice = product.customerPrice,
            quantity = nextQty.toLong()
        )
        viewModelScope.launch {
            customerRepository.upsertCartItem(entry)
                .onSuccess {
                    _statusBanner.value = if (nextQty < existingQty + requestedQty) {
                        "Added max available ($maxAllowed) of ${product.name} to cart"
                    } else if (requestedQty > 1) {
                        "Added $requestedQty × ${product.name} to cart"
                    } else {
                        "Added ${product.name} to cart"
                    }
                    onAdded?.invoke()
                }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to save item to cart" }
        }
    }

    fun updateCustomerCartQuantity(productId: String, newQty: Int) {
        if (newQty <= 0) {
            removeFromCustomerCart(productId)
            return
        }
        val existing = customerCart.value.firstOrNull { it.product.id == productId } ?: return
        if (existing.product.stockQuantity <= 0L) {
            _statusBanner.value = "${existing.product.name} is currently out of stock"
            return
        }
        val maxAllowed = existing.product.stockQuantity.toInt().coerceIn(1, 500)
        val boundedQty = newQty.coerceIn(1, maxAllowed)
        if (newQty > maxAllowed) {
            _statusBanner.value = "Maximum available quantity is $maxAllowed"
        }
        if (boundedQty == existing.quantity) return
        val entry = CustomerCartEntry(
            id = productId,
            userId = currentUserId,
            productId = productId,
            productName = existing.product.name,
            sku = existing.product.sku,
            category = existing.product.category,
            imageKey = existing.product.imageKey,
            imageUrl = existing.product.imageUrl,
            unitPrice = existing.unitPrice,
            quantity = boundedQty.toLong()
        )
        viewModelScope.launch {
            customerRepository.upsertCartItem(entry)
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to update quantity" }
        }
    }

    fun removeFromCustomerCart(productId: String) {
        viewModelScope.launch {
            customerRepository.removeCartItem(productId)
                .onSuccess { _statusBanner.value = "Removed item from cart" }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to remove item" }
        }
    }

    fun clearCustomerCart() {
        viewModelScope.launch {
            customerRepository.clearCart()
                .onSuccess { _statusBanner.value = "Cart cleared" }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to clear cart" }
        }
    }

    // --- DEALER BULK CART (Strictly Approved Dealer Role + Persistent in Firestore) ---
    fun addToDealerCart(product: Product, dealerPricing: DealerProduct, quantity: Int) {
        val dealerApp = (dealerApplicationState.value as? UiState.Success)?.data
        if (dealerApp?.isApprovedDealer != true) {
            _statusBanner.value = "Dealer approval required: customers cannot access wholesale bulk ordering"
            return
        }
        if (!product.inStock) {
            _statusBanner.value = "${product.name} is currently out of stock"
            return
        }
        val moq = dealerPricing.minBulkQty.toInt().coerceIn(1, 500)
        val increment = quantity.coerceAtLeast(moq)
        val currentQty = dealerCart.value.firstOrNull { it.product.id == product.id }?.quantity ?: 0
        val nextQty = (currentQty + increment).coerceIn(moq, 2000)
        val entry = DealerCartEntry(
            id = product.id,
            userId = currentUserId,
            productId = product.id,
            productName = product.name,
            sku = product.sku,
            category = product.category,
            imageKey = product.imageKey,
            imageUrl = product.imageUrl,
            wholesalePrice = dealerPricing.wholesalePrice,
            minBulkQty = dealerPricing.minBulkQty.coerceIn(1L, 500L),
            bulkTierQty = dealerPricing.bulkTierQty.coerceIn(dealerPricing.minBulkQty, 1000L),
            bulkTierDiscountPercent = dealerPricing.bulkTierDiscountPercent.coerceIn(0.0, 50.0),
            quantity = nextQty.toLong()
        )
        viewModelScope.launch {
            dealerRepository.upsertDealerCartItem(entry)
                .onSuccess {
                    _statusBanner.value = "Added $increment × ${product.name} to Dealer Bulk Cart"
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Failed to update Dealer Bulk Cart"
                }
        }
    }

    fun updateDealerCartQuantity(productId: String, newQty: Int, dealerPricing: DealerProduct?) {
        val dealerApp = (dealerApplicationState.value as? UiState.Success)?.data
        if (dealerApp?.isApprovedDealer != true) return
        val existing = dealerCart.value.firstOrNull { it.product.id == productId } ?: return
        val moq = dealerPricing?.minBulkQty?.toInt()?.coerceIn(1, 500) ?: existing.minOrderQty.coerceAtLeast(1)
        if (newQty < moq) {
            removeFromDealerCart(productId)
            return
        }
        val boundedQty = newQty.coerceIn(moq, 2000)
        val dp = dealerPricing ?: wholesalePricingState.value[productId]
        val entry = DealerCartEntry(
            id = productId,
            userId = currentUserId,
            productId = productId,
            productName = existing.product.name,
            sku = existing.product.sku,
            category = existing.product.category,
            imageKey = existing.product.imageKey,
            imageUrl = existing.product.imageUrl,
            wholesalePrice = dp?.wholesalePrice ?: existing.unitPrice,
            minBulkQty = (dp?.minBulkQty ?: moq.toLong()).coerceIn(1L, 500L),
            bulkTierQty = (dp?.bulkTierQty ?: 15L).coerceAtLeast(moq.toLong()),
            bulkTierDiscountPercent = dp?.bulkTierDiscountPercent ?: 8.0,
            quantity = boundedQty.toLong()
        )
        viewModelScope.launch {
            dealerRepository.upsertDealerCartItem(entry)
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to update bulk quantity" }
        }
    }

    fun removeFromDealerCart(productId: String) {
        viewModelScope.launch {
            dealerRepository.removeDealerCartItem(productId)
                .onSuccess { _statusBanner.value = "Removed product from Dealer Bulk Cart" }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to remove item" }
        }
    }

    fun clearDealerCart() {
        viewModelScope.launch {
            dealerRepository.clearDealerCart()
                .onSuccess { _statusBanner.value = "Dealer Bulk Cart cleared" }
                .onFailure { err -> _statusBanner.value = err.message ?: "Failed to clear bulk cart" }
        }
    }

    fun generateOrderNumber(): String = orderRepository.generateOrderId()

    fun placeOrder(
        orderNumber: String,
        orderType: OrderType,
        customerName: String,
        customerPhone: String,
        deliveryAddress: String,
        latitude: Double,
        longitude: Double,
        paymentMethod: PaymentMethod,
        paymentStatus: PaymentStatus,
        razorpayPaymentId: String? = null,
        razorpaySignature: String? = null
    ) {
        if (_isBusy.value) return
        val items = if (orderType == OrderType.DEALER) dealerCart.value else customerCart.value
        if (items.isEmpty()) {
            _statusBanner.value = "Your cart is empty"
            return
        }
        if (orderType == OrderType.CUSTOMER && paymentMethod == PaymentMethod.DEALER_INVOICE) {
            _statusBanner.value = "Dealer Invoice is only available for Approved Dealers"
            return
        }
        if (orderType == OrderType.DEALER) {
            val dealerApp = (dealerApplicationState.value as? UiState.Success)?.data
            if (dealerApp?.isApprovedDealer != true) {
                _statusBanner.value = "Only Approved Dealers can place bulk wholesale orders"
                return
            }
        }
        val pricing = OrderPricingCalculator.calculate(items, orderType)

        viewModelScope.launch {
            _isBusy.value = true
            if (!razorpayPaymentId.isNullOrBlank() && !razorpaySignature.isNullOrBlank()) {
                ExternalIntegrationsService.verifyRazorpaySignatureIfConfigured(
                    orderId = orderNumber,
                    razorpayOrderId = orderNumber,
                    razorpayPaymentId = razorpayPaymentId,
                    razorpaySignature = razorpaySignature
                )
            }
            val result = orderRepository.placeOrder(
                orderNumber = orderNumber,
                orderType = orderType,
                customerName = customerName,
                customerEmail = currentUserEmail.ifBlank { profileState.value?.email ?: "customer@aquapure.app" },
                customerPhone = customerPhone,
                deliveryAddress = deliveryAddress,
                latitude = latitude,
                longitude = longitude,
                cartItems = items,
                subtotal = pricing.subtotal,
                discountAmount = pricing.discountAmount,
                deliveryFee = pricing.deliveryFee,
                totalAmount = pricing.totalAmount,
                paymentMethod = paymentMethod,
                paymentStatus = paymentStatus,
                razorpayPaymentId = razorpayPaymentId,
                razorpayOrderId = if (paymentMethod == PaymentMethod.RAZORPAY_TEST) orderNumber else null
            )
            _isBusy.value = false
            result.onSuccess { placed ->
                val clearResult = if (orderType == OrderType.DEALER) {
                    dealerRepository.clearDealerCart()
                } else {
                    customerRepository.clearCart()
                }
                clearResult.onFailure {
                    _statusBanner.value = "Order placed, but cart could not be cleared automatically."
                }
                _latestPlacedOrder.value = placed
                LocalNotificationHelper.showNotification(
                    appContext,
                    "Order Placed • ${placed.orderNumber}",
                    "Total ₹${placed.totalAmount.toInt()} • ${placed.paymentStatus}",
                    placed.orderNumber.hashCode()
                )
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Failed to place order"
            }
        }
    }

    fun cancelOrder(orderNumber: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = orderRepository.cancelOrder(orderNumber)
            _isBusy.value = false
            res.onSuccess {
                _statusBanner.value = "Order $orderNumber cancelled"
            }.onFailure {
                _statusBanner.value = it.message ?: "Unable to cancel order"
            }
        }
    }

    fun submitServiceBooking(
        customerName: String,
        customerPhone: String,
        serviceCategory: String,
        purifierModel: String,
        preferredDate: String,
        address: String,
        latitude: Double,
        longitude: Double,
        notes: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = serviceRepository.createBooking(
                customerName = customerName,
                customerPhone = customerPhone,
                customerEmail = currentUserEmail.ifBlank { profileState.value?.email ?: "customer@aquapure.app" },
                serviceCategory = serviceCategory,
                purifierModel = purifierModel,
                preferredDate = preferredDate,
                address = address,
                latitude = latitude,
                longitude = longitude,
                notes = notes
            )
            _isBusy.value = false
            res.onSuccess { booking ->
                LocalNotificationHelper.showNotification(
                    appContext,
                    "Service Scheduled • ${booking.bookingCode}",
                    "${booking.serviceCategory} on ${booking.preferredDate}",
                    booking.bookingCode.hashCode()
                )
                _statusBanner.value = "Service booked: ${booking.bookingCode}"
            }.onFailure {
                _statusBanner.value = it.message ?: "Failed to book service"
            }
        }
    }

    fun cancelServiceBooking(bookingCode: String) {
        viewModelScope.launch {
            serviceRepository.cancelBooking(bookingCode)
                .onSuccess { _statusBanner.value = "Service $bookingCode cancelled" }
                .onFailure { _statusBanner.value = it.message ?: "Unable to cancel booking" }
        }
    }

    fun saveAddress(address: CustomerAddress) {
        viewModelScope.launch {
            customerRepository.saveAddress(address)
                .onSuccess { _statusBanner.value = "Delivery address saved" }
                .onFailure { _statusBanner.value = it.message ?: "Failed to save address" }
        }
    }

    fun deleteAddress(addressId: String) {
        viewModelScope.launch {
            customerRepository.deleteAddress(addressId)
                .onSuccess { _statusBanner.value = "Address removed" }
                .onFailure { _statusBanner.value = it.message ?: "Failed to delete address" }
        }
    }

    fun updateProfile(fullName: String, phone: String) {
        viewModelScope.launch {
            customerRepository.updateProfile(fullName, phone)
                .onSuccess { _statusBanner.value = "Profile updated" }
                .onFailure { _statusBanner.value = it.message ?: "Failed to update profile" }
        }
    }

    fun submitDealerApplication(
        businessName: String,
        ownerName: String,
        phone: String,
        gstNumber: String,
        city: String,
        address: String,
        allowUpdateExisting: Boolean = true
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = dealerRepository.submitDealerApplication(
                businessName = businessName,
                ownerName = ownerName,
                email = currentUserEmail,
                phone = phone,
                gstNumber = gstNumber,
                city = city,
                address = address,
                allowUpdateExisting = allowUpdateExisting
            )
            _isBusy.value = false
            res.onSuccess { outcome ->
                _statusBanner.value = when (outcome) {
                    DealerSubmissionOutcome.CREATED ->
                        "Dealer registration submitted! Status: PENDING Admin approval."
                    DealerSubmissionOutcome.UPDATED ->
                        "Dealer application updated and saved for Admin review."
                    DealerSubmissionOutcome.ALREADY_PENDING ->
                        "A dealer application is already pending for this account. Review or update it below."
                    DealerSubmissionOutcome.ALREADY_APPROVED ->
                        "This account is already an Approved Dealer. Wholesale pricing is unlocked."
                    DealerSubmissionOutcome.ALREADY_REJECTED ->
                        "A previous dealer application was declined for this account. Review the reason and update it below."
                }
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Failed to submit dealer application"
            }
        }
    }

    fun adminSyncCatalog() {
        viewModelScope.launch {
            _isBusy.value = true
            catalogRepository.seedCatalogIfAdmin()
                .onSuccess { count ->
                    _statusBanner.value = if (count > 0) "Synced $count products to Firestore" else "Catalog already synced in Firestore"
                }
                .onFailure { _statusBanner.value = it.message ?: "Catalog sync failed" }
            _isBusy.value = false
        }
    }

    fun adminSelfApproveDealerTest() {
        viewModelScope.launch {
            dealerRepository.adminUpdateDealerStatus(currentUserId, DealerStatus.APPROVED, "Approved by Admin")
                .onSuccess { _statusBanner.value = "Dealer status set to APPROVED" }
                .onFailure { _statusBanner.value = it.message ?: "Admin approval failed" }
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            customerRepository.markNotificationRead(id)
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "AquaPureVM"
    }
}
