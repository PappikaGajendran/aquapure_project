package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.ExternalIntegrationsService
import com.example.domain.model.CartItem
import com.example.domain.model.CustomerAddress
import com.example.domain.model.CustomerProfile
import com.example.domain.model.DealerApplication
import com.example.domain.model.OrderPricingCalculator
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderType
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PaymentStatus
import com.example.domain.validation.FormValidators
import com.example.ui.components.OsmMapPickerDialog
import com.example.ui.components.ProductVisualCard
import com.example.ui.components.RazorpayCheckoutDialog
import com.example.ui.theme.AquaSuccess
import com.example.ui.theme.AquaWarning
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartScreen(
    cartItems: List<CartItem>,
    onBack: () -> Unit,
    onUpdateQty: (String, Int) -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearCart: () -> Unit,
    onBrowseCatalog: () -> Unit,
    onProceedCheckout: () -> Unit
) {
    val pricing = remember(cartItems) {
        OrderPricingCalculator.calculate(cartItems, OrderType.CUSTOMER)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Shopping Cart (${pricing.itemCount})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (cartItems.isNotEmpty()) {
                        TextButton(
                            onClick = onClearCart,
                            modifier = Modifier.testTag("cart_clear_btn")
                        ) {
                            Text("Clear", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (cartItems.isNotEmpty()) {
                Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        if (pricing.deliveryFee > 0.0) {
                            val remaining = (OrderPricingCalculator.FREE_DELIVERY_THRESHOLD - pricing.subtotal)
                                .toInt()
                                .coerceAtLeast(1)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                            ) {
                                Text(
                                    text = "Add ₹$remaining more for FREE delivery",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        SummaryRow("Subtotal", "₹${pricing.subtotal.roundToInt()}")
                        if (pricing.discountAmount > 0) {
                            SummaryRow(
                                "AquaPure Instant Savings",
                                "-₹${pricing.discountAmount.roundToInt()}",
                                AquaSuccess
                            )
                        }
                        SummaryRow(
                            "Delivery Charges",
                            if (pricing.deliveryFee == 0.0) "FREE" else "₹${pricing.deliveryFee.roundToInt()}",
                            if (pricing.deliveryFee == 0.0) AquaSuccess else MaterialTheme.colorScheme.onSurface
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Total", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "₹${pricing.totalAmount.roundToInt()}",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onProceedCheckout,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("cart_checkout_btn")
                        ) {
                            Text("Proceed to Checkout")
                        }
                    }
                }
            }
        }
    ) { padding ->
        if (cartItems.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_water_droplet_art),
                    contentDescription = "Empty cart",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(180.dp)
                        .clip(RoundedCornerShape(24.dp))
                )
                Spacer(modifier = Modifier.height(18.dp))
                Text("Your AquaPure Cart is Empty", style = MaterialTheme.typography.headlineSmall)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Explore 56+ smart RO purifiers, mineral cartridges, membranes & accessories.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onBrowseCatalog,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Browse 56+ Products")
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.CloudDone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Cart saved to your AquaPure account in real time",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                items(cartItems, key = { it.product.id }) { item ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProductVisualCard(
                                product = item.product,
                                showModelBadge = false,
                                modifier = Modifier.size(76.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.product.name, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                                Text(
                                    "₹${item.unitPrice.toInt()} each",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onUpdateQty(item.product.id, item.quantity - 1) },
                                        modifier = Modifier.testTag("cart_dec_${item.product.id}")
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = "Decrease quantity")
                                    }
                                    Text("${item.quantity}", style = MaterialTheme.typography.titleMedium)
                                    val maxItemQty = item.product.stockQuantity.toInt().coerceIn(0, 500)
                                    IconButton(
                                        onClick = { onUpdateQty(item.product.id, item.quantity + 1) },
                                        enabled = item.quantity < maxItemQty,
                                        modifier = Modifier.testTag("cart_inc_${item.product.id}")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Increase quantity")
                                    }
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                IconButton(
                                    onClick = { onRemoveItem(item.product.id) },
                                    modifier = Modifier.testTag("cart_remove_${item.product.id}")
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Remove item",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                                Text(
                                    "₹${item.lineTotal.roundToInt()}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutScreen(
    orderType: OrderType,
    cartItems: List<CartItem>,
    profile: CustomerProfile?,
    savedAddresses: List<CustomerAddress>,
    dealerApplication: DealerApplication? = null,
    isBusy: Boolean,
    latestPlacedOrder: OrderRecord?,
    generateOrderNumber: () -> String,
    onBack: () -> Unit,
    onSubmitOrder: (
        orderNumber: String,
        customerName: String,
        customerPhone: String,
        deliveryAddress: String,
        latitude: Double,
        longitude: Double,
        paymentMethod: PaymentMethod,
        paymentStatus: PaymentStatus,
        razorpayPaymentId: String?,
        razorpaySignature: String?
    ) -> Unit,
    onOrderConfirmedDone: () -> Unit
) {
    val defaultAddr = savedAddresses.firstOrNull { it.defaultAddress } ?: savedAddresses.firstOrNull()
    val isRazorpayConfigured = remember { ExternalIntegrationsService.isRazorpayConfigured() }

    val initialName = if (orderType == OrderType.DEALER && dealerApplication != null) {
        dealerApplication.businessName.ifBlank { dealerApplication.ownerName }
    } else {
        profile?.fullName.orEmpty()
    }
    val initialPhone = if (orderType == OrderType.DEALER && dealerApplication != null) {
        dealerApplication.phone.ifBlank { profile?.phone.orEmpty() }
    } else {
        profile?.phone.orEmpty()
    }
    val initialAddress = if (orderType == OrderType.DEALER && dealerApplication != null) {
        listOf(dealerApplication.address, dealerApplication.city)
            .filter { it.isNotBlank() }
            .joinToString(", ")
            .ifBlank { defaultAddr?.formattedAddress().orEmpty() }
    } else {
        defaultAddr?.formattedAddress().orEmpty()
    }

    var fullName by remember(initialName) { mutableStateOf(initialName) }
    var phone by remember(initialPhone) { mutableStateOf(initialPhone) }
    var addressText by remember(defaultAddr?.id, initialAddress) {
        mutableStateOf(initialAddress)
    }
    var lat by remember(defaultAddr?.id) { mutableDoubleStateOf(defaultAddr?.latitude ?: 19.0760) }
    var lng by remember(defaultAddr?.id) { mutableDoubleStateOf(defaultAddr?.longitude ?: 72.8777) }

    var paymentMethod by remember(orderType, isRazorpayConfigured) {
        mutableStateOf(
            when {
                orderType == OrderType.DEALER -> PaymentMethod.DEALER_INVOICE
                isRazorpayConfigured -> PaymentMethod.RAZORPAY_TEST
                else -> PaymentMethod.CASH_ON_DELIVERY
            }
        )
    }

    var showOsmPicker by remember { mutableStateOf(false) }
    var showRazorpayDialog by remember { mutableStateOf(false) }
    var pendingOrderId by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val pricing = remember(cartItems, orderType) {
        OrderPricingCalculator.calculate(cartItems, orderType)
    }

    if (showOsmPicker) {
        OsmMapPickerDialog(
            initialLat = lat,
            initialLng = lng,
            onConfirm = { picked ->
                lat = picked.latitude
                lng = picked.longitude
                addressText = listOf(picked.addressLine, picked.cityAndPin)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(", ")
                validationError = null
                showOsmPicker = false
            },
            onDismiss = { showOsmPicker = false }
        )
    }

    if (showRazorpayDialog) {
        RazorpayCheckoutDialog(
            orderNumber = pendingOrderId,
            amountInr = pricing.totalAmount,
            customerName = fullName,
            customerEmail = profile?.email ?: "customer@aquapure.app",
            customerPhone = phone,
            onPaymentSuccess = { paymentId, signature ->
                showRazorpayDialog = false
                onSubmitOrder(
                    pendingOrderId,
                    fullName,
                    phone,
                    addressText,
                    lat,
                    lng,
                    PaymentMethod.RAZORPAY_TEST,
                    PaymentStatus.PAID,
                    paymentId,
                    signature
                )
            },
            onPaymentFailure = { reason ->
                showRazorpayDialog = false
                validationError = "Razorpay: $reason"
            },
            onDismiss = { showRazorpayDialog = false }
        )
    }

    if (latestPlacedOrder != null) {
        AlertDialog(
            onDismissRequest = onOrderConfirmedDone,
            icon = {
                Icon(
                    Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = AquaSuccess,
                    modifier = Modifier.size(48.dp)
                )
            },
            title = { Text("Order Placed Successfully!") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Order ID: ${latestPlacedOrder.orderNumber}", fontWeight = FontWeight.Bold)
                    Text("Status: ${latestPlacedOrder.orderStatusEnum.label}")
                    Text("Total: ₹${latestPlacedOrder.totalAmount.toInt()}")
                    Text("Payment: ${latestPlacedOrder.paymentStatus} (${latestPlacedOrder.paymentMethodEnum.label})")
                    Text("Delivery: ${latestPlacedOrder.deliveryAddress}", style = MaterialTheme.typography.bodySmall)
                    Text("Email Status: ${latestPlacedOrder.emailStatus}", style = MaterialTheme.typography.bodySmall)
                    Text("SMS Status: ${latestPlacedOrder.smsStatus}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Saved in Cloud Firestore for live tracking & Admin synchronization.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                Button(onClick = onOrderConfirmedDone, modifier = Modifier.testTag("order_confirmed_ok_btn")) {
                    Text("Track & View Orders")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (orderType == OrderType.DEALER) "Dealer Bulk Checkout" else "Checkout")
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (savedAddresses.isNotEmpty()) {
                Text("Saved Delivery Addresses", style = MaterialTheme.typography.titleMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(savedAddresses, key = { it.id }) { addr ->
                        FilterChip(
                            selected = addressText == addr.formattedAddress(),
                            onClick = {
                                fullName = addr.recipientName.ifBlank { fullName }
                                phone = addr.phone.ifBlank { phone }
                                addressText = addr.formattedAddress()
                                lat = addr.latitude
                                lng = addr.longitude
                                validationError = null
                            },
                            label = { Text("${addr.label}: ${addr.city}") }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = fullName,
                onValueChange = {
                    fullName = it
                    validationError = null
                },
                label = { Text("Recipient Full Name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("checkout_name_input")
            )

            OutlinedTextField(
                value = phone,
                onValueChange = {
                    phone = it
                    validationError = null
                },
                label = { Text("Mobile Number") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("checkout_phone_input")
            )

            OutlinedTextField(
                value = addressText,
                onValueChange = {
                    addressText = it
                    validationError = null
                },
                label = { Text("Delivery Address") },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("checkout_address_input")
            )

            OutlinedButton(
                onClick = { showOsmPicker = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("checkout_osm_map_btn")
            ) {
                Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Select Delivery Location on OpenStreetMap")
            }

            Text(
                text = "Pinned Coordinates: ${"%.5f".format(lat)}, ${"%.5f".format(lng)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )

            // Payment Method Selection
            Text("Payment Method", style = MaterialTheme.typography.titleMedium)
            val availableMethods = if (orderType == OrderType.DEALER) {
                listOf(PaymentMethod.DEALER_INVOICE, PaymentMethod.RAZORPAY_TEST)
            } else {
                listOf(PaymentMethod.CASH_ON_DELIVERY, PaymentMethod.RAZORPAY_TEST)
            }
            availableMethods.forEach { method ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    tonalElevation = if (paymentMethod == method) 4.dp else 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("checkout_payment_${method.name.lowercase()}")
                        .clickable { paymentMethod = method }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = paymentMethod == method,
                            onClick = { paymentMethod = method }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            if (method == PaymentMethod.RAZORPAY_TEST) Icons.Default.Payment else Icons.Default.LocalShipping,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(method.label, style = MaterialTheme.typography.titleSmall)
                                if (method == PaymentMethod.RAZORPAY_TEST) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isRazorpayConfigured) {
                                            AquaSuccess.copy(alpha = 0.14f)
                                        } else {
                                            AquaWarning.copy(alpha = 0.18f)
                                        }
                                    ) {
                                        Text(
                                            text = if (isRazorpayConfigured) "Ready" else "Key Required",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isRazorpayConfigured) AquaSuccess else AquaWarning,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = when (method) {
                                    PaymentMethod.RAZORPAY_TEST -> if (isRazorpayConfigured) {
                                        "Cards, UPI & Netbanking via Razorpay Test Checkout"
                                    } else {
                                        "Requires RAZORPAY_KEY_ID in AI Studio Secrets (no simulated approvals)"
                                    }
                                    PaymentMethod.CASH_ON_DELIVERY -> "Pay via cash or UPI upon delivery"
                                    PaymentMethod.DEALER_INVOICE -> "B2B Wholesale Invoice settled on Net-15 terms"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Order Summary Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Order Summary (${pricing.itemCount} items)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    cartItems.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${item.quantity} × ${item.product.name}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "₹${item.lineTotal.roundToInt()}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    SummaryRow("Subtotal", "₹${pricing.subtotal.roundToInt()}")
                    if (pricing.discountAmount > 0) {
                        SummaryRow("Discount", "-₹${pricing.discountAmount.roundToInt()}", AquaSuccess)
                    }
                    SummaryRow(
                        "Delivery Charges",
                        if (pricing.deliveryFee == 0.0) "FREE" else "₹${pricing.deliveryFee.roundToInt()}"
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    SummaryRow(
                        "Payable Total",
                        "₹${pricing.totalAmount.roundToInt()}",
                        MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (validationError != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = validationError.orEmpty(),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    validationError = null
                    val nameErr = FormValidators.validateFullName(fullName)
                    val phoneErr = FormValidators.validatePhone(phone, required = true)
                    val addrErr = FormValidators.validateDeliveryAddress(addressText)
                    when {
                        nameErr != null -> validationError = nameErr
                        phoneErr != null -> validationError = phoneErr
                        phone.trim().length > 24 -> validationError = "Mobile number cannot exceed 24 characters."
                        addrErr != null -> validationError = addrErr
                        !lat.isFinite() || lat !in -90.0..90.0 || !lng.isFinite() || lng !in -180.0..180.0 -> {
                            validationError = "Please select valid delivery coordinates on the map."
                        }
                        else -> {
                            val newOrderId = generateOrderNumber()
                            if (paymentMethod == PaymentMethod.RAZORPAY_TEST) {
                                pendingOrderId = newOrderId
                                showRazorpayDialog = true
                            } else {
                                onSubmitOrder(
                                    newOrderId,
                                    fullName.trim(),
                                    phone.trim(),
                                    addressText.trim(),
                                    lat,
                                    lng,
                                    paymentMethod,
                                    PaymentStatus.PENDING,
                                    null,
                                    null
                                )
                            }
                        }
                    }
                },
                enabled = !isBusy && cartItems.isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("checkout_place_order_btn")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(Icons.Default.ShoppingBag, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (paymentMethod == PaymentMethod.RAZORPAY_TEST)
                            "Pay ₹${pricing.totalAmount.roundToInt()} with Razorpay"
                        else
                            "Place Order • ₹${pricing.totalAmount.roundToInt()}"
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = valueColor)
    }
}
