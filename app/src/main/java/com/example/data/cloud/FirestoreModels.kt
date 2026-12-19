package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudProduct(
    @DocumentId val docId: String = "",
    val name: String = "",
    val category: String = "Curry Cuts",
    val description: String = "",
    val ratePerKg: Long = 240L,
    val imageKey: String = "curry",
    val defaultCut: String = "Medium Curry Cut",
    val minWeightGrams: Long = 250L,
    val available: Boolean = true,
    val customProduct: Boolean = false,
    val tag: String = "Fresh Halal",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudShopSettings(
    @DocumentId val docId: String = "default",
    val businessName: String = "KADRI CHICKEN SUPPLIER",
    val tagline: String = "Fresh Halal Poultry • Cut to Order",
    val ownerPhone: String = "+91 98765 43210",
    val upiId: String = "kadrichicken@upi",
    val upiAccountName: String = "Kadri Chicken Supplier",
    val upiNote: String = "Please share UTR reference after UPI payment",
    val deliveryWindow: String = "1:00 PM – 5:00 PM",
    val serviceArea: String = "All Over Ahmedabad",
    val freeDeliveryAbove: Long = 500L,
    val deliveryCharge: Long = 40L,
    val dailyRateNotice: String = "Today's fresh farm rates updated. Same-day delivery across Ahmedabad between 1 PM – 5 PM!",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudOrder(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val orderCode: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val area: String = "",
    val address: String = "",
    val deliverySlot: String = "",
    val paymentMethod: String = "COD",
    val paymentStatus: String = "Pending",
    val upiRef: String = "",
    val itemsSummary: String = "",
    val totalWeightGrams: Long = 0L,
    val subtotal: Long = 0L,
    val deliveryFee: Long = 0L,
    val totalAmount: Long = 0L,
    val status: String = "PENDING",
    val adminNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
