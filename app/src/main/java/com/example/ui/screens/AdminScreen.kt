package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.OrderEntity
import com.example.data.local.ProductEntity
import com.example.data.local.ShopSettingsEntity
import com.example.data.model.Formatters
import com.example.data.model.OrderStatus
import com.example.ui.components.EmptyStateView
import com.example.ui.components.InfoBadge
import com.example.ui.components.OrderStatusChip

@Composable
fun AdminScreen(
    products: List<ProductEntity>,
    orders: List<OrderEntity>,
    settings: ShopSettingsEntity,
    adminUnlocked: Boolean,
    onUnlock: (String) -> Boolean,
    onLock: () -> Unit,
    onSaveBulkRates: (Map<Int, Int>) -> Unit,
    onSaveSingleRate: (Int, Int) -> Unit,
    onToggleAvailability: (ProductEntity) -> Unit,
    onSaveProduct: (
        existingId: Int?,
        name: String,
        category: String,
        description: String,
        ratePerKg: Int,
        imageKey: String,
        defaultCut: String,
        minWeightGrams: Int,
        tag: String,
        isAvailable: Boolean
    ) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit,
    onUpdateOrderStatus: (Int, OrderStatus) -> Unit,
    onToggleOrderPayment: (OrderEntity) -> Unit,
    onSaveOrderNotes: (Int, String) -> Unit,
    onDeleteOrder: (OrderEntity) -> Unit,
    onSaveSettings: (ShopSettingsEntity) -> Unit,
    onInitializeCatalog: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (settings.pinLockEnabled && !adminUnlocked) {
        AdminPinGate(onUnlock = onUnlock, modifier = modifier)
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showAddProductSheet by remember { mutableStateOf(false) }
    var managingOrder by remember { mutableStateOf<OrderEntity?>(null) }

    val pendingCount = orders.count { it.status == OrderStatus.PENDING.code }
    val revenue = orders.filter { it.status != OrderStatus.CANCELLED.code }.sumOf { it.totalAmount }

    Column(modifier = modifier.fillMaxSize()) {
        // Admin Top Header + KPI Summary
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Admin Panel",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Live cloud server • Synced with all customers",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onLock,
                    modifier = Modifier.testTag("admin_sign_out_button")
                ) {
                    Icon(
                        imageVector = if (settings.pinLockEnabled) Icons.Rounded.Lock else Icons.Rounded.Logout,
                        contentDescription = if (settings.pinLockEnabled) "Lock admin" else "Sign out"
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KpiCard("Orders", orders.size.toString(), MaterialTheme.colorScheme.surfaceContainerLow, Modifier.weight(1f))
                KpiCard("Pending", pendingCount.toString(), MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f), Modifier.weight(1f))
                KpiCard("Revenue", Formatters.formatRupees(revenue), MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f), Modifier.weight(1.25f))
                KpiCard("Items", products.size.toString(), MaterialTheme.colorScheme.surfaceContainerLow, Modifier.weight(0.9f))
            }
        }

        val tabs = listOf(
            "Orders" to Icons.Rounded.ReceiptLong,
            "Rates" to Icons.Rounded.TrendingUp,
            "Products" to Icons.Rounded.Inventory2,
            "Settings" to Icons.Rounded.Settings
        )

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, (label, icon) ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                    icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }
        }

        when (selectedTab) {
            0 -> AdminOrdersTab(
                orders = orders,
                onManageOrder = { managingOrder = it },
                onQuickStatusUpdate = onUpdateOrderStatus
            )
            1 -> AdminDailyRatesTab(
                products = products,
                ratesUpdatedAt = settings.ratesUpdatedAt,
                onSaveBulkRates = onSaveBulkRates,
                onSaveSingleRate = onSaveSingleRate,
                onToggleAvailability = onToggleAvailability
            )
            2 -> AdminProductsTab(
                products = products,
                onAddClick = { showAddProductSheet = true },
                onEditProduct = { editingProduct = it },
                onToggleAvailability = onToggleAvailability,
                onInitializeCatalog = onInitializeCatalog
            )
            3 -> AdminSettingsTab(
                settings = settings,
                onSaveSettings = onSaveSettings
            )
        }
    }

    if (showAddProductSheet || editingProduct != null) {
        AdminProductEditorSheet(
            existing = editingProduct,
            onDismiss = {
                showAddProductSheet = false
                editingProduct = null
            },
            onSave = { id, name, category, desc, rate, imgKey, cut, minW, tag, avail ->
                onSaveProduct(id, name, category, desc, rate, imgKey, cut, minW, tag, avail)
                showAddProductSheet = false
                editingProduct = null
            },
            onDelete = editingProduct?.let { prod ->
                {
                    onDeleteProduct(prod)
                    editingProduct = null
                }
            }
        )
    }

    managingOrder?.let { currentOrder ->
        val freshOrder = orders.firstOrNull { it.id == currentOrder.id } ?: currentOrder
        AdminOrderManageSheet(
            order = freshOrder,
            onDismiss = { managingOrder = null },
            onUpdateStatus = { status -> onUpdateOrderStatus(freshOrder.id, status) },
            onTogglePaymentStatus = { onToggleOrderPayment(freshOrder) },
            onSaveNotes = { notes -> onSaveOrderNotes(freshOrder.id, notes) },
            onDeleteOrder = {
                onDeleteOrder(freshOrder)
                managingOrder = null
            }
        )
    }
}

@Composable
private fun KpiCard(label: String, value: String, bg: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = bg
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AdminOrdersTab(
    orders: List<OrderEntity>,
    onManageOrder: (OrderEntity) -> Unit,
    onQuickStatusUpdate: (Int, OrderStatus) -> Unit
) {
    var filter by remember { mutableStateOf("ALL") }
    val filtered = remember(orders, filter) {
        if (filter == "ALL") orders else orders.filter { it.status == filter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(selected = filter == "ALL", onClick = { filter = "ALL" }, label = { Text("All") })
                }
                items(OrderStatus.entries, key = { it.code }) { st ->
                    FilterChip(
                        selected = filter == st.code,
                        onClick = { filter = st.code },
                        label = { Text(st.shortLabel) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "No orders to manage",
                    subtitle = "Incoming customer orders from Ahmedabad will appear here for confirmation, packing, and delivery dispatch."
                )
            }
        } else {
            items(filtered, key = { it.id }) { order ->
                val status = OrderStatus.fromCode(order.status)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onManageOrder(order) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${order.orderCode} • ${order.customerName}",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            OrderStatusChip(status = status)
                        }
                        Text(
                            text = "${order.area} • ${order.customerPhone} • ${order.deliverySlot}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                InfoBadge(
                                    text = "${order.paymentMethod} • ${order.paymentStatus}",
                                    containerColor = if (order.paymentStatus.equals("Paid", true)) MaterialTheme.colorScheme.tertiaryContainer
                                    else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (order.paymentStatus.equals("Paid", true)) MaterialTheme.colorScheme.onTertiaryContainer
                                    else MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                InfoBadge(
                                    text = Formatters.formatWeight(order.totalWeightGrams),
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = Formatters.formatRupees(order.totalAmount),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        // Next step quick action
                        val nextStatus = when (status) {
                            OrderStatus.PENDING -> OrderStatus.CONFIRMED to "Confirm Order"
                            OrderStatus.CONFIRMED -> OrderStatus.PREPARING to "Start Preparing"
                            OrderStatus.PREPARING -> OrderStatus.OUT_FOR_DELIVERY to "Dispatch (1–5 PM)"
                            OrderStatus.OUT_FOR_DELIVERY -> OrderStatus.DELIVERED to "Mark Delivered"
                            else -> null
                        }
                        if (nextStatus != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { onManageOrder(order) }) {
                                    Text("Details")
                                }
                                Button(
                                    onClick = { onQuickStatusUpdate(order.id, nextStatus.first) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(nextStatus.second, style = MaterialTheme.typography.labelSmall)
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
private fun AdminDailyRatesTab(
    products: List<ProductEntity>,
    ratesUpdatedAt: Long,
    onSaveBulkRates: (Map<Int, Int>) -> Unit,
    onSaveSingleRate: (Int, Int) -> Unit,
    onToggleAvailability: (ProductEntity) -> Unit
) {
    val draftRates = remember { mutableStateMapOf<Int, String>() }
    LaunchedEffect(products) {
        products.forEach { p ->
            if (!draftRates.containsKey(p.id)) {
                draftRates[p.id] = p.ratePerKg.toString()
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Daily Rate Board", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Last updated: ${Formatters.formatTimestamp(ratesUpdatedAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Button(
                        onClick = {
                            val parsed = draftRates.mapNotNull { (id, txt) ->
                                txt.toIntOrNull()?.takeIf { it > 0 }?.let { id to it }
                            }.toMap()
                            onSaveBulkRates(parsed)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("publish_all_rates_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Publish All", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        items(products, key = { it.id }) { product ->
            val currentText = draftRates[product.id] ?: product.ratePerKg.toString()
            val numericRate = currentText.toIntOrNull() ?: product.ratePerKg
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(product.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(product.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = product.isAvailable,
                            onCheckedChange = { onToggleAvailability(product) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = {
                                val next = (numericRate - 10).coerceAtLeast(1)
                                draftRates[product.id] = next.toString()
                            },
                            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(10.dp))
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease rate by 10")
                        }
                        OutlinedTextField(
                            value = currentText,
                            onValueChange = { draftRates[product.id] = it.filter { c -> c.isDigit() } },
                            prefix = { Text("₹") },
                            suffix = { Text("/kg") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("rate_input_${product.id}"),
                            shape = RoundedCornerShape(10.dp)
                        )
                        IconButton(
                            onClick = {
                                val next = numericRate + 10
                                draftRates[product.id] = next.toString()
                            },
                            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(10.dp))
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase rate by 10")
                        }
                        IconButton(
                            onClick = { onSaveSingleRate(product.id, numericRate) }
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = "Save rate",
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminProductsTab(
    products: List<ProductEntity>,
    onAddClick: () -> Unit,
    onEditProduct: (ProductEntity) -> Unit,
    onToggleAvailability: (ProductEntity) -> Unit,
    onInitializeCatalog: (() -> Unit)? = null
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(
                onClick = onAddClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("admin_add_product_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Add Custom Product")
            }
        }

        if (products.isEmpty() && onInitializeCatalog != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Your online menu is empty", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Load the default Kadri Chicken cuts, rates, and UPI settings to your online server in one tap.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Button(
                            onClick = onInitializeCatalog,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("admin_init_catalog_button")
                        ) {
                            Icon(Icons.Rounded.CloudDone, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Initialize Default Menu")
                        }
                    }
                }
            }
        }

        items(products, key = { it.id }) { product ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = product.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (product.isCustomProduct) {
                                InfoBadge(
                                    text = "Custom",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        Text(
                            text = "₹${product.ratePerKg}/kg • ${product.category} • Min ${product.minWeightGrams}g",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(
                            checked = product.isAvailable,
                            onCheckedChange = { onToggleAvailability(product) }
                        )
                        IconButton(onClick = { onEditProduct(product) }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit product")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminSettingsTab(
    settings: ShopSettingsEntity,
    onSaveSettings: (ShopSettingsEntity) -> Unit
) {
    var businessName by remember(settings.businessName) { mutableStateOf(settings.businessName) }
    var tagline by remember(settings.tagline) { mutableStateOf(settings.tagline) }
    var ownerPhone by remember(settings.ownerPhone) { mutableStateOf(settings.ownerPhone) }
    var upiId by remember(settings.upiId) { mutableStateOf(settings.upiId) }
    var upiAccountName by remember(settings.upiAccountName) { mutableStateOf(settings.upiAccountName) }
    var upiNote by remember(settings.upiNote) { mutableStateOf(settings.upiNote) }
    var deliveryWindow by remember(settings.deliveryWindow) { mutableStateOf(settings.deliveryWindow) }
    var serviceArea by remember(settings.serviceArea) { mutableStateOf(settings.serviceArea) }
    var freeAbove by remember(settings.freeDeliveryAbove) { mutableStateOf(settings.freeDeliveryAbove.toString()) }
    var deliveryFee by remember(settings.deliveryCharge) { mutableStateOf(settings.deliveryCharge.toString()) }
    var dailyNotice by remember(settings.dailyRateNotice) { mutableStateOf(settings.dailyRateNotice) }
    var pinLockEnabled by remember(settings.pinLockEnabled) { mutableStateOf(settings.pinLockEnabled) }
    var adminPin by remember(settings.adminPin) { mutableStateOf(settings.adminPin) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("UPI Account & Payments", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = { upiId = it },
                        label = { Text("Shop UPI ID") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_upi_id_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = upiAccountName,
                        onValueChange = { upiAccountName = it },
                        label = { Text("UPI Account Holder Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = upiNote,
                        onValueChange = { upiNote = it },
                        label = { Text("Payment Instruction Note") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Business & Ahmedabad Delivery", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = businessName, onValueChange = { businessName = it }, label = { Text("Business Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text("Tagline") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = ownerPhone, onValueChange = { ownerPhone = it }, label = { Text("Owner Phone / WhatsApp") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = serviceArea, onValueChange = { serviceArea = it }, label = { Text("Delivery Coverage") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = deliveryWindow, onValueChange = { deliveryWindow = it }, label = { Text("Delivery Time Window") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = deliveryFee,
                            onValueChange = { deliveryFee = it.filter { c -> c.isDigit() } },
                            label = { Text("Delivery Fee (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = freeAbove,
                            onValueChange = { freeAbove = it.filter { c -> c.isDigit() } },
                            label = { Text("Free Above (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    OutlinedTextField(
                        value = dailyNotice,
                        onValueChange = { dailyNotice = it },
                        label = { Text("Daily Banner Message") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudDone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Cloud Admin Security", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Admin access is protected by your verified Google owner account. Changes sync live to all customers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Button(
                onClick = {
                    onSaveSettings(
                        settings.copy(
                            businessName = businessName.trim().ifBlank { "KADRI CHICKEN SUPPLIER" },
                            tagline = tagline.trim(),
                            ownerPhone = ownerPhone.trim(),
                            upiId = upiId.trim(),
                            upiAccountName = upiAccountName.trim(),
                            upiNote = upiNote.trim(),
                            deliveryWindow = deliveryWindow.trim().ifBlank { "1:00 PM – 5:00 PM" },
                            serviceArea = serviceArea.trim().ifBlank { "All Over Ahmedabad" },
                            deliveryCharge = deliveryFee.toIntOrNull() ?: 40,
                            freeDeliveryAbove = freeAbove.toIntOrNull() ?: 500,
                            dailyRateNotice = dailyNotice.trim(),
                            pinLockEnabled = pinLockEnabled,
                            adminPin = adminPin.ifBlank { "1234" }
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_settings_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Shop & UPI Settings")
            }
        }
    }
}

@Composable
private fun AdminPinGate(
    onUnlock: (String) -> Boolean,
    modifier: Modifier = Modifier
) {
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Text("Owner Admin Access", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Enter your Admin PIN to manage orders, daily rates, and UPI account settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter { c -> c.isDigit() }.take(6); wrong = false },
                    label = { Text("Enter PIN") },
                    isError = wrong,
                    supportingText = if (wrong) ({ Text("Incorrect PIN") }) else null,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Button(
                    onClick = {
                        if (!onUnlock(pin)) {
                            wrong = true
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Unlock Admin Panel")
                }
            }
        }
    }
}
