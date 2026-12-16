package com.example

import com.example.domain.TaxCalculator
import com.example.model.InvoiceLineItem
import com.example.model.LodgeSettings
import com.example.model.TaxLineItem
import com.example.model.TaxMode
import org.junit.Assert.assertEquals
import org.junit.Test

class TaxCalculatorTest {

    private val defaultSettings = LodgeSettings(
        lodgeName = "Hotel Orange",
        autoCgstPercent = 6.0,
        autoSgstPercent = 6.0,
        autoServiceChargePercent = 5.0
    )

    @Test
    fun autoSlab_applies12PercentForStandardTariff() {
        val items = listOf(
            InvoiceLineItem("Deluxe Room Tariff", "ROOM", 2.0, 2500.0, 5000.0)
        )
        val result = TaxCalculator.calculate(
            items = items,
            nights = 2L,
            discountPercent = 0.0,
            taxMode = TaxMode.AUTO_SLAB,
            taxInclusive = false,
            manualTaxLines = emptyList(),
            settings = defaultSettings.copy(autoServiceChargePercent = 0.0)
        )

        assertEquals(5000.0, result.subtotal, 0.01)
        assertEquals(600.0, result.totalTaxAmount, 0.01)
        assertEquals(5600.0, result.grandTotal, 0.01)
        assertEquals(2, result.resolvedTaxLines.size)
    }

    @Test
    fun manualTax_combinesPercentAndFlatTaxCorrectly() {
        val items = listOf(
            InvoiceLineItem("Suite Tariff", "ROOM", 1.0, 4000.0, 4000.0)
        )
        val manualTaxes = listOf(
            TaxLineItem("VAT", 10.0, 0.0, manualAmountMode = false),
            TaxLineItem("City Fee", 0.0, 150.0, manualAmountMode = true)
        )
        val result = TaxCalculator.calculate(
            items = items,
            nights = 1L,
            discountPercent = 10.0,
            taxMode = TaxMode.MANUAL,
            taxInclusive = false,
            manualTaxLines = manualTaxes,
            settings = defaultSettings
        )

        // 4000 - 10% discount = 3600 taxable; 10% VAT = 360 + 150 flat = 510 tax; grandTotal = 4110
        assertEquals(4000.0, result.subtotal, 0.01)
        assertEquals(400.0, result.discountAmount, 0.01)
        assertEquals(3600.0, result.taxableAmount, 0.01)
        assertEquals(510.0, result.totalTaxAmount, 0.01)
        assertEquals(4110.0, result.grandTotal, 0.01)
    }

    @Test
    fun taxInclusive_backCalculatesTaxFromTotal() {
        val items = listOf(
            InvoiceLineItem("Room", "ROOM", 1.0, 1120.0, 1120.0)
        )
        val result = TaxCalculator.calculate(
            items = items,
            nights = 1L,
            discountPercent = 0.0,
            taxMode = TaxMode.AUTO_FIXED,
            taxInclusive = true,
            manualTaxLines = emptyList(),
            settings = defaultSettings.copy(autoServiceChargePercent = 0.0)
        )

        assertEquals(1000.0, result.taxableAmount, 0.01)
        assertEquals(120.0, result.totalTaxAmount, 0.01)
        assertEquals(1120.0, result.grandTotal, 0.01)
    }

    @Test
    fun manualRoomRent_updatesAutoSlabThresholdsCorrectly() {
        val budgetSettings = defaultSettings.copy(autoServiceChargePercent = 0.0)
        // Budget room rent <= 1000/night -> 0% GST
        val budgetResult = TaxCalculator.calculate(
            items = listOf(InvoiceLineItem("Custom Room Tariff (2 nights)", "ROOM", 2.0, 950.0, 1900.0)),
            nights = 2L,
            discountPercent = 0.0,
            taxMode = TaxMode.AUTO_SLAB,
            taxInclusive = false,
            manualTaxLines = emptyList(),
            settings = budgetSettings
        )
        assertEquals(1900.0, budgetResult.subtotal, 0.01)
        assertEquals(0.0, budgetResult.totalTaxAmount, 0.01)
        assertEquals(1900.0, budgetResult.grandTotal, 0.01)

        // Luxury room rent > 7500/night -> 18% GST (9% + 9%)
        val luxuryResult = TaxCalculator.calculate(
            items = listOf(InvoiceLineItem("Suite Tariff (1 night)", "ROOM", 1.0, 8000.0, 8000.0)),
            nights = 1L,
            discountPercent = 0.0,
            taxMode = TaxMode.AUTO_SLAB,
            taxInclusive = false,
            manualTaxLines = emptyList(),
            settings = budgetSettings
        )
        assertEquals(8000.0, luxuryResult.subtotal, 0.01)
        assertEquals(1440.0, luxuryResult.totalTaxAmount, 0.01)
        assertEquals(9440.0, luxuryResult.grandTotal, 0.01)
    }

    @Test
    fun manualTotalStayRent_preservesExactTotalAcrossMultipleNights() {
        val perNight = 1000.0 / 3.0
        val result = TaxCalculator.calculate(
            items = listOf(InvoiceLineItem("Custom Room Tariff (3 nights)", "ROOM", 3.0, perNight, 1000.0)),
            nights = 3L,
            discountPercent = 0.0,
            taxMode = TaxMode.EXEMPT,
            taxInclusive = false,
            manualTaxLines = emptyList(),
            settings = defaultSettings
        )

        assertEquals(1000.0, result.subtotal, 0.01)
        assertEquals(1000.0, result.grandTotal, 0.01)
    }
}
