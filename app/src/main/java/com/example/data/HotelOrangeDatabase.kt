package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.Invoice
import com.example.model.InvoiceLineItem
import com.example.model.LodgeSettings
import com.example.model.RoomCategory
import com.example.model.TaxLineItem
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "lodge_settings")
data class LodgeSettingsEntity(
    @PrimaryKey val id: String = "lodge",
    val lodgeName: String,
    val tagline: String,
    val address: String,
    val phone: String,
    val mapLink: String,
    val email: String,
    val taxRegistrationNumber: String,
    val currencySymbol: String,
    val invoicePrefix: String,
    val nextInvoiceNumber: Long,
    val autoTaxMode: String,
    val autoCgstPercent: Double,
    val autoSgstPercent: Double,
    val autoServiceChargePercent: Double,
    val roomCategories: List<RoomCategory>,
    val footerNote: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

@Entity(tableName = "invoices")
data class InvoiceEntity(
    @PrimaryKey val id: String,
    val invoiceNumber: String,
    val guestName: String,
    val guestPhone: String,
    val guestEmail: String,
    val guestTaxId: String,
    val roomNumber: String,
    val roomType: String,
    val checkInDateMillis: Long,
    val checkOutDateMillis: Long,
    val nights: Long,
    val items: List<InvoiceLineItem>,
    val subtotal: Double,
    val discountPercent: Double,
    val discountAmount: Double,
    val taxableAmount: Double,
    val taxMode: String,
    val taxInclusive: Boolean,
    val taxLines: List<TaxLineItem>,
    val totalTaxAmount: Double,
    val grandTotal: Double,
    val amountPaid: Double,
    val paymentStatus: String,
    val paymentMethod: String,
    val notes: String,
    val lodgeNameSnapshot: String,
    val lodgeAddressSnapshot: String,
    val lodgePhoneSnapshot: String,
    val lodgeMapLinkSnapshot: String,
    val lodgeTaxIdSnapshot: String,
    val currencySymbol: String,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
)

class InvoiceTypeConverters {
    @TypeConverter
    fun fromLineItems(items: List<InvoiceLineItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("description", item.description)
                    put("category", item.category)
                    put("quantity", item.quantity)
                    put("unitPrice", item.unitPrice)
                    put("total", item.total)
                }
            )
        }
        return array.toString()
    }

    @TypeConverter
    fun toLineItems(raw: String): List<InvoiceLineItem> {
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        InvoiceLineItem(
                            description = obj.optString("description", ""),
                            category = obj.optString("category", "ROOM"),
                            quantity = obj.optDouble("quantity", 1.0),
                            unitPrice = obj.optDouble("unitPrice", 0.0),
                            total = obj.optDouble("total", 0.0)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @TypeConverter
    fun fromTaxLines(lines: List<TaxLineItem>): String {
        val array = JSONArray()
        lines.forEach { line ->
            array.put(
                JSONObject().apply {
                    put("label", line.label)
                    put("ratePercent", line.ratePercent)
                    put("amount", line.amount)
                    put("manualAmountMode", line.manualAmountMode)
                }
            )
        }
        return array.toString()
    }

    @TypeConverter
    fun toTaxLines(raw: String): List<TaxLineItem> {
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        TaxLineItem(
                            label = obj.optString("label", ""),
                            ratePercent = obj.optDouble("ratePercent", 0.0),
                            amount = obj.optDouble("amount", 0.0),
                            manualAmountMode = obj.optBoolean("manualAmountMode", false)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @TypeConverter
    fun fromRoomCategories(categories: List<RoomCategory>): String {
        val array = JSONArray()
        categories.forEach { cat ->
            array.put(
                JSONObject().apply {
                    put("name", cat.name)
                    put("defaultTariff", cat.defaultTariff)
                }
            )
        }
        return array.toString()
    }

    @TypeConverter
    fun toRoomCategories(raw: String): List<RoomCategory> {
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val name = obj.optString("name", "").trim()
                    if (name.isNotEmpty()) {
                        add(
                            RoomCategory(
                                name = name,
                                defaultTariff = obj.optDouble("defaultTariff", 0.0).coerceAtLeast(0.0)
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

@Dao
interface InvoiceDao {
    @Query("SELECT * FROM invoices ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<InvoiceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: InvoiceEntity)

    @Query(
        "UPDATE invoices SET paymentStatus = :status, amountPaid = :amountPaid, " +
            "paymentMethod = :method, updatedAtMillis = :updatedAtMillis WHERE id = :invoiceId"
    )
    suspend fun updatePaymentStatus(
        invoiceId: String,
        status: String,
        amountPaid: Double,
        method: String,
        updatedAtMillis: Long
    )

    @Query("DELETE FROM invoices WHERE id = :invoiceId")
    suspend fun deleteById(invoiceId: String)
}

@Dao
interface LodgeSettingsDao {
    @Query("SELECT * FROM lodge_settings WHERE id = 'lodge' LIMIT 1")
    fun observeSettings(): Flow<LodgeSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LodgeSettingsEntity)
}

@Database(
    entities = [InvoiceEntity::class, LodgeSettingsEntity::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(InvoiceTypeConverters::class)
abstract class HotelOrangeDatabase : RoomDatabase() {
    abstract fun invoiceDao(): InvoiceDao
    abstract fun lodgeSettingsDao(): LodgeSettingsDao

    companion object {
        @Volatile
        private var INSTANCE: HotelOrangeDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE lodge_settings ADD COLUMN roomCategories TEXT NOT NULL DEFAULT '[]'"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE lodge_settings ADD COLUMN mapLink TEXT NOT NULL DEFAULT 'https://maps.app.goo.gl/kSfxBTipb6oZXjth8'"
                )
                db.execSQL(
                    "ALTER TABLE invoices ADD COLUMN lodgeMapLinkSnapshot TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "UPDATE lodge_settings SET address = 'MIDC Chandasing corner, Tirupatinagar, Nanded, Tuppa, Maharashtra 431603' WHERE address = '' OR address = 'MG Road, City Center'"
                )
                db.execSQL(
                    "UPDATE lodge_settings SET phone = '09373735126' WHERE phone = ''"
                )
                db.execSQL(
                    "UPDATE lodge_settings SET mapLink = 'https://maps.app.goo.gl/kSfxBTipb6oZXjth8' WHERE mapLink = ''"
                )
            }
        }

        fun getInstance(context: Context): HotelOrangeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    HotelOrangeDatabase::class.java,
                    "hotel_orange_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

fun LodgeSettingsEntity.toDomain(): LodgeSettings = LodgeSettings(
    id = id,
    lodgeName = lodgeName,
    tagline = tagline,
    address = address,
    phone = phone,
    mapLink = mapLink,
    email = email,
    taxRegistrationNumber = taxRegistrationNumber,
    currencySymbol = currencySymbol,
    invoicePrefix = invoicePrefix,
    nextInvoiceNumber = nextInvoiceNumber,
    autoTaxMode = autoTaxMode,
    autoCgstPercent = autoCgstPercent,
    autoSgstPercent = autoSgstPercent,
    autoServiceChargePercent = autoServiceChargePercent,
    roomCategories = roomCategories,
    footerNote = footerNote,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun LodgeSettings.toEntity(): LodgeSettingsEntity = LodgeSettingsEntity(
    id = id.ifBlank { "lodge" },
    lodgeName = lodgeName,
    tagline = tagline,
    address = address,
    phone = phone,
    mapLink = mapLink,
    email = email,
    taxRegistrationNumber = taxRegistrationNumber,
    currencySymbol = currencySymbol,
    invoicePrefix = invoicePrefix,
    nextInvoiceNumber = nextInvoiceNumber,
    autoTaxMode = autoTaxMode,
    autoCgstPercent = autoCgstPercent,
    autoSgstPercent = autoSgstPercent,
    autoServiceChargePercent = autoServiceChargePercent,
    roomCategories = roomCategories,
    footerNote = footerNote,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun InvoiceEntity.toDomain(): Invoice = Invoice(
    id = id,
    invoiceNumber = invoiceNumber,
    guestName = guestName,
    guestPhone = guestPhone,
    guestEmail = guestEmail,
    guestTaxId = guestTaxId,
    roomNumber = roomNumber,
    roomType = roomType,
    checkInDateMillis = checkInDateMillis,
    checkOutDateMillis = checkOutDateMillis,
    nights = nights,
    items = items,
    subtotal = subtotal,
    discountPercent = discountPercent,
    discountAmount = discountAmount,
    taxableAmount = taxableAmount,
    taxMode = taxMode,
    taxInclusive = taxInclusive,
    taxLines = taxLines,
    totalTaxAmount = totalTaxAmount,
    grandTotal = grandTotal,
    amountPaid = amountPaid,
    paymentStatus = paymentStatus,
    paymentMethod = paymentMethod,
    notes = notes,
    lodgeNameSnapshot = lodgeNameSnapshot,
    lodgeAddressSnapshot = lodgeAddressSnapshot,
    lodgePhoneSnapshot = lodgePhoneSnapshot,
    lodgeMapLinkSnapshot = lodgeMapLinkSnapshot,
    lodgeTaxIdSnapshot = lodgeTaxIdSnapshot,
    currencySymbol = currencySymbol,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)

fun Invoice.toEntity(resolvedId: String): InvoiceEntity = InvoiceEntity(
    id = resolvedId,
    invoiceNumber = invoiceNumber,
    guestName = guestName,
    guestPhone = guestPhone,
    guestEmail = guestEmail,
    guestTaxId = guestTaxId,
    roomNumber = roomNumber,
    roomType = roomType,
    checkInDateMillis = checkInDateMillis,
    checkOutDateMillis = checkOutDateMillis,
    nights = nights,
    items = items,
    subtotal = subtotal,
    discountPercent = discountPercent,
    discountAmount = discountAmount,
    taxableAmount = taxableAmount,
    taxMode = taxMode,
    taxInclusive = taxInclusive,
    taxLines = taxLines,
    totalTaxAmount = totalTaxAmount,
    grandTotal = grandTotal,
    amountPaid = amountPaid,
    paymentStatus = paymentStatus,
    paymentMethod = paymentMethod,
    notes = notes,
    lodgeNameSnapshot = lodgeNameSnapshot,
    lodgeAddressSnapshot = lodgeAddressSnapshot,
    lodgePhoneSnapshot = lodgePhoneSnapshot,
    lodgeMapLinkSnapshot = lodgeMapLinkSnapshot,
    lodgeTaxIdSnapshot = lodgeTaxIdSnapshot,
    currencySymbol = currencySymbol,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis
)
