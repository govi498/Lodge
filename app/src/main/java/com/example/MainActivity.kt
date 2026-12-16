package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.HotelOrangeDatabase
import com.example.data.HotelOrangeRepository
import com.example.print.ReceiptPdfGenerator
import com.example.ui.HotelOrangeViewModel
import com.example.ui.InvoiceEditorScreen
import com.example.ui.InvoicesDashboardScreen
import com.example.ui.LodgeSettingsScreen
import com.example.ui.ReceiptPreviewScreen
import com.example.ui.UiEvent
import com.example.ui.UiState
import com.example.ui.theme.HotelOrangeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HotelOrangeTheme {
                HotelOrangeWorkspace()
            }
        }
    }
}

private enum class MainTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    INVOICES(
        R.string.tab_invoices,
        Icons.AutoMirrored.Filled.ReceiptLong,
        Icons.AutoMirrored.Outlined.ReceiptLong,
        "nav_tab_invoices"
    ),
    NEW_BILL(
        R.string.tab_new_bill,
        Icons.Filled.AddCircle,
        Icons.Outlined.AddCircleOutline,
        "nav_tab_new_bill"
    ),
    SETTINGS(
        R.string.tab_lodge_tax,
        Icons.Filled.Settings,
        Icons.Outlined.Settings,
        "nav_tab_settings"
    )
}

@Composable
private fun HotelOrangeWorkspace() {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: HotelOrangeViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = HotelOrangeDatabase.getInstance(app)
                HotelOrangeViewModel(
                    repository = HotelOrangeRepository(
                        invoiceDao = db.invoiceDao(),
                        settingsDao = db.lodgeSettingsDao()
                    )
                )
            }
        }
    )

    val invoicesState by viewModel.invoicesState.collectAsStateWithLifecycle()
    val settings by viewModel.lodgeSettings.collectAsStateWithLifecycle()
    val draftState by viewModel.draftState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.INVOICES) }
    var previewInvoiceId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.OpenReceiptPreview -> {
                    previewInvoiceId = event.invoiceId
                    currentTab = MainTab.INVOICES
                }
            }
        }
    }

    LaunchedEffect(settings.invoicePrefix, settings.nextInvoiceNumber) {
        if (draftState.editingInvoiceId.isBlank() && draftState.guestName.isBlank()) {
            val expected = "${settings.invoicePrefix}${settings.nextInvoiceNumber}"
            if (draftState.invoiceNumber != expected) {
                viewModel.updateDraft { it.copy(invoiceNumber = expected) }
            }
        }
    }

    val previewInvoice = remember(invoicesState, previewInvoiceId) {
        val list = (invoicesState as? UiState.Success)?.data ?: return@remember null
        val id = previewInvoiceId ?: return@remember null
        list.firstOrNull { it.id == id }
    }

    if (previewInvoice != null) {
        ReceiptPreviewScreen(
            invoice = previewInvoice,
            settings = settings,
            onBack = { previewInvoiceId = null },
            onPrint = {
                ReceiptPdfGenerator.printReceipt(context, previewInvoice, settings)
                    .onFailure { err ->
                        Toast.makeText(
                            context,
                            err.localizedMessage ?: "Unable to print",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
            },
            onSharePdf = {
                ReceiptPdfGenerator.shareReceiptPdf(context, previewInvoice, settings)
                    .onFailure { err ->
                        Toast.makeText(
                            context,
                            err.localizedMessage ?: "Unable to share PDF",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
            },
            onEdit = {
                viewModel.loadInvoiceForEdit(previewInvoice)
                previewInvoiceId = null
                currentTab = MainTab.NEW_BILL
            },
            onMarkPaid = {
                viewModel.markInvoicePaid(previewInvoice)
            }
        )
        return
    }

    if (currentTab != MainTab.INVOICES) {
        BackHandler {
            currentTab = MainTab.INVOICES
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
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
                if (useNavRail) {
                    NavigationRail {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                when (currentTab) {
                    MainTab.INVOICES -> {
                        InvoicesDashboardScreen(
                            invoicesState = invoicesState,
                            settings = settings,
                            onCreateNewInvoice = {
                                viewModel.startNewInvoice()
                                currentTab = MainTab.NEW_BILL
                            },
                            onOpenReceipt = { inv ->
                                previewInvoiceId = inv.id
                            },
                            onPrintInvoice = { inv ->
                                ReceiptPdfGenerator.printReceipt(context, inv, settings)
                                    .onFailure { err ->
                                        Toast.makeText(
                                            context,
                                            err.localizedMessage ?: "Unable to print A4 bill",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                            },
                            onEditInvoice = { inv ->
                                viewModel.loadInvoiceForEdit(inv)
                                currentTab = MainTab.NEW_BILL
                            },
                            onDuplicateInvoice = { inv ->
                                viewModel.duplicateInvoice(inv)
                                currentTab = MainTab.NEW_BILL
                            },
                            onMarkPaid = { inv ->
                                viewModel.markInvoicePaid(inv)
                            },
                            onDeleteInvoice = { inv ->
                                viewModel.deleteInvoice(inv)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    MainTab.NEW_BILL -> {
                        InvoiceEditorScreen(
                            draft = draftState,
                            settings = settings,
                            onUpdateDraft = viewModel::updateDraft,
                            onAdjustNights = viewModel::adjustNights,
                            onSelectRoomType = viewModel::selectRoomType,
                            onSelectCustomRoomType = viewModel::selectCustomRoomType,
                            onUpdateRoomRentPerNight = viewModel::updateRoomRentPerNight,
                            onUpdateTotalRoomRent = viewModel::updateTotalRoomRent,
                            onClearRoomCharge = viewModel::clearRoomCharge,
                            onAddRoomCategory = { name, rate ->
                                viewModel.addRoomCategory(name, rate, selectAfterAdd = true)
                            },
                            onRemoveRoomCategory = viewModel::removeRoomCategory,
                            onAddOrUpdateItem = viewModel::addOrUpdateLineItem,
                            onRemoveItem = viewModel::removeLineItem,
                            onAddManualTaxLine = viewModel::addManualTaxLine,
                            onUpdateManualTaxLine = viewModel::updateManualTaxLine,
                            onRemoveManualTaxLine = viewModel::removeManualTaxLine,
                            onSaveAndPreview = { viewModel.saveInvoice(openReceiptAfterSave = true) },
                            onSaveOnly = {
                                viewModel.saveInvoice(openReceiptAfterSave = false)
                                currentTab = MainTab.INVOICES
                            },
                            onResetNew = { viewModel.startNewInvoice() },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    MainTab.SETTINGS -> {
                        LodgeSettingsScreen(
                            settings = settings,
                            onSaveSettings = viewModel::saveLodgeSettings,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
