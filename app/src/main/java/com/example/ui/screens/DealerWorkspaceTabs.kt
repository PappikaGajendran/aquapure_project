package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCartCheckout
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.domain.model.CartItem
import com.example.domain.model.DealerApplication
import com.example.domain.model.DealerProduct
import com.example.domain.model.OrderPricingCalculator
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.OrderType
import com.example.domain.model.Product
import com.example.domain.model.ProductCategory
import com.example.domain.validation.FormValidators
import com.example.ui.components.ProductVisualCard
import com.example.ui.theme.AquaSuccess
import com.example.viewmodel.UiState

@Composable
internal fun DealerWholesaleCatalogTab(
    dealerApplication: DealerApplication,
    productsState: UiState<List<Product>>,
    wholesalePricing: Map<String, DealerProduct>,
    dealerCart: List<CartItem>,
    onAddBulkItem: (Product, DealerProduct, Int) -> Unit,
    onUpdateBulkQty: (String, Int, DealerProduct?) -> Unit,
    onOpenBulkCart: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ProductCategory?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = AquaSuccess.copy(alpha = 0.12f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = AquaSuccess,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${dealerApplication.businessName} • GST ${dealerApplication.gstNumber}",
                        style = MaterialTheme.typography.labelLarge,
                        color = AquaSuccess
                    )
                }
                if (dealerCart.isNotEmpty()) {
                    Button(
                        onClick = onOpenBulkCart,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dealer_open_cart_banner_btn")
                    ) {
                        Text("Bulk Cart ₹${dealerCart.sumOf { it.lineTotal }.toInt()}")
                    }
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search wholesale catalog, SKUs, RO membranes...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("dealer_catalog_search")
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All Wholesale") }
                )
            }
            items(ProductCategory.entries) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat.shortLabel) }
                )
            }
        }

        when (productsState) {
            is UiState.Loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Loading wholesale catalog...", style = MaterialTheme.typography.bodyMedium)
                }
            }

            is UiState.Error -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(productsState.message, color = MaterialTheme.colorScheme.error)
                }
            }

            is UiState.Success -> {
                val filtered = remember(productsState.data, searchQuery, selectedCategory) {
                    FormValidators.filterCatalogProducts(productsState.data, searchQuery, selectedCategory)
                }
                if (filtered.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Inventory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("No Wholesale Products Found", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Try clearing your search or choosing another category.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { product ->
                            val pricing = wholesalePricing[product.id] ?: DealerProduct(
                                id = product.id,
                                productId = product.id,
                                sku = product.sku,
                                wholesalePrice = (product.customerPrice * 0.70).toInt().toDouble(),
                                minBulkQty = 5L,
                                bulkTierQty = 15L,
                                bulkTierDiscountPercent = 8.0
                            )
                            val guaranteedWholesale = minOf(
                                pricing.wholesalePrice,
                                (product.customerPrice - 1.0).coerceAtLeast(1.0)
                            )
                            val effectivePricing = pricing.copy(wholesalePrice = guaranteedWholesale)
                            val marginPct = if (product.customerPrice > 0.0) {
                                (((product.customerPrice - effectivePricing.wholesalePrice) / product.customerPrice) * 100.0)
                                    .toInt()
                                    .coerceAtLeast(1)
                            } else 30

                            val inCart = dealerCart.firstOrNull { it.product.id == product.id }

                            Card(
                                shape = RoundedCornerShape(16.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dealer_product_${product.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ProductVisualCard(
                                        product = product,
                                        showModelBadge = false,
                                        modifier = Modifier.size(72.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = product.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 2
                                        )
                                        Text(
                                            text = "${product.sku} • Stock: ${product.stockQuantity}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "₹${effectivePricing.wholesalePrice.toInt()}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "₹${product.customerPrice.toInt()}",
                                                style = MaterialTheme.typography.bodySmall,
                                                textDecoration = TextDecoration.LineThrough,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = AquaSuccess.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = "$marginPct% OFF",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = AquaSuccess,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "MOQ ${effectivePricing.minBulkQty} • ${effectivePricing.bulkTierQty}+ extra ${effectivePricing.bulkTierDiscountPercent.toInt()}% off",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    if (inCart == null) {
                                        Button(
                                            onClick = {
                                                onAddBulkItem(
                                                    product,
                                                    effectivePricing,
                                                    effectivePricing.minBulkQty.toInt()
                                                )
                                            },
                                            enabled = product.inStock,
                                            contentPadding = PaddingValues(horizontal = 12.dp),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("dealer_add_${product.id}")
                                        ) {
                                            Text(if (product.inStock) "+${effectivePricing.minBulkQty}" else "Out")
                                        }
                                    } else {
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = "${inCart.quantity} units",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                OutlinedButton(
                                                    onClick = {
                                                        val moq = effectivePricing.minBulkQty.toInt().coerceAtLeast(1)
                                                        onUpdateBulkQty(
                                                            product.id,
                                                            inCart.quantity - moq,
                                                            effectivePricing
                                                        )
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Text("-${effectivePricing.minBulkQty}")
                                                }
                                                Button(
                                                    onClick = {
                                                        val moq = effectivePricing.minBulkQty.toInt().coerceAtLeast(1)
                                                        onUpdateBulkQty(
                                                            product.id,
                                                            inCart.quantity + moq,
                                                            effectivePricing
                                                        )
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Text("+${effectivePricing.minBulkQty}")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DealerBulkCartTab(
    dealerCart: List<CartItem>,
    wholesalePricing: Map<String, DealerProduct>,
    onUpdateBulkQty: (String, Int, DealerProduct?) -> Unit,
    onRemoveBulkItem: (String) -> Unit,
    onClearBulkCart: () -> Unit,
    onBrowseWholesale: () -> Unit,
    onProceedDealerCheckout: () -> Unit
) {
    if (dealerCart.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.ShoppingCartCheckout,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text("Bulk Order Cart is Empty", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Add MOQ wholesale packs from the catalog to get B2B volume discounts & Net-15 invoicing.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onBrowseWholesale,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Browse Wholesale Catalog")
            }
        }
        return
    }

    val pricingSummary = remember(dealerCart) {
        OrderPricingCalculator.calculate(dealerCart, OrderType.DEALER)
    }
    val retailTotal = dealerCart.sumOf { it.product.customerPrice * it.quantity }
    val dealerSavings = (retailTotal - pricingSummary.totalAmount).coerceAtLeast(0.0)

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Bulk Cart (${pricingSummary.itemCount} units)",
                style = MaterialTheme.typography.titleMedium
            )
            TextButton(
                onClick = onClearBulkCart,
                modifier = Modifier.testTag("dealer_cart_clear_btn")
            ) {
                Text("Clear Cart", color = MaterialTheme.colorScheme.error)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(dealerCart, key = { it.product.id }) { item ->
                val dp = wholesalePricing[item.product.id]
                val step = (dp?.minBulkQty?.toInt() ?: item.minOrderQty).coerceAtLeast(1)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProductVisualCard(
                            product = item.product,
                            showModelBadge = false,
                            modifier = Modifier.size(68.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.product.name, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                            Text(
                                text = "₹${item.unitPrice.toInt()} / unit (MOQ $step)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onUpdateBulkQty(item.product.id, item.quantity - step, dp) }
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Decrease MOQ pack")
                                }
                                Text("${item.quantity}", style = MaterialTheme.typography.titleMedium)
                                IconButton(
                                    onClick = { onUpdateBulkQty(item.product.id, item.quantity + step, dp) }
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Increase MOQ pack")
                                }
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            IconButton(onClick = { onRemoveBulkItem(item.product.id) }) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Remove bulk item",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                            Text(
                                text = "₹${item.lineTotal.toInt()}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Surface(tonalElevation = 6.dp, shadowElevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total B2B Margin Saved vs MRP", style = MaterialTheme.typography.bodySmall, color = AquaSuccess)
                    Text("₹${dealerSavings.toInt()}", style = MaterialTheme.typography.bodySmall, color = AquaSuccess, fontWeight = FontWeight.Bold)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Freight / B2B Shipping", style = MaterialTheme.typography.bodySmall)
                    Text("FREE", style = MaterialTheme.typography.bodySmall, color = AquaSuccess, fontWeight = FontWeight.Bold)
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Bulk Subtotal", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "₹${pricingSummary.totalAmount.toInt()}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onProceedDealerCheckout,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("dealer_proceed_checkout_btn")
                ) {
                    Text("Proceed to Bulk Checkout")
                }
            }
        }
    }
}

@Composable
internal fun DealerOrdersTab(
    ordersState: UiState<List<OrderRecord>>,
    onCancelOrder: (String) -> Unit,
    onBrowseWholesale: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf(OrderFilterTab.ALL) }
    var inspectedOrderNumber by remember { mutableStateOf<String?>(null) }

    val allDealerOrders = (ordersState as? UiState.Success)?.data
        .orEmpty()
        .filter { it.orderTypeEnum == OrderType.DEALER }

    val inspectedOrder = inspectedOrderNumber?.let { target ->
        allDealerOrders.firstOrNull { it.orderNumber == target }
    }

    if (inspectedOrder != null) {
        OrderDetailAndTrackingDialog(
            order = inspectedOrder,
            onDismiss = { inspectedOrderNumber = null },
            onCancelOrder = onCancelOrder
        )
    }

    when (ordersState) {
        is UiState.Loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }

        is UiState.Error -> Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(ordersState.message, color = MaterialTheme.colorScheme.error)
        }

        is UiState.Success -> {
            if (allDealerOrders.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalShipping,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(60.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("No Dealer Bulk Orders Yet", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Place wholesale MOQ orders from your Bulk Cart to track freight & Net-15 invoices here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onBrowseWholesale,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Order Wholesale Stock")
                    }
                }
            } else {
                val filtered = remember(allDealerOrders, selectedFilter) {
                    when (selectedFilter) {
                        OrderFilterTab.ALL -> allDealerOrders
                        OrderFilterTab.PENDING -> allDealerOrders.filter { it.orderStatusEnum == OrderStatus.PLACED }
                        OrderFilterTab.CONFIRMED -> allDealerOrders.filter { it.orderStatusEnum == OrderStatus.CONFIRMED }
                        OrderFilterTab.SHIPPED -> allDealerOrders.filter {
                            it.orderStatusEnum == OrderStatus.PACKED || it.orderStatusEnum == OrderStatus.SHIPPED
                        }
                        OrderFilterTab.DELIVERED -> allDealerOrders.filter { it.orderStatusEnum == OrderStatus.DELIVERED }
                        OrderFilterTab.CANCELLED -> allDealerOrders.filter {
                            it.orderStatusEnum == OrderStatus.CANCELLED || it.orderStatusEnum == OrderStatus.REJECTED
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(OrderFilterTab.entries) { filterTab ->
                            FilterChip(
                                selected = selectedFilter == filterTab,
                                onClick = { selectedFilter = filterTab },
                                label = { Text(filterTab.label) },
                                modifier = Modifier.testTag("dealer_order_filter_${filterTab.name.lowercase()}")
                            )
                        }
                    }

                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No ${selectedFilter.label.lowercase()} dealer orders.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filtered, key = { it.orderNumber.ifBlank { it.id } }) { order ->
                                OrderCard(
                                    order = order,
                                    onInspectOrder = { inspectedOrderNumber = order.orderNumber },
                                    onCancelOrder = onCancelOrder
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
