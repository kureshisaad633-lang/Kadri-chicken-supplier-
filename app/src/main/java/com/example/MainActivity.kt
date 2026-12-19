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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.local.KadriDatabase
import com.example.data.local.KadriRepository
import com.example.data.model.OrderStatus
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.CartCheckoutScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.theme.KadriChickenTheme
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.KadriViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KadriChickenTheme {
                val vm: KadriViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val db = KadriDatabase.getDatabase(app)
                            KadriViewModel(KadriRepository(db.kadriDao()))
                        }
                    }
                )
                KadriChickenApp(viewModel = vm)
            }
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
    val products by viewModel.products.collectAsStateWithLifecycle()
    val cartItems by viewModel.cartItems.collectAsStateWithLifecycle()
    val orders by viewModel.orders.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selectedDestination by viewModel.selectedDestination.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedArea by viewModel.selectedArea.collectAsStateWithLifecycle()
    val lastPlacedOrder by viewModel.lastPlacedOrder.collectAsStateWithLifecycle()
    val adminUnlocked by viewModel.adminUnlocked.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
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
                                AppDestination.ADMIN -> pendingOrderCount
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
                                AppDestination.ADMIN -> pendingOrderCount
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

                        AppDestination.ADMIN -> AdminScreen(
                            products = products,
                            orders = orders,
                            settings = settings,
                            adminUnlocked = adminUnlocked,
                            onUnlock = viewModel::unlockAdmin,
                            onLock = viewModel::lockAdmin,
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
                            modifier = contentModifier
                        )
                    }
                }
            }
        }
    }
}
