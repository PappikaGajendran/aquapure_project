package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.CartItem
import com.example.domain.model.CustomerProfile
import com.example.domain.model.DealerApplication
import com.example.domain.model.DealerProduct
import com.example.domain.model.DealerStatus
import com.example.domain.model.OrderRecord
import com.example.domain.model.OrderType
import com.example.domain.model.Product
import com.example.domain.validation.FormValidators
import com.example.ui.theme.AquaWarning
import com.example.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DealerScreen(
    isAdmin: Boolean,
    profile: CustomerProfile?,
    dealerApplicationState: UiState<DealerApplication?>,
    productsState: UiState<List<Product>>,
    wholesalePricing: Map<String, DealerProduct>,
    dealerCart: List<CartItem>,
    ordersState: UiState<List<OrderRecord>>,
    isBusy: Boolean,
    onSubmitApplication: (
        businessName: String,
        ownerName: String,
        phone: String,
        gstNumber: String,
        city: String,
        address: String
    ) -> Unit,
    onAddBulkItem: (Product, DealerProduct, Int) -> Unit,
    onUpdateBulkQty: (String, Int, DealerProduct?) -> Unit,
    onRemoveBulkItem: (String) -> Unit,
    onClearBulkCart: () -> Unit,
    onProceedDealerCheckout: () -> Unit,
    onCancelOrder: (String) -> Unit,
    onSwitchToDealerAccount: () -> Unit,
    onAdminSyncCatalog: () -> Unit,
    onAdminQuickApproveSelf: () -> Unit
) {
    val dealerApplication = (dealerApplicationState as? UiState.Success)?.data
    val status = dealerApplication?.dealerStatus ?: DealerStatus.NONE
    val canAccessWholesale = dealerApplication?.isApprovedDealer == true

    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("AquaPure B2B Dealer Portal", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = when (dealerApplicationState) {
                            is UiState.Loading -> "Verifying dealer role & permissions..."
                            is UiState.Error -> "Dealer verification error"
                            is UiState.Success -> when {
                                canAccessWholesale -> "Role: DEALER • Wholesale Pricing Unlocked"
                                status == DealerStatus.PENDING -> "Role Pending Admin Approval"
                                status == DealerStatus.REJECTED -> "Application Declined — Update & Resubmit"
                                else -> "Customer Account — Dealer Role Required"
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (canAccessWholesale) {
                    IconButton(
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.testTag("dealer_cart_btn")
                    ) {
                        BadgedBox(
                            badge = {
                                if (dealerCart.isNotEmpty()) {
                                    Badge { Text(dealerCart.sumOf { it.quantity }.toString()) }
                                }
                            }
                        ) {
                            Icon(Icons.Default.ShoppingCart, contentDescription = "Dealer Bulk Cart")
                        }
                    }
                }
            }
        }

        if (isAdmin) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Admin Utilities (Authorized Email)", style = MaterialTheme.typography.titleSmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onAdminSyncCatalog,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Seed 56 Products")
                        }
                        if (dealerApplication != null && !canAccessWholesale) {
                            Button(
                                onClick = onAdminQuickApproveSelf,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("admin_approve_dealer_btn")
                            ) {
                                Text("Approve My Dealer")
                            }
                        }
                    }
                }
            }
        }

        when (dealerApplicationState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Checking B2B dealer authorization...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Unable to Verify Dealer Account", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(dealerApplicationState.message, color = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onSwitchToDealerAccount,
                        modifier = Modifier.height(48.dp).testTag("dealer_switch_account_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Dealer Login (Switch Account)")
                    }
                }
            }

            is UiState.Success -> {
                if (!canAccessWholesale) {
                    DealerOnboardingAndGate(
                        profile = profile,
                        existingApp = dealerApplication,
                        isBusy = isBusy,
                        onSubmitApplication = onSubmitApplication,
                        onSwitchToDealerAccount = onSwitchToDealerAccount
                    )
                } else {
                    val productCount = (productsState as? UiState.Success)?.data?.size ?: 56
                    val bulkUnits = dealerCart.sumOf { it.quantity }
                    val dealerOrderCount = (ordersState as? UiState.Success)?.data
                        ?.count { it.orderTypeEnum == OrderType.DEALER } ?: 0

                    SecondaryTabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("Wholesale ($productCount)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.testTag("dealer_tab_catalog")
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("Bulk Cart ($bulkUnits)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.testTag("dealer_tab_cart")
                        )
                        Tab(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            text = { Text("Orders ($dealerOrderCount)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.testTag("dealer_tab_orders")
                        )
                    }

                    when (selectedTab) {
                        0 -> DealerWholesaleCatalogTab(
                            dealerApplication = dealerApplication,
                            productsState = productsState,
                            wholesalePricing = wholesalePricing,
                            dealerCart = dealerCart,
                            onAddBulkItem = onAddBulkItem,
                            onUpdateBulkQty = onUpdateBulkQty,
                            onOpenBulkCart = { selectedTab = 1 }
                        )
                        1 -> DealerBulkCartTab(
                            dealerCart = dealerCart,
                            wholesalePricing = wholesalePricing,
                            onUpdateBulkQty = onUpdateBulkQty,
                            onRemoveBulkItem = onRemoveBulkItem,
                            onClearBulkCart = onClearBulkCart,
                            onBrowseWholesale = { selectedTab = 0 },
                            onProceedDealerCheckout = onProceedDealerCheckout
                        )
                        2 -> DealerOrdersTab(
                            ordersState = ordersState,
                            onCancelOrder = onCancelOrder,
                            onBrowseWholesale = { selectedTab = 0 }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DealerOnboardingAndGate(
    profile: CustomerProfile?,
    existingApp: DealerApplication?,
    isBusy: Boolean,
    onSubmitApplication: (String, String, String, String, String, String) -> Unit,
    onSwitchToDealerAccount: () -> Unit
) {
    var businessName by remember(existingApp?.businessName) { mutableStateOf(existingApp?.businessName.orEmpty()) }
    var ownerName by remember(existingApp?.ownerName, profile?.fullName) {
        mutableStateOf(existingApp?.ownerName ?: profile?.fullName.orEmpty())
    }
    var phone by remember(existingApp?.phone, profile?.phone) {
        mutableStateOf(existingApp?.phone ?: profile?.phone.orEmpty())
    }
    var gstNumber by remember(existingApp?.gstNumber) { mutableStateOf(existingApp?.gstNumber.orEmpty()) }
    var city by remember(existingApp?.city) { mutableStateOf(existingApp?.city.orEmpty()) }
    var address by remember(existingApp?.address) { mutableStateOf(existingApp?.address.orEmpty()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Explicit Customer-Restricted Role Guard + Dealer Login Switch
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dealer_access_restricted_card")
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Wholesale Access Restricted", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = "Customer accounts cannot access B2B wholesale pricing or place bulk dealer orders (enforced by Firestore security rules).",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedButton(
                    onClick = onSwitchToDealerAccount,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("dealer_switch_account_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Dealer Login (Switch Google Account)")
                }
            }
        }

        if (existingApp != null) {
            val isPending = existingApp.dealerStatus == DealerStatus.PENDING
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isPending) AquaWarning.copy(alpha = 0.14f) else MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isPending) Icons.Default.HourglassTop else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (isPending) AquaWarning else MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Role: ${existingApp.role} • Status: ${existingApp.status}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (isPending) {
                                "Your wholesale partner application for ${existingApp.businessName} is pending Admin approval. Wholesale rates unlock automatically once approved."
                            } else {
                                "Reason: ${existingApp.adminNotes ?: "Verification details required"}. Update and resubmit below."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text("Apply as an AquaPure B2B Dealer", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Unlock wholesale pricing across 56+ SKUs, MOQ bulk carts, Net-15 B2B invoicing, and live dealer order tracking.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = businessName,
            onValueChange = { businessName = it; errorText = null },
            label = { Text("Business / Firm Name") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("dealer_business_input")
        )
        OutlinedTextField(
            value = ownerName,
            onValueChange = { ownerName = it; errorText = null },
            label = { Text("Authorized Owner Name") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it; errorText = null },
            label = { Text("Business Mobile Number") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = gstNumber,
            onValueChange = { gstNumber = it.uppercase(); errorText = null },
            label = { Text("GSTIN / Business Tax ID") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = city,
            onValueChange = { city = it; errorText = null },
            label = { Text("City") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = address,
            onValueChange = { address = it; errorText = null },
            label = { Text("Warehouse / Shop Address") },
            minLines = 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (errorText != null) {
            Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error)
        }

        Button(
            onClick = {
                errorText = null
                val validationErr = FormValidators.validateDealerRegistration(
                    businessName = businessName,
                    ownerName = ownerName,
                    phone = phone,
                    gstNumber = gstNumber,
                    city = city,
                    address = address
                )
                if (validationErr != null) {
                    errorText = validationErr
                } else {
                    onSubmitApplication(businessName, ownerName, phone, gstNumber, city, address)
                }
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("dealer_submit_btn")
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Saving dealer details...")
            } else {
                Icon(Icons.Default.AddBusiness, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (existingApp == null) "Register as Dealer" else "Update Dealer Application")
            }
        }
    }
}
