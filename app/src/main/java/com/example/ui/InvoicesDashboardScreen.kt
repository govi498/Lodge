package com.example.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.TaxCalculator
import com.example.model.Invoice
import com.example.model.LodgeSettings
import com.example.model.PaymentMethod
import com.example.model.PaymentStatus
import com.example.model.TaxMode
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StatusPaidBg
import com.example.ui.theme.StatusPaidGreen
import com.example.ui.theme.StatusPartialAmber
import com.example.ui.theme.StatusPartialBg
import com.example.ui.theme.StatusPendingBg
import com.example.ui.theme.StatusPendingRed
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun InvoicesDashboardScreen(
    invoicesState: UiState<List<Invoice>>,
    settings: LodgeSettings,
    onCreateNewInvoice: () -> Unit,
    onOpenReceipt: (Invoice) -> Unit,
    onPrintInvoice: (Invoice) -> Unit,
    onEditInvoice: (Invoice) -> Unit,
    onDuplicateInvoice: (Invoice) -> Unit,
    onMarkPaid: (Invoice) -> Unit,
    onDeleteInvoice: (Invoice) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<PaymentStatus?>(null) }
    var invoicePendingDelete by remember { mutableStateOf<Invoice?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
            ) {
                when (invoicesState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    is UiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Could not load invoices",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = invoicesState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }

                    is UiState.Success -> {
                        val allInvoices = invoicesState.data
                        val filteredInvoices = remember(allInvoices, searchQuery, statusFilter) {
                            allInvoices.filter { inv ->
                                val matchesFilter = statusFilter == null || inv.paymentStatus == statusFilter?.code
                                val q = searchQuery.trim().lowercase()
                                val matchesQuery = q.isEmpty() ||
                                    inv.guestName.lowercase().contains(q) ||
                                    inv.invoiceNumber.lowercase().contains(q) ||
                                    inv.roomNumber.lowercase().contains(q)
                                matchesFilter && matchesQuery
                            }
                        }

                        val currency = settings.currencySymbol.ifBlank { "₹" }
                        val totalBilled = allInvoices.sumOf { it.grandTotal }
                        val totalCollected = allInvoices.sumOf { it.amountPaid }
                        val totalTaxCollected = allInvoices.sumOf { it.totalTaxAmount }

                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 12.dp,
                                bottom = 96.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                HotelHeaderBanner(
                                    lodgeName = settings.lodgeName.ifBlank { "Hotel Orange" },
                                    tagline = settings.tagline.ifBlank { "Boutique Lodge & Hospitality" },
                                    invoiceCount = allInvoices.size,
                                    onCreateNewInvoice = onCreateNewInvoice
                                )
                            }

                            item {
                                LodgeAddressBar(
                                    address = settings.address,
                                    phone = settings.phone,
                                    mapLink = settings.mapLink
                                )
                            }

                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    SummaryMetricCard(
                                        label = "Total Billed",
                                        value = TaxCalculator.formatCurrency(currency, totalBilled),
                                        accent = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SummaryMetricCard(
                                        label = "Collected",
                                        value = TaxCalculator.formatCurrency(currency, totalCollected),
                                        accent = StatusPaidGreen,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SummaryMetricCard(
                                        label = "Total Tax",
                                        value = TaxCalculator.formatCurrency(currency, totalTaxCollected),
                                        accent = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            item {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("invoice_search_input"),
                                    placeholder = { Text("Search guest, room #, or invoice #") },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Search, contentDescription = null)
                                    },
                                    trailingIcon = {
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(
                                                    Icons.Filled.Close,
                                                    contentDescription = "Clear search"
                                                )
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = MaterialTheme.shapes.medium
                                )
                            }

                            item {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    item {
                                        FilterChip(
                                            selected = statusFilter == null,
                                            onClick = { statusFilter = null },
                                            label = { Text("All (${allInvoices.size})") },
                                            modifier = Modifier.testTag("filter_all")
                                        )
                                    }
                                    PaymentStatus.entries.forEach { status ->
                                        val count = allInvoices.count { it.paymentStatus == status.code }
                                        item {
                                            FilterChip(
                                                selected = statusFilter == status,
                                                onClick = {
                                                    statusFilter = if (statusFilter == status) null else status
                                                },
                                                label = { Text("${status.displayName} ($count)") },
                                                modifier = Modifier.testTag("filter_${status.code.lowercase()}")
                                            )
                                        }
                                    }
                                }
                            }

                            if (filteredInvoices.isEmpty()) {
                                item {
                                    EmptyInvoicesCard(
                                        hasAnyInvoices = allInvoices.isNotEmpty(),
                                        onCreateNewInvoice = onCreateNewInvoice,
                                        onClearFilters = {
                                            searchQuery = ""
                                            statusFilter = null
                                        }
                                    )
                                }
                            } else {
                                items(
                                    items = filteredInvoices,
                                    key = { it.id.ifBlank { it.invoiceNumber } }
                                ) { invoice ->
                                    InvoiceLedgerCard(
                                        invoice = invoice,
                                        onOpenReceipt = { onOpenReceipt(invoice) },
                                        onPrint = { onPrintInvoice(invoice) },
                                        onEdit = { onEditInvoice(invoice) },
                                        onDuplicate = { onDuplicateInvoice(invoice) },
                                        onMarkPaid = { onMarkPaid(invoice) },
                                        onDelete = { invoicePendingDelete = invoice }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onCreateNewInvoice,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("fab_new_invoice")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.new_invoice)
            )
        }
    }

    invoicePendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { invoicePendingDelete = null },
            title = { Text("Delete Invoice ${target.invoiceNumber}?") },
            text = {
                Text("This permanently removes the receipt for ${target.guestName} from Hotel Orange records.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteInvoice(target)
                        invoicePendingDelete = null
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { invoicePendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun HotelHeaderBanner(
    lodgeName: String,
    tagline: String,
    invoiceCount: Int,
    onCreateNewInvoice: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_lodge_banner_1797424468073),
                contentDescription = stringResource(R.string.lodge_banner_desc),
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFF2B1305).copy(alpha = 0.86f),
                                Color(0xFF2B1305).copy(alpha = 0.45f)
                            )
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_hotel_orange_fg_1797424466355),
                        contentDescription = stringResource(R.string.lodge_crest_desc),
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = lodgeName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.86f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$invoiceCount saved receipt${if (invoiceCount == 1) "" else "s"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFD5B4)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onCreateNewInvoice,
                    modifier = Modifier.testTag("banner_new_bill_button"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Bill")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LodgeAddressBar(
    address: String,
    phone: String,
    mapLink: String
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val cleanAddress = address.trim()
    val cleanPhone = phone.trim()
    val cleanMapLink = mapLink.trim()

    if (cleanAddress.isBlank() && cleanPhone.isBlank() && cleanMapLink.isBlank()) return

    val openMaps: () -> Unit = {
        if (cleanMapLink.isNotBlank()) {
            runCatching { uriHandler.openUri(cleanMapLink) }
                .onFailure {
                    Toast.makeText(context, "Unable to open map link", Toast.LENGTH_SHORT).show()
                }
        }
    }
    val dialPhone: () -> Unit = {
        if (cleanPhone.isNotBlank()) {
            runCatching { uriHandler.openUri("tel:$cleanPhone") }
                .onFailure {
                    Toast.makeText(context, "Unable to open dialer", Toast.LENGTH_SHORT).show()
                }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lodge_address_bar"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (cleanAddress.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = "Lodge Address",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                    )
                    Text(
                        text = cleanAddress,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (cleanMapLink.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                        .clickable(onClick = openMaps)
                        .padding(horizontal = 10.dp, vertical = 10.dp)
                        .testTag("lodge_address_map_link_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = cleanMapLink,
                        style = MaterialTheme.typography.labelMedium.copy(
                            textDecoration = TextDecoration.Underline
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Open Map",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open Google Maps location",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (cleanPhone.isNotBlank() || cleanMapLink.isNotBlank()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (cleanPhone.isNotBlank()) {
                        OutlinedButton(
                            onClick = dialPhone,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("lodge_address_phone_button"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = cleanPhone,
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily)
                            )
                        }
                    }
                    if (cleanMapLink.isNotBlank()) {
                        Button(
                            onClick = openMaps,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("lodge_address_map_button"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Directions")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InvoiceLedgerCard(
    invoice: Invoice,
    onOpenReceipt: () -> Unit,
    onPrint: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onMarkPaid: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val status = PaymentStatus.fromCode(invoice.paymentStatus)
    val taxMode = TaxMode.fromCode(invoice.taxMode)
    val currency = invoice.currencySymbol.ifBlank { "₹" }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
    val dateLabel = if (invoice.createdAtMillis > 0L) dateFormat.format(Date(invoice.createdAtMillis)) else "Today"

    val (statusFg, statusBg) = when (status) {
        PaymentStatus.PAID -> StatusPaidGreen to StatusPaidBg
        PaymentStatus.PARTIAL -> StatusPartialAmber to StatusPartialBg
        PaymentStatus.PENDING -> StatusPendingRed to StatusPendingBg
    }

    Card(
        onClick = onOpenReceipt,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("invoice_card_${invoice.invoiceNumber}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = invoice.invoiceNumber,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = statusBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = status.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = statusFg,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = taxMode.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPrint,
                        modifier = Modifier.testTag("print_invoice_button_${invoice.invoiceNumber}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Print,
                            contentDescription = "Print A4 bill",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Invoice options"
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Preview Receipt") },
                                leadingIcon = { Icon(Icons.Filled.Visibility, null) },
                                onClick = {
                                    menuExpanded = false
                                    onOpenReceipt()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Print A4 Bill") },
                                leadingIcon = { Icon(Icons.Filled.Print, null) },
                                onClick = {
                                    menuExpanded = false
                                    onPrint()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Edit Invoice") },
                                leadingIcon = { Icon(Icons.Filled.Edit, null) },
                                onClick = {
                                    menuExpanded = false
                                    onEdit()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Duplicate") },
                                leadingIcon = { Icon(Icons.Filled.ContentCopy, null) },
                                onClick = {
                                    menuExpanded = false
                                    onDuplicate()
                                }
                            )
                            if (status != PaymentStatus.PAID) {
                                DropdownMenuItem(
                                    text = { Text("Mark as Paid") },
                                    leadingIcon = { Icon(Icons.Filled.CheckCircle, null) },
                                    onClick = {
                                        menuExpanded = false
                                        onMarkPaid()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Delete") },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = invoice.guestName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val stayMeta = buildString {
                        if (invoice.roomNumber.isNotBlank()) append("Room ${invoice.roomNumber} • ")
                        append(invoice.roomType.ifBlank { "Stay" })
                        append(" • ${invoice.nights} night${if (invoice.nights == 1L) "" else "s"}")
                        append(" • $dateLabel")
                    }
                    Text(
                        text = stayMeta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = TaxCalculator.formatCurrency(currency, invoice.grandTotal),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tax ${TaxCalculator.formatCurrency(currency, invoice.totalTaxAmount)} • ${PaymentMethod.fromCode(invoice.paymentMethod).displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenReceipt,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(
                        imageVector = Icons.Filled.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Receipt")
                }
                Button(
                    onClick = onPrint,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(
                        imageVector = Icons.Filled.Print,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Print")
                }
            }
        }
    }
}

@Composable
private fun EmptyInvoicesCard(
    hasAnyInvoices: Boolean,
    onCreateNewInvoice: () -> Unit,
    onClearFilters: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = if (hasAnyInvoices) "No matching invoices" else stringResource(R.string.empty_invoices_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (hasAnyInvoices) {
                    "Try a different guest name, room number, or payment status filter."
                } else {
                    stringResource(R.string.empty_invoices_subtitle)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (hasAnyInvoices) {
                OutlinedButton(onClick = onClearFilters) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reset Filters")
                }
            } else {
                Button(
                    onClick = onCreateNewInvoice,
                    modifier = Modifier.testTag("empty_create_invoice_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Create First Invoice")
                }
            }
        }
    }
}
