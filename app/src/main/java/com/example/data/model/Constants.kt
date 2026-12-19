package com.example.data.model

import androidx.annotation.DrawableRes
import com.example.R
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class OrderStatus(val code: String, val label: String, val shortLabel: String) {
    PENDING("PENDING", "Pending Confirmation", "Pending"),
    CONFIRMED("CONFIRMED", "Order Confirmed", "Confirmed"),
    PREPARING("PREPARING", "Freshly Preparing", "Preparing"),
    OUT_FOR_DELIVERY("OUT_FOR_DELIVERY", "Out for Delivery", "On the Way"),
    DELIVERED("DELIVERED", "Delivered", "Delivered"),
    CANCELLED("CANCELLED", "Cancelled", "Cancelled");

    companion object {
        fun fromCode(code: String): OrderStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: PENDING
    }
}

enum class PaymentMethod(val code: String, val label: String, val subtitle: String) {
    COD("COD", "Cash on Delivery", "Pay cash at your doorstep (1 PM – 5 PM)"),
    UPI("UPI", "UPI Payment", "Pay directly to Kadri Chicken UPI account");

    companion object {
        fun fromCode(code: String): PaymentMethod =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: COD
    }
}

object ProductCategories {
    const val ALL = "All"
    const val CURRY = "Curry Cuts"
    const val BONELESS = "Boneless"
    const val LEGS_WINGS = "Legs & Wings"
    const val WHOLE = "Whole Bird"
    const val SPECIALS = "Specials"

    val list = listOf(ALL, CURRY, BONELESS, LEGS_WINGS, WHOLE, SPECIALS)
    val editableList = listOf(CURRY, BONELESS, LEGS_WINGS, WHOLE, SPECIALS)
}

object CutStyles {
    val defaultOptions = listOf(
        "Medium Curry Cut",
        "Small Pieces",
        "Biryani Large Cut",
        "Skinless",
        "With Skin",
        "Whole Cleaned",
        "Boneless Cubes",
        "Keema Fine"
    )
}

object DeliverySlots {
    val ahmedabadSlots = listOf(
        "Anytime (1:00 PM – 5:00 PM)",
        "1:00 PM – 2:30 PM",
        "2:30 PM – 4:00 PM",
        "4:00 PM – 5:00 PM"
    )
}

object AhmedabadAreas {
    val list = listOf(
        "All Ahmedabad (Custom Area)",
        "Navrangpura",
        "Satellite",
        "Prahlad Nagar",
        "Bopal",
        "South Bopal",
        "Vastrapur",
        "Bodakdev",
        "Thaltej",
        "SG Highway",
        "Maninagar",
        "Paldi",
        "Vasna",
        "Juhapura",
        "Sarkhej",
        "Shahpur",
        "Jamalpur",
        "Kalupur",
        "Ellisbridge",
        "Ashram Road",
        "CG Road",
        "Naranpura",
        "Memnagar",
        "Gota",
        "Chandkheda",
        "Sabarmati",
        "Ranip",
        "Naroda",
        "Nikol",
        "Isanpur",
        "Vatva",
        "Danilimda",
        "Behrampura",
        "Kankaria",
        "Ambawadi"
    )
}

object ImagePresets {
    const val CURRY = "curry"
    const val BONELESS = "boneless"
    const val WINGS = "wings"
    const val HERO = "hero"

    val all = listOf(
        CURRY to "Curry Cut",
        BONELESS to "Boneless / Fillet",
        WINGS to "Drumsticks / Wings",
        HERO to "Whole / Mixed Cuts"
    )

    @DrawableRes
    fun drawableFor(key: String): Int = when (key.lowercase(Locale.ROOT)) {
        BONELESS -> R.drawable.img_boneless_cut_1797673270000
        WINGS -> R.drawable.img_wings_drumsticks_1797673270566
        HERO -> R.drawable.img_hero_banner_1797673270399
        else -> R.drawable.img_curry_cut_1797673269853
    }
}

object Formatters {
    private val inrFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 0
    }

    fun formatRupees(amount: Double): String = "₹${NumberFormat.getNumberInstance(Locale("en", "IN")).format(amount.roundToInt())}"

    fun formatRupees(amount: Int): String = "₹${NumberFormat.getNumberInstance(Locale("en", "IN")).format(amount)}"

    fun formatWeight(grams: Int): String {
        return when {
            grams <= 0 -> "0 g"
            grams < 1000 -> "$grams g"
            grams % 1000 == 0 -> "${grams / 1000} kg"
            grams % 500 == 0 -> String.format(Locale.US, "%.1f kg", grams / 1000.0)
            grams % 100 == 0 -> String.format(Locale.US, "%.1f kg", grams / 1000.0)
            else -> String.format(Locale.US, "%.2f kg", grams / 1000.0)
        }
    }

    fun calculateItemPrice(ratePerKg: Int, weightGrams: Int): Int {
        return ((ratePerKg.toLong() * weightGrams.toLong()) / 1000.0).roundToInt()
    }

    fun formatTimestamp(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale("en", "IN"))
        return sdf.format(Date(millis))
    }

    fun formatShortDate(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale("en", "IN"))
        return sdf.format(Date(millis))
    }
}
