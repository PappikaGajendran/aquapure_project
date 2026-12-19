package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.seed.CatalogSeedData
import com.example.domain.model.CustomerProfile
import com.example.domain.model.Product
import com.example.domain.model.ProductCategory
import com.example.domain.validation.FormValidators
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.AquaPureTheme
import com.example.viewmodel.UiState
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AquaPureStep1To5Test {

    @get:Rule
    val composeRule = createComposeRule()

    // --- STEP 1: FIREBASE CONFIGURATION TESTS ---

    @Test
    fun firebaseConfigResourcesArePresentAndValid() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbId = context.getString(R.string.firestore_database_id)
        val webClientId = context.getString(R.string.default_web_client_id)

        assertTrue("Firestore named database ID must be configured", dbId.isNotBlank())
        assertTrue("Google Sign-In default_web_client_id must be generated", webClientId.isNotBlank())
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        assertTrue("FirebaseApp must initialize cleanly", FirebaseApp.getApps(context).isNotEmpty())
    }

    // --- STEP 2: AUTHENTICATION, FORM VALIDATION & PROFILE MODEL TESTS ---

    @Test
    fun formValidatorsEnforceNameEmailPasswordPhoneAndAddressRules() {
        assertNotNull(FormValidators.validateFullName(""))
        assertNotNull(FormValidators.validateFullName("A"))
        assertNull(FormValidators.validateFullName("Rohan Verma"))

        assertNotNull(FormValidators.validateEmail(""))
        assertNotNull(FormValidators.validateEmail("invalid-email"))
        assertNull(FormValidators.validateEmail("rohan.verma@aquapure.in"))

        assertNotNull(FormValidators.validatePassword("short"))
        assertNotNull(FormValidators.validatePassword("onlyletters"))
        assertNull(FormValidators.validatePassword("AquaPure2026"))

        assertNotNull(FormValidators.validatePhone("12345", required = true))
        assertNull(FormValidators.validatePhone("", required = false))
        assertNull(FormValidators.validatePhone("9876543210", required = true))

        assertNotNull(FormValidators.validateAddress("ab", "Mumbai", "400001"))
        assertNull(FormValidators.validateAddress("42 Marine Drive", "Mumbai", "400001"))
    }

    @Test
    fun customerProfileCreateMapMatchesFirestoreSecurityRules() {
        val profile = CustomerProfile(
            id = "uid_test_123",
            userId = "uid_test_123",
            fullName = "Rohan Verma",
            email = "rohan@aquapure.in",
            phone = "9876543210",
            referralCode = "AQUAROHAN",
            referralCredits = 0L
        )
        val map = profile.toCreateMap()
        assertEquals("uid_test_123", map["userId"])
        assertEquals("Rohan Verma", map["fullName"])
        assertEquals("rohan@aquapure.in", map["email"])
        assertEquals("9876543210", map["phone"])
        assertEquals("AQUAROHAN", map["referralCode"])
        assertEquals(0L, map["referralCredits"])
        assertTrue(map.containsKey("createdAt"))
        assertTrue(map.containsKey("updatedAt"))
    }

    @Test
    fun authScreenPreservesAquaPureWelcomeAndGoogleSignInButton() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        composeRule.setContent {
            AquaPureTheme {
                AuthScreen(onAuthSuccess = { _, _ -> })
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("AquaPure").assertIsDisplayed()
        composeRule.onNodeWithText("Pure Hydration, Engineered").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
    }

    @Test
    fun profileScreenValidatesInputBeforeSavingAndSupportsLogout() {
        var updatedName: String? = null
        var updatedPhone: String? = null
        var signedOut = false

        val testProfile = CustomerProfile(
            id = "uid_1",
            userId = "uid_1",
            fullName = "Alice Sharma",
            email = "alice@example.com",
            phone = "9876543210",
            referralCode = "AQUA123",
            referralCredits = 0L
        )

        composeRule.setContent {
            AquaPureTheme {
                ProfileScreen(
                    profile = testProfile,
                    addresses = emptyList(),
                    isDarkMode = false,
                    onToggleDarkMode = {},
                    onUpdateProfile = { n, p ->
                        updatedName = n
                        updatedPhone = p
                    },
                    onSaveAddress = {},
                    onDeleteAddress = {},
                    onOpenOrders = {},
                    onOpenServices = {},
                    onOpenDealer = {},
                    onShowMessage = {},
                    onSignOut = { signedOut = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Edit profile").performClick()
        composeRule.waitForIdle()

        // Blank name shows validation error and does not save
        composeRule.onNodeWithTag("profile_name_input").performTextClearance()
        composeRule.onNodeWithTag("profile_save_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Full name is required.").assertIsDisplayed()
        assertNull(updatedName)

        // Valid name saves cleanly
        composeRule.onNodeWithTag("profile_name_input").performTextInput("Alice S. Verma")
        composeRule.onNodeWithTag("profile_save_btn").performClick()
        composeRule.waitForIdle()
        assertEquals("Alice S. Verma", updatedName)
        assertEquals("9876543210", updatedPhone)

        // Logout action works
        composeRule.onNodeWithTag("profile_sign_out_btn").performClick()
        assertTrue(signedOut)
    }

    // --- STEP 3 & 4: HOME, 50+ PRODUCT CATALOG, SEARCH, FILTERS & DETAILS TESTS ---

    @Test
    fun productCatalogHasAtLeast50ProductsAcrossAll8CategoriesWithWholesaleIsolation() {
        val products = CatalogSeedData.allProducts
        val wholesale = CatalogSeedData.allDealerPricing

        assertTrue("Catalog must contain at least 50 products", products.size >= 50)
        assertEquals("Expected 56 curated catalog items", 56, products.size)

        ProductCategory.entries.forEach { category ->
            val catItems = products.filter { it.category == category.displayName }
            assertEquals("Category ${category.displayName} should have 7 items", 7, catItems.size)
        }

        products.forEach { p ->
            assertTrue(p.name.isNotBlank())
            assertTrue(p.description.isNotBlank())
            assertTrue(p.imageKey.isNotBlank())
            assertTrue(p.customerPrice > 0.0)
            assertTrue(p.stockQuantity > 0L)
            val dp = wholesale[p.id]
            assertNotNull("Wholesale price entry missing for ${p.id}", dp)
            assertTrue("Dealer price must be lower than customer price", dp!!.wholesalePrice < p.customerPrice)
        }

        val glacierMatches = FormValidators.filterCatalogProducts(products, "Glacier")
        assertTrue(glacierMatches.any { it.sku == "AQP-PUR-001" })

        val membraneMatches = FormValidators.filterCatalogProducts(
            products,
            "",
            ProductCategory.RO_MEMBRANES
        )
        assertEquals(7, membraneMatches.size)
    }

    @Test
    fun homeScreenDisplaysBannersCategoriesFeaturedBestSellersAndLiveSearch() {
        var query by mutableStateOf("")
        composeRule.setContent {
            AquaPureTheme {
                HomeScreen(
                    customerName = "Rohan",
                    productsState = UiState.Success(CatalogSeedData.allProducts),
                    searchQuery = query,
                    cartCount = 0,
                    unreadNotifications = 0,
                    onSearchChange = { query = it },
                    onOpenCatalog = {},
                    onOpenProduct = {},
                    onAddToCart = {},
                    onOpenCart = {},
                    onOpenNotifications = {},
                    onOpenServices = {},
                    onOpenDealer = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("AquaPure").assertIsDisplayed()
        composeRule.onNodeWithText("Shop by Category").assertIsDisplayed()
        composeRule.onNodeWithText("Featured Purifiers & Tech").assertIsDisplayed()

        composeRule.onNodeWithTag("home_search_input").performTextInput("Glacier")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Search Results (1)").assertIsDisplayed()
    }

    @Test
    fun catalogScreenFiltersByCategoryAndProductDetailSupportsQuantityAndAddToCart() {
        var query by mutableStateOf("")
        var selectedCat by mutableStateOf<ProductCategory?>(null)
        var addedProduct: Product? = null
        var addedQty = 0

        composeRule.setContent {
            AquaPureTheme {
                CatalogScreen(
                    productsState = UiState.Success(CatalogSeedData.allProducts),
                    searchQuery = query,
                    selectedCategory = selectedCat,
                    cartCount = 0,
                    onSearchChange = { query = it },
                    onSelectCategory = { selectedCat = it },
                    onOpenProduct = {},
                    onAddToCart = {},
                    onOpenCart = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("56 verified products across 8 categories").assertIsDisplayed()

        composeRule.onNodeWithText("RO Membranes").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("catalog_item_aqp_mem_001").assertIsDisplayed()

        // Verify ProductDetailScreen quantity stepper and Add to Cart
        val targetProduct = CatalogSeedData.allProducts.first { it.id == "aqp_pur_001" }
        composeRule.setContent {
            AquaPureTheme {
                ProductDetailScreen(
                    product = targetProduct,
                    onBack = {},
                    onAddToCart = { prod, qty ->
                        addedProduct = prod
                        addedQty = qty
                    },
                    onBuyNow = { _, _ -> }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(targetProduct.name).assertIsDisplayed()
        composeRule.onNodeWithTag("detail_qty_plus").performClick()
        composeRule.onNodeWithTag("detail_add_to_cart_btn").performClick()
        composeRule.waitForIdle()

        assertEquals(targetProduct.id, addedProduct?.id)
        assertEquals(2, addedQty)
    }
}
