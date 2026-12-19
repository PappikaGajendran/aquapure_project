package com.example.ui.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.data.repository.CatalogRepository
import com.example.data.repository.CustomerRepository
import com.example.data.repository.DealerRepository
import com.example.data.repository.OrderRepository
import com.example.data.repository.ServiceRepository
import com.example.data.repository.authStateFlow
import com.example.data.repository.signOutUser
import com.example.domain.model.AuthEntryMode
import com.example.domain.model.OrderType
import com.example.domain.model.PendingDealerRegistration
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CartScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.CheckoutScreen
import com.example.ui.screens.DealerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ServicesScreen
import com.example.viewmodel.AquaPureViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.serialization.Serializable

@Serializable object HomeRoute
@Serializable object CatalogRoute
@Serializable data class ProductDetailRoute(val productId: String)
@Serializable object CartRoute
@Serializable data class CheckoutRoute(val isDealerOrder: Boolean = false)
@Serializable object OrdersRoute
@Serializable object ServicesRoute
@Serializable object DealerRoute
@Serializable object ProfileRoute
@Serializable object NotificationsRoute

private data class TopTabItem(
    val label: String,
    val route: Any,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun AquaPureRoot(
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit
) {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    var pendingEntryMode by remember { mutableStateOf(AuthEntryMode.CUSTOMER) }
    var pendingDealerRegistration by remember { mutableStateOf<PendingDealerRegistration?>(null) }

    if (user == null) {
        AuthScreen(
            initialMode = pendingEntryMode,
            onAuthSuccess = { entryMode, pendingReg ->
                pendingEntryMode = entryMode
                pendingDealerRegistration = pendingReg
            }
        )
    } else {
        key(user.uid) {
            AuthenticatedAquaPureShell(
                currentUserId = user.uid,
                currentUserEmail = user.email.orEmpty(),
                currentUserEmailVerified = user.isEmailVerified,
                initialEntryMode = pendingEntryMode,
                pendingDealerRegistration = pendingDealerRegistration,
                onConsumePendingRegistration = { pendingDealerRegistration = null },
                onRequestDealerAccountSwitch = {
                    pendingEntryMode = AuthEntryMode.DEALER_LOGIN
                    pendingDealerRegistration = null
                },
                onSignedOutReset = {
                    pendingEntryMode = AuthEntryMode.CUSTOMER
                    pendingDealerRegistration = null
                },
                isDarkMode = isDarkMode,
                onToggleDarkMode = onToggleDarkMode
            )
        }
    }
}

@Composable
private fun AuthenticatedAquaPureShell(
    currentUserId: String,
    currentUserEmail: String,
    currentUserEmailVerified: Boolean,
    initialEntryMode: AuthEntryMode,
    pendingDealerRegistration: PendingDealerRegistration?,
    onConsumePendingRegistration: () -> Unit,
    onRequestDealerAccountSwitch: () -> Unit,
    onSignedOutReset: () -> Unit,
    isDarkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: AquaPureViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val customerRepo = CustomerRepository(db)
                AquaPureViewModel(
                    appContext = app.applicationContext,
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    catalogRepository = CatalogRepository(db),
                    customerRepository = customerRepo,
                    dealerRepository = DealerRepository(db),
                    orderRepository = OrderRepository(db, customerRepo),
                    serviceRepository = ServiceRepository(db, customerRepo),
                    currentUserEmailVerified = currentUserEmailVerified
                )
            }
        }
    )

    // Request POST_NOTIFICATIONS runtime permission on Android 13+
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val customerCart by viewModel.customerCart.collectAsStateWithLifecycle()
    val dealerCart by viewModel.dealerCart.collectAsStateWithLifecycle()
    val profile by viewModel.profileState.collectAsStateWithLifecycle()
    val addresses by viewModel.addressesState.collectAsStateWithLifecycle()
    val notifications by viewModel.notificationsState.collectAsStateWithLifecycle()
    val dealerApplicationState by viewModel.dealerApplicationState.collectAsStateWithLifecycle()
    val wholesalePricing by viewModel.wholesalePricingState.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val bookingsState by viewModel.serviceBookingsState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val latestPlacedOrder by viewModel.latestPlacedOrder.collectAsStateWithLifecycle()

    LaunchedEffect(currentUserId, initialEntryMode, pendingDealerRegistration) {
        val pending = pendingDealerRegistration
        if (pending != null) {
            viewModel.submitDealerApplication(
                businessName = pending.businessName,
                ownerName = pending.ownerName,
                phone = pending.phone,
                gstNumber = pending.gstNumber,
                city = pending.city,
                address = pending.address,
                allowUpdateExisting = false
            )
            onConsumePendingRegistration()
        }
        if (initialEntryMode != AuthEntryMode.CUSTOMER) {
            navController.navigate(DealerRoute) {
                popUpTo<HomeRoute> { saveState = true }
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    val tabs = remember {
        listOf(
            TopTabItem("Home", HomeRoute, Icons.Filled.Home, Icons.Outlined.Home),
            TopTabItem("Catalog", CatalogRoute, Icons.Filled.GridView, Icons.Outlined.GridView),
            TopTabItem("Orders", OrdersRoute, Icons.Filled.LocalShipping, Icons.Outlined.LocalShipping),
            TopTabItem("Service", ServicesRoute, Icons.Filled.Build, Icons.Outlined.Build),
            TopTabItem("Dealer", DealerRoute, Icons.Filled.Storefront, Icons.Outlined.Storefront),
            TopTabItem("Profile", ProfileRoute, Icons.Filled.Person, Icons.Outlined.Person)
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination
    val showChrome = currentDest?.hasRoute<HomeRoute>() == true ||
        currentDest?.hasRoute<CatalogRoute>() == true ||
        currentDest?.hasRoute<OrdersRoute>() == true ||
        currentDest?.hasRoute<ServicesRoute>() == true ||
        currentDest?.hasRoute<DealerRoute>() == true ||
        currentDest?.hasRoute<ProfileRoute>() == true

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar {
                        tabs.forEach { tab ->
                            val selected = currentDest.hasRoute(tab.route::class)
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo<HomeRoute> { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChrome && useRail) {
                    NavigationRail {
                        tabs.forEach { tab ->
                            val selected = currentDest.hasRoute(tab.route::class)
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo<HomeRoute> { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute
                    ) {
                        composable<HomeRoute> {
                            HomeScreen(
                                customerName = profile?.fullName ?: "Guest",
                                productsState = productsState,
                                searchQuery = searchQuery,
                                cartCount = customerCart.sumOf { it.quantity },
                                unreadNotifications = notifications.count { !it.readFlag },
                                onSearchChange = viewModel::updateSearchQuery,
                                onOpenCatalog = { cat ->
                                    viewModel.selectCategory(cat)
                                    navController.navigate(CatalogRoute) {
                                        popUpTo<HomeRoute> { saveState = true }
                                        launchSingleTop = true
                                    }
                                },
                                onOpenProduct = { id ->
                                    navController.navigate(ProductDetailRoute(id))
                                },
                                onAddToCart = { prod -> viewModel.addToCustomerCart(prod, 1) },
                                onOpenCart = { navController.navigate(CartRoute) },
                                onOpenNotifications = { navController.navigate(NotificationsRoute) },
                                onOpenServices = {
                                    navController.navigate(ServicesRoute) { launchSingleTop = true }
                                },
                                onOpenDealer = {
                                    navController.navigate(DealerRoute) { launchSingleTop = true }
                                }
                            )
                        }

                        composable<CatalogRoute> {
                            CatalogScreen(
                                productsState = productsState,
                                searchQuery = searchQuery,
                                selectedCategory = selectedCategory,
                                cartCount = customerCart.sumOf { it.quantity },
                                onSearchChange = viewModel::updateSearchQuery,
                                onSelectCategory = viewModel::selectCategory,
                                onOpenProduct = { id ->
                                    navController.navigate(ProductDetailRoute(id))
                                },
                                onAddToCart = { prod -> viewModel.addToCustomerCart(prod, 1) },
                                onOpenCart = { navController.navigate(CartRoute) }
                            )
                        }

                        composable<ProductDetailRoute> { entry ->
                            val route = entry.toRoute<ProductDetailRoute>()
                            when (val state = productsState) {
                                is UiState.Loading -> {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator()
                                    }
                                }
                                else -> {
                                    val product = (state as? UiState.Success)?.data
                                        ?.firstOrNull { it.id == route.productId }
                                    ProductDetailScreen(
                                        product = product,
                                        onBack = { navController.popBackStack() },
                                        onAddToCart = { prod, qty ->
                                            viewModel.addToCustomerCart(prod, qty)
                                        },
                                        onBuyNow = { prod, qty ->
                                            viewModel.addToCustomerCart(
                                                product = prod,
                                                quantity = qty,
                                                onAdded = {
                                                    navController.navigate(CheckoutRoute(isDealerOrder = false))
                                                }
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        composable<CartRoute> {
                            CartScreen(
                                cartItems = customerCart,
                                onBack = { navController.popBackStack() },
                                onUpdateQty = viewModel::updateCustomerCartQuantity,
                                onRemoveItem = viewModel::removeFromCustomerCart,
                                onClearCart = viewModel::clearCustomerCart,
                                onBrowseCatalog = {
                                    navController.navigate(CatalogRoute) {
                                        popUpTo<HomeRoute> { saveState = true }
                                        launchSingleTop = true
                                    }
                                },
                                onProceedCheckout = {
                                    navController.navigate(CheckoutRoute(isDealerOrder = false))
                                }
                            )
                        }

                        composable<CheckoutRoute> { entry ->
                            val route = entry.toRoute<CheckoutRoute>()
                            val isDealer = route.isDealerOrder
                            val dealerApp = (dealerApplicationState as? UiState.Success)?.data
                            CheckoutScreen(
                                orderType = if (isDealer) OrderType.DEALER else OrderType.CUSTOMER,
                                cartItems = if (isDealer) dealerCart else customerCart,
                                profile = profile,
                                savedAddresses = addresses,
                                dealerApplication = if (isDealer) dealerApp else null,
                                isBusy = isBusy,
                                latestPlacedOrder = latestPlacedOrder,
                                generateOrderNumber = viewModel::generateOrderNumber,
                                onBack = { navController.popBackStack() },
                                onSubmitOrder = { orderNum, name, phone, addr, lat, lng, method, payStatus, rzpId, rzpSig ->
                                    viewModel.placeOrder(
                                        orderNumber = orderNum,
                                        orderType = if (isDealer) OrderType.DEALER else OrderType.CUSTOMER,
                                        customerName = name,
                                        customerPhone = phone,
                                        deliveryAddress = addr,
                                        latitude = lat,
                                        longitude = lng,
                                        paymentMethod = method,
                                        paymentStatus = payStatus,
                                        razorpayPaymentId = rzpId,
                                        razorpaySignature = rzpSig
                                    )
                                },
                                onOrderConfirmedDone = {
                                    viewModel.clearLatestPlacedOrder()
                                    if (isDealer) {
                                        navController.navigate(DealerRoute) {
                                            popUpTo<HomeRoute> { inclusive = false }
                                            launchSingleTop = true
                                        }
                                    } else {
                                        navController.navigate(OrdersRoute) {
                                            popUpTo<HomeRoute> { inclusive = false }
                                            launchSingleTop = true
                                        }
                                    }
                                }
                            )
                        }

                        composable<OrdersRoute> {
                            OrdersScreen(
                                ordersState = ordersState,
                                isBusy = isBusy,
                                onCancelOrder = viewModel::cancelOrder,
                                onShopNow = {
                                    navController.navigate(CatalogRoute) { launchSingleTop = true }
                                }
                            )
                        }

                        composable<ServicesRoute> {
                            ServicesScreen(
                                profile = profile,
                                bookingsState = bookingsState,
                                isBusy = isBusy,
                                onBookService = viewModel::submitServiceBooking,
                                onCancelBooking = viewModel::cancelServiceBooking
                            )
                        }

                        composable<DealerRoute> {
                            DealerScreen(
                                isAdmin = viewModel.isAdmin,
                                profile = profile,
                                dealerApplicationState = dealerApplicationState,
                                productsState = productsState,
                                wholesalePricing = wholesalePricing,
                                dealerCart = dealerCart,
                                ordersState = ordersState,
                                isBusy = isBusy,
                                onSubmitApplication = viewModel::submitDealerApplication,
                                onAddBulkItem = viewModel::addToDealerCart,
                                onUpdateBulkQty = viewModel::updateDealerCartQuantity,
                                onRemoveBulkItem = viewModel::removeFromDealerCart,
                                onClearBulkCart = viewModel::clearDealerCart,
                                onProceedDealerCheckout = {
                                    navController.navigate(CheckoutRoute(isDealerOrder = true))
                                },
                                onCancelOrder = viewModel::cancelOrder,
                                onSwitchToDealerAccount = {
                                    onRequestDealerAccountSwitch()
                                    signOutUser(credentialManager = credentialManager, scope = scope)
                                },
                                onAdminSyncCatalog = viewModel::adminSyncCatalog,
                                onAdminQuickApproveSelf = viewModel::adminSelfApproveDealerTest
                            )
                        }

                        composable<ProfileRoute> {
                            ProfileScreen(
                                profile = profile,
                                addresses = addresses,
                                isDarkMode = isDarkMode,
                                onToggleDarkMode = onToggleDarkMode,
                                onUpdateProfile = viewModel::updateProfile,
                                onSaveAddress = viewModel::saveAddress,
                                onDeleteAddress = viewModel::deleteAddress,
                                onOpenOrders = { navController.navigate(OrdersRoute) { launchSingleTop = true } },
                                onOpenServices = { navController.navigate(ServicesRoute) { launchSingleTop = true } },
                                onOpenDealer = { navController.navigate(DealerRoute) { launchSingleTop = true } },
                                onShowMessage = viewModel::showBanner,
                                onSignOut = {
                                    onSignedOutReset()
                                    signOutUser(credentialManager = credentialManager, scope = scope)
                                }
                            )
                        }

                        composable<NotificationsRoute> {
                            NotificationsScreen(
                                notifications = notifications,
                                onBack = { navController.popBackStack() },
                                onMarkRead = viewModel::markNotificationRead
                            )
                        }
                    }
                }
            }
        }
    }
}
