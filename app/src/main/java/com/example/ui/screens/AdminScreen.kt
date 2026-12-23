package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ImagePresets
import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.Product
import com.example.data.ProductCategory
import com.example.data.formatPrice
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FloralImage
import com.example.ui.components.OrderStatusPill
import com.example.viewmodel.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    productsState: UiState<List<Product>>,
    ordersState: UiState<List<Order>>,
    isSubmitting: Boolean,
    onSaveProduct: (
        productId: String?,
        title: String,
        description: String,
        category: ProductCategory,
        priceCents: Long,
        imageKey: String,
        imageUrl: String,
        available: Boolean,
        featured: Boolean,
        stemCount: Long,
        onSaved: () -> Unit
    ) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onSeedCatalog: () -> Unit,
    onUpdateOrderStatus: (String, OrderStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var productToDelete by remember { mutableStateOf<Product?>(null) }
    var statusFilter by remember { mutableStateOf<OrderStatus?>(null) }

    val products = (productsState as? UiState.Success)?.data ?: emptyList()
    val orders = (ordersState as? UiState.Success)?.data ?: emptyList()

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "STORE MANAGEMENT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Text(
                        text = "Admin Console",
                        style = MaterialTheme.typography.displayMedium
                    )
                }
                Button(
                    onClick = { showCreateSheet = true },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_add_product_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Item")
                }
            }

            PrimaryTabRow(
                selectedTabIndex = activeTab,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Overview") },
                    modifier = Modifier.testTag("admin_tab_overview")
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Products (${products.size})") },
                    modifier = Modifier.testTag("admin_tab_products")
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    text = { Text("Orders (${orders.size})") },
                    modifier = Modifier.testTag("admin_tab_orders")
                )
            }

            when (activeTab) {
                0 -> AdminOverviewTab(
                    products = products,
                    orders = orders,
                    isSubmitting = isSubmitting,
                    onSeedCatalog = onSeedCatalog,
                    onOpenProducts = { activeTab = 1 },
                    onOpenOrders = { activeTab = 2 }
                )
                1 -> AdminProductsTab(
                    productsState = productsState,
                    isSubmitting = isSubmitting,
                    onEdit = { editingProduct = it },
                    onDelete = { productToDelete = it },
                    onSeedCatalog = onSeedCatalog
                )
                2 -> AdminOrdersTab(
                    ordersState = ordersState,
                    statusFilter = statusFilter,
                    onFilterChange = { statusFilter = it },
                    onUpdateStatus = onUpdateOrderStatus
                )
            }
        }
    }

    if (showCreateSheet || editingProduct != null) {
        ProductEditorSheet(
            existing = editingProduct,
            isSubmitting = isSubmitting,
            onDismiss = {
                showCreateSheet = false
                editingProduct = null
            },
            onSave = { title, desc, cat, cents, imgKey, imgUrl, avail, feat, stems ->
                onSaveProduct(
                    editingProduct?.id,
                    title,
                    desc,
                    cat,
                    cents,
                    imgKey,
                    imgUrl,
                    avail,
                    feat,
                    stems
                ) {
                    showCreateSheet = false
                    editingProduct = null
                }
            }
        )
    }

    productToDelete?.let { product ->
        AlertDialog(
            onDismissRequest = { productToDelete = null },
            title = { Text("Delete \"${product.title}\"?") },
            text = { Text("This product will be removed from the storefront immediately.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteProduct(product.id)
                        productToDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { productToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AdminOverviewTab(
    products: List<Product>,
    orders: List<Order>,
    isSubmitting: Boolean,
    onSeedCatalog: () -> Unit,
    onOpenProducts: () -> Unit,
    onOpenOrders: () -> Unit
) {
    val revenue = orders.filter { it.statusEnum != OrderStatus.CANCELLED }.sumOf { it.totalCents }
    val activeOrders = orders.count { it.statusEnum in listOf(OrderStatus.PENDING, OrderStatus.PREPARING, OrderStatus.OUT_FOR_DELIVERY) }
    val deliveredOrders = orders.count { it.statusEnum == OrderStatus.DELIVERED }
    val outOfStock = products.count { !it.available }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KpiCard(
                    label = "Total Sales",
                    value = formatPrice(revenue),
                    icon = Icons.Outlined.TrendingUp,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    label = "Active Orders",
                    value = activeOrders.toString(),
                    icon = Icons.Outlined.ReceiptLong,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KpiCard(
                    label = "Catalog Items",
                    value = products.size.toString(),
                    icon = Icons.Outlined.Inventory2,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    label = "Delivered",
                    value = deliveredOrders.toString(),
                    icon = Icons.Outlined.ReceiptLong,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (outOfStock > 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "$outOfStock product(s) currently marked out of stock.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Quick Actions", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onOpenProducts,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Manage Products")
                        }
                        Button(
                            onClick = onOpenOrders,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("View Orders")
                        }
                    }
                    OutlinedButton(
                        onClick = onSeedCatalog,
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_seed_catalog_button")
                    ) {
                        Text("Load / Reset 8 Starter Products")
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AdminProductsTab(
    productsState: UiState<List<Product>>,
    isSubmitting: Boolean,
    onEdit: (Product) -> Unit,
    onDelete: (Product) -> Unit,
    onSeedCatalog: () -> Unit
) {
    when (productsState) {
        is UiState.Loading -> Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(48.dp),
            contentAlignment = Alignment.Center
        ) { CircularProgressIndicator() }
        is UiState.Error -> Box(modifier = Modifier.padding(16.dp)) {
            EmptyStateCard("Failed to load products", productsState.message, Icons.Outlined.Inventory2)
        }
        is UiState.Success -> {
            val products = productsState.data
            if (products.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        title = "Catalog is empty",
                        subtitle = "Add your first flower bouquet or load the 8 starter arrangements.",
                        icon = Icons.Outlined.Inventory2,
                        action = {
                            Button(
                                onClick = onSeedCatalog,
                                enabled = !isSubmitting,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text("Load Starter Collection")
                            }
                        }
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(products, key = { it.id }) { product ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FloralImage(
                                    imageKey = product.imageKey,
                                    imageUrl = product.imageUrl,
                                    contentDescription = product.title,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = product.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${product.categoryEnum.shortLabel} • ${formatPrice(product.priceCents)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = if (product.available) "In Stock" else "Out of Stock",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (product.available) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.error
                                    )
                                }
                                IconButton(
                                    onClick = { onEdit(product) },
                                    modifier = Modifier.testTag("admin_edit_${product.id}")
                                ) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit ${product.title}")
                                }
                                IconButton(
                                    onClick = { onDelete(product) },
                                    modifier = Modifier.testTag("admin_delete_${product.id}")
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete ${product.title}",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminOrdersTab(
    ordersState: UiState<List<Order>>,
    statusFilter: OrderStatus?,
    onFilterChange: (OrderStatus?) -> Unit,
    onUpdateStatus: (String, OrderStatus) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { onFilterChange(null) },
                    label = { Text("All") },
                    modifier = Modifier.height(48.dp)
                )
            }
            items(OrderStatus.entries) { status ->
                FilterChip(
                    selected = statusFilter == status,
                    onClick = { onFilterChange(status) },
                    label = { Text(status.displayName) },
                    modifier = Modifier.height(48.dp)
                )
            }
        }

        when (ordersState) {
            is UiState.Loading -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(48.dp),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }
            is UiState.Error -> Box(modifier = Modifier.padding(16.dp)) {
                EmptyStateCard("Unable to load orders", ordersState.message, Icons.Outlined.ReceiptLong)
            }
            is UiState.Success -> {
                val filtered = ordersState.data.filter { statusFilter == null || it.statusEnum == statusFilter }
                if (filtered.isEmpty()) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            title = "No matching orders",
                            subtitle = "Customer orders will appear here in real time as they are placed.",
                            icon = Icons.Outlined.ReceiptLong
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { order ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                "${order.shortOrderCode} • ${order.recipientName}",
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                "${formatPrice(order.totalCents)} • ${order.paymentMethodEnum.displayName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        OrderStatusPill(status = order.statusEnum)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "${order.phone} • ${order.formattedAddress}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Delivery: ${order.deliveryDateLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (order.deliveryNotes.isNotBlank()) {
                                        Text(
                                            text = "Note: ${order.deliveryNotes}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                    order.items.forEach { item ->
                                        Text(
                                            text = "• ${item.quantity}× ${item.title}" +
                                                if (item.customDetails.isNotBlank()) " (${item.customDetails})" else "",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        if (item.giftNote.isNotBlank()) {
                                            Text(
                                                text = "   Gift card: \"${item.giftNote}\"",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf(
                                            OrderStatus.PREPARING to "Prepare",
                                            OrderStatus.OUT_FOR_DELIVERY to "Dispatch",
                                            OrderStatus.DELIVERED to "Deliver",
                                            OrderStatus.CANCELLED to "Cancel"
                                        ).forEach { (target, label) ->
                                            val isCurrent = order.statusEnum == target
                                            FilterChip(
                                                selected = isCurrent,
                                                onClick = {
                                                    if (!isCurrent) onUpdateStatus(order.id, target)
                                                },
                                                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("admin_status_${order.id}_${target.name.lowercase()}")
                                            )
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ProductEditorSheet(
    existing: Product?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        category: ProductCategory,
        priceCents: Long,
        imageKey: String,
        imageUrl: String,
        available: Boolean,
        featured: Boolean,
        stemCount: Long
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var category by remember { mutableStateOf(existing?.categoryEnum ?: ProductCategory.BOUQUET) }
    var priceText by remember {
        mutableStateOf(
            if (existing != null) String.format(java.util.Locale.US, "%.2f", existing.priceCents / 100.0)
            else ""
        )
    }
    var stemText by remember { mutableStateOf(existing?.stemCount?.toString() ?: "18") }
    var imageKey by remember { mutableStateOf(existing?.imageKey ?: ImagePresets.BOUQUET_HERO) }
    var imageUrl by remember { mutableStateOf(existing?.imageUrl ?: "") }
    var available by remember { mutableStateOf(existing?.available ?: true) }
    var featured by remember { mutableStateOf(existing?.featured ?: false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existing == null) "Add New Product" else "Edit Product",
                    style = MaterialTheme.typography.headlineMedium
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Outlined.Close, contentDescription = "Close editor")
                }
            }

            if (errorMsg != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        errorMsg ?: "",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80) },
                label = { Text("Product Name *") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_title_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Price (USD) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("editor_price_input")
                )
                OutlinedTextField(
                    value = stemText,
                    onValueChange = { stemText = it.filter { ch -> ch.isDigit() }.take(3) },
                    label = { Text("Stems / Pcs") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Category", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ProductCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = {
                            category = cat
                            if (existing == null) {
                                imageKey = when (cat) {
                                    ProductCategory.GARLAND -> ImagePresets.GARLAND_CLASSIC
                                    ProductCategory.MONEY -> ImagePresets.MONEY_LUXURY
                                    ProductCategory.CHOCOLATE -> ImagePresets.CHOCOLATE_TRUFFLE
                                    ProductCategory.BOUQUET -> ImagePresets.BOUQUET_HERO
                                }
                            }
                        },
                        label = { Text(cat.shortLabel) },
                        modifier = Modifier.height(48.dp)
                    )
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(500) },
                label = { Text("Description *") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_description_input")
            )

            Text("Photo Preset", style = MaterialTheme.typography.titleSmall)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ImagePresets.all.forEach { preset ->
                    val selected = imageKey == preset.key
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .clickable { imageKey = preset.key }
                    ) {
                        FloralImage(
                            imageKey = preset.key,
                            contentDescription = preset.label,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            OutlinedTextField(
                value = imageUrl,
                onValueChange = { imageUrl = it.take(500) },
                label = { Text("Custom Photo URL (Optional, https://)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Available in Stock", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = available, onCheckedChange = { available = it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Feature at Top of Store", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = featured, onCheckedChange = { featured = it })
            }

            Button(
                onClick = {
                    val parsedPrice = priceText.toDoubleOrNull()
                    val cents = if (parsedPrice != null) Math.round(parsedPrice * 100.0) else -1L
                    val stems = stemText.toLongOrNull() ?: 0L
                    when {
                        title.trim().length < 2 -> errorMsg = "Please enter a product name (2+ characters)."
                        description.trim().isEmpty() -> errorMsg = "Please add a short product description."
                        cents < 100L -> errorMsg = "Please enter a valid price of at least $1.00."
                        imageUrl.isNotBlank() && !imageUrl.trim().startsWith("https://") ->
                            errorMsg = "Photo URL must start with https://"
                        else -> {
                            errorMsg = null
                            onSave(title, description, category, cents, imageKey, imageUrl, available, featured, stems)
                        }
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("editor_save_product_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(if (existing == null) "Publish Product" else "Save Changes")
                }
            }
        }
    }
}
