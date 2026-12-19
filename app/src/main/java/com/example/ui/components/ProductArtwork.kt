package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.domain.model.Product
import com.example.domain.model.ProductCategory

fun resolveProductDrawable(imageKey: String, category: String): Int {
    return when (imageKey) {
        "ic_prod_ro_wall" -> R.drawable.ic_prod_ro_wall
        "ic_prod_ro_undersink" -> R.drawable.ic_prod_ro_undersink
        "ic_prod_dispenser_floor" -> R.drawable.ic_prod_dispenser_floor
        "ic_prod_dispenser_tabletop" -> R.drawable.ic_prod_dispenser_tabletop
        "ic_prod_pump_booster" -> R.drawable.ic_prod_pump_booster
        "ic_prod_pump_submersible" -> R.drawable.ic_prod_pump_submersible
        "ic_prod_filter_sediment" -> R.drawable.ic_prod_filter_sediment
        "ic_prod_filter_carbon" -> R.drawable.ic_prod_filter_carbon
        "ic_prod_membrane_ro" -> R.drawable.ic_prod_membrane_ro
        "ic_prod_membrane_uf" -> R.drawable.ic_prod_membrane_uf
        "ic_prod_cartridge_mineral" -> R.drawable.ic_prod_cartridge_mineral
        "ic_prod_cartridge_uv" -> R.drawable.ic_prod_cartridge_uv
        "ic_prod_spare_valve" -> R.drawable.ic_prod_spare_valve
        "ic_prod_spare_smps" -> R.drawable.ic_prod_spare_smps
        "ic_prod_acc_tds_meter" -> R.drawable.ic_prod_acc_tds_meter
        "ic_prod_acc_faucet" -> R.drawable.ic_prod_acc_faucet
        else -> when (ProductCategory.fromDisplayName(category)) {
            ProductCategory.WATER_PURIFIERS -> R.drawable.ic_prod_ro_wall
            ProductCategory.WATER_DISPENSERS -> R.drawable.ic_prod_dispenser_floor
            ProductCategory.WATER_PUMPS -> R.drawable.ic_prod_pump_booster
            ProductCategory.WATER_FILTERS -> R.drawable.ic_prod_filter_carbon
            ProductCategory.RO_MEMBRANES -> R.drawable.ic_prod_membrane_ro
            ProductCategory.FILTER_CARTRIDGES -> R.drawable.ic_prod_cartridge_mineral
            ProductCategory.SPARE_PARTS -> R.drawable.ic_prod_spare_valve
            ProductCategory.ACCESSORIES -> R.drawable.ic_prod_acc_tds_meter
        }
    }
}

@Composable
fun ProductVisualCard(
    product: Product,
    modifier: Modifier = Modifier,
    showModelBadge: Boolean = true
) {
    val drawableRes = remember(product.imageKey, product.category) {
        resolveProductDrawable(product.imageKey, product.category)
    }
    val gradientColors = when (product.categoryEnum) {
        ProductCategory.WATER_PURIFIERS -> listOf(Color(0xFFE3F2FD), Color(0xFFBBDEFB))
        ProductCategory.WATER_DISPENSERS -> listOf(Color(0xFFE0F7FA), Color(0xFFB2EBF2))
        ProductCategory.WATER_PUMPS -> listOf(Color(0xFFECEFF1), Color(0xFFCFD8DC))
        ProductCategory.WATER_FILTERS -> listOf(Color(0xFFE1F5FE), Color(0xFFB3E5FC))
        ProductCategory.RO_MEMBRANES -> listOf(Color(0xFFE8F5FF), Color(0xFFC5E4FF))
        ProductCategory.FILTER_CARTRIDGES -> listOf(Color(0xFFE0F2F1), Color(0xFFB2DFDB))
        ProductCategory.SPARE_PARTS -> listOf(Color(0xFFF1F5F9), Color(0xFFCBD5E1))
        ProductCategory.ACCESSORIES -> listOf(Color(0xFFE8F0FE), Color(0xFFC7DCFC))
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(gradientColors)),
        contentAlignment = Alignment.Center
    ) {
        if (!product.imageUrl.isNullOrBlank()) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(product.imageUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = product.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = {
                    Image(
                        painter = painterResource(id = drawableRes),
                        contentDescription = product.name,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        contentScale = ContentScale.Fit
                    )
                },
                loading = {
                    Image(
                        painter = painterResource(id = drawableRes),
                        contentDescription = product.name,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        contentScale = ContentScale.Fit
                    )
                }
            )
        } else {
            Image(
                painter = painterResource(id = drawableRes),
                contentDescription = product.name,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                contentScale = ContentScale.Fit
            )
        }

        if (showModelBadge) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
            ) {
                Text(
                    text = product.sku,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
fun ProductZoomLightbox(
    product: Product,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF06101B)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = product.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Text(
                            text = "Pinch or drag to inspect • Tap Reset for 1x",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close zoom viewer",
                            tint = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF0E2136))
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                scale = nextScale
                                if (nextScale > 1f) {
                                    offset += pan
                                } else {
                                    offset = Offset.Zero
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    ProductVisualCard(
                        product = product,
                        showModelBadge = false,
                        modifier = Modifier
                            .size(280.dp)
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offset.x,
                                translationY = offset.y
                            )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF16324F),
                        modifier = Modifier.clickable {
                            scale = (scale + 0.5f).coerceAtMost(4f)
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.ZoomIn,
                                contentDescription = "Zoom in",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = "Zoom ${"%.1f".format(scale)}x",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF0060B4),
                        modifier = Modifier.clickable {
                            scale = 1f
                            offset = Offset.Zero
                        }
                    ) {
                        Text(
                            text = "Reset View",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}
