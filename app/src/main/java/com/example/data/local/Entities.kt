package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val category: String,
    val description: String,
    val ratePerKg: Int,
    val imageKey: String = "curry",
    val defaultCut: String = "Medium Curry Cut",
    val minWeightGrams: Int = 250,
    val isAvailable: Boolean = true,
    val isCustomProduct: Boolean = false,
    val tag: String = "Fresh Halal",
    val lastRateUpdatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cart_items")
data class CartItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val productId: Int, // 0 for customer-entered custom special order
    val productName: String,
    val imageKey: String = "curry",
    val ratePerKg: Int,
    val weightGrams: Int,
    val cutStyle: String = "Medium Curry Cut",
    val instructions: String = "",
    val isCustomOrder: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
) {
    val lineTotal: Int
        get() = ((ratePerKg.toLong() * weightGrams.toLong()) / 1000.0).let { kotlin.math.round(it).toInt() }
}

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val orderCode: String,
    val customerName: String,
    val customerPhone: String,
    val area: String,
    val address: String,
    val deliverySlot: String,
    val paymentMethod: String, // "COD" or "UPI"
    val paymentStatus: String, // "Pending" or "Paid"
    val upiRef: String = "",
    val itemsSummaryJson: String, // Pipe-delimited readable line items stored cleanly
    val totalWeightGrams: Int,
    val subtotal: Int,
    val deliveryFee: Int,
    val totalAmount: Int,
    val status: String = "PENDING",
    val adminNotes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "shop_settings")
data class ShopSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val businessName: String = "KADRI CHICKEN SUPPLIER",
    val tagline: String = "Fresh Halal Poultry • Cut to Order",
    val ownerPhone: String = "+91 98765 43210",
    val upiId: String = "kadrichicken@upi",
    val upiAccountName: String = "Kadri Chicken Supplier",
    val upiNote: String = "Please share UTR reference after UPI payment",
    val deliveryWindow: String = "1:00 PM – 5:00 PM",
    val serviceArea: String = "All Over Ahmedabad",
    val freeDeliveryAbove: Int = 500,
    val deliveryCharge: Int = 40,
    val dailyRateNotice: String = "Today's fresh farm rates updated. Same-day delivery across Ahmedabad between 1 PM – 5 PM!",
    val pinLockEnabled: Boolean = false,
    val adminPin: String = "1234",
    val ratesUpdatedAt: Long = System.currentTimeMillis()
)
