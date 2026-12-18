package com.example.ui

import android.widget.Toast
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Bed
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.TaxCalculator
import com.example.model.AutoTaxStrategy
import com.example.model.LodgeSettings
import com.example.model.RoomCategory
import com.example.ui.theme.JetBrainsMonoFamily

private val CURRENCY_OPTIONS = listOf("₹", "$", "€", "£", "AED ")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LodgeSettingsScreen(
    settings: LodgeSettings,
    onSaveSettings: (LodgeSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var lodgeName by remember(settings) { mutableStateOf(settings.lodgeName) }
    var tagline by remember(settings) { mutableStateOf(settings.tagline) }
    var address by remember(settings) { mutableStateOf(settings.address) }
    var phone by remember(settings) { mutableStateOf(settings.phone) }
    var mapLink by remember(settings) { mutableStateOf(settings.mapLink) }
    var email by remember(settings) { mutableStateOf(settings.email) }
    var taxReg by remember(settings) { mutableStateOf(settings.taxRegistrationNumber) }
    var currencySymbol by remember(settings) { mutableStateOf(settings.currencySymbol) }
    var invoicePrefix by remember(settings) { mutableStateOf(settings.invoicePrefix) }
    var nextInvoiceNumberText by remember(settings) { mutableStateOf(settings.nextInvoiceNumber.toString()) }
    var autoTaxMode by remember(settings) { mutableStateOf(AutoTaxStrategy.fromCode(settings.autoTaxMode)) }
    var cgstText by remember(settings) { mutableStateOf(TaxCalculator.formatRate(settings.autoCgstPercent)) }
    var sgstText by remember(settings) { mutableStateOf(TaxCalculator.formatRate(settings.autoSgstPercent)) }
    var serviceChargeText by remember(settings) { mutableStateOf(TaxCalculator.formatRate(settings.autoServiceChargePercent)) }
    var footerNote by remember(settings) { mutableStateOf(settings.footerNote) }
    var roomCategories by remember(settings) { mutableStateOf(settings.roomCategories) }
    var newCategoryName by remember { mutableStateOf("") }
    var newCategoryRateText by remember { mutableStateOf("") }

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
            item {
                Column {
                    Text(
                        text = "Lodge & Tax Setup",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Printed on every Hotel Orange receipt and used for automatic tax calculation",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Apartment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Hotel Orange Profile", style = MaterialTheme.typography.titleMedium)
                        }

                        OutlinedTextField(
                            value = lodgeName,
                            onValueChange = { lodgeName = it.take(80) },
                            label = { Text("Lodge Name *") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_lodge_name_input")
                        )
                        OutlinedTextField(
                            value = tagline,
                            onValueChange = { tagline = it.take(120) },
                            label = { Text("Tagline") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it.take(200) },
                            label = { Text("Lodge Address") },
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_lodge_address_input")
                        )
                        OutlinedTextField(
                            value = mapLink,
                            onValueChange = { mapLink = it.take(240) },
                            label = { Text("Google Maps / Address Link") },
                            placeholder = { Text("https://maps.app.goo.gl/...") },
                            singleLine = true,
                            trailingIcon = {
                                if (mapLink.trim().isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            runCatching { uriHandler.openUri(mapLink.trim()) }
                                                .onFailure {
                                                    Toast.makeText(
                                                        context,
                                                        "Unable to open map link",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                        },
                                        modifier = Modifier.testTag("settings_open_map_link_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                            contentDescription = "Open map link"
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_lodge_map_link_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it.take(40) },
                                label = { Text("Phone") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_lodge_phone_input")
                            )
                            OutlinedTextField(
                                value = taxReg,
                                onValueChange = { taxReg = it.take(40) },
                                label = { Text("GSTIN / Tax ID") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it.take(80) },
                            label = { Text("Lodge Email") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = footerNote,
                            onValueChange = { footerNote = it.take(200) },
                            label = { Text("Receipt Footer Note") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Calculate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Currency, Numbering & Auto Tax", style = MaterialTheme.typography.titleMedium)
                        }

                        Text("Currency Symbol", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CURRENCY_OPTIONS.forEach { sym ->
                                FilterChip(
                                    selected = currencySymbol == sym,
                                    onClick = { currencySymbol = sym },
                                    label = { Text(sym.trim()) }
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = invoicePrefix,
                                onValueChange = { invoicePrefix = it.take(12) },
                                label = { Text("Invoice Prefix") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = nextInvoiceNumberText,
                                onValueChange = { nextInvoiceNumberText = it },
                                label = { Text("Next Invoice #") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text("Default Automatic Tax Mode", style = MaterialTheme.typography.labelLarge)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AutoTaxStrategy.entries.forEach { strategy ->
                                FilterChip(
                                    selected = autoTaxMode == strategy,
                                    onClick = { autoTaxMode = strategy },
                                    label = { Text(strategy.displayName) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = cgstText,
                                onValueChange = { cgstText = it },
                                label = { Text("Auto CGST %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = sgstText,
                                onValueChange = { sgstText = it },
                                label = { Text("Auto SGST %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = serviceChargeText,
                                onValueChange = { serviceChargeText = it },
                                label = { Text("Service %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        fun buildUpdatedSettings(categories: List<RoomCategory>): LodgeSettings = settings.copy(
                            lodgeName = lodgeName.trim().ifEmpty { "Hotel Orange" },
                            tagline = tagline.trim(),
                            address = address.trim(),
                            phone = phone.trim(),
                            mapLink = mapLink.trim(),
                            email = email.trim(),
                            taxRegistrationNumber = taxReg.trim(),
                            currencySymbol = currencySymbol.ifBlank { "₹" },
                            invoicePrefix = invoicePrefix.trim().ifEmpty { "HO-" },
                            nextInvoiceNumber = (nextInvoiceNumberText.toLongOrNull() ?: 1001L).coerceIn(1L, 9999999L),
                            autoTaxMode = autoTaxMode.code,
                            autoCgstPercent = (cgstText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 50.0),
                            autoSgstPercent = (sgstText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 50.0),
                            autoServiceChargePercent = (serviceChargeText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 50.0),
                            roomCategories = categories,
                            footerNote = footerNote.trim()
                        )

                        Button(
                            onClick = {
                                onSaveSettings(buildUpdatedSettings(roomCategories))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("save_settings_button"),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Lodge & Tax Settings")
                        }
                    }
                }
            }

            item {
                val cur = currencySymbol.ifBlank { "₹" }
                fun currentSettingsWith(categories: List<RoomCategory>): LodgeSettings = settings.copy(
                    lodgeName = lodgeName.trim().ifEmpty { "Hotel Orange" },
                    tagline = tagline.trim(),
                    address = address.trim(),
                    phone = phone.trim(),
                    mapLink = mapLink.trim(),
                    email = email.trim(),
                    taxRegistrationNumber = taxReg.trim(),
                    currencySymbol = currencySymbol.ifBlank { "₹" },
                    invoicePrefix = invoicePrefix.trim().ifEmpty { "HO-" },
                    nextInvoiceNumber = (nextInvoiceNumberText.toLongOrNull() ?: 1001L).coerceIn(1L, 9999999L),
                    autoTaxMode = autoTaxMode.code,
                    autoCgstPercent = (cgstText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 50.0),
                    autoSgstPercent = (sgstText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 50.0),
                    autoServiceChargePercent = (serviceChargeText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 50.0),
                    roomCategories = categories,
                    footerNote = footerNote.trim()
                )
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Bed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Room Categories (Manual)", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "Add only your lodge's room types, or leave empty to enter manually per bill",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = newCategoryName,
                                onValueChange = { newCategoryName = it.take(40) },
                                label = { Text("Category Name") },
                                placeholder = { Text("e.g. AC Double") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("settings_room_category_name_input")
                            )
                            OutlinedTextField(
                                value = newCategoryRateText,
                                onValueChange = { newCategoryRateText = it },
                                label = { Text("Rate ($cur)") },
                                placeholder = { Text("Optional") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(0.9f)
                                    .testTag("settings_room_category_rate_input")
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                val cleanName = newCategoryName.trim()
                                if (cleanName.isNotEmpty()) {
                                    val rate = (newCategoryRateText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                                    val updatedList = roomCategories.filterNot {
                                        it.name.equals(cleanName, ignoreCase = true)
                                    } + RoomCategory(cleanName, rate)
                                    roomCategories = updatedList
                                    newCategoryName = ""
                                    newCategoryRateText = ""
                                    onSaveSettings(currentSettingsWith(updatedList))
                                }
                            },
                            enabled = newCategoryName.trim().isNotEmpty(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_add_room_category_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Room Category")
                        }

                        if (roomCategories.isNotEmpty()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            roomCategories.forEach { cat ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = cat.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = if (cat.defaultTariff > 0.0) {
                                                    "Default: ${TaxCalculator.formatCurrency(cur, cat.defaultTariff)} / night"
                                                } else {
                                                    "Manual rent per bill"
                                                },
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                val updatedList = roomCategories.filterNot {
                                                    it.name.equals(cat.name, ignoreCase = true)
                                                }
                                                roomCategories = updatedList
                                                onSaveSettings(currentSettingsWith(updatedList))
                                            },
                                            modifier = Modifier.testTag("settings_remove_room_category_${cat.name}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = "Remove ${cat.name}",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
