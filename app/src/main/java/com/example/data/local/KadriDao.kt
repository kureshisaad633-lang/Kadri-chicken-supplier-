package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface KadriDao {
    // --- Products ---
    @Query("SELECT * FROM products ORDER BY isAvailable DESC, isCustomProduct ASC, id ASC")
    fun observeAllProducts(): Flow<List<ProductEntity>>

    @Query("SELECT COUNT(*) FROM products")
    suspend fun getProductCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProducts(products: List<ProductEntity>)

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("UPDATE products SET ratePerKg = :ratePerKg, lastRateUpdatedAt = :updatedAt WHERE id = :productId")
    suspend fun updateProductRate(productId: Int, ratePerKg: Int, updatedAt: Long)

    @Query("UPDATE products SET isAvailable = :available WHERE id = :productId")
    suspend fun updateProductAvailability(productId: Int, available: Boolean)

    @Delete
    suspend fun deleteProduct(product: ProductEntity)

    // --- Cart ---
    @Query("SELECT * FROM cart_items ORDER BY addedAt DESC")
    fun observeCartItems(): Flow<List<CartItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCartItem(item: CartItemEntity)

    @Update
    suspend fun updateCartItem(item: CartItemEntity)

    @Delete
    suspend fun deleteCartItem(item: CartItemEntity)

    @Query("DELETE FROM cart_items")
    suspend fun clearCart()

    // --- Orders ---
    @Query("SELECT * FROM orders ORDER BY createdAt DESC")
    fun observeAllOrders(): Flow<List<OrderEntity>>

    @Query("SELECT COUNT(*) FROM orders")
    suspend fun getOrderCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: OrderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrders(orders: List<OrderEntity>)

    @Query("UPDATE orders SET status = :status, updatedAt = :updatedAt WHERE id = :orderId")
    suspend fun updateOrderStatus(orderId: Int, status: String, updatedAt: Long)

    @Query("UPDATE orders SET paymentStatus = :paymentStatus, updatedAt = :updatedAt WHERE id = :orderId")
    suspend fun updateOrderPaymentStatus(orderId: Int, paymentStatus: String, updatedAt: Long)

    @Query("UPDATE orders SET adminNotes = :notes, updatedAt = :updatedAt WHERE id = :orderId")
    suspend fun updateOrderAdminNotes(orderId: Int, notes: String, updatedAt: Long)

    @Delete
    suspend fun deleteOrder(order: OrderEntity)

    // --- Shop Settings ---
    @Query("SELECT * FROM shop_settings WHERE id = 1")
    fun observeSettings(): Flow<ShopSettingsEntity?>

    @Query("SELECT * FROM shop_settings WHERE id = 1")
    suspend fun getSettingsOnce(): ShopSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: ShopSettingsEntity)
}
