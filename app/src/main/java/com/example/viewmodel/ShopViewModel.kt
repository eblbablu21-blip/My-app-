package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CartItem
import com.example.data.CustomBuilderCatalog
import com.example.data.FREE_DELIVERY_THRESHOLD_CENTS
import com.example.data.FlowerShopRepository
import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.PaymentMethod
import com.example.data.Product
import com.example.data.ProductCategory
import com.example.data.STANDARD_DELIVERY_FEE_CENTS
import com.example.data.UserProfile
import com.example.data.formatPrice
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class CustomBouquetState(
    val selectedStyleId: String = "hand_tied",
    val selectedSizeId: String = "classic",
    val selectedFlowerIds: Set<String> = setOf("blush_rose", "ivory_peony"),
    val selectedGreeneryIds: Set<String> = setOf("eucalyptus"),
    val selectedWrappingId: String = "alabaster_linen",
    val giftNote: String = ""
) {
    val estimatedPriceCents: Long
        get() {
            val stylePrice = CustomBuilderCatalog.styles.firstOrNull { it.id == selectedStyleId }?.priceDeltaCents ?: 0L
            val sizePrice = CustomBuilderCatalog.sizes.firstOrNull { it.id == selectedSizeId }?.priceDeltaCents ?: 0L
            val flowerPrice = CustomBuilderCatalog.flowers
                .filter { it.id in selectedFlowerIds }
                .sumOf { it.priceDeltaCents }
            val greeneryPrice = CustomBuilderCatalog.greenery
                .filter { it.id in selectedGreeneryIds }
                .sumOf { it.priceDeltaCents }
            val wrapPrice = CustomBuilderCatalog.wrappings.firstOrNull { it.id == selectedWrappingId }?.priceDeltaCents ?: 0L
            return (stylePrice + sizePrice + flowerPrice + greeneryPrice + wrapPrice).coerceAtLeast(1500L)
        }

    val title: String
        get() {
            val size = CustomBuilderCatalog.sizes.firstOrNull { it.id == selectedSizeId }?.label ?: "Custom"
            val style = CustomBuilderCatalog.styles.firstOrNull { it.id == selectedStyleId }?.label ?: "Bouquet"
            return "Custom $size $style"
        }

    val summary: String
        get() {
            val flowerLabels = CustomBuilderCatalog.flowers
                .filter { it.id in selectedFlowerIds }
                .joinToString(", ") { it.label }
            val greenLabels = CustomBuilderCatalog.greenery
                .filter { it.id in selectedGreeneryIds }
                .joinToString(", ") { it.label }
            val wrap = CustomBuilderCatalog.wrappings.firstOrNull { it.id == selectedWrappingId }?.label ?: "Linen"
            val parts = listOfNotNull(
                flowerLabels.takeIf { it.isNotBlank() },
                greenLabels.takeIf { it.isNotBlank() },
                "Wrap: $wrap"
            )
            return parts.joinToString(" • ").take(400)
        }

    val imageKey: String
        get() = CustomBuilderCatalog.imageKeyForStyle(selectedStyleId)
}

@OptIn(ExperimentalCoroutinesApi::class)
class ShopViewModel(
    private val repository: FlowerShopRepository,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String,
    private val isEmailVerified: Boolean
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _userProfile = MutableStateFlow<UserProfile?>(null)
    val userProfile: StateFlow<UserProfile?> = _userProfile.asStateFlow()

    private val _selectedCategory = MutableStateFlow<ProductCategory?>(null)
    val selectedCategory: StateFlow<ProductCategory?> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _customBouquet = MutableStateFlow(CustomBouquetState())
    val customBouquet: StateFlow<CustomBouquetState> = _customBouquet.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _lastOrderId = MutableStateFlow<String?>(null)
    val lastOrderId: StateFlow<String?> = _lastOrderId.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    val productsState: StateFlow<UiState<List<Product>>> = repository.observeProducts()
        .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
        .catch { error -> emitStreamError("products", error) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val cartState: StateFlow<UiState<List<CartItem>>> = repository.observeCart(currentUserId)
        .map<List<CartItem>, UiState<List<CartItem>>> { UiState.Success(it) }
        .catch { error -> emitStreamError("cart", error) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val myOrdersState: StateFlow<UiState<List<Order>>> = repository.observeMyOrders(currentUserId)
        .map<List<Order>, UiState<List<Order>>> { UiState.Success(it) }
        .catch { error -> emitStreamError("my orders", error) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val adminOrdersState: StateFlow<UiState<List<Order>>> = _isAdmin
        .flatMapLatest { admin ->
            if (!admin) {
                flowOf<UiState<List<Order>>>(UiState.Success(emptyList()))
            } else {
                repository.observeAllOrders(currentUserId)
                    .map<List<Order>, UiState<List<Order>>> { UiState.Success(it) }
                    .catch { error -> emitStreamError("admin orders", error) }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            val adminGranted = repository.checkAdminAccess(currentUserId, userEmail, isEmailVerified)
            _isAdmin.value = adminGranted
        }
        viewModelScope.launch {
            _userProfile.value = repository.getUserProfile(currentUserId)
        }
    }

    fun selectCategory(category: ProductCategory?) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearLastOrderConfirmation() {
        _lastOrderId.value = null
    }

    fun cartSubtotalCents(items: List<CartItem>): Long = items.sumOf { it.lineTotalCents }

    fun deliveryFeeCents(subtotalCents: Long): Long =
        if (subtotalCents == 0L || subtotalCents >= FREE_DELIVERY_THRESHOLD_CENTS) 0L
        else STANDARD_DELIVERY_FEE_CENTS

    fun addProductToCart(product: Product, quantity: Long = 1L, giftNote: String = "") {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.addToCart(
                productId = product.id,
                title = product.title,
                category = product.category,
                unitPriceCents = product.priceCents,
                quantity = quantity,
                imageKey = product.imageKey,
                imageUrl = product.imageUrl,
                giftNote = giftNote
            )
            _isSubmitting.value = false
            result.fold(
                onSuccess = { _snackbarMessages.tryEmit("Added ${product.title} to cart") },
                onFailure = { _snackbarMessages.tryEmit(it.message ?: "Could not add item to cart") }
            )
        }
    }

    fun updateCustomStyle(styleId: String) {
        _customBouquet.update { it.copy(selectedStyleId = styleId) }
    }

    fun updateCustomSize(sizeId: String) {
        _customBouquet.update { it.copy(selectedSizeId = sizeId) }
    }

    fun toggleCustomFlower(flowerId: String) {
        _customBouquet.update { state ->
            val updated = state.selectedFlowerIds.toMutableSet()
            if (flowerId in updated) {
                if (updated.size > 1) updated.remove(flowerId)
            } else {
                updated.add(flowerId)
            }
            state.copy(selectedFlowerIds = updated)
        }
    }

    fun toggleCustomGreenery(greeneryId: String) {
        _customBouquet.update { state ->
            val updated = state.selectedGreeneryIds.toMutableSet()
            if (greeneryId in updated) updated.remove(greeneryId) else updated.add(greeneryId)
            state.copy(selectedGreeneryIds = updated)
        }
    }

    fun updateCustomWrapping(wrappingId: String) {
        _customBouquet.update { it.copy(selectedWrappingId = wrappingId) }
    }

    fun updateCustomGiftNote(note: String) {
        _customBouquet.update { it.copy(giftNote = note.take(200)) }
    }

    fun addCustomBouquetToCart() {
        val state = _customBouquet.value
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.addToCart(
                productId = "custom",
                title = state.title,
                category = "CUSTOM",
                unitPriceCents = state.estimatedPriceCents,
                quantity = 1L,
                imageKey = state.imageKey,
                customDetails = state.summary,
                giftNote = state.giftNote
            )
            _isSubmitting.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessages.tryEmit("Added custom creation (${formatPrice(state.estimatedPriceCents)}) to cart")
                    _customBouquet.update { it.copy(giftNote = "") }
                },
                onFailure = { _snackbarMessages.tryEmit(it.message ?: "Could not add custom bouquet") }
            )
        }
    }

    fun updateCartItemQuantity(cartItemId: String, newQty: Long) {
        viewModelScope.launch {
            val result = repository.updateCartQuantity(cartItemId, newQty)
            result.onFailure {
                _snackbarMessages.tryEmit(it.message ?: "Could not update quantity")
            }
        }
    }

    fun removeCartItem(cartItemId: String) {
        viewModelScope.launch {
            val result = repository.removeCartItem(cartItemId)
            result.fold(
                onSuccess = { _snackbarMessages.tryEmit("Removed item from cart") },
                onFailure = { _snackbarMessages.tryEmit(it.message ?: "Could not remove item") }
            )
        }
    }

    fun placeOrder(
        cartItems: List<CartItem>,
        recipientName: String,
        phone: String,
        streetAddress: String,
        apartment: String,
        city: String,
        postalCode: String,
        deliveryDateLabel: String,
        deliveryNotes: String,
        paymentMethod: PaymentMethod,
        onComplete: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.placeOrder(
                cartItems = cartItems,
                customerEmail = userEmail,
                recipientName = recipientName,
                phone = phone,
                streetAddress = streetAddress,
                apartment = apartment,
                city = city,
                postalCode = postalCode,
                deliveryDateLabel = deliveryDateLabel,
                deliveryNotes = deliveryNotes,
                paymentMethod = paymentMethod
            )
            _isSubmitting.value = false
            result.fold(
                onSuccess = { orderId ->
                    _lastOrderId.value = orderId
                    _userProfile.value = repository.getUserProfile(currentUserId)
                    _snackbarMessages.tryEmit("Order placed successfully!")
                    onComplete(orderId)
                },
                onFailure = {
                    _snackbarMessages.tryEmit(it.message ?: "Unable to place order. Please check your details.")
                }
            )
        }
    }

    fun cancelMyOrder(orderId: String) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.cancelMyOrder(orderId)
            _isSubmitting.value = false
            result.fold(
                onSuccess = { _snackbarMessages.tryEmit("Order cancelled") },
                onFailure = { _snackbarMessages.tryEmit(it.message ?: "Unable to cancel order") }
            )
        }
    }

    fun adminUpdateOrderStatus(orderId: String, newStatus: OrderStatus) {
        viewModelScope.launch {
            val result = repository.updateOrderStatus(orderId, newStatus)
            result.fold(
                onSuccess = { _snackbarMessages.tryEmit("Order marked ${newStatus.displayName}") },
                onFailure = { _snackbarMessages.tryEmit(it.message ?: "Could not update order status") }
            )
        }
    }

    fun adminSaveProduct(
        productId: String?,
        title: String,
        description: String,
        category: ProductCategory,
        priceCents: Long,
        imageKey: String,
        imageUrl: String,
        available: Boolean,
        featured: Boolean,
        stemCount: Long,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.saveProduct(
                productId = productId,
                title = title,
                description = description,
                category = category,
                priceCents = priceCents,
                imageKey = imageKey,
                imageUrl = imageUrl,
                available = available,
                featured = featured,
                stemCount = stemCount
            )
            _isSubmitting.value = false
            result.fold(
                onSuccess = {
                    val label = if (productId.isNullOrBlank()) "Product added" else "Product updated"
                    _snackbarMessages.tryEmit(label)
                    onSaved()
                },
                onFailure = {
                    _snackbarMessages.tryEmit(it.message ?: "Could not save product")
                }
            )
        }
    }

    fun adminDeleteProduct(productId: String) {
        viewModelScope.launch {
            val result = repository.deleteProduct(productId)
            result.fold(
                onSuccess = { _snackbarMessages.tryEmit("Product removed") },
                onFailure = { _snackbarMessages.tryEmit(it.message ?: "Could not delete product") }
            )
        }
    }

    fun adminSeedCatalog() {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.seedStarterCatalog()
            _isSubmitting.value = false
            result.fold(
                onSuccess = { count -> _snackbarMessages.tryEmit("Loaded $count curated floral products") },
                onFailure = { _snackbarMessages.tryEmit(it.message ?: "Could not seed catalog") }
            )
        }
    }

    private suspend fun <T> kotlinx.coroutines.flow.FlowCollector<UiState<T>>.emitStreamError(
        label: String,
        error: Throwable
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $label", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
    }

    private companion object {
        const val TAG = "ShopViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
