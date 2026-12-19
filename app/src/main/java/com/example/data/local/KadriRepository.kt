package com.example.data.local

import kotlinx.coroutines.flow.Flow

class KadriRepository(private val dao: KadriDao) {
    val products: Flow<List<ProductEntity>> = dao.observeAllProducts()
    val cartItems: Flow<List<CartItemEntity>> = dao.observeCartItems()
    val orders: Flow<List<OrderEntity>> = dao.observeAllOrders()
    val settings: Flow<ShopSettingsEntity?> = dao.observeSettings()

    suspend fun ensureSeeded() {
        if (dao.getProductCount() == 0) {
            dao.insertProducts(KadriDatabase.initialProducts())
        }
        if (dao.getSettingsOnce() == null) {
            dao.saveSettings(ShopSettingsEntity())
        }
    }

    // --- Products & Daily Rates ---
    suspend fun addProduct(product: ProductEntity): Long = dao.insertProduct(product)

    suspend fun updateProduct(product: ProductEntity) = dao.updateProduct(product)

    suspend fun updateProductRate(productId: Int, newRate: Int) {
        val now = System.currentTimeMillis()
        dao.updateProductRate(productId, newRate.coerceAtLeast(1), now)
        val current = dao.getSettingsOnce() ?: ShopSettingsEntity()
        dao.saveSettings(current.copy(ratesUpdatedAt = now))
    }

    suspend fun updateBulkRates(rates: Map<Int, Int>) {
        val now = System.currentTimeMillis()
        rates.forEach { (id, rate) ->
            if (rate > 0) {
                dao.updateProductRate(id, rate, now)
            }
        }
        val current = dao.getSettingsOnce() ?: ShopSettingsEntity()
        dao.saveSettings(current.copy(ratesUpdatedAt = now))
    }

    suspend fun updateAvailability(productId: Int, available: Boolean) =
        dao.updateProductAvailability(productId, available)

    suspend fun deleteProduct(product: ProductEntity) = dao.deleteProduct(product)

    // --- Cart ---
    suspend fun addToCart(item: CartItemEntity) = dao.insertCartItem(item)

    suspend fun updateCartItem(item: CartItemEntity) = dao.updateCartItem(item)

    suspend fun removeCartItem(item: CartItemEntity) = dao.deleteCartItem(item)

    suspend fun clearCart() = dao.clearCart()

    // --- Orders ---
    suspend fun getOrderCount(): Int = dao.getOrderCount()

    suspend fun placeOrder(order: OrderEntity): Long {
        val id = dao.insertOrder(order)
        dao.clearCart()
        return id
    }

    suspend fun updateOrderStatus(orderId: Int, status: String) =
        dao.updateOrderStatus(orderId, status, System.currentTimeMillis())

    suspend fun updateOrderPaymentStatus(orderId: Int, paymentStatus: String) =
        dao.updateOrderPaymentStatus(orderId, paymentStatus, System.currentTimeMillis())

    suspend fun updateOrderAdminNotes(orderId: Int, notes: String) =
        dao.updateOrderAdminNotes(orderId, notes, System.currentTimeMillis())

    suspend fun deleteOrder(order: OrderEntity) = dao.deleteOrder(order)

    // --- Settings ---
    suspend fun saveSettings(settings: ShopSettingsEntity) = dao.saveSettings(settings)
}
