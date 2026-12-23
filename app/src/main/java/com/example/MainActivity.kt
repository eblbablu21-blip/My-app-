package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.FlowerShopRepository
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CartScreen
import com.example.ui.screens.CustomBouquetScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ShopScreen
import com.example.ui.theme.PetalAtelierTheme
import com.example.viewmodel.ShopViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    SHOP("Shop", Icons.Rounded.LocalFlorist, Icons.Outlined.LocalFlorist, "nav_shop"),
    CUSTOM("Custom", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_custom"),
    CART("Bag", Icons.Rounded.ShoppingBag, Icons.Outlined.ShoppingBag, "nav_cart"),
    ORDERS("Orders", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_orders"),
    ADMIN("Admin", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_admin")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PetalAtelierTheme {
                PetalAtelierRoot()
            }
        }
    }
}

@Composable
private fun PetalAtelierRoot() {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedShopApp(user = user)
        }
    }
}

@Composable
private fun AuthenticatedShopApp(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: ShopViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ShopViewModel(
                    repository = FlowerShopRepository(db),
                    currentUserId = user.uid,
                    userEmail = user.email ?: "",
                    userDisplayName = user.displayName ?: "",
                    isEmailVerified = user.isEmailVerified
                )
            }
        }
    )

    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val cartState by viewModel.cartState.collectAsStateWithLifecycle()
    val myOrdersState by viewModel.myOrdersState.collectAsStateWithLifecycle()
    val adminOrdersState by viewModel.adminOrdersState.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val customState by viewModel.customBouquet.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val lastOrderId by viewModel.lastOrderId.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppTab.SHOP) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (currentTab != AppTab.SHOP) {
        BackHandler { currentTab = AppTab.SHOP }
    }

    val cartBadgeCount = (cartState as? UiState.Success)?.data?.sumOf { it.quantity }?.toInt() ?: 0
    val visibleTabs = remember(isAdmin) {
        if (isAdmin) AppTab.entries else AppTab.entries.filter { it != AppTab.ADMIN }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        visibleTabs.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        cartCount = cartBadgeCount
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        visibleTabs.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        cartCount = cartBadgeCount
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("${tab.testTag}_rail")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        AppTab.SHOP -> ShopScreen(
                            productsState = productsState,
                            selectedCategory = selectedCategory,
                            searchQuery = searchQuery,
                            isAdmin = isAdmin,
                            isSubmitting = isSubmitting,
                            userDisplayName = viewModel.userDisplayName,
                            onSelectCategory = viewModel::selectCategory,
                            onSearchChange = viewModel::updateSearchQuery,
                            onQuickAdd = { viewModel.addProductToCart(it) },
                            onAddWithNote = { p, qty, note -> viewModel.addProductToCart(p, qty, note) },
                            onNavigateToCustom = { currentTab = AppTab.CUSTOM },
                            onSeedCatalog = viewModel::adminSeedCatalog
                        )
                        AppTab.CUSTOM -> CustomBouquetScreen(
                            state = customState,
                            isSubmitting = isSubmitting,
                            onSelectStyle = viewModel::updateCustomStyle,
                            onSelectSize = viewModel::updateCustomSize,
                            onToggleFlower = viewModel::toggleCustomFlower,
                            onToggleGreenery = viewModel::toggleCustomGreenery,
                            onSelectWrapping = viewModel::updateCustomWrapping,
                            onGiftNoteChange = viewModel::updateCustomGiftNote,
                            onAddToCart = viewModel::addCustomBouquetToCart
                        )
                        AppTab.CART -> CartScreen(
                            cartState = cartState,
                            userProfile = userProfile,
                            userDisplayName = viewModel.userDisplayName,
                            isSubmitting = isSubmitting,
                            lastOrderId = lastOrderId,
                            subtotalCentsFor = viewModel::cartSubtotalCents,
                            deliveryFeeCentsFor = viewModel::deliveryFeeCents,
                            onUpdateQuantity = viewModel::updateCartItemQuantity,
                            onRemoveItem = viewModel::removeCartItem,
                            onPlaceOrder = { items, name, phone, street, apt, city, postal, dateLabel, notes, payment ->
                                viewModel.placeOrder(
                                    cartItems = items,
                                    recipientName = name,
                                    phone = phone,
                                    streetAddress = street,
                                    apartment = apt,
                                    city = city,
                                    postalCode = postal,
                                    deliveryDateLabel = dateLabel,
                                    deliveryNotes = notes,
                                    paymentMethod = payment,
                                    onComplete = {}
                                )
                            },
                            onDismissConfirmation = viewModel::clearLastOrderConfirmation,
                            onNavigateToShop = { currentTab = AppTab.SHOP },
                            onNavigateToOrders = { currentTab = AppTab.ORDERS }
                        )
                        AppTab.ORDERS -> OrdersScreen(
                            ordersState = myOrdersState,
                            userDisplayName = viewModel.userDisplayName,
                            userEmail = viewModel.userEmail,
                            isAdmin = isAdmin,
                            onCancelOrder = viewModel::cancelMyOrder,
                            onSignOut = {
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            },
                            onNavigateToShop = { currentTab = AppTab.SHOP }
                        )
                        AppTab.ADMIN -> if (isAdmin) {
                            AdminScreen(
                                productsState = productsState,
                                ordersState = adminOrdersState,
                                isSubmitting = isSubmitting,
                                onSaveProduct = viewModel::adminSaveProduct,
                                onDeleteProduct = viewModel::adminDeleteProduct,
                                onSeedCatalog = viewModel::adminSeedCatalog,
                                onUpdateOrderStatus = viewModel::adminUpdateOrderStatus
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: AppTab,
    selected: Boolean,
    cartCount: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == AppTab.CART && cartCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ) {
                    Text(if (cartCount > 99) "99+" else cartCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tab.label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = tab.label)
    }
}
