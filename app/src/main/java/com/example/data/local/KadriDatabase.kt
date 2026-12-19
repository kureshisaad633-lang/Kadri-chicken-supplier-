package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.ImagePresets
import com.example.data.model.ProductCategories

@Database(
    entities = [
        ProductEntity::class,
        CartItemEntity::class,
        OrderEntity::class,
        ShopSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class KadriDatabase : RoomDatabase() {
    abstract fun kadriDao(): KadriDao

    companion object {
        @Volatile
        private var INSTANCE: KadriDatabase? = null

        fun getDatabase(context: Context): KadriDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    KadriDatabase::class.java,
                    "kadri_chicken_db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }

        fun initialProducts(): List<ProductEntity> {
            val now = System.currentTimeMillis()
            return listOf(
                ProductEntity(
                    name = "Fresh Skinless Curry Cut",
                    category = ProductCategories.CURRY,
                    description = "Farm-fresh tender bone-in pieces cleaned and cut for daily gravies & handi.",
                    ratePerKg = 240,
                    imageKey = ImagePresets.CURRY,
                    defaultCut = "Medium Curry Cut",
                    minWeightGrams = 250,
                    tag = "Bestseller",
                    lastRateUpdatedAt = now
                ),
                ProductEntity(
                    name = "Boneless Chicken Breast",
                    category = ProductCategories.BONELESS,
                    description = "Lean, fat-trimmed pure breast fillets ideal for grilling, curries, and meal prep.",
                    ratePerKg = 340,
                    imageKey = ImagePresets.BONELESS,
                    defaultCut = "Boneless Cubes",
                    minWeightGrams = 250,
                    tag = "High Protein",
                    lastRateUpdatedAt = now
                ),
                ProductEntity(
                    name = "Chicken Drumsticks (Tangdi)",
                    category = ProductCategories.LEGS_WINGS,
                    description = "Meaty, juicy lower leg pieces cleaned spotless for tandoori, fry & biryani.",
                    ratePerKg = 290,
                    imageKey = ImagePresets.WINGS,
                    defaultCut = "Skinless",
                    minWeightGrams = 250,
                    tag = "Juicy Cut",
                    lastRateUpdatedAt = now
                ),
                ProductEntity(
                    name = "Whole Chicken (Skinless)",
                    category = ProductCategories.WHOLE,
                    description = "Fresh whole bird neatly dressed & cleaned. Choose custom cut or whole roast.",
                    ratePerKg = 220,
                    imageKey = ImagePresets.HERO,
                    defaultCut = "Whole Cleaned",
                    minWeightGrams = 500,
                    tag = "Daily Rate",
                    lastRateUpdatedAt = now
                ),
                ProductEntity(
                    name = "Chicken Biryani Special Cut",
                    category = ProductCategories.CURRY,
                    description = "Generous bone-in leg & thigh pieces tailored to stay succulent during dum cooking.",
                    ratePerKg = 260,
                    imageKey = ImagePresets.CURRY,
                    defaultCut = "Biryani Large Cut",
                    minWeightGrams = 500,
                    tag = "Ahmedabad Fav",
                    lastRateUpdatedAt = now
                ),
                ProductEntity(
                    name = "Chicken Wings & Lollipops",
                    category = ProductCategories.LEGS_WINGS,
                    description = "Crispy-ready wingettes & drumettes trimmed fresh for starters and party platters.",
                    ratePerKg = 270,
                    imageKey = ImagePresets.WINGS,
                    defaultCut = "With Skin",
                    minWeightGrams = 250,
                    tag = "Party Hit",
                    lastRateUpdatedAt = now
                ),
                ProductEntity(
                    name = "Boneless Tikka Cubes",
                    category = ProductCategories.BONELESS,
                    description = "Evenly diced boneless thigh & breast blend that stays tender on skewers.",
                    ratePerKg = 350,
                    imageKey = ImagePresets.BONELESS,
                    defaultCut = "Boneless Cubes",
                    minWeightGrams = 250,
                    tag = "Tender",
                    lastRateUpdatedAt = now
                ),
                ProductEntity(
                    name = "Fresh Chicken Keema (Mince)",
                    category = ProductCategories.SPECIALS,
                    description = "Double-minced hygienic boneless chicken for kebabs, samosas, and keema pav.",
                    ratePerKg = 360,
                    imageKey = ImagePresets.BONELESS,
                    defaultCut = "Keema Fine",
                    minWeightGrams = 250,
                    tag = "Fresh Mince",
                    lastRateUpdatedAt = now
                ),
                ProductEntity(
                    name = "Chicken Curry Cut (With Skin)",
                    category = ProductCategories.CURRY,
                    description = "Classic rich-flavour pieces with clean trimmed skin for roast & rich masalas.",
                    ratePerKg = 230,
                    imageKey = ImagePresets.HERO,
                    defaultCut = "With Skin",
                    minWeightGrams = 500,
                    tag = "Value Rate",
                    lastRateUpdatedAt = now
                ),
                ProductEntity(
                    name = "Fresh Liver & Gizzard (Kaleji)",
                    category = ProductCategories.SPECIALS,
                    description = "Carefully washed, farm-fresh chicken liver and gizzard cleaned on order.",
                    ratePerKg = 210,
                    imageKey = ImagePresets.CURRY,
                    defaultCut = "Small Pieces",
                    minWeightGrams = 250,
                    tag = "Special",
                    lastRateUpdatedAt = now
                )
            )
        }
    }
}
