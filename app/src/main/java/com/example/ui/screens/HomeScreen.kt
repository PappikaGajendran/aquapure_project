package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.Product
import com.example.domain.model.ProductCategory
import com.example.domain.validation.FormValidators
import com.example.ui.components.ProductVisualCard
import com.example.ui.theme.AquaGold
import com.example.viewmodel.UiState

private data class PromoBannerItem(
    val title: String,
    val subtitle: String,
    val badge: String,
    val imageRes: Int,
    val actionCategory: ProductCategory?
)

@Composable
fun HomeScreen(
    customerName: String,
    productsState: UiState<List<Product>>,
    searchQuery: String,
    cartCount: Int,
    unreadNotifications: Int,
    onSearchChange: (String) -> Unit,
    onOpenCatalog: (ProductCategory?) -> Unit,
    onOpenProduct: (String) -> Unit,
    onAddToCart: (Product) -> Unit,
    onOpenCart: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenServices: () -> Unit,
    onOpenDealer: () -> Unit
) {
    val banners = listOf(
        PromoBannerItem(
            title = "Smart RO + UV Pro Series",
            subtitle = "Mineral-balanced hydration with live TDS monitoring",
            badge = "FLAT ₹500 OFF ORDERS ₹15K+",
            imageRes = R.drawable.img_hero_purifier,
            actionCategory = ProductCategory.WATER_PURIFIERS
        ),
        PromoBannerItem(
            title = "Genuine Membranes & Kits",
            subtitle = "High-recovery 80/100 GPD RO membranes & alkaline boosters",
            badge = "56+ CERTIFIED PRODUCTS",
            imageRes = R.drawable.img_promo_filtration,
            actionCategory = ProductCategory.RO_MEMBRANES
        ),
        PromoBannerItem(
            title = "Doorstep RO Care & AMC",
            subtitle = "Book verified technicians in 60 seconds",
            badge = "SAME-DAY SUPPORT",
            imageRes = R.drawable.img_service_banner,
            actionCategory = null
        )
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header with AquaPure Logo, Notifications, and Cart
        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.WaterDrop,
                                        contentDescription = "AquaPure Brand",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "AquaPure",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Hi, ${customerName.substringBefore(" ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onOpenNotifications,
                                modifier = Modifier.testTag("home_notifications_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (unreadNotifications > 0) {
                                            Badge { Text(unreadNotifications.toString()) }
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.Notifications,
                                        contentDescription = "Notifications"
                                    )
                                }
                            }
                            IconButton(
                                onClick = onOpenCart,
                                modifier = Modifier.testTag("home_cart_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (cartCount > 0) {
                                            Badge { Text(cartCount.toString()) }
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.ShoppingCart,
                                        contentDescription = "Shopping Cart"
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            onSearchChange(it)
                        },
                        placeholder = { Text("Search RO purifiers, membranes, pumps...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { onOpenCatalog(null) }) {
                                        Text("Find")
                                    }
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                                    }
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_search_input")
                    )
                }
            }
        }

        // Promotional Banner Carousel
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(banners) { banner ->
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .width(310.dp)
                            .height(168.dp)
                            .clickable {
                                if (banner.actionCategory != null) {
                                    onOpenCatalog(banner.actionCategory)
                                } else {
                                    onOpenServices()
                                }
                            }
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Image(
                                painter = painterResource(id = banner.imageRes),
                                contentDescription = banner.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                Color(0xD9002447),
                                                Color(0x99004A8F),
                                                Color(0x26000000)
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondary
                                ) {
                                    Text(
                                        text = banner.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = banner.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White
                                    )
                                    Text(
                                        text = banner.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.9f),
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Actions (Book Service & Dealer B2B)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenServices,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("home_book_service_btn")
                ) {
                    Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Book RO Service", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                FilledTonalButton(
                    onClick = onOpenDealer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("home_dealer_portal_btn")
                ) {
                    Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Dealer Portal", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // 8 Product Categories
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                SectionHeader(
                    title = "Shop by Category",
                    actionLabel = "All 8",
                    onAction = { onOpenCatalog(null) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ProductCategory.entries) { category ->
                        FilterChip(
                            selected = false,
                            onClick = { onOpenCatalog(category) },
                            label = { Text(category.displayName) },
                            modifier = Modifier.height(40.dp)
                        )
                    }
                }
            }
        }

        when (productsState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = productsState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            is UiState.Success -> {
                val allProducts = productsState.data
                val filtered = FormValidators.filterCatalogProducts(allProducts, searchQuery)

                if (searchQuery.isNotBlank()) {
                    item {
                        SectionHeader(
                            title = "Search Results (${filtered.size})",
                            actionLabel = "Full Catalog",
                            onAction = { onOpenCatalog(null) }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        ProductHorizontalRow(
                            products = filtered.take(12),
                            onOpenProduct = onOpenProduct,
                            onAddToCart = onAddToCart
                        )
                    }
                } else {
                    val featured = allProducts.filter { it.featured }
                    val bestSellers = allProducts.filter { it.bestSeller }
                    val recentlyAdded = allProducts.filter { it.recentlyAdded }
                    val recommended = allProducts.filter { it.recommended }

                    item {
                        SectionHeader(
                            title = "Featured Purifiers & Tech",
                            actionLabel = "See All",
                            onAction = { onOpenCatalog(null) }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        ProductHorizontalRow(
                            products = featured,
                            onOpenProduct = onOpenProduct,
                            onAddToCart = onAddToCart
                        )
                    }

                    item {
                        SectionHeader(
                            title = "Best Sellers",
                            actionLabel = "56 Items",
                            onAction = { onOpenCatalog(null) }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        ProductHorizontalRow(
                            products = bestSellers,
                            onOpenProduct = onOpenProduct,
                            onAddToCart = onAddToCart
                        )
                    }

                    item {
                        SectionHeader(
                            title = "Recently Added",
                            actionLabel = "Explore",
                            onAction = { onOpenCatalog(null) }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        ProductHorizontalRow(
                            products = recentlyAdded,
                            onOpenProduct = onOpenProduct,
                            onAddToCart = onAddToCart
                        )
                    }

                    item {
                        SectionHeader(
                            title = "Recommended for Your Home",
                            actionLabel = "Catalog",
                            onAction = { onOpenCatalog(null) }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        ProductHorizontalRow(
                            products = recommended,
                            onOpenProduct = onOpenProduct,
                            onAddToCart = onAddToCart
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onAction) {
            Text(actionLabel)
            Spacer(modifier = Modifier.width(4.dp))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun ProductHorizontalRow(
    products: List<Product>,
    onOpenProduct: (String) -> Unit,
    onAddToCart: (Product) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(products, key = { it.id }) { product ->
            HomeProductCard(
                product = product,
                onClick = { onOpenProduct(product.id) },
                onAddToCart = { onAddToCart(product) }
            )
        }
    }
}

@Composable
fun HomeProductCard(
    product: Product,
    onClick: () -> Unit,
    onAddToCart: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .width(196.dp)
            .clickable(onClick = onClick)
            .testTag("product_card_${product.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            ProductVisualCard(
                product = product,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(128.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = product.category,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = AquaGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "${product.rating} (${product.reviewCount})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (product.inStock) "In Stock" else "Out",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (product.inStock) Color(0xFF059669) else MaterialTheme.colorScheme.error
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "₹${product.customerPrice.toInt()}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Button(
                    onClick = onAddToCart,
                    enabled = product.inStock,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AddShoppingCart,
                        contentDescription = "Add ${product.name} to cart",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
