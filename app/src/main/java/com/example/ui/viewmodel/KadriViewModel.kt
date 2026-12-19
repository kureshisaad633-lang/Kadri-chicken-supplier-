package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cloud.CloudOrder
import com.example.data.cloud.CloudProduct
import com.example.data.cloud.CloudShopSettings
import com.example.data.cloud.KadriFirestoreRepository
import com.example.data.local.CartItemEntity
import com.example.data.local.KadriRepository
import com.example.data.local.OrderEntity
import com.example.data.local.ProductEntity
import com.example.data.local.ShopSettingsEntity
import com.example.data.model.Formatters
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.ProductCategories
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

enum class AppDestination(val label: String) {
    SHOP("Shop"),
    CART("Cart"),
    ORDERS("Orders"),
    ADMIN("Admin")
}

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

class KadriViewModel(
    private val cloudRepository: KadriFirestoreRepository,
    private val localCartRepository: KadriRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val isAdmin: Boolean
) : ViewModel() {

    private val productDocIds = ConcurrentHashMap<Int, String>()
    private val orderDocIds = ConcurrentHashMap<Int, String>()

    private fun stableUiId(docId: String): Int =
        ((docId.hashCode() and 0x7FFFFFFF).takeIf { it != 0 } ?: 1)

    private fun CloudProduct.toUiEntity(): ProductEntity {
        val uiId = stableUiId(docId)
        productDocIds[uiId] = docId
        val updatedMs = (updatedAt ?: createdAt ?: Timestamp.now()).toDate().time
        return ProductEntity(
            id = uiId,
            name = name,
            category = category,
            description = description,
            ratePerKg = ratePerKg.toInt(),
            imageKey = imageKey,
            defaultCut = defaultCut,
            minWeightGrams = minWeightGrams.toInt(),
            isAvailable = available,
            isCustomProduct = customProduct,
            tag = tag,
            lastRateUpdatedAt = updatedMs
        )
    }

    private fun CloudOrder.toUiEntity(): OrderEntity {
        val uiId = stableUiId(docId)
        orderDocIds[uiId] = docId
        val createdMs = (createdAt ?: Timestamp.now()).toDate().time
        val updatedMs = (updatedAt ?: createdAt ?: Timestamp.now()).toDate().time
        return OrderEntity(
            id = uiId,
            orderCode = orderCode,
            customerName = customerName,
            customerPhone = customerPhone,
            area = area,
            address = address,
            deliverySlot = deliverySlot,
            paymentMethod = paymentMethod,
            paymentStatus = paymentStatus,
            upiRef = upiRef,
            itemsSummaryJson = itemsSummary,
            totalWeightGrams = totalWeightGrams.toInt(),
            subtotal = subtotal.toInt(),
            deliveryFee = deliveryFee.toInt(),
            totalAmount = totalAmount.toInt(),
            status = status,
            adminNotes = adminNotes,
            createdAt = createdMs,
            updatedAt = updatedMs
        )
    }

    private fun CloudShopSettings.toUiEntity(): ShopSettingsEntity {
        val updatedMs = (updatedAt ?: Timestamp.now()).toDate().time
        return ShopSettingsEntity(
            id = 1,
            businessName = businessName,
            tagline = tagline,
            ownerPhone = ownerPhone,
            upiId = upiId,
            upiAccountName = upiAccountName,
            upiNote = upiNote,
            deliveryWindow = deliveryWindow,
            serviceArea = serviceArea,
            freeDeliveryAbove = freeDeliveryAbove.toInt(),
            deliveryCharge = deliveryCharge.toInt(),
            dailyRateNotice = dailyRateNotice,
            pinLockEnabled = false,
            adminPin = "1234",
            ratesUpdatedAt = updatedMs
        )
    }

    // --- Real-time Cloud Streams (Two-tier CancellationException unwrapping) ---
    val productsState: StateFlow<CloudUiState<List<ProductEntity>>> = cloudRepository.observeProducts()
        .map<List<CloudProduct>, CloudUiState<List<ProductEntity>>> { list ->
            CloudUiState.Success(list.map { it.toUiEntity() })
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing cloud products", rootError)
            emit(CloudUiState.Error(rootError.message ?: "Failed to load online catalog"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudUiState.Loading)

    val products: StateFlow<List<ProductEntity>> = productsState
        .map { if (it is CloudUiState.Success) it.data else emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val ordersState: StateFlow<CloudUiState<List<OrderEntity>>> = cloudRepository.observeOrders(isAdmin = isAdmin)
        .map<List<CloudOrder>, CloudUiState<List<OrderEntity>>> { list ->
            CloudUiState.Success(list.map { it.toUiEntity() })
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing cloud orders", rootError)
            emit(CloudUiState.Error(rootError.message ?: "Failed to load online orders"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CloudUiState.Loading)

    val orders: StateFlow<List<OrderEntity>> = ordersState
        .map { if (it is CloudUiState.Success) it.data else emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val settings: StateFlow<ShopSettingsEntity> = cloudRepository.observeShopSettings()
        .map { it?.toUiEntity() ?: ShopSettingsEntity() }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing shop settings", firestoreError ?: error)
            emit(ShopSettingsEntity())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ShopSettingsEntity())

    // --- Fast Local Cart ---
    val cartItems: StateFlow<List<CartItemEntity>> = localCartRepository.cartItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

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

    private val _events = MutableSharedFlow<String>()
    val events = _events.asSharedFlow()

    init {
        if (isAdmin) {
            viewModelScope.launch {
                val res = cloudRepository.seedDefaultsIfEmpty()
                if (res.isFailure) {
                    Log.w(TAG, "Initial seed check skipped/failed: ${res.exceptionOrNull()?.message}")
                }
            }
        }
    }

    fun initializeStoreCatalog() {
        viewModelScope.launch {
            val res = cloudRepository.seedDefaultsIfEmpty()
            res.fold(
                onSuccess = { _events.emit("Online menu & UPI settings initialized!") },
                onFailure = { _events.emit(it.message ?: "Could not initialize online store.") }
            )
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

    fun addProductToCart(
        product: ProductEntity,
        weightGrams: Int,
        cutStyle: String,
        instructions: String
    ) {
        if (weightGrams <= 0) return
        viewModelScope.launch {
            localCartRepository.addToCart(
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
            localCartRepository.addToCart(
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
            localCartRepository.updateCartItem(item.copy(weightGrams = newWeightGrams))
        }
    }

    fun removeCartItem(item: CartItemEntity) {
        viewModelScope.launch {
            localCartRepository.removeCartItem(item)
            _events.emit("Removed ${item.productName}")
        }
    }

    fun clearCart() {
        viewModelScope.launch {
            localCartRepository.clearCart()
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
            onError("Please enter a valid UPI UTR / reference number (or leave blank).")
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

        val code = "KCS-${(System.currentTimeMillis() % 90000L + 10000L)}"
        val cloudOrder = CloudOrder(
            userId = currentUserId,
            orderCode = code,
            customerName = customerName.trim(),
            customerPhone = cleanPhone,
            area = area.ifBlank { "Ahmedabad" },
            address = address.trim(),
            deliverySlot = deliverySlot,
            paymentMethod = paymentMethod.code,
            paymentStatus = if (paymentMethod == PaymentMethod.UPI && upiRef.trim().isNotBlank()) "Verify Pending" else "Pending",
            upiRef = upiRef.trim(),
            itemsSummary = summary,
            totalWeightGrams = totalWeight.toLong(),
            subtotal = subtotal.toLong(),
            deliveryFee = deliveryFee.toLong(),
            totalAmount = total.toLong(),
            status = OrderStatus.PENDING.code
        )

        viewModelScope.launch {
            val result = cloudRepository.createOrder(cloudOrder)
            result.fold(
                onSuccess = { saved ->
                    localCartRepository.clearCart()
                    _lastPlacedOrder.value = saved.toUiEntity()
                    _events.emit("Order ${saved.orderCode} sent online!")
                },
                onFailure = { err ->
                    onError(err.message ?: "Failed to send order online. Please retry.")
                }
            )
        }
    }

    // --- Admin Cloud Actions ---
    fun saveSingleRate(productId: Int, newRate: Int) {
        val docId = productDocIds[productId] ?: return
        viewModelScope.launch {
            cloudRepository.updateProductRate(docId, newRate).fold(
                onSuccess = { _events.emit("Live rate updated to ₹$newRate/kg") },
                onFailure = { _events.emit(it.message ?: "Failed to update rate") }
            )
        }
    }

    fun saveAllRates(rates: Map<Int, Int>) {
        val mapped = rates.mapNotNull { (uiId, rate) ->
            productDocIds[uiId]?.let { docId -> docId to rate }
        }.toMap()
        if (mapped.isEmpty()) return
        viewModelScope.launch {
            cloudRepository.updateBulkRates(mapped).fold(
                onSuccess = { _events.emit("All daily rates published live online!") },
                onFailure = { _events.emit(it.message ?: "Failed to publish rates") }
            )
        }
    }

    fun toggleProductAvailability(product: ProductEntity) {
        val docId = productDocIds[product.id] ?: return
        viewModelScope.launch {
            cloudRepository.updateProductAvailability(docId, !product.isAvailable).fold(
                onSuccess = {
                    val statusText = if (!product.isAvailable) "marked Available" else "marked Out of Stock"
                    _events.emit("${product.name} $statusText")
                },
                onFailure = { _events.emit(it.message ?: "Failed to update availability") }
            )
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
        val docId = existingId?.let { productDocIds[it] }
        viewModelScope.launch {
            cloudRepository.saveProduct(
                docId = docId,
                name = name,
                category = category,
                description = description,
                ratePerKg = ratePerKg,
                imageKey = imageKey,
                defaultCut = defaultCut,
                minWeightGrams = minWeightGrams,
                tag = tag,
                available = isAvailable
            ).fold(
                onSuccess = { _events.emit(if (docId == null) "Custom product published online!" else "Product updated online!") },
                onFailure = { _events.emit(it.message ?: "Failed to save product") }
            )
        }
    }

    fun deleteProduct(product: ProductEntity) {
        val docId = productDocIds[product.id] ?: return
        viewModelScope.launch {
            cloudRepository.deleteProduct(docId).fold(
                onSuccess = { _events.emit("Deleted ${product.name}") },
                onFailure = { _events.emit(it.message ?: "Failed to delete product") }
            )
        }
    }

    fun updateOrderStatus(orderId: Int, status: OrderStatus) {
        val docId = orderDocIds[orderId] ?: return
        viewModelScope.launch {
            cloudRepository.updateOrderStatus(docId, status).fold(
                onSuccess = { _events.emit("Order updated to ${status.label}") },
                onFailure = { _events.emit(it.message ?: "Failed to update order status") }
            )
        }
    }

    fun toggleOrderPaymentStatus(order: OrderEntity) {
        val docId = orderDocIds[order.id] ?: return
        val next = if (order.paymentStatus.equals("Paid", ignoreCase = true)) "Pending" else "Paid"
        viewModelScope.launch {
            cloudRepository.updateOrderPaymentStatus(docId, next).fold(
                onSuccess = { _events.emit("Payment marked $next") },
                onFailure = { _events.emit(it.message ?: "Failed to update payment status") }
            )
        }
    }

    fun updateOrderAdminNotes(orderId: Int, notes: String) {
        val docId = orderDocIds[orderId] ?: return
        viewModelScope.launch {
            cloudRepository.updateOrderAdminNotes(docId, notes).fold(
                onSuccess = { _events.emit("Order note saved online") },
                onFailure = { _events.emit(it.message ?: "Failed to save note") }
            )
        }
    }

    fun deleteOrder(order: OrderEntity) {
        val docId = orderDocIds[order.id] ?: return
        viewModelScope.launch {
            cloudRepository.deleteOrder(docId).fold(
                onSuccess = { _events.emit("Order ${order.orderCode} removed") },
                onFailure = { _events.emit(it.message ?: "Failed to delete order") }
            )
        }
    }

    fun saveShopSettings(updated: ShopSettingsEntity) {
        viewModelScope.launch {
            val cloud = CloudShopSettings(
                businessName = updated.businessName,
                tagline = updated.tagline,
                ownerPhone = updated.ownerPhone,
                upiId = updated.upiId,
                upiAccountName = updated.upiAccountName,
                upiNote = updated.upiNote,
                deliveryWindow = updated.deliveryWindow,
                serviceArea = updated.serviceArea,
                freeDeliveryAbove = updated.freeDeliveryAbove.toLong(),
                deliveryCharge = updated.deliveryCharge.toLong(),
                dailyRateNotice = updated.dailyRateNotice
            )
            cloudRepository.saveShopSettings(cloud).fold(
                onSuccess = { _events.emit("Live Shop & UPI settings published!") },
                onFailure = { _events.emit(it.message ?: "Failed to save settings") }
            )
        }
    }

    private companion object {
        const val TAG = "KadriVM"
    }
}
