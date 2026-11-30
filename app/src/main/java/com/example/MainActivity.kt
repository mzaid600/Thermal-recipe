package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DesignServices
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.rounded.DesignServices
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Print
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.MainPosViewModel
import com.example.ui.components.PosTopHeader
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.PosCounterScreen
import com.example.ui.screens.PrinterManagerScreen
import com.example.ui.screens.ReceiptDesignerScreen
import com.example.ui.theme.ResitTermalTheme
import kotlinx.coroutines.launch

const val ROUTE_POS = "pos"
const val ROUTE_DESIGNER = "designer"
const val ROUTE_HISTORY = "history"
const val ROUTE_PRINTER = "printer"

private data class NavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val NAV_ITEMS = listOf(
    NavItem(
        route = ROUTE_POS,
        label = "Kaunter",
        selectedIcon = Icons.Rounded.PointOfSale,
        unselectedIcon = Icons.Outlined.PointOfSale,
        testTag = "nav_pos"
    ),
    NavItem(
        route = ROUTE_DESIGNER,
        label = "Reka Resit",
        selectedIcon = Icons.Rounded.DesignServices,
        unselectedIcon = Icons.Outlined.DesignServices,
        testTag = "nav_designer"
    ),
    NavItem(
        route = ROUTE_HISTORY,
        label = "Rekod",
        selectedIcon = Icons.Rounded.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_history"
    ),
    NavItem(
        route = ROUTE_PRINTER,
        label = "Pencetak",
        selectedIcon = Icons.Rounded.Print,
        unselectedIcon = Icons.Outlined.Print,
        testTag = "nav_printer"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ResitTermalTheme {
                ResitTermalApp()
            }
        }
    }
}

@Composable
fun ResitTermalApp(
    viewModel: MainPosViewModel = viewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_POS

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshBluetooth()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val cartState by viewModel.cartState.collectAsStateWithLifecycle()
    val quickItems by viewModel.quickItems.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val activeTemplate by viewModel.activeTemplate.collectAsStateWithLifecycle()
    val draftTemplate by viewModel.draftTemplate.collectAsStateWithLifecycle()
    val designerItems by viewModel.designerItems.collectAsStateWithLifecycle()
    val designerDiscount by viewModel.designerDiscount.collectAsStateWithLifecycle()
    val designerPaymentMethod by viewModel.designerPaymentMethod.collectAsStateWithLifecycle()
    val designerAmountPaid by viewModel.designerAmountPaid.collectAsStateWithLifecycle()
    val todayCount by viewModel.todayCount.collectAsStateWithLifecycle()
    val todayRevenue by viewModel.todayRevenue.collectAsStateWithLifecycle()
    val lastSavedPrinter by viewModel.lastSavedPrinter.collectAsStateWithLifecycle()

    val isBluetoothAvailable by viewModel.isBluetoothAvailable.collectAsStateWithLifecycle()
    val isBluetoothEnabled by viewModel.isBluetoothEnabled.collectAsStateWithLifecycle()
    val hasBluetoothPermissions by viewModel.hasBluetoothPermissions.collectAsStateWithLifecycle()
    val pairedDevices by viewModel.pairedDevices.collectAsStateWithLifecycle()
    val discoveredDevices by viewModel.discoveredDevices.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val headerTitle = when (currentRoute) {
        ROUTE_DESIGNER -> "Reka Bentuk Resit"
        ROUTE_HISTORY -> "Rekod Pembayaran"
        ROUTE_PRINTER -> "Pencetak Bluetooth"
        else -> "Kaunter ResitTermal"
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp
        val isExpandedWidth = maxWidth >= 840.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                PosTopHeader(
                    title = headerTitle,
                    subtitle = "Luar Talian • Tanpa Data Internet",
                    connectionState = connectionState,
                    onPrinterPillClick = { navigateTo(ROUTE_PRINTER) }
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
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
                if (useNavRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_POS
                    ) {
                        composable(ROUTE_POS) {
                            PosCounterScreen(
                                cartState = cartState,
                                quickItems = quickItems,
                                activeTemplate = activeTemplate,
                                connectionState = connectionState,
                                onAddQuickItem = viewModel::addQuickItemToCart,
                                onAddManualItem = viewModel::addManualItemToCart,
                                onCreateCatalogItem = viewModel::addQuickItem,
                                onDeleteCatalogItem = viewModel::deleteQuickItem,
                                onIncrementItem = viewModel::incrementCartItem,
                                onDecrementItem = viewModel::decrementCartItem,
                                onRemoveItem = viewModel::removeCartItem,
                                onClearCart = viewModel::clearCart,
                                onUpdateDiscount = viewModel::updateDiscount,
                                onUpdateCustomerName = viewModel::updateCustomerName,
                                onUpdateNotes = viewModel::updateNotes,
                                onUpdatePaymentMethod = viewModel::updatePaymentMethod,
                                onUpdateAmountPaid = viewModel::updateAmountPaidInput,
                                onBuildPayload = viewModel::buildCartPayload,
                                onCompleteTransaction = { shouldPrint ->
                                    viewModel.completeTransaction(shouldPrint)
                                },
                                onGoToPrinter = { navigateTo(ROUTE_PRINTER) },
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }

                        composable(ROUTE_DESIGNER) {
                            ReceiptDesignerScreen(
                                draftTemplate = draftTemplate,
                                templates = templates,
                                designerItems = designerItems,
                                designerDiscount = designerDiscount,
                                designerPaymentMethod = designerPaymentMethod,
                                designerAmountPaid = designerAmountPaid,
                                designerPayload = viewModel.buildDesignerPayload(),
                                hasCartItems = cartState.items.isNotEmpty(),
                                connectionState = connectionState,
                                isExpandedWidth = isExpandedWidth,
                                onUpdateTemplate = viewModel::updateDraftTemplate,
                                onSaveTemplate = viewModel::saveDraftTemplate,
                                onSaveAsNewTemplate = viewModel::saveAsNewTemplate,
                                onSelectTemplate = viewModel::selectTemplatePreset,
                                onDeleteTemplate = viewModel::deleteTemplate,
                                onAddDesignerItem = viewModel::addDesignerItem,
                                onRemoveDesignerItem = viewModel::removeDesignerItem,
                                onUpdateDesignerDiscount = viewModel::updateDesignerDiscount,
                                onUpdateDesignerPayment = viewModel::updateDesignerPayment,
                                onLoadCartIntoDesigner = viewModel::loadCartIntoDesigner,
                                onResetDesignerSamples = viewModel::resetDesignerSampleItems,
                                onPrintPreview = viewModel::printDesignerPreview,
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }

                        composable(ROUTE_HISTORY) {
                            HistoryScreen(
                                transactions = transactions,
                                todayCount = todayCount,
                                todayRevenue = todayRevenue,
                                activeTemplate = activeTemplate,
                                onReprint = viewModel::reprintTransaction,
                                onDelete = viewModel::deleteTransaction,
                                onShowMessage = { msg ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }

                        composable(ROUTE_PRINTER) {
                            PrinterManagerScreen(
                                isBluetoothAvailable = isBluetoothAvailable,
                                isBluetoothEnabled = isBluetoothEnabled,
                                hasPermissions = hasBluetoothPermissions,
                                requiredPermissions = viewModel.printerManager.requiredPermissions(),
                                pairedDevices = pairedDevices,
                                discoveredDevices = discoveredDevices,
                                isScanning = isScanning,
                                connectionState = connectionState,
                                lastSavedPrinter = lastSavedPrinter,
                                onPermissionsResult = viewModel::refreshBluetooth,
                                onRefreshDevices = viewModel::refreshBluetooth,
                                onStartScan = viewModel::startBluetoothScan,
                                onStopScan = viewModel::stopBluetoothScan,
                                onConnectDevice = viewModel::connectPrinter,
                                onReconnectLast = viewModel::reconnectLastPrinter,
                                onDisconnect = viewModel::disconnectPrinter,
                                onTestPrint = viewModel::printTestReceipt
                            )
                        }
                    }
                }
            }
        }
    }
}
