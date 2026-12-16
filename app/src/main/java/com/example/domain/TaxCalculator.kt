package com.example.domain

import com.example.model.InvoiceLineItem
import com.example.model.LodgeSettings
import com.example.model.TaxLineItem
import com.example.model.TaxMode
import kotlin.math.roundToLong

data class TaxCalculationResult(
    val subtotal: Double,
    val discountAmount: Double,
    val taxableAmount: Double,
    val resolvedTaxLines: List<TaxLineItem>,
    val totalTaxAmount: Double,
    val grandTotal: Double,
    val appliedSlabSummary: String
)

object TaxCalculator {

    fun round2(value: Double): Double {
        if (value.isNaN() || value.isInfinite()) return 0.0
        return (value * 100.0).roundToLong() / 100.0
    }

    fun calculate(
        items: List<InvoiceLineItem>,
        nights: Long,
        discountPercent: Double,
        taxMode: TaxMode,
        taxInclusive: Boolean,
        manualTaxLines: List<TaxLineItem>,
        settings: LodgeSettings
    ): TaxCalculationResult {
        val sanitizedItems = items.map { item ->
            item.copy(total = round2(item.quantity.coerceAtLeast(0.0) * item.unitPrice.coerceAtLeast(0.0)))
        }
        val subtotal = round2(sanitizedItems.sumOf { it.total })
        val clampedDiscount = discountPercent.coerceIn(0.0, 100.0)
        val discountAmount = round2(subtotal * (clampedDiscount / 100.0))
        val netAfterDiscount = (subtotal - discountAmount).coerceAtLeast(0.0)

        val (rawTaxSpecs, slabSummary) = when (taxMode) {
            TaxMode.EXEMPT -> emptyList<TaxLineItem>() to "Tax Exempt (0%)"
            TaxMode.AUTO_SLAB -> buildAutoSlabTaxSpecs(sanitizedItems, nights, netAfterDiscount, settings)
            TaxMode.AUTO_FIXED -> buildAutoFixedTaxSpecs(settings)
            TaxMode.MANUAL -> manualTaxLines to "Manual custom tax configuration"
        }

        if (taxMode == TaxMode.EXEMPT || rawTaxSpecs.isEmpty()) {
            return TaxCalculationResult(
                subtotal = subtotal,
                discountAmount = discountAmount,
                taxableAmount = round2(netAfterDiscount),
                resolvedTaxLines = emptyList(),
                totalTaxAmount = 0.0,
                grandTotal = round2(netAfterDiscount),
                appliedSlabSummary = slabSummary
            )
        }

        val percentLines = rawTaxSpecs.filter { !it.manualAmountMode }
        val flatLines = rawTaxSpecs.filter { it.manualAmountMode }
        val flatTotal = round2(flatLines.sumOf { it.amount.coerceAtLeast(0.0) })

        val taxableAmount: Double
        val resolvedLines: List<TaxLineItem>
        val totalTaxAmount: Double
        val grandTotal: Double

        if (taxInclusive) {
            val totalRatePercent = percentLines.sumOf { it.ratePercent.coerceIn(0.0, 100.0) }
            val netMinusFlat = (netAfterDiscount - flatTotal).coerceAtLeast(0.0)
            val base = if (totalRatePercent > 0.0) {
                round2(netMinusFlat / (1.0 + totalRatePercent / 100.0))
            } else {
                round2(netMinusFlat)
            }
            taxableAmount = base
            resolvedLines = rawTaxSpecs.map { spec ->
                if (spec.manualAmountMode) {
                    spec.copy(ratePercent = 0.0, amount = round2(spec.amount.coerceAtLeast(0.0)))
                } else {
                    val rate = spec.ratePercent.coerceIn(0.0, 100.0)
                    spec.copy(
                        ratePercent = rate,
                        amount = round2(base * (rate / 100.0))
                    )
                }
            }
            totalTaxAmount = round2(resolvedLines.sumOf { it.amount })
            grandTotal = round2(netAfterDiscount.coerceAtLeast(base + totalTaxAmount))
        } else {
            taxableAmount = round2(netAfterDiscount)
            resolvedLines = rawTaxSpecs.map { spec ->
                if (spec.manualAmountMode) {
                    spec.copy(ratePercent = 0.0, amount = round2(spec.amount.coerceAtLeast(0.0)))
                } else {
                    val rate = spec.ratePercent.coerceIn(0.0, 100.0)
                    spec.copy(
                        ratePercent = rate,
                        amount = round2(taxableAmount * (rate / 100.0))
                    )
                }
            }
            totalTaxAmount = round2(resolvedLines.sumOf { it.amount })
            grandTotal = round2(taxableAmount + totalTaxAmount)
        }

        return TaxCalculationResult(
            subtotal = subtotal,
            discountAmount = discountAmount,
            taxableAmount = taxableAmount,
            resolvedTaxLines = resolvedLines,
            totalTaxAmount = totalTaxAmount,
            grandTotal = grandTotal,
            appliedSlabSummary = slabSummary
        )
    }

    private fun buildAutoSlabTaxSpecs(
        items: List<InvoiceLineItem>,
        nights: Long,
        netAfterDiscount: Double,
        settings: LodgeSettings
    ): Pair<List<TaxLineItem>, String> {
        val effectiveNights = nights.coerceAtLeast(1L).toDouble()
        val roomItemsTotal = items.filter { it.category == "ROOM" }.sumOf { it.total }
        val perNightTariff = if (roomItemsTotal > 0.0) {
            roomItemsTotal / effectiveNights
        } else {
            netAfterDiscount / effectiveNights
        }

        val (cgst, sgst, slabLabel) = when {
            perNightTariff <= 1000.0 -> Triple(0.0, 0.0, "Slab <= 1,000/night: 0% GST")
            perNightTariff <= 7500.0 -> Triple(6.0, 6.0, "Slab 1,001–7,500/night: 12% GST (6% + 6%)")
            else -> Triple(9.0, 9.0, "Slab > 7,500/night: 18% GST (9% + 9%)")
        }

        val lines = mutableListOf<TaxLineItem>()
        if (cgst > 0.0) lines.add(TaxLineItem(label = "CGST", ratePercent = cgst, amount = 0.0, manualAmountMode = false))
        if (sgst > 0.0) lines.add(TaxLineItem(label = "SGST", ratePercent = sgst, amount = 0.0, manualAmountMode = false))
        if (settings.autoServiceChargePercent > 0.0) {
            lines.add(
                TaxLineItem(
                    label = "Service Charge",
                    ratePercent = settings.autoServiceChargePercent,
                    amount = 0.0,
                    manualAmountMode = false
                )
            )
        }
        return lines to slabLabel
    }

    private fun buildAutoFixedTaxSpecs(settings: LodgeSettings): Pair<List<TaxLineItem>, String> {
        val lines = mutableListOf<TaxLineItem>()
        if (settings.autoCgstPercent > 0.0) {
            lines.add(TaxLineItem(label = "CGST", ratePercent = settings.autoCgstPercent, amount = 0.0, manualAmountMode = false))
        }
        if (settings.autoSgstPercent > 0.0) {
            lines.add(TaxLineItem(label = "SGST", ratePercent = settings.autoSgstPercent, amount = 0.0, manualAmountMode = false))
        }
        if (settings.autoServiceChargePercent > 0.0) {
            lines.add(TaxLineItem(label = "Service Charge", ratePercent = settings.autoServiceChargePercent, amount = 0.0, manualAmountMode = false))
        }
        val totalPct = settings.autoCgstPercent + settings.autoSgstPercent + settings.autoServiceChargePercent
        return lines to "Auto Fixed Rate (${formatRate(totalPct)}%)"
    }

    fun formatRate(rate: Double): String {
        val rounded = round2(rate)
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    }

    fun formatCurrency(symbol: String, amount: Double): String {
        return "$symbol${String.format(java.util.Locale.US, "%,.2f", round2(amount))}"
    }
}
