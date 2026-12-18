package com.example.data

import com.example.model.Invoice
import com.example.model.LodgeSettings
import com.example.model.PaymentMethod
import com.example.model.PaymentStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class HotelOrangeRepository(
    private val invoiceDao: InvoiceDao,
    private val settingsDao: LodgeSettingsDao
) {
    fun observeInvoices(): Flow<List<Invoice>> =
        invoiceDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    fun observeLodgeSettings(): Flow<LodgeSettings> =
        settingsDao.observeSettings().map { entity -> entity?.toDomain() ?: LodgeSettings() }

    suspend fun saveLodgeSettings(settings: LodgeSettings): Result<Unit> {
        return try {
            val now = System.currentTimeMillis()
            val cleaned = settings.copy(
                id = "lodge",
                lodgeName = settings.lodgeName.trim().ifEmpty { "Hotel Orange" }.take(80),
                tagline = settings.tagline.trim().take(120),
                address = settings.address.trim().take(200),
                phone = settings.phone.trim().take(40),
                mapLink = settings.mapLink.trim().take(240),
                email = settings.email.trim().take(80),
                taxRegistrationNumber = settings.taxRegistrationNumber.trim().take(40),
                currencySymbol = settings.currencySymbol.trim().ifEmpty { "₹" }.take(6),
                invoicePrefix = settings.invoicePrefix.trim().ifEmpty { "HO-" }.take(12),
                nextInvoiceNumber = settings.nextInvoiceNumber.coerceIn(1L, 9999999L),
                autoCgstPercent = settings.autoCgstPercent.coerceIn(0.0, 50.0),
                autoSgstPercent = settings.autoSgstPercent.coerceIn(0.0, 50.0),
                autoServiceChargePercent = settings.autoServiceChargePercent.coerceIn(0.0, 50.0),
                roomCategories = settings.roomCategories
                    .mapNotNull { cat ->
                        val cleanName = cat.name.trim().take(40)
                        if (cleanName.isEmpty()) null else cat.copy(
                            name = cleanName,
                            defaultTariff = cat.defaultTariff.coerceAtLeast(0.0)
                        )
                    }
                    .distinctBy { it.name.lowercase() }
                    .take(25),
                footerNote = settings.footerNote.trim().take(200),
                updatedAtMillis = now
            )
            settingsDao.upsert(cleaned.toEntity())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveInvoice(
        invoice: Invoice,
        currentSettings: LodgeSettings,
        incrementInvoiceCounter: Boolean
    ): Result<String> {
        return try {
            require(invoice.guestName.trim().isNotEmpty()) { "Guest name is required." }
            require(invoice.items.isNotEmpty()) { "Add at least one line item." }

            val now = System.currentTimeMillis()
            val isNew = invoice.id.isBlank()
            val resolvedId = if (isNew) UUID.randomUUID().toString() else invoice.id
            val createdMillis = if (isNew || invoice.createdAtMillis <= 0L) now else invoice.createdAtMillis

            val entity = invoice.copy(
                id = resolvedId,
                invoiceNumber = invoice.invoiceNumber.trim().ifEmpty { "HO-1001" }.take(32),
                guestName = invoice.guestName.trim().take(100),
                createdAtMillis = createdMillis,
                updatedAtMillis = now
            ).toEntity(resolvedId)

            invoiceDao.upsert(entity)

            if (isNew && incrementInvoiceCounter) {
                val updatedSettings = currentSettings.copy(
                    nextInvoiceNumber = (currentSettings.nextInvoiceNumber + 1L).coerceIn(1L, 9999999L),
                    updatedAtMillis = now
                )
                settingsDao.upsert(updatedSettings.toEntity())
            }

            Result.success(resolvedId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePaymentStatus(
        invoiceId: String,
        status: PaymentStatus,
        amountPaid: Double,
        method: PaymentMethod
    ): Result<Unit> {
        return try {
            require(invoiceId.isNotBlank()) { "Invoice ID must not be blank." }
            invoiceDao.updatePaymentStatus(
                invoiceId = invoiceId,
                status = status.code,
                amountPaid = amountPaid.coerceAtLeast(0.0),
                method = method.code,
                updatedAtMillis = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteInvoice(invoiceId: String): Result<Unit> {
        return try {
            require(invoiceId.isNotBlank()) { "Invoice ID must not be blank." }
            invoiceDao.deleteById(invoiceId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
