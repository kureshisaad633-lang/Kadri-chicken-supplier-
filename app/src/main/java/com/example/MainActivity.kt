package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.cloud.KadriFirestoreRepository
import com.example.data.cloud.OWNER_ADMIN_EMAIL
import com.example.data.local.KadriDatabase
import com.example.data.local.KadriRepository
import com.example.data.model.OrderStatus
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.CartCheckoutScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.theme.KadriChickenTheme
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.CloudUiState
import com.example.ui.viewmodel.KadriViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KadriChickenTheme {
                KadriAppRoot()
            }
        }
    }
}

@Composable
private fun KadriAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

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
        val uid = user.uid
        val email = user.email.orEmpty()
        val isAdmin = user.isEmailVerified && email.equals(OWNER_ADMIN_EMAIL, ignoreCase = true)
        key(uid) {
            val vm: KadriViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        val firestore = FirebaseFirestore.getInstance(dbId)
                        val roomDb = KadriDatabase.getDatabase(app)
                        KadriViewModel(
                            cloudRepository = KadriFirestoreRepository(firestore),
                            localCartRepository = KadriRepository(roomDb.kadriDao()),
                            currentUserId = uid,
                            currentUserEmail = email,
                            isAdmin = isAdmin
                        )
                    }
                }
            )
            KadriChickenApp(viewModel = vm)
        }
    }
}

private data class NavTabItem(
    val destination: AppDestination,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val navItems = listOf(
    NavTabItem(AppDestination.SHOP, Icons.Rounded.Storefront, Icons.Outlined.Storefront),
    NavTabItem(AppDestination.CART, Icons.Rounded.ShoppingCart, Icons.Outlined.ShoppingCart),
    NavTabItem(AppDestination.ORDERS, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    NavTabItem(AppDestination.ADMIN, Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
)

@Composable
private fun KadriChickenApp(viewModel: KadriViewModel) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val products by viewModel.products.collectAsStateWithLifecycle()
    val cartItems by viewModel.cartItems.collectAsStateWithLifecycle()
    val orders by viewModel.orders.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selectedDestination by viewModel.selectedDestination.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedArea by viewModel.selectedArea.collectAsStateWithLifecycle()
    val lastPlacedOrder by viewModel.lastPlacedOrder.collectAsStateWithLifecycle()

    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(productsState) {
        val err = productsState as? CloudUiState.Error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar("Catalog sync issue: ${err.message}")
    }

    LaunchedEffect(ordersState) {
        val err = ordersState as? CloudUiState.Error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar("Orders sync issue: ${err.message}")
    }

    if (selectedDestination != AppDestination.SHOP) {
        BackHandler {
            viewModel.navigateTo(AppDestination.SHOP)
        }
    }

    val cartCount = cartItems.size
    val cartSubtotal = cartItems.sumOf { it.lineTotal }
    val pendingOrderCount = orders.count { it.status == OrderStatus.PENDING.code }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navItems.forEach { item ->
                            val selected = selectedDestination == item.destination
                            val badgeCount = when (item.destination) {
                                AppDestination.CART -> cartCount
                                AppDestination.ADMIN -> if (viewModel.isAdmin) pendingOrderCount else 0
                                else -> 0
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(item.destination) },
                                modifier = Modifier.testTag("nav_${item.destination.name.lowercase()}"),
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) {
                                                Badge { Text(badgeCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.destination.label
                                        )
                                    }
                                },
                                label = { Text(item.destination.label) }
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
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        navItems.forEach { item ->
                            val selected = selectedDestination == item.destination
                            val badgeCount = when (item.destination) {
                                AppDestination.CART -> cartCount
                                AppDestination.ADMIN -> if (viewModel.isAdmin) pendingOrderCount else 0
                                else -> 0
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.navigateTo(item.destination) },
                                modifier = Modifier.testTag("rail_${item.destination.name.lowercase()}"),
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (badgeCount > 0) {
                                                Badge { Text(badgeCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.destination.label
                                        )
                                    }
                                },
                                label = { Text(item.destination.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)

                    when (selectedDestination) {
                        AppDestination.SHOP -> HomeScreen(
                            products = products,
                            settings = settings,
                            selectedCategory = selectedCategory,
                            searchQuery = searchQuery,
                            selectedArea = selectedArea,
                            cartCount = cartCount,
                            cartSubtotal = cartSubtotal,
                            onCategorySelected = viewModel::selectCategory,
                            onSearchQueryChange = viewModel::updateSearchQuery,
                            onAreaSelected = viewModel::updateSelectedArea,
                            onAddProductToCart = viewModel::addProductToCart,
                            onAddCustomOrder = viewModel::addCustomOrderToCart,
                            onOpenCart = { viewModel.navigateTo(AppDestination.CART) },
                            modifier = contentModifier
                        )

                        AppDestination.CART -> CartCheckoutScreen(
                            cartItems = cartItems,
                            settings = settings,
                            selectedArea = selectedArea,
                            lastPlacedOrder = lastPlacedOrder,
                            onAreaSelected = viewModel::updateSelectedArea,
                            onUpdateItemWeight = viewModel::updateCartItemWeight,
                            onRemoveItem = viewModel::removeCartItem,
                            onClearCart = viewModel::clearCart,
                            onPlaceOrder = viewModel::placeOrder,
                            onBrowseShop = {
                                viewModel.dismissOrderReceipt()
                                viewModel.navigateTo(AppDestination.SHOP)
                            },
                            onViewOrders = {
                                viewModel.dismissOrderReceipt()
                                viewModel.navigateTo(AppDestination.ORDERS)
                            },
                            onShowMessage = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            modifier = contentModifier
                        )

                        AppDestination.ORDERS -> OrdersScreen(
                            orders = orders,
                            settings = settings,
                            onBrowseShop = { viewModel.navigateTo(AppDestination.SHOP) },
                            modifier = contentModifier
                        )

                        AppDestination.ADMIN -> {
                            if (viewModel.isAdmin) {
                                AdminScreen(
                                    products = products,
                                    orders = orders,
                                    settings = settings,
                                    adminUnlocked = true,
                                    onUnlock = { true },
                                    onLock = {
                                        signOutUser(credentialManager, scope)
                                    },
                                    onSaveBulkRates = viewModel::saveAllRates,
                                    onSaveSingleRate = viewModel::saveSingleRate,
                                    onToggleAvailability = viewModel::toggleProductAvailability,
                                    onSaveProduct = viewModel::saveProduct,
                                    onDeleteProduct = viewModel::deleteProduct,
                                    onUpdateOrderStatus = viewModel::updateOrderStatus,
                                    onToggleOrderPayment = viewModel::toggleOrderPaymentStatus,
                                    onSaveOrderNotes = viewModel::updateOrderAdminNotes,
                                    onDeleteOrder = viewModel::deleteOrder,
                                    onSaveSettings = viewModel::saveShopSettings,
                                    onInitializeCatalog = viewModel::initializeStoreCatalog,
                                    modifier = contentModifier
                                )
                            } else {
                                CustomerAccountPanel(
                                    email = viewModel.currentUserEmail,
                                    onSignOut = { signOutUser(credentialManager, scope) },
                                    modifier = contentModifier
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerAccountPanel(
    email: String,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudDone,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(44.dp)
                )
                Text("Connected Online", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Signed in as $email",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Admin controls are restricted to the shop owner account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }
    }
}
