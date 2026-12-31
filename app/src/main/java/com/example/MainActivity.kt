package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppDestination
import com.example.ui.ProteinSamaViewModel
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.util.PersianDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ProteinSamaTheme {
                ProteinSamaApp()
            }
        }
    }
}

private data class NavTab(
    val label: String,
    val icon: ImageVector,
    val destination: AppDestination
)

@Composable
fun ProteinSamaApp(viewModel: ProteinSamaViewModel = viewModel()) {
    val context = LocalContext.current
    val parties by viewModel.parties.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val payments by viewModel.payments.collectAsStateWithLifecycle()
    val inventoryRows by viewModel.inventoryRows.collectAsStateWithLifecycle()
    val partyBalances by viewModel.partyBalances.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val summary by viewModel.financialSummary.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    // Zero-permission Storage Access Framework launchers for offline JSON Backup & Restore
    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(context, uri)
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreBackupFromUri(context, uri)
        }
    }

    var backStack by remember { mutableStateOf(listOf<AppDestination>(AppDestination.Dashboard)) }
    val current = backStack.last()
    var showSettings by remember { mutableStateOf(false) }

    val navigateTo: (AppDestination) -> Unit = { dest ->
        if (current != dest) {
            backStack = backStack + dest
        }
    }
    val navigateBack: () -> Unit = {
        if (backStack.size > 1) {
            backStack = backStack.dropLast(1)
        }
    }
    val switchRootTab: (AppDestination) -> Unit = { dest ->
        backStack = if (dest == AppDestination.Dashboard) {
            listOf(AppDestination.Dashboard)
        } else {
            listOf(AppDestination.Dashboard, dest)
        }
    }

    // System back button handling for all secondary screens
    BackHandler(enabled = backStack.size > 1) {
        navigateBack()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message?.id) {
        message?.let { msg ->
            snackbarHostState.showSnackbar(msg.text)
            viewModel.clearMessage()
        }
    }

    val navTabs = remember {
        listOf(
            NavTab("داشبورد", Icons.Default.Dashboard, AppDestination.Dashboard),
            NavTab("فاکتورها", Icons.AutoMirrored.Filled.ReceiptLong, AppDestination.Invoices),
            NavTab("خرید", Icons.Default.LocalShipping, AppDestination.Purchases),
            NavTab("انبار", Icons.Default.Inventory2, AppDestination.Inventory),
            NavTab("گزارشات", Icons.Default.Assessment, AppDestination.Reports)
        )
    }

    val showBottomBar = current in listOf(
        AppDestination.Dashboard,
        AppDestination.Invoices,
        AppDestination.Purchases,
        AppDestination.Inventory,
        AppDestination.Reports
    )

    Scaffold(
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = if (message?.isError == true) SamaRed else SamaInk,
                    contentColor = SamaWhite,
                    shape = RoundedCornerShape(14.dp)
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(thickness = 1.2.dp, color = SamaGoldBorder)
                    NavigationBar(
                        containerColor = SamaCreamLight,
                        tonalElevation = 0.dp
                    ) {
                        navTabs.forEach { tab ->
                            val selected = current == tab.destination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { switchRootTab(tab.destination) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = {
                                    Text(
                                        tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Medium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SamaGoldBright,
                                    selectedTextColor = SamaBurgundy,
                                    indicatorColor = SamaBurgundy,
                                    unselectedIconColor = SamaMuted,
                                    unselectedTextColor = SamaMuted
                                )
                            )
                        }
                    }
                }
            }
        },
        containerColor = SamaBackground
    ) { outerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (showBottomBar) outerPadding.calculateBottomPadding() else 0.dp)
        ) {
            when (val dest = current) {
                is AppDestination.Dashboard -> {
                    Box(modifier = Modifier.padding(top = outerPadding.calculateTopPadding())) {
                        DashboardScreen(
                            summary = summary,
                            settings = settings,
                            recentInvoices = invoices,
                            onNavigate = navigateTo,
                            onOpenSettings = { showSettings = true },
                            onQuickNewInvoice = { navigateTo(AppDestination.InvoiceEditor(null)) }
                        )
                    }
                }

                is AppDestination.Invoices -> {
                    InvoicesScreen(
                        invoices = invoices,
                        onBack = navigateBack,
                        onCreateInvoice = { navigateTo(AppDestination.InvoiceEditor(null)) },
                        onOpenDetail = { id -> navigateTo(AppDestination.InvoiceDetail(id)) },
                        onExportPdf = { inv -> viewModel.exportAndShareInvoicePdf(context, inv) },
                        onPrintPdf = { inv -> viewModel.printInvoicePdf(context, inv) }
                    )
                }

                is AppDestination.InvoiceEditor -> {
                    val editing = dest.invoiceId?.let { id -> invoices.find { it.invoice.id == id } }
                    InvoiceEditorScreen(
                        editingInvoice = editing,
                        settings = settings,
                        partyBalances = partyBalances,
                        inventoryRows = inventoryRows,
                        isSaving = isSaving,
                        loadPreviousBalance = { custId, excludeId ->
                            viewModel.getCustomerPreviousBalance(custId, excludeId)
                        },
                        onBack = navigateBack,
                        onSave = { custId, date, millis, items, discount, extraCost, paid, method, notes ->
                            viewModel.saveInvoice(
                                editingInvoiceId = dest.invoiceId,
                                customerId = custId,
                                jalaliDate = date,
                                epochMillis = millis,
                                items = items,
                                discount = discount,
                                extraCost = extraCost,
                                amountPaid = paid,
                                paymentMethod = method,
                                notes = notes,
                                onSaved = { savedId ->
                                    backStack = backStack.dropLast(1) + AppDestination.InvoiceDetail(savedId)
                                }
                            )
                        }
                    )
                }

                is AppDestination.InvoiceDetail -> {
                    val inv = invoices.find { it.invoice.id == dest.invoiceId }
                    InvoiceDetailScreen(
                        invoiceWithItems = inv,
                        settings = settings,
                        isExporting = isExporting,
                        onBack = navigateBack,
                        onEdit = { id -> navigateTo(AppDestination.InvoiceEditor(id)) },
                        onDelete = { id -> viewModel.deleteInvoice(id, onDeleted = navigateBack) },
                        onExportPdf = { viewModel.exportAndShareInvoicePdf(context, it) },
                        onPrintPdf = { viewModel.printInvoicePdf(context, it) },
                        onExportImage = { viewModel.exportAndShareInvoiceImage(context, it) }
                    )
                }

                is AppDestination.Purchases -> {
                    PurchasesScreen(
                        purchases = purchases,
                        parties = parties,
                        products = products,
                        onBack = navigateBack,
                        onSavePurchase = { editId, supId, prodId, date, millis, qty, price, paid, method, notes ->
                            viewModel.savePurchase(editId, supId, prodId, date, millis, qty, price, paid, method, notes) {}
                        },
                        onDeletePurchase = { viewModel.deletePurchase(it) }
                    )
                }

                is AppDestination.Payments -> {
                    PaymentsScreen(
                        payments = payments,
                        partyBalances = partyBalances,
                        onBack = navigateBack,
                        onSavePayment = { pId, type, method, amount, date, millis, desc ->
                            viewModel.savePayment(pId, type, method, amount, date, millis, desc) {}
                        },
                        onDeletePayment = { viewModel.deletePayment(it) }
                    )
                }

                is AppDestination.Parties -> {
                    PartiesScreen(
                        partyBalances = partyBalances,
                        onBack = navigateBack,
                        onOpenDetail = { id -> navigateTo(AppDestination.PartyDetail(id)) },
                        onSaveParty = { viewModel.saveParty(it) {} }
                    )
                }

                is AppDestination.PartyDetail -> {
                    val summaryRow = partyBalances.find { it.party.id == dest.partyId }
                    PartyDetailScreen(
                        summary = summaryRow,
                        invoices = invoices,
                        purchases = purchases,
                        payments = payments,
                        products = products,
                        onBack = navigateBack,
                        onUpdateParty = { viewModel.saveParty(it) {} },
                        onDeleteParty = { viewModel.deleteParty(it, onDeleted = navigateBack) },
                        onOpenInvoice = { id -> navigateTo(AppDestination.InvoiceDetail(id)) }
                    )
                }

                is AppDestination.Inventory -> {
                    InventoryScreen(
                        inventoryRows = inventoryRows,
                        onBack = navigateBack,
                        onSaveProduct = { viewModel.saveProduct(it) {} },
                        onDeleteProduct = { viewModel.deleteProduct(it) }
                    )
                }

                is AppDestination.Reports -> {
                    ReportsScreen(
                        summary = summary,
                        partyBalances = partyBalances,
                        isExporting = isExporting,
                        onBack = navigateBack,
                        onExportPdf = { viewModel.exportAndShareFinancialReport(context) },
                        onPrintPdf = { viewModel.printFinancialReport(context) }
                    )
                }
            }
        }
    }

    if (showSettings) {
        BusinessSettingsDialog(
            settings = settings,
            onDismiss = { showSettings = false },
            onSave = {
                viewModel.saveSettings(it) { showSettings = false }
            },
            onBackup = {
                val fileName = "ProteinSama_Backup_${PersianDate.todayString().replace('/', '-')}.json"
                backupLauncher.launch(fileName)
            },
            onRestore = {
                restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }
        )
    }
}
