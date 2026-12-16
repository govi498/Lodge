package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.TaxCalculator
import com.example.model.InvoiceLineItem
import com.example.model.LodgeSettings
import com.example.model.PaymentMethod
import com.example.model.PaymentStatus
import com.example.model.TaxLineItem
import com.example.model.TaxMode
import com.example.ui.theme.JetBrainsMonoFamily

private val QUICK_SERVICE_ITEMS = listOf(
    InvoiceLineItem("Extra Bed", "ROOM", 1.0, 500.0, 500.0),
    InvoiceLineItem("Breakfast", "FOOD", 1.0, 250.0, 250.0),
    InvoiceLineItem("Lunch / Dinner", "FOOD", 1.0, 450.0, 450.0),
    InvoiceLineItem("Laundry Service", "SERVICE", 1.0, 180.0, 180.0),
    InvoiceLineItem("Cab / Airport Pickup", "TRAVEL", 1.0, 650.0, 650.0),
    InvoiceLineItem("Late Checkout", "ROOM", 1.0, 600.0, 600.0)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InvoiceEditorScreen(
    draft: InvoiceDraftState,
    settings: LodgeSettings,
    onUpdateDraft: ((InvoiceDraftState) -> InvoiceDraftState) -> Unit,
    onAdjustNights: (Long) -> Unit,
    onSelectRoomType: (String, Double) -> Unit,
    onSelectCustomRoomType: (String) -> Unit,
    onUpdateRoomRentPerNight: (Double) -> Unit,
    onUpdateTotalRoomRent: (Double) -> Unit,
    onClearRoomCharge: () -> Unit,
    onAddRoomCategory: (String, Double) -> Unit,
    onRemoveRoomCategory: (String) -> Unit,
    onAddOrUpdateItem: (Int?, InvoiceLineItem) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onAddManualTaxLine: (TaxLineItem) -> Unit,
    onUpdateManualTaxLine: (Int, TaxLineItem) -> Unit,
    onRemoveManualTaxLine: (Int) -> Unit,
    onSaveAndPreview: () -> Unit,
    onSaveOnly: () -> Unit,
    onResetNew: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = settings.currencySymbol.ifBlank { "₹" }
    val focusManager = LocalFocusManager.current
    val calc = remember(draft, settings) {
        TaxCalculator.calculate(
            items = draft.items,
            nights = draft.nights,
            discountPercent = draft.discountPercent,
            taxMode = draft.taxMode,
            taxInclusive = draft.taxInclusive,
            manualTaxLines = draft.manualTaxLines,
            settings = settings
        )
    }

    val primaryRoomItem = remember(draft.items) {
        draft.items.firstOrNull()?.takeIf { it.category == "ROOM" }
            ?: draft.items.firstOrNull {
                it.category == "ROOM" &&
                    !it.description.startsWith("Extra Bed", ignoreCase = true) &&
                    !it.description.startsWith("Late Checkout", ignoreCase = true)
            }
    }

    var editingItemIndex by remember { mutableStateOf<Int?>(null) }
    var showItemDialog by remember { mutableStateOf(false) }

    var editingTaxIndex by remember { mutableStateOf<Int?>(null) }
    var showManualTaxDialog by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }

    var activeRentField by remember { mutableStateOf<String?>(null) }
    var rentPerNightText by remember {
        mutableStateOf(primaryRoomItem?.let { formatRentInput(it.unitPrice) } ?: "")
    }
    var totalRoomRentText by remember {
        mutableStateOf(primaryRoomItem?.let { formatRentInput(it.total) } ?: "")
    }

    LaunchedEffect(
        draft.editingInvoiceId,
        primaryRoomItem?.unitPrice,
        primaryRoomItem?.total,
        draft.nights,
        activeRentField
    ) {
        if (activeRentField != "PER_NIGHT") {
            rentPerNightText = primaryRoomItem?.let { formatRentInput(it.unitPrice) } ?: ""
        }
        if (activeRentField != "TOTAL") {
            totalRoomRentText = primaryRoomItem?.let { formatRentInput(it.total) } ?: ""
        }
    }

    var discountText by remember(draft.editingInvoiceId, draft.discountPercent) {
        mutableStateOf(
            if (draft.discountPercent == 0.0) "" else TaxCalculator.formatRate(draft.discountPercent)
        )
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar with invoice # & reset
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (draft.editingInvoiceId.isBlank()) {
                                "${settings.lodgeName.ifBlank { "Hotel Orange" }} • New Bill"
                            } else {
                                "Editing ${draft.invoiceNumber}"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Auto-calculates or lets you add manual taxes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = {
                            activeRentField = null
                            focusManager.clearFocus()
                            onResetNew()
                        },
                        modifier = Modifier.testTag("reset_invoice_button")
                    ) {
                        Text(if (draft.editingInvoiceId.isBlank()) "Clear" else "New Blank")
                    }
                }
            }

            if (draft.validationError != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = draft.validationError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            // 1. Guest & Stay Card
            item {
                SectionCard(
                    title = "Guest & Room Stay",
                    icon = Icons.Filled.Person
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = draft.invoiceNumber,
                            onValueChange = { v -> onUpdateDraft { it.copy(invoiceNumber = v.take(32)) } },
                            label = { Text("Invoice #") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(0.42f)
                                .testTag("invoice_number_input")
                        )
                        OutlinedTextField(
                            value = draft.roomNumber,
                            onValueChange = { v -> onUpdateDraft { it.copy(roomNumber = v.take(30)) } },
                            label = { Text("Room #") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(0.58f)
                                .testTag("room_number_input")
                        )
                    }

                    OutlinedTextField(
                        value = draft.guestName,
                        onValueChange = { v -> onUpdateDraft { it.copy(guestName = v.take(100)) } },
                        label = { Text("Guest Name *") },
                        placeholder = { Text("e.g. Aarav Sharma") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guest_name_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = draft.guestPhone,
                            onValueChange = { v -> onUpdateDraft { it.copy(guestPhone = v.take(40)) } },
                            label = { Text("Phone") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.guestTaxId,
                            onValueChange = { v -> onUpdateDraft { it.copy(guestTaxId = v.take(60)) } },
                            label = { Text("Guest GST/Tax ID") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Room Category",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = { showAddCategoryDialog = true },
                            modifier = Modifier.testTag("add_room_category_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Category")
                        }
                    }

                    OutlinedTextField(
                        value = draft.roomType,
                        onValueChange = { onSelectCustomRoomType(it) },
                        label = { Text("Room Category (Manual)") },
                        placeholder = { Text("e.g. AC Room, Non-AC, Family Room") },
                        trailingIcon = {
                            if (draft.roomType.isNotBlank()) {
                                IconButton(
                                    onClick = { onSelectCustomRoomType("") },
                                    modifier = Modifier.testTag("clear_room_category_button")
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear room category")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_room_category_input")
                    )

                    if (settings.roomCategories.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            settings.roomCategories.forEach { cat ->
                                val selected = draft.roomType.equals(cat.name, ignoreCase = true)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow
                                    },
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    )
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(start = 12.dp, end = 2.dp)
                                    ) {
                                        val labelText = if (cat.defaultTariff > 0.0) {
                                            "${cat.name} ($currency${formatRentInput(cat.defaultTariff)})"
                                        } else {
                                            cat.name
                                        }
                                        Text(
                                            text = labelText,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            modifier = Modifier
                                                .clickable {
                                                    activeRentField = null
                                                    focusManager.clearFocus()
                                                    onSelectRoomType(cat.name, cat.defaultTariff)
                                                }
                                                .padding(vertical = 12.dp)
                                        )
                                        IconButton(
                                            onClick = { onRemoveRoomCategory(cat.name) },
                                            modifier = Modifier.testTag("remove_room_category_${cat.name}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Remove ${cat.name}",
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Nights Stayed",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Syncs room tariff quantity automatically",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    activeRentField = null
                                    focusManager.clearFocus()
                                    onAdjustNights(-1)
                                },
                                enabled = draft.nights > 1L,
                                modifier = Modifier.testTag("nights_minus_button")
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease nights")
                            }
                            Text(
                                text = "${draft.nights}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                modifier = Modifier.padding(horizontal = 8.dp)
                            )
                            IconButton(
                                onClick = {
                                    activeRentField = null
                                    focusManager.clearFocus()
                                    onAdjustNights(1)
                                },
                                modifier = Modifier.testTag("nights_plus_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase nights")
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Manual Room Rent",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Enter per-night or total rent — clear to remove room charge",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (primaryRoomItem != null) {
                            TextButton(
                                onClick = {
                                    activeRentField = null
                                    rentPerNightText = ""
                                    totalRoomRentText = ""
                                    focusManager.clearFocus()
                                    onClearRoomCharge()
                                },
                                modifier = Modifier.testTag("remove_room_charge_button")
                            ) {
                                Text("Remove", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = rentPerNightText,
                            onValueChange = { raw ->
                                rentPerNightText = raw
                                val parsed = raw.toDoubleOrNull()?.coerceAtLeast(0.0)
                                if (parsed != null) {
                                    onUpdateRoomRentPerNight(parsed)
                                } else if (raw.isBlank()) {
                                    totalRoomRentText = ""
                                    onClearRoomCharge()
                                }
                            },
                            label = { Text("Rent / Night ($currency)") },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused) {
                                        activeRentField = "PER_NIGHT"
                                    } else if (activeRentField == "PER_NIGHT") {
                                        activeRentField = null
                                    }
                                }
                                .testTag("manual_room_rent_input")
                        )
                        OutlinedTextField(
                            value = totalRoomRentText,
                            onValueChange = { raw ->
                                totalRoomRentText = raw
                                val parsed = raw.toDoubleOrNull()?.coerceAtLeast(0.0)
                                if (parsed != null) {
                                    onUpdateTotalRoomRent(parsed)
                                } else if (raw.isBlank()) {
                                    rentPerNightText = ""
                                    onClearRoomCharge()
                                }
                            },
                            label = { Text("Total Stay Rent ($currency)") },
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused) {
                                        activeRentField = "TOTAL"
                                    } else if (activeRentField == "TOTAL") {
                                        activeRentField = null
                                    }
                                }
                                .testTag("manual_total_room_rent_input")
                        )
                    }
                }
            }

            // 2. Charges & Line Items Card
            item {
                SectionCard(
                    title = "Stay & Service Charges",
                    icon = Icons.Filled.Bed
                ) {
                    Text(
                        text = "Quick Add Services",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        QUICK_SERVICE_ITEMS.forEach { preset ->
                            AssistChip(
                                onClick = { onAddOrUpdateItem(null, preset) },
                                label = { Text("+ ${preset.description} ($currency${preset.unitPrice.toInt()})") }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (draft.items.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No charges added yet. Enter Manual Room Rent above, tap Quick Add Services, or add a custom item.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    draft.items.forEachIndexed { index, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val qtyLabel = if (item.quantity % 1.0 == 0.0) {
                                    item.quantity.toInt().toString()
                                } else {
                                    item.quantity.toString()
                                }
                                Text(
                                    text = "$qtyLabel × ${TaxCalculator.formatCurrency(currency, item.unitPrice)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = TaxCalculator.formatCurrency(currency, item.total),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = {
                                    editingItemIndex = index
                                    showItemDialog = true
                                }
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit item")
                            }
                            IconButton(onClick = { onRemoveItem(index) }) {
                                Icon(
                                    Icons.Filled.DeleteOutline,
                                    contentDescription = "Remove item",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        if (index < draft.items.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                editingItemIndex = null
                                showItemDialog = true
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_custom_item_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Custom Item")
                        }
                        OutlinedTextField(
                            value = discountText,
                            onValueChange = { raw ->
                                discountText = raw
                                val parsed = raw.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
                                onUpdateDraft { it.copy(discountPercent = parsed) }
                            },
                            label = { Text("Discount %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                }
            }

            // 3. Automatic & Manual Tax Card
            item {
                SectionCard(
                    title = "Taxes (Automatic & Manual)",
                    icon = Icons.Filled.Calculate
                ) {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val modes = TaxMode.entries
                        modes.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = draft.taxMode == mode,
                                onClick = {
                                    onUpdateDraft { it.copy(taxMode = mode) }
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = modes.size
                                ),
                                modifier = Modifier.testTag("tax_mode_${mode.code.lowercase()}")
                            ) {
                                Text(
                                    text = mode.displayName,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Prices Inclusive of Tax",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (draft.taxInclusive) {
                                    "Back-calculates tax from total item prices"
                                } else {
                                    "Adds tax on top of taxable amount"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = draft.taxInclusive,
                            onCheckedChange = { checked ->
                                onUpdateDraft { it.copy(taxInclusive = checked) }
                            },
                            modifier = Modifier.testTag("tax_inclusive_switch")
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (draft.taxMode == TaxMode.MANUAL) {
                                    Icons.Filled.Tune
                                } else {
                                    Icons.Filled.AutoAwesome
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = calc.appliedSlabSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Manual Tax Controls
                    AnimatedVisibility(visible = draft.taxMode == TaxMode.MANUAL) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Quick Add Manual Tax",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                AssistChip(
                                    onClick = { onAddManualTaxLine(TaxLineItem("CGST", 6.0, 0.0, false)) },
                                    label = { Text("+ CGST 6%") }
                                )
                                AssistChip(
                                    onClick = { onAddManualTaxLine(TaxLineItem("SGST", 6.0, 0.0, false)) },
                                    label = { Text("+ SGST 6%") }
                                )
                                AssistChip(
                                    onClick = { onAddManualTaxLine(TaxLineItem("GST", 18.0, 0.0, false)) },
                                    label = { Text("+ GST 18%") }
                                )
                                AssistChip(
                                    onClick = { onAddManualTaxLine(TaxLineItem("VAT", 5.0, 0.0, false)) },
                                    label = { Text("+ VAT 5%") }
                                )
                                AssistChip(
                                    onClick = { onAddManualTaxLine(TaxLineItem("Luxury Tax", 10.0, 0.0, false)) },
                                    label = { Text("+ Luxury 10%") }
                                )
                                AssistChip(
                                    onClick = { onAddManualTaxLine(TaxLineItem("City Fee", 0.0, 100.0, true)) },
                                    label = { Text("+ Flat Fee $currency" + "100") }
                                )
                            }

                            draft.manualTaxLines.forEachIndexed { idx, line ->
                                val resolvedAmount = calc.resolvedTaxLines.getOrNull(idx)?.amount ?: line.amount
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = line.label.ifBlank { "Custom Tax" },
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = if (line.manualAmountMode) {
                                                    "Fixed flat amount"
                                                } else {
                                                    "${TaxCalculator.formatRate(line.ratePercent)}% of taxable value"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = TaxCalculator.formatCurrency(currency, resolvedAmount),
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            fontWeight = FontWeight.Bold
                                        )
                                        IconButton(
                                            onClick = {
                                                editingTaxIndex = idx
                                                showManualTaxDialog = true
                                            }
                                        ) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit tax line")
                                        }
                                        IconButton(onClick = { onRemoveManualTaxLine(idx) }) {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = "Remove tax line",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    editingTaxIndex = null
                                    showManualTaxDialog = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_manual_tax_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Custom Manual Tax (% or Flat $currency)")
                            }
                        }
                    }

                    // Live Tax Breakdown Preview
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SummaryLineRow("Subtotal", TaxCalculator.formatCurrency(currency, calc.subtotal))
                    if (calc.discountAmount > 0.0) {
                        SummaryLineRow(
                            "Discount (${TaxCalculator.formatRate(draft.discountPercent)}%)",
                            "-${TaxCalculator.formatCurrency(currency, calc.discountAmount)}"
                        )
                    }
                    SummaryLineRow("Taxable Value", TaxCalculator.formatCurrency(currency, calc.taxableAmount))
                    calc.resolvedTaxLines.forEach { tax ->
                        val label = if (tax.manualAmountMode) {
                            "${tax.label} (Manual)"
                        } else {
                            "${tax.label} (${TaxCalculator.formatRate(tax.ratePercent)}%)"
                        }
                        SummaryLineRow(label, TaxCalculator.formatCurrency(currency, tax.amount))
                    }
                    if (calc.resolvedTaxLines.isEmpty()) {
                        SummaryLineRow("Total Tax", TaxCalculator.formatCurrency(currency, 0.0))
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Grand Total",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = TaxCalculator.formatCurrency(currency, calc.grandTotal),
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 4. Payment & Notes Card
            item {
                SectionCard(
                    title = "Settlement & Receipt Notes",
                    icon = Icons.Filled.Save
                ) {
                    Text(
                        text = "Payment Status",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaymentStatus.entries.forEach { st ->
                            FilterChip(
                                selected = draft.paymentStatus == st,
                                onClick = { onUpdateDraft { it.copy(paymentStatus = st) } },
                                label = { Text(st.displayName) }
                            )
                        }
                    }

                    if (draft.paymentStatus == PaymentStatus.PARTIAL) {
                        OutlinedTextField(
                            value = draft.customAmountPaid,
                            onValueChange = { v -> onUpdateDraft { it.copy(customAmountPaid = v) } },
                            label = { Text("Amount Paid ($currency)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Text(
                        text = "Payment Method",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaymentMethod.entries.forEach { method ->
                            FilterChip(
                                selected = draft.paymentMethod == method,
                                onClick = { onUpdateDraft { it.copy(paymentMethod = method) } },
                                label = { Text(method.displayName) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = draft.notes,
                        onValueChange = { v -> onUpdateDraft { it.copy(notes = v.take(300)) } },
                        label = { Text("Receipt Notes / Remarks") },
                        placeholder = { Text("e.g. Early check-in approved, ID verified") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 5. Save & Print Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onSaveAndPreview,
                        enabled = !draft.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("save_and_preview_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        if (draft.isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Saving Invoice...")
                        } else {
                            Icon(Icons.Filled.Print, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.save_and_preview))
                        }
                    }
                    OutlinedButton(
                        onClick = onSaveOnly,
                        enabled = !draft.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_only_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.save_invoice))
                    }
                }
            }
        }
    }

    if (showItemDialog) {
        val initial = editingItemIndex?.let { draft.items.getOrNull(it) }
        LineItemDialog(
            currency = currency,
            initial = initial,
            onDismiss = { showItemDialog = false },
            onSave = { item ->
                onAddOrUpdateItem(editingItemIndex, item)
                showItemDialog = false
            }
        )
    }

    if (showManualTaxDialog) {
        val initial = editingTaxIndex?.let { draft.manualTaxLines.getOrNull(it) }
        ManualTaxDialog(
            currency = currency,
            initial = initial,
            onDismiss = { showManualTaxDialog = false },
            onSave = { taxLine ->
                val idx = editingTaxIndex
                if (idx != null) {
                    onUpdateManualTaxLine(idx, taxLine)
                } else {
                    onAddManualTaxLine(taxLine)
                }
                showManualTaxDialog = false
            }
        )
    }

    if (showAddCategoryDialog) {
        AddRoomCategoryDialog(
            currency = currency,
            onDismiss = { showAddCategoryDialog = false },
            onSave = { name, rate ->
                activeRentField = null
                focusManager.clearFocus()
                onAddRoomCategory(name, rate)
                showAddCategoryDialog = false
            }
        )
    }
}

@Composable
private fun AddRoomCategoryDialog(
    currency: String,
    onDismiss: () -> Unit,
    onSave: (String, Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var rateText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Room Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Category Name *") },
                    placeholder = { Text("e.g. AC Room, Non-AC, Cottage") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_room_category_name_input")
                )
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it },
                    label = { Text("Default Rent / Night ($currency) — optional") },
                    placeholder = { Text("Leave blank for manual rent") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_room_category_rate_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    if (cleanName.isNotEmpty()) {
                        val rate = (rateText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                        onSave(cleanName, rate)
                    }
                },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_add_room_category_button")
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun formatRentInput(amount: Double): String {
    val rounded = TaxCalculator.round2(amount)
    return if (rounded % 1.0 == 0.0) {
        rounded.toLong().toString()
    } else {
        rounded.toString()
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .padding(6.dp)
                            .size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}

@Composable
private fun SummaryLineRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun LineItemDialog(
    currency: String,
    initial: InvoiceLineItem?,
    onDismiss: () -> Unit,
    onSave: (InvoiceLineItem) -> Unit
) {
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "SERVICE") }
    var qtyText by remember {
        mutableStateOf(
            initial?.quantity?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "1"
        )
    }
    var priceText by remember {
        mutableStateOf(initial?.unitPrice?.let { if (it == 0.0) "" else it.toString() } ?: "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Line Item" else "Edit Line Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(120) },
                    label = { Text("Description *") },
                    placeholder = { Text("e.g. Deluxe Room Tariff") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Qty / Nights") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Unit Price ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = (qtyText.toDoubleOrNull() ?: 1.0).coerceAtLeast(0.1)
                    val price = (priceText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    onSave(
                        InvoiceLineItem(
                            description = description.trim().ifEmpty { "Lodge Charge" },
                            category = category,
                            quantity = qty,
                            unitPrice = price,
                            total = TaxCalculator.round2(qty * price)
                        )
                    )
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ManualTaxDialog(
    currency: String,
    initial: TaxLineItem?,
    onDismiss: () -> Unit,
    onSave: (TaxLineItem) -> Unit
) {
    var label by remember { mutableStateOf(initial?.label ?: "") }
    var manualAmountMode by remember { mutableStateOf(initial?.manualAmountMode ?: false) }
    var valueText by remember {
        mutableStateOf(
            if (initial == null) "" else if (initial.manualAmountMode) initial.amount.toString() else TaxCalculator.formatRate(initial.ratePercent)
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Manual Tax" else "Edit Manual Tax") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(40) },
                    label = { Text("Tax Name *") },
                    placeholder = { Text("e.g. CGST, VAT, Municipal Tax") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_tax_label_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !manualAmountMode,
                        onClick = { manualAmountMode = false },
                        label = { Text("Percentage (%)") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = manualAmountMode,
                        onClick = { manualAmountMode = true },
                        label = { Text("Flat Amount ($currency)") },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it },
                    label = {
                        Text(if (manualAmountMode) "Flat Tax Amount ($currency)" else "Tax Rate (%)")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_tax_value_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val numeric = (valueText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    onSave(
                        if (manualAmountMode) {
                            TaxLineItem(
                                label = label.trim().ifEmpty { "Manual Tax" },
                                ratePercent = 0.0,
                                amount = TaxCalculator.round2(numeric),
                                manualAmountMode = true
                            )
                        } else {
                            TaxLineItem(
                                label = label.trim().ifEmpty { "Custom Tax" },
                                ratePercent = numeric.coerceIn(0.0, 100.0),
                                amount = 0.0,
                                manualAmountMode = false
                            )
                        }
                    )
                },
                modifier = Modifier.testTag("confirm_manual_tax_button")
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
