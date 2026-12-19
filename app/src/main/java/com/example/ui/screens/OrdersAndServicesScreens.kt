package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.domain.model.CustomerProfile
import com.example.domain.model.OrderPricingCalculator
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderStatus
import com.example.domain.model.OrderType
import com.example.domain.model.PaymentStatus
import com.example.domain.model.ServiceBooking
import com.example.domain.model.ServiceStatus
import com.example.ui.components.OsmMapPickerDialog
import com.example.ui.theme.AquaSuccess
import com.example.ui.theme.AquaWarning
import com.example.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal enum class OrderFilterTab(val label: String) {
    ALL("All"),
    PENDING("Pending"),
    CONFIRMED("Confirmed"),
    SHIPPED("Shipped"),
    DELIVERED("Delivered"),
    CANCELLED("Cancelled")
}

@Composable
fun OrdersScreen(
    ordersState: UiState<List<OrderRecord>>,
    onCancelOrder: (String) -> Unit,
    onShopNow: () -> Unit,
    isBusy: Boolean = false
) {
    var selectedFilter by remember { mutableStateOf(OrderFilterTab.ALL) }
    var inspectedOrderNumber by remember { mutableStateOf<String?>(null) }
    var confirmCancelOrderNumber by remember { mutableStateOf<String?>(null) }

    val allOrders = (ordersState as? UiState.Success)?.data.orEmpty()
    val liveInspectedOrder = inspectedOrderNumber?.let { target ->
        allOrders.firstOrNull { it.orderNumber == target }
    }

    if (confirmCancelOrderNumber != null) {
        val targetOrder = confirmCancelOrderNumber.orEmpty()
        AlertDialog(
            onDismissRequest = { confirmCancelOrderNumber = null },
            title = { Text("Cancel Order?") },
            text = { Text("Are you sure you want to cancel order $targetOrder? This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmCancelOrderNumber = null
                        onCancelOrder(targetOrder)
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Yes, Cancel")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmCancelOrderNumber = null }) {
                    Text("Keep Order")
                }
            }
        )
    }

    if (liveInspectedOrder != null) {
        OrderDetailAndTrackingDialog(
            order = liveInspectedOrder,
            isBusy = isBusy,
            onDismiss = { inspectedOrderNumber = null },
            onCancelOrder = { orderNum ->
                confirmCancelOrderNumber = orderNum
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("My Orders", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Real-time Firestore order history, details & delivery tracking",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        when (ordersState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(ordersState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val orders = ordersState.data
                if (orders.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.LocalShipping,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("No Orders Placed Yet", style = MaterialTheme.typography.titleLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Your placed orders with unique AquaPure Order IDs will appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = onShopNow) {
                            Text("Explore Purifiers")
                        }
                    }
                } else {
                    val filteredOrders = remember(orders, selectedFilter) {
                        when (selectedFilter) {
                            OrderFilterTab.ALL -> orders
                            OrderFilterTab.PENDING -> orders.filter { it.orderStatusEnum == OrderStatus.PLACED }
                            OrderFilterTab.CONFIRMED -> orders.filter { it.orderStatusEnum == OrderStatus.CONFIRMED }
                            OrderFilterTab.SHIPPED -> orders.filter {
                                it.orderStatusEnum == OrderStatus.PACKED || it.orderStatusEnum == OrderStatus.SHIPPED
                            }
                            OrderFilterTab.DELIVERED -> orders.filter { it.orderStatusEnum == OrderStatus.DELIVERED }
                            OrderFilterTab.CANCELLED -> orders.filter {
                                it.orderStatusEnum == OrderStatus.CANCELLED || it.orderStatusEnum == OrderStatus.REJECTED
                            }
                        }
                    }

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(OrderFilterTab.entries) { filterTab ->
                            FilterChip(
                                selected = selectedFilter == filterTab,
                                onClick = { selectedFilter = filterTab },
                                label = { Text(filterTab.label) },
                                modifier = Modifier.testTag("order_filter_${filterTab.name.lowercase()}")
                            )
                        }
                    }

                    if (filteredOrders.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No ${selectedFilter.label.lowercase()} orders found.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filteredOrders, key = { it.orderNumber.ifBlank { it.id } }) { order ->
                                OrderCard(
                                    order = order,
                                    isBusy = isBusy,
                                    onInspectOrder = { inspectedOrderNumber = order.orderNumber },
                                    onCancelOrder = { orderNum -> confirmCancelOrderNumber = orderNum }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun OrderCard(
    order: OrderRecord,
    onInspectOrder: () -> Unit,
    onCancelOrder: (String) -> Unit,
    isBusy: Boolean = false
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }
    val dateText = order.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Just now"
    val statusColor = statusColorFor(order.orderStatusEnum)
    val stepIdx = OrderPricingCalculator.trackingStepIndex(order.orderStatusEnum)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInspectOrder)
            .testTag("order_card_${order.orderNumber}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = order.orderNumber,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (order.orderTypeEnum == OrderType.DEALER) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = "B2B BULK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        dateText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(shape = RoundedCornerShape(8.dp), color = statusColor.copy(alpha = 0.14f)) {
                    Text(
                        text = order.orderStatusEnum.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (stepIdx >= 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val steps = listOf("Pending", "Confirmed", "Shipped", "Delivered")
                    steps.forEachIndexed { idx, label ->
                        val reached = idx <= stepIdx
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(
                                        if (reached) statusColor
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (reached) statusColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (idx == stepIdx) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            HorizontalDivider()

            order.lineItems.take(3).forEach { line ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "${line.qty} × ${line.name}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "₹${(line.qty * line.unitPrice).toInt()}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (order.lineItems.size > 3) {
                Text(
                    "+ ${order.lineItems.size - 3} more item(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider()

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Deliver to: ${order.deliveryAddress}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                    Text(
                        text = "Payment: ${order.paymentStatusEnum.name} • ${order.paymentMethodEnum.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (order.paymentStatusEnum == PaymentStatus.PAID) AquaSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!order.razorpayPaymentId.isNullOrBlank()) {
                        Text(
                            text = "Razorpay ID: ${order.razorpayPaymentId}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Total", style = MaterialTheme.typography.labelSmall)
                    Text(
                        "₹${order.totalAmount.toInt()}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onInspectOrder,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("order_track_${order.orderNumber}")
                ) {
                    Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Track & Details")
                }

                if (order.orderStatusEnum == OrderStatus.PLACED) {
                    TextButton(
                        onClick = { onCancelOrder(order.orderNumber) },
                        enabled = !isBusy,
                        modifier = Modifier.testTag("order_cancel_${order.orderNumber}")
                    ) {
                        Text("Cancel Order", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
internal fun OrderDetailAndTrackingDialog(
    order: OrderRecord,
    onDismiss: () -> Unit,
    onCancelOrder: (String) -> Unit,
    isBusy: Boolean = false
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }
    val createdText = order.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Just now"
    val updatedText = order.updatedAt?.toDate()?.let { dateFmt.format(it) } ?: createdText
    val statusColor = statusColorFor(order.orderStatusEnum)
    val currentStep = OrderPricingCalculator.trackingStepIndex(order.orderStatusEnum)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Order Details & Tracking", style = MaterialTheme.typography.titleLarge)
                        Text(
                            order.orderNumber,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close order details")
                    }
                }

                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Status & Live Tracking Timeline
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Live Order Tracking", style = MaterialTheme.typography.titleMedium)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = statusColor.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = order.orderStatusEnum.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (currentStep < 0) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Default.Cancel,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                "Order ${order.orderStatusEnum.label}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                            Text(
                                                "Updated: $updatedText",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }
                            } else {
                                val milestones = listOf(
                                    "Pending" to "Order placed with ID ${order.orderNumber}",
                                    "Confirmed" to "Verified by AquaPure Operations",
                                    "Shipped" to if (order.orderStatusEnum == OrderStatus.PACKED) {
                                        "Packed and ready for dispatch"
                                    } else {
                                        "Dispatched for delivery to your pinned address"
                                    },
                                    "Delivered" to "Delivered to recipient"
                                )
                                milestones.forEachIndexed { idx, (title, subtitle) ->
                                    val completed = idx <= currentStep
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Box(
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = if (completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                                    contentDescription = title,
                                                    tint = if (completed) statusColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                            if (idx < milestones.lastIndex) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(2.dp)
                                                        .height(22.dp)
                                                        .background(
                                                            if (idx < currentStep) statusColor
                                                            else MaterialTheme.colorScheme.outlineVariant
                                                        )
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.padding(bottom = 8.dp)) {
                                            Text(
                                                title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = if (idx == currentStep) FontWeight.Bold else FontWeight.Medium,
                                                color = if (completed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            Text(
                                text = "Placed: $createdText • Last Synced: $updatedText",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Ordered Items
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Ordered Products (${order.itemCount})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            order.lineItems.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${item.qty} × ${item.name}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            "SKU: ${item.sku.ifBlank { "AQP" }} • ₹${item.unitPrice.toInt()} each",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        "₹${(item.qty * item.unitPrice).toInt()}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            DetailRow("Subtotal", "₹${order.subtotal.toInt()}")
                            if (order.discountAmount > 0.0) {
                                DetailRow("Instant Savings", "-₹${order.discountAmount.toInt()}", AquaSuccess)
                            }
                            DetailRow(
                                "Delivery Fee",
                                if (order.deliveryFee == 0.0) "FREE" else "₹${order.deliveryFee.toInt()}"
                            )
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            DetailRow("Total Paid / Payable", "₹${order.totalAmount.toInt()}", MaterialTheme.colorScheme.primary)
                        }
                    }

                    // Delivery & Payment Info
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Delivery & Payment Info", style = MaterialTheme.typography.titleMedium)
                            Text("Recipient: ${order.customerName} (${order.customerPhone})", style = MaterialTheme.typography.bodySmall)
                            Text("Email: ${order.customerEmail}", style = MaterialTheme.typography.bodySmall)
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "${order.deliveryAddress} (${"%.4f".format(order.latitude)}, ${"%.4f".format(order.longitude)})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                            Text(
                                "Method: ${order.paymentMethodEnum.label} • Status: ${order.paymentStatusEnum.name}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (!order.razorpayPaymentId.isNullOrBlank()) {
                                Text(
                                    "Razorpay Payment ID: ${order.razorpayPaymentId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                "Email Dispatch: ${order.emailStatus}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "SMS Dispatch: ${order.smsStatus}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (order.orderStatusEnum == OrderStatus.PLACED) {
                        OutlinedButton(
                            onClick = { onCancelOrder(order.orderNumber) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel Order")
                        }
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

@Composable
private fun statusColorFor(status: OrderStatus): Color = when (status) {
    OrderStatus.DELIVERED -> AquaSuccess
    OrderStatus.CANCELLED, OrderStatus.REJECTED -> MaterialTheme.colorScheme.error
    OrderStatus.PLACED -> AquaWarning
    else -> MaterialTheme.colorScheme.primary
}

@Composable
fun ServicesScreen(
    profile: CustomerProfile?,
    bookingsState: UiState<List<ServiceBooking>>,
    isBusy: Boolean,
    onBookService: (
        customerName: String,
        customerPhone: String,
        serviceCategory: String,
        purifierModel: String,
        preferredDate: String,
        address: String,
        latitude: Double,
        longitude: Double,
        notes: String
    ) -> Unit,
    onCancelBooking: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val serviceCategories = listOf(
        "Routine RO Service",
        "Filter Replacement",
        "Membrane Change",
        "New Installation",
        "Leakage & Pump Repair",
        "Water TDS Check"
    )
    val purifierModels = listOf(
        "AquaPure Glacier RO+UV+UF Pro",
        "AquaPure UnderSink Stealth 800G",
        "AquaPure Copper-Guard RO+UV",
        "AquaPure Mineralize Alkaline",
        "Other / Universal RO Brand"
    )

    var selectedCategory by remember { mutableStateOf(serviceCategories.first()) }
    var selectedModel by remember { mutableStateOf(purifierModels.first()) }
    var customerName by remember(profile?.fullName) { mutableStateOf(profile?.fullName.orEmpty()) }
    var customerPhone by remember(profile?.phone) { mutableStateOf(profile?.phone.orEmpty()) }
    var preferredDate by remember {
        mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis() + 86_400_000L)))
    }
    var address by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var lat by remember { mutableDoubleStateOf(19.0760) }
    var lng by remember { mutableDoubleStateOf(72.8777) }
    var showOsmPicker by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }

    if (showOsmPicker) {
        OsmMapPickerDialog(
            initialLat = lat,
            initialLng = lng,
            onConfirm = { picked ->
                lat = picked.latitude
                lng = picked.longitude
                address = listOf(picked.addressLine, picked.cityAndPin).filter { it.isNotBlank() }.joinToString(", ")
                showOsmPicker = false
            },
            onDismiss = { showOsmPicker = false }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Column {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("RO Service & AMC Desk", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Schedule certified AquaPure water technicians",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Book Service") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Booking History") }
                    )
                }
            }
        }

        if (selectedTab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Image(
                        painter = painterResource(id = R.drawable.img_service_banner),
                        contentDescription = "Water purifier service technician",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                }

                item {
                    Text("Service Category", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(serviceCategories) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat) }
                            )
                        }
                    }
                }

                item {
                    Text("Purifier Model", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(purifierModels) { mdl ->
                            FilterChip(
                                selected = selectedModel == mdl,
                                onClick = { selectedModel = mdl },
                                label = { Text(mdl) }
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = { Text("Contact Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it },
                        label = { Text("Mobile Number") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    OutlinedTextField(
                        value = preferredDate,
                        onValueChange = { preferredDate = it },
                        label = { Text("Preferred Date (YYYY-MM-DD)") },
                        leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Service Visit Address") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showOsmPicker = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Select Service Pin on OpenStreetMap")
                    }
                }

                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Issue Notes / TDS Reading (Optional)") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (formError != null) {
                    item {
                        Text(formError.orEmpty(), color = MaterialTheme.colorScheme.error)
                    }
                }

                item {
                    Button(
                        onClick = {
                            formError = null
                            when {
                                customerName.isBlank() -> formError = "Enter your name"
                                customerPhone.trim().length < 6 -> formError = "Enter a valid phone number"
                                preferredDate.trim().length < 4 -> formError = "Enter preferred date"
                                address.trim().length < 4 -> formError = "Enter or pin service address"
                                else -> {
                                    onBookService(
                                        customerName,
                                        customerPhone,
                                        selectedCategory,
                                        selectedModel,
                                        preferredDate,
                                        address,
                                        lat,
                                        lng,
                                        notes
                                    )
                                    selectedTab = 1
                                }
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("service_submit_btn")
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Submit Service Request")
                    }
                }
            }
        } else {
            when (bookingsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(bookingsState.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    val bookings = bookingsState.data
                    if (bookings.isEmpty()) {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text("No service bookings yet. Schedule a visit anytime!", style = MaterialTheme.typography.bodyLarge)
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(bookings, key = { it.bookingCode.ifBlank { it.id } }) { booking ->
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(booking.bookingCode, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    booking.statusEnum.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        Text(booking.serviceCategory, style = MaterialTheme.typography.titleMedium)
                                        Text("Model: ${booking.purifierModel}", style = MaterialTheme.typography.bodySmall)
                                        Text("Preferred Date: ${booking.preferredDate}", style = MaterialTheme.typography.bodySmall)
                                        Text("Address: ${booking.address}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (!booking.technicianName.isNullOrBlank()) {
                                            Text("Technician: ${booking.technicianName}", style = MaterialTheme.typography.labelMedium, color = Color(0xFF059669))
                                        }
                                        if (booking.statusEnum == ServiceStatus.REQUESTED) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                                TextButton(onClick = { onCancelBooking(booking.bookingCode) }) {
                                                    Text("Cancel Request", color = MaterialTheme.colorScheme.error)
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
