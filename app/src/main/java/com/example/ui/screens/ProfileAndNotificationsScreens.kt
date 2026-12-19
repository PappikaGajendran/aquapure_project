package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.CustomerAddress
import com.example.domain.model.CustomerNotification
import com.example.domain.model.CustomerProfile
import com.example.domain.model.NotificationType
import com.example.domain.validation.FormValidators
import com.example.ui.components.OsmMapPickerDialog
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun ProfileScreen(
    profile: CustomerProfile?,
    addresses: List<CustomerAddress>,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onUpdateProfile: (String, String) -> Unit,
    onSaveAddress: (CustomerAddress) -> Unit,
    onDeleteAddress: (String) -> Unit,
    onOpenOrders: () -> Unit,
    onOpenServices: () -> Unit,
    onOpenDealer: () -> Unit,
    onShowMessage: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var showEditDialog by remember { mutableStateOf(false) }
    var showAddAddressDialog by remember { mutableStateOf(false) }
    var showOsmForAddress by remember { mutableStateOf(false) }

    var addrLabel by remember { mutableStateOf("Home") }
    var addrPhone by remember(profile?.phone) { mutableStateOf(profile?.phone.orEmpty()) }
    var addrLine by remember { mutableStateOf("") }
    var addrCity by remember { mutableStateOf("") }
    var addrPin by remember { mutableStateOf("") }
    var addrLat by remember { mutableDoubleStateOf(19.0760) }
    var addrLng by remember { mutableDoubleStateOf(72.8777) }

    if (showEditDialog) {
        var nameInput by remember(profile?.fullName) { mutableStateOf(profile?.fullName.orEmpty()) }
        var phoneInput by remember(profile?.phone) { mutableStateOf(profile?.phone.orEmpty()) }
        var nameError by remember { mutableStateOf<String?>(null) }
        var phoneError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = {
                            nameInput = it
                            nameError = null
                        },
                        label = { Text("Full Name") },
                        isError = nameError != null,
                        supportingText = nameError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        modifier = Modifier.testTag("profile_name_input")
                    )
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = {
                            phoneInput = it
                            phoneError = null
                        },
                        label = { Text("Mobile Number") },
                        isError = phoneError != null,
                        supportingText = phoneError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        modifier = Modifier.testTag("profile_phone_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val nErr = FormValidators.validateFullName(nameInput)
                        val pErr = FormValidators.validatePhone(phoneInput, required = false)
                        nameError = nErr
                        phoneError = pErr
                        if (nErr == null && pErr == null) {
                            onUpdateProfile(nameInput.trim(), phoneInput.trim())
                            showEditDialog = false
                        }
                    },
                    modifier = Modifier.testTag("profile_save_btn")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showOsmForAddress) {
        OsmMapPickerDialog(
            initialLat = addrLat,
            initialLng = addrLng,
            onConfirm = { picked ->
                addrLat = picked.latitude
                addrLng = picked.longitude
                addrLine = picked.addressLine
                val parts = picked.cityAndPin.split(" - ")
                if (parts.isNotEmpty() && parts[0].isNotBlank()) addrCity = parts[0]
                if (parts.size > 1 && parts[1].isNotBlank()) addrPin = parts[1]
                showOsmForAddress = false
            },
            onDismiss = { showOsmForAddress = false }
        )
    }

    if (showAddAddressDialog) {
        var addrFormError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAddAddressDialog = false },
            title = { Text("Save Delivery Address") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = addrLabel,
                        onValueChange = {
                            addrLabel = it
                            addrFormError = null
                        },
                        label = { Text("Label (Home / Office)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = addrPhone,
                        onValueChange = {
                            addrPhone = it
                            addrFormError = null
                        },
                        label = { Text("Mobile Number") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = addrLine,
                        onValueChange = {
                            addrLine = it
                            addrFormError = null
                        },
                        label = { Text("Street / Flat Address") },
                        minLines = 2
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = addrCity,
                            onValueChange = {
                                addrCity = it
                                addrFormError = null
                            },
                            label = { Text("City") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = addrPin,
                            onValueChange = {
                                addrPin = it
                                addrFormError = null
                            },
                            label = { Text("Pincode") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (addrFormError != null) {
                        Text(
                            text = addrFormError.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    OutlinedButton(
                        onClick = { showOsmForAddress = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Pick on OpenStreetMap")
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val phoneErr = FormValidators.validatePhone(addrPhone, required = true)
                    val err = FormValidators.validateAddress(addrLine, addrCity, addrPin)
                    when {
                        phoneErr != null -> addrFormError = phoneErr
                        addrPhone.trim().length > 24 -> addrFormError = "Mobile number cannot exceed 24 characters."
                        err != null -> addrFormError = err
                        else -> {
                            onSaveAddress(
                                CustomerAddress(
                                    label = addrLabel.trim().ifBlank { "Home" },
                                    recipientName = profile?.fullName?.trim()?.ifBlank { "Customer" } ?: "Customer",
                                    phone = addrPhone.trim(),
                                    addressLine = addrLine.trim(),
                                    city = addrCity.trim(),
                                    pincode = addrPin.trim(),
                                    latitude = addrLat,
                                    longitude = addrLng,
                                    defaultAddress = addresses.isEmpty()
                                )
                            )
                            showAddAddressDialog = false
                        }
                    }
                }) { Text("Save Address") }
            },
            dismissButton = {
                TextButton(onClick = { showAddAddressDialog = false }) { Text("Cancel") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile?.fullName ?: "AquaPure Member", style = MaterialTheme.typography.titleLarge)
                        Text(profile?.email.orEmpty(), style = MaterialTheme.typography.bodySmall)
                        if (profile != null && profile.phone.isNotBlank()) {
                            Text(profile.phone, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    IconButton(onClick = { showEditDialog = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit profile")
                    }
                }
            }
        }

        // Referral card
        item {
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Refer & Earn ₹500", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Code: ${profile?.referralCode ?: "AQUAPURE"} • Credits: ₹${profile?.referralCredits ?: 0}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = {
                        val code = profile?.referralCode ?: "AQUAPURE"
                        clipboard.setText(AnnotatedString(code))
                        onShowMessage("Referral code $code copied")
                    }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy referral code")
                    }
                }
            }
        }

        // Appearance toggle
        item {
            Card(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Dark Ocean Theme", style = MaterialTheme.typography.titleSmall)
                            Text("Switch between light & dark mode", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Switch(
                        checked = isDarkMode,
                        onCheckedChange = onToggleDarkMode,
                        modifier = Modifier.testTag("theme_dark_switch")
                    )
                }
            }
        }

        // Quick Links
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onOpenOrders, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Orders")
                }
                OutlinedButton(onClick = onOpenServices, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Services")
                }
                OutlinedButton(onClick = onOpenDealer, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Dealer")
                }
            }
        }

        // Saved Addresses
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Saved Delivery Addresses", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { showAddAddressDialog = true }) {
                    Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add New")
                }
            }
        }

        if (addresses.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "No saved addresses yet. Add a home or office location with OpenStreetMap.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(addresses, key = { it.id }) { addr ->
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(addr.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(addr.formattedAddress(), style = MaterialTheme.typography.bodySmall)
                            Text(
                                "OSM: ${"%.4f".format(addr.latitude)}, ${"%.4f".format(addr.longitude)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { onDeleteAddress(addr.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete address", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Sign out
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("profile_sign_out_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    notifications: List<CustomerNotification>,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.US) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notifications") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (notifications.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Default.Notifications,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text("No Notifications Yet", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Order confirmations, Razorpay receipts, and service updates will appear here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(notifications, key = { it.id }) { notif ->
                    val icon = when (notif.notificationType) {
                        NotificationType.PAYMENT -> Icons.Default.Payment
                        NotificationType.SERVICE -> Icons.Default.Build
                        NotificationType.DELIVERY -> Icons.Default.LocalShipping
                        NotificationType.DEALER -> Icons.Default.Storefront
                        NotificationType.ORDER -> Icons.Default.Notifications
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = if (notif.readFlag) 1.dp else 5.dp,
                        color = if (notif.readFlag) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onMarkRead(notif.id) }
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(notif.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(notif.body, style = MaterialTheme.typography.bodySmall)
                                val ts = notif.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Just now"
                                Text(ts, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
