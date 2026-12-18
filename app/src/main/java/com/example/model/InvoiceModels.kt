package com.example.model

enum class TaxMode(val code: String, val displayName: String) {
    AUTO_SLAB("AUTO_SLAB", "Auto Slab"),
    AUTO_FIXED("AUTO_FIXED", "Auto Fixed"),
    MANUAL("MANUAL", "Manual Tax"),
    EXEMPT("EXEMPT", "No Tax");

    companion object {
        fun fromCode(raw: String?): TaxMode =
            entries.firstOrNull { it.code == raw } ?: AUTO_SLAB
    }
}

enum class AutoTaxStrategy(val code: String, val displayName: String) {
    AUTO_SLAB("AUTO_SLAB", "Auto GST Slabs (by Room Tariff)"),
    AUTO_FIXED("AUTO_FIXED", "Fixed Default Percentages");

    companion object {
        fun fromCode(raw: String?): AutoTaxStrategy =
            entries.firstOrNull { it.code == raw } ?: AUTO_SLAB
    }
}

enum class PaymentStatus(val code: String, val displayName: String) {
    PAID("PAID", "Paid"),
    PARTIAL("PARTIAL", "Partial"),
    PENDING("PENDING", "Pending");

    companion object {
        fun fromCode(raw: String?): PaymentStatus =
            entries.firstOrNull { it.code == raw } ?: PAID
    }
}

enum class PaymentMethod(val code: String, val displayName: String) {
    CASH("CASH", "Cash"),
    UPI("UPI", "UPI"),
    CARD("CARD", "Card"),
    BANK_TRANSFER("BANK_TRANSFER", "Bank Transfer");

    companion object {
        fun fromCode(raw: String?): PaymentMethod =
            entries.firstOrNull { it.code == raw } ?: CASH
    }
}

data class RoomCategory(
    val name: String = "",
    val defaultTariff: Double = 0.0
)

data class InvoiceLineItem(
    val description: String = "",
    val category: String = "ROOM",
    val quantity: Double = 1.0,
    val unitPrice: Double = 0.0,
    val total: Double = 0.0
)

data class TaxLineItem(
    val label: String = "",
    val ratePercent: Double = 0.0,
    val amount: Double = 0.0,
    val manualAmountMode: Boolean = false
)

data class LodgeSettings(
    val id: String = "lodge",
    val lodgeName: String = "Hotel Orange",
    val tagline: String = "Boutique Lodge & Hospitality",
    val address: String = "MIDC Chandasing corner, Tirupatinagar, Nanded, Tuppa, Maharashtra 431603",
    val phone: String = "09373735126",
    val mapLink: String = "https://maps.app.goo.gl/kSfxBTipb6oZXjth8",
    val email: String = "",
    val taxRegistrationNumber: String = "",
    val currencySymbol: String = "₹",
    val invoicePrefix: String = "HO-",
    val nextInvoiceNumber: Long = 1001L,
    val autoTaxMode: String = AutoTaxStrategy.AUTO_SLAB.code,
    val autoCgstPercent: Double = 6.0,
    val autoSgstPercent: Double = 6.0,
    val autoServiceChargePercent: Double = 0.0,
    val roomCategories: List<RoomCategory> = emptyList(),
    val footerNote: String = "Thank you for staying at Hotel Orange!",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class Invoice(
    val id: String = "",
    val invoiceNumber: String = "",
    val guestName: String = "",
    val guestPhone: String = "",
    val guestEmail: String = "",
    val guestTaxId: String = "",
    val roomNumber: String = "",
    val roomType: String = "",
    val checkInDateMillis: Long = 0L,
    val checkOutDateMillis: Long = 0L,
    val nights: Long = 1L,
    val items: List<InvoiceLineItem> = emptyList(),
    val subtotal: Double = 0.0,
    val discountPercent: Double = 0.0,
    val discountAmount: Double = 0.0,
    val taxableAmount: Double = 0.0,
    val taxMode: String = TaxMode.AUTO_SLAB.code,
    val taxInclusive: Boolean = false,
    val taxLines: List<TaxLineItem> = emptyList(),
    val totalTaxAmount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val amountPaid: Double = 0.0,
    val paymentStatus: String = PaymentStatus.PAID.code,
    val paymentMethod: String = PaymentMethod.CASH.code,
    val notes: String = "",
    val lodgeNameSnapshot: String = "Hotel Orange",
    val lodgeAddressSnapshot: String = "",
    val lodgePhoneSnapshot: String = "",
    val lodgeMapLinkSnapshot: String = "",
    val lodgeTaxIdSnapshot: String = "",
    val currencySymbol: String = "₹",
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)
