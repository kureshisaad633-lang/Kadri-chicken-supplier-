package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CartItemEntity
import com.example.data.local.KadriRepository
import com.example.data.local.OrderEntity
import com.example.data.local.ProductEntity
import com.example.data.local.ShopSettingsEntity
import com.example.data.model.Formatters
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.ProductCategories
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppDestination(val label: String) {
    SHOP("Shop"),
    CART("Cart"),
    ORDERS("Orders"),
    ADMIN("Admin")
}

class KadriViewModel(private val repository: KadriRepository) : ViewModel() {

    val products: StateFlow<List<ProductEntity>> = repository.products
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val cartItems: StateFlow<List<CartItemEntity>> = repository.cartItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val orders: StateFlow<List<OrderEntity>> = repository.orders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val settings: StateFlow<ShopSettingsEntity> = repository.settings
        .map { it ?: ShopSettingsEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ShopSettingsEntity())

    private val _selectedDestination = MutableStateFlow(AppDestination.SHOP)
    val selectedDestination: StateFlow<AppDestination> = _selectedDestination.asStateFlow()

    private val _selectedCategory = MutableStateFlow(ProductCategories.ALL)
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedArea = MutableStateFlow("Navrangpura")
    val selectedArea: StateFlow<String> = _selectedArea.asStateFlow()

    private val _lastPlacedOrder = MutableStateFlow<OrderEntity?>(null)
    val lastPlacedOrder: StateFlow<OrderEntity?> = _lastPlacedOrder.asStateFlow()

    private val _adminUnlocked = MutableStateFlow(false)
    val adminUnlocked: StateFlow<Boolean> = _adminUnlocked.asStateFlow()

    private val _events = MutableSharedFlow<String>()
    val events = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun navigateTo(destination: AppDestination) {
        _selectedDestination.value = destination
        if (destination != AppDestination.CART) {
            _lastPlacedOrder.value = null
        }
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateSelectedArea(area: String) {
        _selectedArea.value = area
    }

    fun unlockAdmin(pin: String): Boolean {
        val required = settings.value.adminPin
        val ok = pin == required
        if (ok) {
            _adminUnlocked.value = true
        }
        return ok
    }

    fun lockAdmin() {
        _adminUnlocked.value = false
    }

    fun addProductToCart(
        product: ProductEntity,
        weightGrams: Int,
        cutStyle: String,
        instructions: String
    ) {
        if (weightGrams <= 0) return
        viewModelScope.launch {
            repository.addToCart(
                CartItemEntity(
                    productId = product.id,
                    productName = product.name,
                    imageKey = product.imageKey,
                    ratePerKg = product.ratePerKg,
                    weightGrams = weightGrams,
                    cutStyle = cutStyle,
                    instructions = instructions.trim(),
                    isCustomOrder = false
                )
            )
            _events.emit("Added ${Formatters.formatWeight(weightGrams)} ${product.name} to cart")
        }
    }

    fun addCustomOrderToCart(
        customName: String,
        weightGrams: Int,
        estimatedRatePerKg: Int,
        cutStyle: String,
        instructions: String
    ) {
        if (customName.isBlank() || weightGrams <= 0) return
        viewModelScope.launch {
            repository.addToCart(
                CartItemEntity(
                    productId = 0,
                    productName = customName.trim(),
                    imageKey = "hero",
                    ratePerKg = estimatedRatePerKg.coerceAtLeast(1),
                    weightGrams = weightGrams,
                    cutStyle = cutStyle.ifBlank { "Custom Cut" },
                    instructions = instructions.trim(),
                    isCustomOrder = true
                )
            )
            _events.emit("Custom request '${customName.trim()}' (${Formatters.formatWeight(weightGrams)}) added")
        }
    }

    fun updateCartItemWeight(item: CartItemEntity, newWeightGrams: Int) {
        if (newWeightGrams < 100) return
        viewModelScope.launch {
            repository.updateCartItem(item.copy(weightGrams = newWeightGrams))
        }
    }

    fun removeCartItem(item: CartItemEntity) {
        viewModelScope.launch {
            repository.removeCartItem(item)
            _events.emit("Removed ${item.productName}")
        }
    }

    fun clearCart() {
        viewModelScope.launch {
            repository.clearCart()
        }
    }

    fun dismissOrderReceipt() {
        _lastPlacedOrder.value = null
    }

    fun placeOrder(
        customerName: String,
        customerPhone: String,
        area: String,
        address: String,
        deliverySlot: String,
        paymentMethod: PaymentMethod,
        upiRef: String,
        onError: (String) -> Unit
    ) {
        val currentCart = cartItems.value
        val currentSettings = settings.value
        if (currentCart.isEmpty()) {
            onError("Your cart is empty.")
            return
        }
        if (customerName.trim().length < 2) {
            onError("Please enter your full name.")
            return
        }
        val cleanPhone = customerPhone.filter { it.isDigit() }
        if (cleanPhone.length < 10) {
            onError("Please enter a valid 10-digit mobile number.")
            return
        }
        if (address.trim().length < 8) {
            onError("Please enter your complete Ahmedabad delivery address.")
            return
        }
        if (paymentMethod == PaymentMethod.UPI && upiRef.trim().isNotEmpty() && upiRef.trim().length < 6) {
            onError("Please enter a valid UPI UTR / reference number (or leave blank to confirm on call).")
            return
        }

        val subtotal = currentCart.sumOf { it.lineTotal }
        val deliveryFee = if (subtotal >= currentSettings.freeDeliveryAbove) 0 else currentSettings.deliveryCharge
        val total = subtotal + deliveryFee
        val totalWeight = currentCart.sumOf { it.weightGrams }

        val summary = currentCart.joinToString("\n") { item ->
            val cutPart = if (item.cutStyle.isNotBlank()) " • ${item.cutStyle}" else ""
            val customTag = if (item.isCustomOrder) " [Custom]" else ""
            val notePart = if (item.instructions.isNotBlank()) " (Note: ${item.instructions})" else ""
            "${item.productName}$customTag — ${Formatters.formatWeight(item.weightGrams)} @ ₹${item.ratePerKg}/kg$cutPart = ${Formatters.formatRupees(item.lineTotal)}$notePart"
        }

        viewModelScope.launch {
            val count = repository.getOrderCount()
            val code = "KCS-${1001 + count}"
            val order = OrderEntity(
                orderCode = code,
                customerName = customerName.trim(),
                customerPhone = cleanPhone,
                area = area.ifBlank { "Ahmedabad" },
                address = address.trim(),
                deliverySlot = deliverySlot,
                paymentMethod = paymentMethod.code,
                paymentStatus = if (paymentMethod == PaymentMethod.UPI && upiRef.trim().isNotBlank()) "Verification Pending" else "Pending",
                upiRef = upiRef.trim(),
                itemsSummaryJson = summary,
                totalWeightGrams = totalWeight,
                subtotal = subtotal,
                deliveryFee = deliveryFee,
                totalAmount = total,
                status = OrderStatus.PENDING.code
            )
            val id = repository.placeOrder(order)
            _lastPlacedOrder.value = order.copy(id = id.toInt())
            _events.emit("Order $code placed for ${currentSettings.deliveryWindow} delivery!")
        }
    }

    // --- Admin Actions ---
    fun saveSingleRate(productId: Int, newRate: Int) {
        if (newRate <= 0) return
        viewModelScope.launch {
            repository.updateProductRate(productId, newRate)
            _events.emit("Daily rate updated to ₹$newRate/kg")
        }
    }

    fun saveAllRates(rates: Map<Int, Int>) {
        viewModelScope.launch {
            repository.updateBulkRates(rates)
            _events.emit("All daily rates published live!")
        }
    }

    fun toggleProductAvailability(product: ProductEntity) {
        viewModelScope.launch {
            repository.updateAvailability(product.id, !product.isAvailable)
            val statusText = if (!product.isAvailable) "marked Available" else "marked Out of Stock"
            _events.emit("${product.name} $statusText")
        }
    }

    fun saveProduct(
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
    ) {
        if (name.isBlank() || ratePerKg <= 0) return
        viewModelScope.launch {
            if (existingId == null || existingId == 0) {
                repository.addProduct(
                    ProductEntity(
                        name = name.trim(),
                        category = category,
                        description = description.trim().ifBlank { "Fresh custom cut prepared hygienically on order." },
                        ratePerKg = ratePerKg,
                        imageKey = imageKey,
                        defaultCut = defaultCut.ifBlank { "Custom Cut" },
                        minWeightGrams = minWeightGrams.coerceAtLeast(100),
                        isAvailable = isAvailable,
                        isCustomProduct = true,
                        tag = tag.trim().ifBlank { "Custom" },
                        lastRateUpdatedAt = System.currentTimeMillis()
                    )
                )
                _events.emit("Custom product '${name.trim()}' added!")
            } else {
                repository.updateProduct(
                    ProductEntity(
                        id = existingId,
                        name = name.trim(),
                        category = category,
                        description = description.trim(),
                        ratePerKg = ratePerKg,
                        imageKey = imageKey,
                        defaultCut = defaultCut.ifBlank { "Medium Curry Cut" },
                        minWeightGrams = minWeightGrams.coerceAtLeast(100),
                        isAvailable = isAvailable,
                        isCustomProduct = true,
                        tag = tag.trim().ifBlank { "Fresh Halal" },
                        lastRateUpdatedAt = System.currentTimeMillis()
                    )
                )
                _events.emit("Updated '${name.trim()}'")
            }
        }
    }

    fun deleteProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.deleteProduct(product)
            _events.emit("Deleted ${product.name}")
        }
    }

    fun updateOrderStatus(orderId: Int, status: OrderStatus) {
        viewModelScope.launch {
            repository.updateOrderStatus(orderId, status.code)
            _events.emit("Order updated to ${status.label}")
        }
    }

    fun toggleOrderPaymentStatus(order: OrderEntity) {
        viewModelScope.launch {
            val next = if (order.paymentStatus.equals("Paid", ignoreCase = true)) "Pending" else "Paid"
            repository.updateOrderPaymentStatus(order.id, next)
            _events.emit("Payment marked $next")
        }
    }

    fun updateOrderAdminNotes(orderId: Int, notes: String) {
        viewModelScope.launch {
            repository.updateOrderAdminNotes(orderId, notes.trim())
            _events.emit("Order note saved")
        }
    }

    fun deleteOrder(order: OrderEntity) {
        viewModelScope.launch {
            repository.deleteOrder(order)
            _events.emit("Order ${order.orderCode} removed")
        }
    }

    fun saveShopSettings(updated: ShopSettingsEntity) {
        viewModelScope.launch {
            repository.saveSettings(updated.copy(id = 1))
            _events.emit("Shop & UPI settings saved!")
        }
    }
}
