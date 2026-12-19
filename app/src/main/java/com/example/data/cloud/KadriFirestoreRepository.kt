package com.example.data.cloud

import com.example.data.local.KadriDatabase
import com.example.data.model.OrderStatus
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

const val OWNER_ADMIN_EMAIL = "kureshisaad633@gmail.com"

class KadriFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(OWNER_ADMIN_EMAIL, ignoreCase = true)
    }

    // --- Real-time Products ---
    fun observeProducts(): Flow<List<CloudProduct>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("products")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CloudProduct::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<CloudProduct> { it.available }.thenBy { it.customProduct }.thenBy { it.name })
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    val toLog = fe ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, "products")
                    }
                    throw error
                }
        )
    }

    // --- Real-time Shop Settings ---
    fun observeShopSettings(): Flow<CloudShopSettings?> = flow {
        val uid = requireUserId()
        val docPath = "shop_settings/default"
        emitAll(
            db.collection("shop_settings").document("default")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(CloudShopSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    val toLog = fe ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, docPath)
                    }
                    throw error
                }
        )
    }

    // --- Real-time Orders (Admin lists all; Customer filters by userId == uid) ---
    fun observeOrders(isAdmin: Boolean): Flow<List<CloudOrder>> = flow {
        val uid = requireUserId()
        val query = if (isAdmin) {
            db.collection("orders")
        } else {
            db.collection("orders").whereEqualTo("userId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CloudOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    val toLog = fe ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, "orders")
                    }
                    throw error
                }
        )
    }

    // --- Admin Seed Default Catalog & Settings ---
    suspend fun seedDefaultsIfEmpty(): Result<Unit> {
        return try {
            requireUserId()
            if (!isCurrentUserAdmin()) {
                return Result.failure(IllegalStateException("Only the shop owner can initialize store data."))
            }
            val existingSettings = db.collection("shop_settings").document("default").get().await()
            if (!existingSettings.exists()) {
                saveShopSettings(CloudShopSettings()).getOrThrow()
            }
            val existingProducts = db.collection("products").limit(1).get().await()
            if (existingProducts.isEmpty) {
                val batch = db.batch()
                KadriDatabase.initialProducts().forEachIndexed { idx, p ->
                    val ref = db.collection("products").document("item_${idx + 1}")
                    batch.set(
                        ref,
                        mapOf(
                            "name" to p.name.take(100),
                            "category" to p.category.take(40),
                            "description" to p.description.take(300),
                            "ratePerKg" to p.ratePerKg.toLong().coerceIn(1L, 50000L),
                            "imageKey" to p.imageKey.takeIf { it in listOf("curry", "boneless", "wings", "hero") }.orEmpty().ifEmpty { "curry" },
                            "defaultCut" to p.defaultCut.take(60),
                            "minWeightGrams" to p.minWeightGrams.toLong().coerceIn(50L, 10000L),
                            "available" to p.isAvailable,
                            "customProduct" to false,
                            "tag" to p.tag.take(30),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "products/seed")
            Result.failure(e)
        }
    }

    // --- Admin Product & Daily Rate Mutations ---
    suspend fun saveProduct(
        docId: String?,
        name: String,
        category: String,
        description: String,
        ratePerKg: Int,
        imageKey: String,
        defaultCut: String,
        minWeightGrams: Int,
        tag: String,
        available: Boolean
    ): Result<Unit> {
        var path = "products/${docId ?: "new"}"
        return try {
            requireUserId()
            require(name.trim().length in 2..100) { "Product name must be 2–100 characters." }
            require(ratePerKg in 1..50000) { "Rate must be between ₹1 and ₹50,000." }
            val safeImageKey = if (imageKey in listOf("curry", "boneless", "wings", "hero")) imageKey else "curry"

            if (docId.isNullOrBlank()) {
                val docRef = db.collection("products").document()
                path = docRef.path
                val payload = mapOf(
                    "name" to name.trim().take(100),
                    "category" to category.trim().take(40),
                    "description" to description.trim().ifBlank { "Fresh custom cut prepared hygienically on order." }.take(300),
                    "ratePerKg" to ratePerKg.toLong(),
                    "imageKey" to safeImageKey,
                    "defaultCut" to defaultCut.trim().ifBlank { "Custom Cut" }.take(60),
                    "minWeightGrams" to minWeightGrams.coerceIn(50, 10000).toLong(),
                    "available" to available,
                    "customProduct" to true,
                    "tag" to tag.trim().ifBlank { "Custom" }.take(30),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val docRef = db.collection("products").document(docId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "name" to name.trim().take(100),
                        "category" to category.trim().take(40),
                        "description" to description.trim().take(300),
                        "ratePerKg" to ratePerKg.toLong(),
                        "imageKey" to safeImageKey,
                        "defaultCut" to defaultCut.trim().ifBlank { "Medium Curry Cut" }.take(60),
                        "minWeightGrams" to minWeightGrams.coerceIn(50, 10000).toLong(),
                        "available" to available,
                        "customProduct" to true,
                        "tag" to tag.trim().ifBlank { "Fresh Halal" }.take(30),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProductRate(docId: String, newRate: Int): Result<Unit> {
        val path = "products/$docId"
        return try {
            requireUserId()
            require(docId.isNotBlank()) { "Invalid product ID." }
            require(newRate in 1..50000) { "Rate must be between ₹1 and ₹50,000." }
            db.collection("products").document(docId).update(
                mapOf(
                    "ratePerKg" to newRate.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBulkRates(rates: Map<String, Int>): Result<Unit> {
        return try {
            requireUserId()
            val batch = db.batch()
            rates.forEach { (docId, rate) ->
                if (docId.isNotBlank() && rate in 1..50000) {
                    val ref = db.collection("products").document(docId)
                    batch.update(
                        ref,
                        mapOf(
                            "ratePerKg" to rate.toLong(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "products/bulk_rates")
            Result.failure(e)
        }
    }

    suspend fun updateProductAvailability(docId: String, available: Boolean): Result<Unit> {
        val path = "products/$docId"
        return try {
            requireUserId()
            db.collection("products").document(docId).update(
                mapOf(
                    "available" to available,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(docId: String): Result<Unit> {
        val path = "products/$docId"
        return try {
            requireUserId()
            db.collection("products").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Shop & UPI Settings ---
    suspend fun saveShopSettings(settings: CloudShopSettings): Result<Unit> {
        val path = "shop_settings/default"
        return try {
            requireUserId()
            val payload = mapOf(
                "businessName" to settings.businessName.trim().ifBlank { "KADRI CHICKEN SUPPLIER" }.take(80),
                "tagline" to settings.tagline.trim().take(120),
                "ownerPhone" to settings.ownerPhone.trim().take(25),
                "upiId" to settings.upiId.trim().ifBlank { "kadrichicken@upi" }.take(100),
                "upiAccountName" to settings.upiAccountName.trim().ifBlank { "Kadri Chicken Supplier" }.take(80),
                "upiNote" to settings.upiNote.trim().take(250),
                "deliveryWindow" to settings.deliveryWindow.trim().ifBlank { "1:00 PM – 5:00 PM" }.take(60),
                "serviceArea" to settings.serviceArea.trim().ifBlank { "All Over Ahmedabad" }.take(80),
                "freeDeliveryAbove" to settings.freeDeliveryAbove.coerceIn(0L, 100000L),
                "deliveryCharge" to settings.deliveryCharge.coerceIn(0L, 5000L),
                "dailyRateNotice" to settings.dailyRateNotice.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("shop_settings").document("default").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Orders ---
    suspend fun createOrder(order: CloudOrder): Result<CloudOrder> {
        var path = "orders/new"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("orders").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "orderCode" to order.orderCode.take(30),
                "customerName" to order.customerName.trim().take(80),
                "customerPhone" to order.customerPhone.filter { it.isDigit() }.take(15),
                "area" to order.area.trim().ifBlank { "Ahmedabad" }.take(80),
                "address" to order.address.trim().take(300),
                "deliverySlot" to order.deliverySlot.take(60),
                "paymentMethod" to if (order.paymentMethod == "UPI") "UPI" else "COD",
                "paymentStatus" to if (order.paymentStatus == "Verify Pending") "Verify Pending" else "Pending",
                "upiRef" to order.upiRef.trim().take(60),
                "itemsSummary" to order.itemsSummary.take(4000),
                "totalWeightGrams" to order.totalWeightGrams.coerceIn(50L, 500000L),
                "subtotal" to order.subtotal.coerceIn(0L, 1000000L),
                "deliveryFee" to order.deliveryFee.coerceIn(0L, 50000L),
                "totalAmount" to order.totalAmount.coerceIn(0L, 1050000L),
                "status" to OrderStatus.PENDING.code,
                "adminNotes" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(order.copy(docId = docRef.id, userId = uid, status = OrderStatus.PENDING.code))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatus(docId: String, status: OrderStatus): Result<Unit> {
        val path = "orders/$docId"
        return try {
            requireUserId()
            db.collection("orders").document(docId).update(
                mapOf(
                    "status" to status.code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOrderPaymentStatus(docId: String, paymentStatus: String): Result<Unit> {
        val path = "orders/$docId"
        val valid = if (paymentStatus in listOf("Pending", "Verify Pending", "Paid")) paymentStatus else "Pending"
        return try {
            requireUserId()
            db.collection("orders").document(docId).update(
                mapOf(
                    "paymentStatus" to valid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOrderAdminNotes(docId: String, notes: String): Result<Unit> {
        val path = "orders/$docId"
        return try {
            requireUserId()
            db.collection("orders").document(docId).update(
                mapOf(
                    "adminNotes" to notes.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteOrder(docId: String): Result<Unit> {
        val path = "orders/$docId"
        return try {
            requireUserId()
            db.collection("orders").document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
