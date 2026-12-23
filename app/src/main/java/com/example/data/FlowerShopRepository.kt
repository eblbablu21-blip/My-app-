package com.example.data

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

class FlowerShopRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")
    }

    suspend fun checkAdminAccess(uid: String, email: String?, isEmailVerified: Boolean): Boolean {
        if (uid.isBlank()) return false
        if (email == BOOTSTRAP_ADMIN_EMAIL && isEmailVerified) return true
        val path = "admins/$uid"
        return try {
            db.collection("admins").document(uid).get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            false
        }
    }

    fun observeProducts(): Flow<List<Product>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("products")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Product::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<Product> { it.featured }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, "products")
                    throw error
                }
        )
    }

    fun observeCart(userId: String): Flow<List<CartItem>> = flow {
        val path = "users/$userId/cart"
        emitAll(
            db.collection("users").document(userId).collection("cart")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CartItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(userId, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeMyOrders(userId: String): Flow<List<Order>> = flow {
        emitAll(
            db.collection("orders")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Order::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(userId, error, OperationType.LIST, "orders")
                    throw error
                }
        )
    }

    fun observeAllOrders(adminUid: String): Flow<List<Order>> = flow {
        emitAll(
            db.collection("orders")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Order::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(adminUid, error, OperationType.LIST, "orders")
                    throw error
                }
        )
    }

    suspend fun getUserProfile(userId: String): UserProfile? {
        val path = "users/$userId"
        return try {
            db.collection("users").document(userId).get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            null
        }
    }

    suspend fun saveUserProfile(
        displayName: String,
        email: String,
        phone: String,
        streetAddress: String,
        apartment: String,
        city: String,
        postalCode: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val existing = ref.get().await()
            val safeName = displayName.trim().ifBlank { "Petal Guest" }.take(100)
            val safeEmail = email.trim().ifBlank { "guest@petalatelier.app" }.take(150)

            val payload = mutableMapOf<String, Any?>(
                "displayName" to safeName,
                "email" to safeEmail,
                "phone" to phone.trim().take(30).ifBlank { null },
                "streetAddress" to streetAddress.trim().take(200).ifBlank { null },
                "apartment" to apartment.trim().take(100).ifBlank { null },
                "city" to city.trim().take(100).ifBlank { null },
                "postalCode" to postalCode.trim().take(20).ifBlank { null },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                val cleanUpdate = payload.filterValues { it != null }.mapValues { it.value!! }
                ref.update(cleanUpdate).await()
            } else {
                payload["userId"] = uid
                payload["createdAt"] = FieldValue.serverTimestamp()
                val cleanCreate = payload.filterValues { it != null }.mapValues { it.value!! }
                ref.set(cleanCreate).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addToCart(
        productId: String,
        title: String,
        category: String,
        unitPriceCents: Long,
        quantity: Long,
        imageKey: String,
        imageUrl: String = "",
        customDetails: String = "",
        giftNote: String = ""
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cart"
        return try {
            val uid = requireUserId()
            require(title.isNotBlank()) { "Product title is required." }
            require(unitPriceCents in 100L..10_000_000L) { "Price is out of supported range." }
            require(quantity in 1L..50L) { "Quantity must be between 1 and 50." }

            val cartCol = db.collection("users").document(uid).collection("cart")
            // Merge identical non-custom items with no gift note by incrementing quantity
            val existingSame = if (productId != "custom" && giftNote.isBlank()) {
                cartCol.whereEqualTo("productId", productId).get().await()
                    .documents.firstOrNull { (it.getString("giftNote") ?: "").isBlank() }
            } else {
                null
            }

            if (existingSame != null) {
                docPath = existingSame.reference.path
                val currentQty = (existingSame.getLong("quantity") ?: 1L)
                val nextQty = (currentQty + quantity).coerceAtMost(50L)
                existingSame.reference.update(
                    mapOf(
                        "quantity" to nextQty,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = cartCol.document()
                docPath = docRef.path
                val payload = mutableMapOf<String, Any?>(
                    "productId" to productId.take(128).ifBlank { "custom" },
                    "title" to title.trim().take(120),
                    "category" to category,
                    "unitPriceCents" to unitPriceCents,
                    "quantity" to quantity,
                    "imageKey" to imageKey.ifBlank { ImagePresets.BOUQUET_HERO }.take(80),
                    "imageUrl" to imageUrl.trim().take(500).ifBlank { null },
                    "customDetails" to customDetails.trim().take(400).ifBlank { null },
                    "giftNote" to giftNote.trim().take(250).ifBlank { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCartQuantity(cartItemId: String, newQuantity: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cart/$cartItemId"
        return try {
            val uid = requireUserId()
            require(cartItemId.isNotBlank()) { "Cart item ID is missing." }
            val docRef = db.collection("users").document(uid).collection("cart").document(cartItemId)
            docPath = docRef.path
            if (newQuantity <= 0L) {
                docRef.delete().await()
            } else {
                val clamped = newQuantity.coerceAtMost(50L)
                docRef.update(
                    mapOf(
                        "quantity" to clamped,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeCartItem(cartItemId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cart/$cartItemId"
        return try {
            val uid = requireUserId()
            require(cartItemId.isNotBlank()) { "Cart item ID is missing." }
            val docRef = db.collection("users").document(uid).collection("cart").document(cartItemId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun placeOrder(
        cartItems: List<CartItem>,
        customerEmail: String,
        recipientName: String,
        phone: String,
        streetAddress: String,
        apartment: String,
        city: String,
        postalCode: String,
        deliveryDateLabel: String,
        deliveryNotes: String,
        paymentMethod: PaymentMethod
    ): Result<String> {
        var docPath = "orders"
        return try {
            val uid = requireUserId()
            require(cartItems.isNotEmpty()) { "Your cart is empty." }
            require(cartItems.size <= 25) { "Maximum 25 distinct items per order." }
            require(recipientName.trim().length >= 2) { "Please enter the recipient's name." }
            require(phone.trim().length >= 6) { "Please enter a valid contact phone number." }
            require(streetAddress.trim().length >= 4) { "Please enter a full street address." }
            require(city.trim().length >= 2) { "Please enter a delivery city." }
            require(postalCode.trim().length >= 3) { "Please enter a valid postal code." }

            val subtotal = cartItems.sumOf { it.lineTotalCents }
            val deliveryFee = if (subtotal >= FREE_DELIVERY_THRESHOLD_CENTS) 0L else STANDARD_DELIVERY_FEE_CENTS
            val total = subtotal + deliveryFee
            val itemCount = cartItems.sumOf { it.quantity }

            val orderItems = cartItems.map { item ->
                OrderItem(
                    title = item.title,
                    category = item.category,
                    quantity = item.quantity,
                    unitPriceCents = item.unitPriceCents,
                    imageKey = item.imageKey,
                    customDetails = item.customDetails,
                    giftNote = item.giftNote
                ).toMap()
            }

            val orderRef = db.collection("orders").document()
            docPath = orderRef.path

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "customerEmail" to customerEmail.trim().ifBlank { "customer@petalatelier.app" }.take(150),
                "recipientName" to recipientName.trim().take(100),
                "phone" to phone.trim().take(30),
                "streetAddress" to streetAddress.trim().take(200),
                "apartment" to apartment.trim().take(100).ifBlank { null },
                "city" to city.trim().take(100),
                "postalCode" to postalCode.trim().take(20),
                "deliveryDateLabel" to deliveryDateLabel.trim().take(60),
                "deliveryNotes" to deliveryNotes.trim().take(300).ifBlank { null },
                "paymentMethod" to paymentMethod.name,
                "status" to OrderStatus.PENDING.name,
                "subtotalCents" to subtotal,
                "deliveryFeeCents" to deliveryFee,
                "totalCents" to total,
                "itemCount" to itemCount,
                "items" to orderItems,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value!! }

            val batch = db.batch()
            batch.set(orderRef, payload)
            cartItems.forEach { cartItem ->
                if (cartItem.id.isNotBlank()) {
                    val cartRef = db.collection("users").document(uid)
                        .collection("cart").document(cartItem.id)
                    batch.delete(cartRef)
                }
            }
            batch.commit().await()

            // Save delivery address for next checkout without blocking confirmation
            saveUserProfile(
                displayName = auth.currentUser?.displayName ?: recipientName,
                email = customerEmail,
                phone = phone,
                streetAddress = streetAddress,
                apartment = apartment,
                city = city,
                postalCode = postalCode
            )

            Result.success(orderRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelMyOrder(orderId: String): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            db.collection("orders").document(orderId).update(
                mapOf(
                    "status" to OrderStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatus(orderId: String, newStatus: OrderStatus): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            db.collection("orders").document(orderId).update(
                mapOf(
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveProduct(
        productId: String?,
        title: String,
        description: String,
        category: ProductCategory,
        priceCents: Long,
        imageKey: String,
        imageUrl: String,
        available: Boolean,
        featured: Boolean,
        stemCount: Long
    ): Result<Unit> {
        var docPath = "products"
        return try {
            requireUserId()
            require(title.trim().length in 2..80) { "Product name must be 2–80 characters." }
            require(description.trim().length in 1..500) { "Description must be 1–500 characters." }
            require(priceCents in 100L..10_000_000L) { "Price must be at least $1.00." }
            require(stemCount in 0L..200L) { "Stem count must be between 0 and 200." }

            val cleanImageUrl = imageUrl.trim().take(500)
            if (cleanImageUrl.isNotBlank()) {
                require(cleanImageUrl.startsWith("https://")) {
                    "Image URL must start with https://"
                }
            }

            if (productId.isNullOrBlank()) {
                val docRef = db.collection("products").document()
                docPath = docRef.path
                val payload = mutableMapOf<String, Any?>(
                    "title" to title.trim(),
                    "description" to description.trim(),
                    "category" to category.name,
                    "priceCents" to priceCents,
                    "imageKey" to imageKey.ifBlank { ImagePresets.BOUQUET_HERO },
                    "imageUrl" to cleanImageUrl.ifBlank { null },
                    "available" to available,
                    "featured" to featured,
                    "stemCount" to stemCount,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.set(payload).await()
            } else {
                val docRef = db.collection("products").document(productId)
                docPath = docRef.path
                val payload = mutableMapOf<String, Any?>(
                    "title" to title.trim(),
                    "description" to description.trim(),
                    "category" to category.name,
                    "priceCents" to priceCents,
                    "imageKey" to imageKey.ifBlank { ImagePresets.BOUQUET_HERO },
                    "available" to available,
                    "featured" to featured,
                    "stemCount" to stemCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanImageUrl.isNotBlank()) {
                    payload["imageUrl"] = cleanImageUrl
                } else {
                    payload["imageUrl"] = FieldValue.delete()
                }
                docRef.update(payload.mapValues { it.value!! }).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        val docPath = "products/$productId"
        return try {
            requireUserId()
            require(productId.isNotBlank()) { "Product ID is required." }
            db.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun seedStarterCatalog(): Result<Int> {
        return try {
            requireUserId()
            val batch = db.batch()
            StarterCatalog.items.forEach { item ->
                val ref = db.collection("products").document(item.docId)
                batch.set(
                    ref,
                    mapOf(
                        "title" to item.title,
                        "description" to item.description,
                        "category" to item.category.name,
                        "priceCents" to item.priceCents,
                        "imageKey" to item.imageKey,
                        "available" to true,
                        "featured" to item.featured,
                        "stemCount" to item.stemCount,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(StarterCatalog.items.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "products")
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        uid: String,
        error: Throwable,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
