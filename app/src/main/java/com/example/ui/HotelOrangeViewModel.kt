package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.HotelOrangeRepository
import com.example.domain.TaxCalculationResult
import com.example.domain.TaxCalculator
import com.example.model.AutoTaxStrategy
import com.example.model.Invoice
import com.example.model.InvoiceLineItem
import com.example.model.LodgeSettings
import com.example.model.PaymentMethod
import com.example.model.PaymentStatus
import com.example.model.RoomCategory
import com.example.model.TaxLineItem
import com.example.model.TaxMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class InvoiceDraftState(
    val editingInvoiceId: String = "",
    val invoiceNumber: String = "HO-1001",
    val guestName: String = "",
    val guestPhone: String = "",
    val guestEmail: String = "",
    val guestTaxId: String = "",
    val roomNumber: String = "101",
    val roomType: String = "",
    val nights: Long = 1L,
    val checkInDateMillis: Long = System.currentTimeMillis(),
    val checkOutDateMillis: Long = System.currentTimeMillis() + 86_400_000L,
    val items: List<InvoiceLineItem> = emptyList(),
    val discountPercent: Double = 0.0,
    val taxMode: TaxMode = TaxMode.AUTO_SLAB,
    val taxInclusive: Boolean = false,
    val manualTaxLines: List<TaxLineItem> = listOf(
        TaxLineItem(label = "CGST", ratePercent = 6.0, amount = 0.0, manualAmountMode = false),
        TaxLineItem(label = "SGST", ratePercent = 6.0, amount = 0.0, manualAmountMode = false)
    ),
    val paymentStatus: PaymentStatus = PaymentStatus.PAID,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val customAmountPaid: String = "",
    val notes: String = "",
    val existingCreatedAtMillis: Long = 0L,
    val isSaving: Boolean = false,
    val validationError: String? = null
)

sealed interface UiEvent {
    data class ShowMessage(val message: String) : UiEvent
    data class OpenReceiptPreview(val invoiceId: String) : UiEvent
}

class HotelOrangeViewModel(
    private val repository: HotelOrangeRepository
) : ViewModel() {

    val invoicesState: StateFlow<UiState<List<Invoice>>> = repository.observeInvoices()
        .map<List<Invoice>, UiState<List<Invoice>>> { UiState.Success(it) }
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing invoices", error)
            emit(UiState.Error(error.localizedMessage ?: "Failed to load invoices"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val lodgeSettings: StateFlow<LodgeSettings> = repository.observeLodgeSettings()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "Error observing lodge settings", error)
            emit(LodgeSettings())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = LodgeSettings()
        )

    private val _draftState = MutableStateFlow(InvoiceDraftState())
    val draftState: StateFlow<InvoiceDraftState> = _draftState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events = _events.asSharedFlow()

    fun calculateDraftTotals(
        draft: InvoiceDraftState = _draftState.value,
        settings: LodgeSettings = lodgeSettings.value
    ): TaxCalculationResult {
        return TaxCalculator.calculate(
            items = draft.items,
            nights = draft.nights,
            discountPercent = draft.discountPercent,
            taxMode = draft.taxMode,
            taxInclusive = draft.taxInclusive,
            manualTaxLines = draft.manualTaxLines,
            settings = settings
        )
    }

    fun startNewInvoice() {
        val settings = lodgeSettings.value
        val defaultTaxMode = if (settings.autoTaxMode == AutoTaxStrategy.AUTO_FIXED.code) {
            TaxMode.AUTO_FIXED
        } else {
            TaxMode.AUTO_SLAB
        }
        val now = System.currentTimeMillis()
        _draftState.value = InvoiceDraftState(
            invoiceNumber = "${settings.invoicePrefix}${settings.nextInvoiceNumber}",
            taxMode = defaultTaxMode,
            checkInDateMillis = now,
            checkOutDateMillis = now + 86_400_000L,
            manualTaxLines = listOf(
                TaxLineItem(label = "CGST", ratePercent = settings.autoCgstPercent, amount = 0.0, manualAmountMode = false),
                TaxLineItem(label = "SGST", ratePercent = settings.autoSgstPercent, amount = 0.0, manualAmountMode = false)
            )
        )
    }

    fun loadInvoiceForEdit(invoice: Invoice) {
        val mode = TaxMode.fromCode(invoice.taxMode)
        _draftState.value = InvoiceDraftState(
            editingInvoiceId = invoice.id,
            invoiceNumber = invoice.invoiceNumber,
            guestName = invoice.guestName,
            guestPhone = invoice.guestPhone,
            guestEmail = invoice.guestEmail,
            guestTaxId = invoice.guestTaxId,
            roomNumber = invoice.roomNumber,
            roomType = invoice.roomType,
            nights = invoice.nights.coerceAtLeast(1L),
            checkInDateMillis = invoice.checkInDateMillis,
            checkOutDateMillis = invoice.checkOutDateMillis,
            items = invoice.items,
            discountPercent = invoice.discountPercent,
            taxMode = mode,
            taxInclusive = invoice.taxInclusive,
            manualTaxLines = if (mode == TaxMode.MANUAL && invoice.taxLines.isNotEmpty()) {
                invoice.taxLines
            } else {
                listOf(
                    TaxLineItem("CGST", 6.0, 0.0, false),
                    TaxLineItem("SGST", 6.0, 0.0, false)
                )
            },
            paymentStatus = PaymentStatus.fromCode(invoice.paymentStatus),
            paymentMethod = PaymentMethod.fromCode(invoice.paymentMethod),
            customAmountPaid = if (invoice.paymentStatus == PaymentStatus.PARTIAL.code) {
                invoice.amountPaid.toString()
            } else "",
            notes = invoice.notes,
            existingCreatedAtMillis = invoice.createdAtMillis
        )
    }

    fun duplicateInvoice(invoice: Invoice) {
        val settings = lodgeSettings.value
        val now = System.currentTimeMillis()
        val nights = invoice.nights.coerceAtLeast(1L)
        loadInvoiceForEdit(invoice)
        _draftState.update {
            it.copy(
                editingInvoiceId = "",
                invoiceNumber = "${settings.invoicePrefix}${settings.nextInvoiceNumber}",
                checkInDateMillis = now,
                checkOutDateMillis = now + (nights * 86_400_000L),
                paymentStatus = PaymentStatus.PENDING,
                customAmountPaid = "",
                existingCreatedAtMillis = 0L
            )
        }
    }

    fun updateDraft(transform: (InvoiceDraftState) -> InvoiceDraftState) {
        _draftState.update { current -> transform(current).copy(validationError = null) }
    }

    fun adjustNights(delta: Long) {
        _draftState.update { draft ->
            val newNights = (draft.nights + delta).coerceIn(1L, 365L)
            val newCheckOut = draft.checkInDateMillis + (newNights * 86_400_000L)
            val roomIdx = primaryRoomItemIndex(draft.items)
            val updatedItems = if (roomIdx >= 0) {
                draft.items.mapIndexed { idx, item ->
                    if (idx == roomIdx) {
                        val qty = newNights.toDouble()
                        item.copy(
                            description = roomTariffDescription(draft.roomType, newNights),
                            quantity = qty,
                            total = TaxCalculator.round2(qty * item.unitPrice)
                        )
                    } else {
                        item
                    }
                }
            } else {
                draft.items
            }
            draft.copy(
                nights = newNights,
                checkOutDateMillis = newCheckOut,
                items = updatedItems,
                validationError = null
            )
        }
    }

    fun selectRoomType(roomType: String, defaultTariff: Double) {
        _draftState.update { draft ->
            val cleanType = roomType.take(40)
            val updatedItems = if (defaultTariff > 0.0) {
                upsertPrimaryRoomItem(
                    items = draft.items,
                    roomType = cleanType,
                    nights = draft.nights,
                    unitPrice = defaultTariff
                )
            } else {
                val roomIdx = primaryRoomItemIndex(draft.items)
                if (roomIdx >= 0) {
                    draft.items.mapIndexed { idx, item ->
                        if (idx == roomIdx) {
                            item.copy(description = roomTariffDescription(cleanType, draft.nights))
                        } else {
                            item
                        }
                    }
                } else {
                    draft.items
                }
            }
            draft.copy(roomType = cleanType, items = updatedItems, validationError = null)
        }
    }

    fun selectCustomRoomType(roomType: String) {
        _draftState.update { draft ->
            val cleanType = roomType.take(40)
            val roomIdx = primaryRoomItemIndex(draft.items)
            val updatedItems = if (roomIdx >= 0) {
                draft.items.mapIndexed { idx, item ->
                    if (idx == roomIdx) {
                        item.copy(description = roomTariffDescription(cleanType, draft.nights))
                    } else {
                        item
                    }
                }
            } else {
                draft.items
            }
            draft.copy(roomType = cleanType, items = updatedItems, validationError = null)
        }
    }

    fun updateRoomRentPerNight(rentPerNight: Double) {
        val cleanRent = rentPerNight.coerceAtLeast(0.0)
        _draftState.update { draft ->
            val updatedItems = upsertPrimaryRoomItem(
                items = draft.items,
                roomType = draft.roomType,
                nights = draft.nights,
                unitPrice = cleanRent
            )
            draft.copy(items = updatedItems, validationError = null)
        }
    }

    fun updateTotalRoomRent(totalRoomRent: Double) {
        val cleanTotal = totalRoomRent.coerceAtLeast(0.0)
        _draftState.update { draft ->
            val effectiveNights = draft.nights.coerceAtLeast(1L).toDouble()
            val perNight = cleanTotal / effectiveNights
            val updatedItems = upsertPrimaryRoomItem(
                items = draft.items,
                roomType = draft.roomType,
                nights = draft.nights,
                unitPrice = perNight,
                explicitTotal = TaxCalculator.round2(cleanTotal)
            )
            draft.copy(items = updatedItems, validationError = null)
        }
    }

    fun clearRoomCharge() {
        _draftState.update { draft ->
            val roomIdx = primaryRoomItemIndex(draft.items)
            if (roomIdx < 0) return@update draft
            val list = draft.items.toMutableList().apply { removeAt(roomIdx) }
            draft.copy(items = list, validationError = null)
        }
    }

    fun addRoomCategory(name: String, defaultTariff: Double, selectAfterAdd: Boolean = false) {
        val cleanName = name.trim().take(40)
        if (cleanName.isEmpty()) return
        val cleanTariff = defaultTariff.coerceAtLeast(0.0)
        val currentSettings = lodgeSettings.value
        val existingFiltered = currentSettings.roomCategories.filterNot {
            it.name.equals(cleanName, ignoreCase = true)
        }
        val updatedSettings = currentSettings.copy(
            roomCategories = existingFiltered + RoomCategory(cleanName, cleanTariff)
        )
        viewModelScope.launch {
            repository.saveLodgeSettings(updatedSettings)
                .onSuccess {
                    if (selectAfterAdd) {
                        selectRoomType(cleanName, cleanTariff)
                    }
                    _events.emit(UiEvent.ShowMessage("Added room category \"$cleanName\""))
                }
                .onFailure { err ->
                    _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Could not save room category"))
                }
        }
    }

    fun removeRoomCategory(name: String) {
        val currentSettings = lodgeSettings.value
        val updatedCategories = currentSettings.roomCategories.filterNot {
            it.name.equals(name, ignoreCase = true)
        }
        if (updatedCategories.size == currentSettings.roomCategories.size) return
        viewModelScope.launch {
            repository.saveLodgeSettings(currentSettings.copy(roomCategories = updatedCategories))
                .onSuccess {
                    _events.emit(UiEvent.ShowMessage("Removed room category \"$name\""))
                }
                .onFailure { err ->
                    _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Could not remove room category"))
                }
        }
    }

    private fun upsertPrimaryRoomItem(
        items: List<InvoiceLineItem>,
        roomType: String,
        nights: Long,
        unitPrice: Double,
        explicitTotal: Double? = null
    ): List<InvoiceLineItem> {
        val effectiveNights = nights.coerceAtLeast(1L)
        val qty = effectiveNights.toDouble()
        val resolvedTotal = explicitTotal ?: TaxCalculator.round2(qty * unitPrice)
        val newItem = InvoiceLineItem(
            description = roomTariffDescription(roomType, effectiveNights),
            category = "ROOM",
            quantity = qty,
            unitPrice = unitPrice,
            total = resolvedTotal
        )
        val roomIdx = primaryRoomItemIndex(items)
        return if (roomIdx >= 0) {
            items.mapIndexed { idx, item -> if (idx == roomIdx) newItem else item }
        } else {
            listOf(newItem) + items
        }
    }

    private fun roomTariffDescription(roomType: String, nights: Long): String {
        val label = roomType.trim().ifBlank { "Room" }
        val suffix = if (nights == 1L) "night" else "nights"
        return "$label Tariff ($nights $suffix)"
    }

    private fun primaryRoomItemIndex(items: List<InvoiceLineItem>): Int {
        if (items.firstOrNull()?.category == "ROOM") return 0
        return items.indexOfFirst {
            it.category == "ROOM" &&
                !it.description.startsWith("Extra Bed", ignoreCase = true) &&
                !it.description.startsWith("Late Checkout", ignoreCase = true)
        }
    }

    fun addOrUpdateLineItem(index: Int?, item: InvoiceLineItem) {
        val clean = item.copy(
            description = item.description.trim(),
            quantity = item.quantity.coerceAtLeast(0.1),
            unitPrice = item.unitPrice.coerceAtLeast(0.0),
            total = TaxCalculator.round2(item.quantity.coerceAtLeast(0.1) * item.unitPrice.coerceAtLeast(0.0))
        )
        _draftState.update { draft ->
            val list = draft.items.toMutableList()
            if (index != null && index in list.indices) {
                list[index] = clean
            } else if (list.size < 30) {
                list.add(clean)
            }
            draft.copy(items = list, validationError = null)
        }
    }

    fun removeLineItem(index: Int) {
        _draftState.update { draft ->
            if (index !in draft.items.indices) return@update draft
            val list = draft.items.toMutableList().apply { removeAt(index) }
            draft.copy(items = list)
        }
    }

    fun addManualTaxLine(taxLine: TaxLineItem) {
        _draftState.update { draft ->
            if (draft.manualTaxLines.size >= 10) return@update draft
            draft.copy(
                taxMode = TaxMode.MANUAL,
                manualTaxLines = draft.manualTaxLines + taxLine
            )
        }
    }

    fun updateManualTaxLine(index: Int, taxLine: TaxLineItem) {
        _draftState.update { draft ->
            if (index !in draft.manualTaxLines.indices) return@update draft
            val list = draft.manualTaxLines.toMutableList()
            list[index] = taxLine
            draft.copy(manualTaxLines = list)
        }
    }

    fun removeManualTaxLine(index: Int) {
        _draftState.update { draft ->
            if (index !in draft.manualTaxLines.indices) return@update draft
            val list = draft.manualTaxLines.toMutableList().apply { removeAt(index) }
            draft.copy(manualTaxLines = list)
        }
    }

    fun saveInvoice(openReceiptAfterSave: Boolean) {
        val draft = _draftState.value
        val settings = lodgeSettings.value
        val trimmedGuest = draft.guestName.trim()
        if (trimmedGuest.isEmpty()) {
            _draftState.update { it.copy(validationError = "Please enter the guest's name.") }
            return
        }
        if (draft.items.isEmpty()) {
            _draftState.update { it.copy(validationError = "Add at least one room or service charge.") }
            return
        }
        if (draft.taxMode == TaxMode.MANUAL && draft.manualTaxLines.any { it.label.isBlank() }) {
            _draftState.update { it.copy(validationError = "Every manual tax line needs a label (e.g. CGST, VAT).") }
            return
        }

        val calc = calculateDraftTotals(draft, settings)
        val resolvedPaid = when (draft.paymentStatus) {
            PaymentStatus.PAID -> calc.grandTotal
            PaymentStatus.PENDING -> 0.0
            PaymentStatus.PARTIAL -> (draft.customAmountPaid.toDoubleOrNull() ?: 0.0)
                .coerceIn(0.0, calc.grandTotal)
        }

        val invoice = Invoice(
            id = draft.editingInvoiceId,
            invoiceNumber = draft.invoiceNumber.trim().ifEmpty { "${settings.invoicePrefix}${settings.nextInvoiceNumber}" },
            guestName = trimmedGuest,
            guestPhone = draft.guestPhone.trim(),
            guestEmail = draft.guestEmail.trim(),
            guestTaxId = draft.guestTaxId.trim(),
            roomNumber = draft.roomNumber.trim(),
            roomType = draft.roomType.trim(),
            checkInDateMillis = draft.checkInDateMillis,
            checkOutDateMillis = draft.checkOutDateMillis,
            nights = draft.nights,
            items = draft.items.map {
                it.copy(total = TaxCalculator.round2(it.quantity * it.unitPrice))
            },
            subtotal = calc.subtotal,
            discountPercent = draft.discountPercent.coerceIn(0.0, 100.0),
            discountAmount = calc.discountAmount,
            taxableAmount = calc.taxableAmount,
            taxMode = draft.taxMode.code,
            taxInclusive = draft.taxInclusive,
            taxLines = calc.resolvedTaxLines,
            totalTaxAmount = calc.totalTaxAmount,
            grandTotal = calc.grandTotal,
            amountPaid = TaxCalculator.round2(resolvedPaid),
            paymentStatus = draft.paymentStatus.code,
            paymentMethod = draft.paymentMethod.code,
            notes = draft.notes.trim(),
            lodgeNameSnapshot = settings.lodgeName.ifBlank { "Hotel Orange" },
            lodgeAddressSnapshot = settings.address,
            lodgePhoneSnapshot = settings.phone,
            lodgeMapLinkSnapshot = settings.mapLink,
            lodgeTaxIdSnapshot = settings.taxRegistrationNumber,
            currencySymbol = settings.currencySymbol.ifBlank { "₹" },
            createdAtMillis = draft.existingCreatedAtMillis
        )

        _draftState.update { it.copy(isSaving = true, validationError = null) }
        viewModelScope.launch {
            val isNew = draft.editingInvoiceId.isBlank()
            val result = repository.saveInvoice(
                invoice = invoice,
                currentSettings = settings,
                incrementInvoiceCounter = isNew
            )
            _draftState.update { it.copy(isSaving = false) }
            result.onSuccess { savedId ->
                startNewInvoice()
                _events.emit(UiEvent.ShowMessage(if (isNew) "Invoice saved" else "Invoice updated"))
                if (openReceiptAfterSave) {
                    _events.emit(UiEvent.OpenReceiptPreview(savedId))
                }
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to save invoice"))
            }
        }
    }

    fun markInvoicePaid(invoice: Invoice) {
        viewModelScope.launch {
            val result = repository.updatePaymentStatus(
                invoiceId = invoice.id,
                status = PaymentStatus.PAID,
                amountPaid = invoice.grandTotal,
                method = PaymentMethod.fromCode(invoice.paymentMethod)
            )
            result.onSuccess {
                _events.emit(UiEvent.ShowMessage("${invoice.invoiceNumber} marked as Paid"))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Could not update payment status"))
            }
        }
    }

    fun deleteInvoice(invoice: Invoice) {
        viewModelScope.launch {
            val result = repository.deleteInvoice(invoice.id)
            result.onSuccess {
                _events.emit(UiEvent.ShowMessage("Deleted ${invoice.invoiceNumber}"))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to delete invoice"))
            }
        }
    }

    fun saveLodgeSettings(updated: LodgeSettings) {
        viewModelScope.launch {
            val result = repository.saveLodgeSettings(updated)
            result.onSuccess {
                if (_draftState.value.editingInvoiceId.isBlank()) {
                    _draftState.update {
                        it.copy(invoiceNumber = "${updated.invoicePrefix}${updated.nextInvoiceNumber}")
                    }
                }
                _events.emit(UiEvent.ShowMessage("Hotel Orange settings saved"))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.localizedMessage ?: "Failed to save settings"))
            }
        }
    }

    private companion object {
        const val TAG = "HotelOrangeVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
