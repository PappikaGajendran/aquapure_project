package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.repository.attemptAutoSignIn
import com.example.data.repository.onGoogleSignInClicked
import com.example.domain.model.AuthEntryMode
import com.example.domain.model.PendingDealerRegistration
import com.example.domain.validation.FormValidators

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    initialMode: AuthEntryMode = AuthEntryMode.CUSTOMER,
    onAuthSuccess: (AuthEntryMode, PendingDealerRegistration?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var entryMode by remember(initialMode) { mutableStateOf(initialMode) }
    var isLoading by remember { mutableStateOf(false) }
    var isCheckingSession by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Dealer registration form fields (only used in DEALER_REGISTER mode)
    var businessName by remember { mutableStateOf("") }
    var ownerName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var gstNumber by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }

    LaunchedEffect(initialMode) {
        if (initialMode == AuthEntryMode.DEALER_LOGIN) {
            isCheckingSession = false
            return@LaunchedEffect
        }
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isCheckingSession = false
                onAuthSuccess(entryMode, null)
            },
            onUnauthenticated = {
                isCheckingSession = false
            },
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                modifier = Modifier.size(80.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.WaterDrop,
                        contentDescription = "AquaPure Logo",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "AquaPure",
                style = MaterialTheme.typography.displaySmall,
                color = Color.White
            )
            Text(
                text = "Smart Water Solutions",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.9f)
            )

            Spacer(modifier = Modifier.height(18.dp))

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val selectedIndex = entryMode.ordinal
                    SecondaryTabRow(selectedTabIndex = selectedIndex) {
                        Tab(
                            selected = entryMode == AuthEntryMode.CUSTOMER,
                            onClick = {
                                entryMode = AuthEntryMode.CUSTOMER
                                errorMessage = null
                            },
                            text = { Text("Customer", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.testTag("auth_mode_customer")
                        )
                        Tab(
                            selected = entryMode == AuthEntryMode.DEALER_LOGIN,
                            onClick = {
                                entryMode = AuthEntryMode.DEALER_LOGIN
                                errorMessage = null
                            },
                            text = { Text("Dealer Login", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.testTag("auth_mode_dealer_login")
                        )
                        Tab(
                            selected = entryMode == AuthEntryMode.DEALER_REGISTER,
                            onClick = {
                                entryMode = AuthEntryMode.DEALER_REGISTER
                                errorMessage = null
                            },
                            text = { Text("Dealer Join", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.testTag("auth_mode_dealer_register")
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (entryMode != AuthEntryMode.DEALER_REGISTER) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_purifier),
                            contentDescription = "AquaPure Smart Water Purifier",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(145.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                    }

                    when (entryMode) {
                        AuthEntryMode.CUSTOMER -> {
                            Text(
                                text = "Pure Hydration, Engineered",
                                style = MaterialTheme.typography.headlineSmall,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Shop 56+ certified RO purifiers, mineral cartridges & book doorstep technician maintenance.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            AuthFeatureRow(
                                icon = Icons.Default.VerifiedUser,
                                text = "Role-secured Customer & B2B Dealer accounts"
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            AuthFeatureRow(
                                icon = Icons.Default.LocalShipping,
                                text = "OpenStreetMap pin delivery & live order tracking"
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            AuthFeatureRow(
                                icon = Icons.Default.Build,
                                text = "Instant technician booking & smart service history"
                            )
                        }

                        AuthEntryMode.DEALER_LOGIN -> {
                            Text(
                                text = "Authorized Dealer Sign In",
                                style = MaterialTheme.typography.headlineSmall,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Sign in with your verified B2B Dealer Google account to unlock wholesale rates, MOQ bulk carts & dealer order tracking.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            AuthFeatureRow(
                                icon = Icons.Default.Storefront,
                                text = "Wholesale pricing lower than retail across 56+ SKUs"
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            AuthFeatureRow(
                                icon = Icons.Default.LocalShipping,
                                text = "MOQ bulk cart, Net-15 invoice & bulk order dispatch"
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            AuthFeatureRow(
                                icon = Icons.Default.VerifiedUser,
                                text = "Role-protected B2B portal enforced by Firestore rules"
                            )
                        }

                        AuthEntryMode.DEALER_REGISTER -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddBusiness,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Dealer Partner Registration",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Submit your firm & GST details, then verify with your Dealer Google account.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = businessName,
                                onValueChange = { businessName = it; errorMessage = null },
                                label = { Text("Business / Firm Name") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("auth_dealer_business_input")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = ownerName,
                                onValueChange = { ownerName = it; errorMessage = null },
                                label = { Text("Authorized Owner Name") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("auth_dealer_owner_input")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it; errorMessage = null },
                                label = { Text("Business Mobile (10-15 digits)") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("auth_dealer_phone_input")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = gstNumber,
                                    onValueChange = { gstNumber = it.uppercase(); errorMessage = null },
                                    label = { Text("GSTIN / Tax ID") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("auth_dealer_gst_input")
                                )
                                OutlinedTextField(
                                    value = city,
                                    onValueChange = { city = it; errorMessage = null },
                                    label = { Text("City") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("auth_dealer_city_input")
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = address,
                                onValueChange = { address = it; errorMessage = null },
                                label = { Text("Warehouse / Shop Address") },
                                minLines = 2,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("auth_dealer_address_input")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    AnimatedVisibility(visible = errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    val primaryActionTag = when (entryMode) {
                        AuthEntryMode.CUSTOMER -> "google_sign_in_button"
                        AuthEntryMode.DEALER_LOGIN -> "dealer_login_button"
                        AuthEntryMode.DEALER_REGISTER -> "dealer_register_button"
                    }

                    Button(
                        onClick = {
                            errorMessage = null
                            var pendingReg: PendingDealerRegistration? = null
                            if (entryMode == AuthEntryMode.DEALER_REGISTER) {
                                val formErr = FormValidators.validateDealerRegistration(
                                    businessName = businessName,
                                    ownerName = ownerName,
                                    phone = phone,
                                    gstNumber = gstNumber,
                                    city = city,
                                    address = address
                                )
                                if (formErr != null) {
                                    errorMessage = formErr
                                    return@Button
                                }
                                pendingReg = PendingDealerRegistration(
                                    businessName = businessName.trim(),
                                    ownerName = ownerName.trim(),
                                    phone = phone.trim(),
                                    gstNumber = gstNumber.trim().uppercase(),
                                    city = city.trim(),
                                    address = address.trim()
                                )
                            }
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess(entryMode, pendingReg)
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                }
                            )
                        },
                        enabled = !isLoading && !isCheckingSession,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag(primaryActionTag)
                    ) {
                        if (isLoading || isCheckingSession) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(if (isCheckingSession) "Checking session..." else "Signing in...")
                        } else {
                            Text(
                                text = when (entryMode) {
                                    AuthEntryMode.CUSTOMER -> "Sign in with Google"
                                    AuthEntryMode.DEALER_LOGIN -> "Dealer Sign In with Google"
                                    AuthEntryMode.DEALER_REGISTER -> "Register Dealer & Verify Google"
                                },
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthFeatureRow(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(32.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
