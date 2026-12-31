package com.example.util

import androidx.room.withTransaction
import com.example.data.local.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Real offline JSON backup & atomic validated restore for Protein Sama SQLite database.
 * Validates full payload BEFORE modifying any table, and executes restore inside a single
 * Room transaction so any error rolls back cleanly with zero loss of previous data.
 */
object BackupManager {
    private const val BACKUP_FORMAT = "PROTEIN_SAMA_BACKUP"
    private const val BACKUP_VERSION = 2

    suspend fun exportToJson(db: ProteinSamaDatabase): String = withContext(Dispatchers.IO) {
        val root = JSONObject().apply {
            put("format", BACKUP_FORMAT)
            put("version", BACKUP_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("exportedDateJalali", PersianDate.todayString())
        }

        val settings = db.settingsDao().getSettings() ?: BusinessSettingsEntity()
        root.put("settings", JSONObject().apply {
            put("id", settings.id)
            put("businessName", settings.businessName)
            put("slogan", settings.slogan)
            put("ownerName", settings.ownerName)
            put("phone", settings.phone)
            put("address", settings.address)
            put("invoiceFooterNote", settings.invoiceFooterNote)
            put("invoicePrefix", settings.invoicePrefix)
            put("nextInvoiceSeq", settings.nextInvoiceSeq)
            put("nextPurchaseSeq", settings.nextPurchaseSeq)
            put("nextPaymentSeq", settings.nextPaymentSeq)
            put("initialCashBalance", settings.initialCashBalance)
            put("initialBankBalance", settings.initialBankBalance)
        })

        val partiesArr = JSONArray()
        db.partyDao().getAllParties().forEach { p ->
            partiesArr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("shopName", p.shopName)
                put("phone", p.phone)
                put("address", p.address)
                put("type", p.type.name)
                put("openingBalance", p.openingBalance)
                put("notes", p.notes)
                put("createdAt", p.createdAt)
            })
        }
        root.put("parties", partiesArr)

        val productsArr = JSONArray()
        db.productDao().getAllProducts().forEach { p ->
            productsArr.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("category", p.category.name)
                put("unit", p.unit)
                put("purchasePrice", p.purchasePrice)
                put("salePrice", p.salePrice)
                put("initialStockKg", p.initialStockKg)
                put("minStockWarningKg", p.minStockWarningKg)
                put("createdAt", p.createdAt)
            })
        }
        root.put("products", productsArr)

        val invoicesArr = JSONArray()
        db.salesInvoiceDao().getAllInvoices().forEach { inv ->
            invoicesArr.put(JSONObject().apply {
                put("id", inv.id)
                put("invoiceNumber", inv.invoiceNumber)
                put("customerId", inv.customerId)
                put("customerNameSnapshot", inv.customerNameSnapshot)
                put("shopNameSnapshot", inv.shopNameSnapshot)
                put("phoneSnapshot", inv.phoneSnapshot)
                put("addressSnapshot", inv.addressSnapshot)
                put("jalaliDate", inv.jalaliDate)
                put("epochMillis", inv.epochMillis)
                put("subtotal", inv.subtotal)
                put("discount", inv.discount)
                put("extraCost", inv.extraCost)
                put("invoiceTotal", inv.invoiceTotal)
                put("previousBalance", inv.previousBalance)
                put("finalPayable", inv.finalPayable)
                put("amountPaid", inv.amountPaid)
                put("paymentMethod", inv.paymentMethod.name)
                put("remainingDebt", inv.remainingDebt)
                put("notes", inv.notes)
                put("clientRequestId", inv.clientRequestId ?: JSONObject.NULL)
                put("createdAt", inv.createdAt)
                put("updatedAt", inv.updatedAt)
            })
        }
        root.put("sales_invoices", invoicesArr)

        val itemsArr = JSONArray()
        db.salesInvoiceDao().getAllItems().forEach { item ->
            itemsArr.put(JSONObject().apply {
                put("id", item.id)
                put("invoiceId", item.invoiceId)
                put("productId", item.productId)
                put("productNameSnapshot", item.productNameSnapshot)
                put("quantityKg", item.quantityKg)
                put("unitPrice", item.unitPrice)
                put("unitCostSnapshot", item.unitCostSnapshot)
                put("lineTotal", item.lineTotal)
            })
        }
        root.put("sales_invoice_items", itemsArr)

        val purchasesArr = JSONArray()
        db.purchaseDao().getAllPurchases().forEach { pu ->
            purchasesArr.put(JSONObject().apply {
                put("id", pu.id)
                put("purchaseNumber", pu.purchaseNumber)
                put("supplierId", pu.supplierId)
                put("productId", pu.productId)
                put("jalaliDate", pu.jalaliDate)
                put("epochMillis", pu.epochMillis)
                put("quantityKg", pu.quantityKg)
                put("unitPrice", pu.unitPrice)
                put("totalCost", pu.totalCost)
                put("amountPaid", pu.amountPaid)
                put("paymentMethod", pu.paymentMethod.name)
                put("remainingPayable", pu.remainingPayable)
                put("notes", pu.notes)
                put("clientRequestId", pu.clientRequestId ?: JSONObject.NULL)
                put("createdAt", pu.createdAt)
            })
        }
        root.put("purchases", purchasesArr)

        val paymentsArr = JSONArray()
        db.paymentDao().getAllPayments().forEach { pay ->
            paymentsArr.put(JSONObject().apply {
                put("id", pay.id)
                put("referenceNumber", pay.referenceNumber)
                put("partyId", pay.partyId)
                put("type", pay.type.name)
                put("method", pay.method.name)
                put("amount", pay.amount)
                put("jalaliDate", pay.jalaliDate)
                put("epochMillis", pay.epochMillis)
                put("description", pay.description)
                put("clientRequestId", pay.clientRequestId ?: JSONObject.NULL)
                put("createdAt", pay.createdAt)
            })
        }
        root.put("payments", paymentsArr)

        root.toString(2)
    }

    suspend fun restoreFromJson(db: ProteinSamaDatabase, jsonString: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = JSONObject(jsonString)
                val format = root.optString("format")
                require(format == BACKUP_FORMAT) { "فایل انتخاب‌شده نسخه پشتیبان معتبر پروتئین سما نیست." }

                // Parse & validate ALL tables in memory before touching SQLite
                val sObj = root.getJSONObject("settings")
                val settings = BusinessSettingsEntity(
                    id = 1,
                    businessName = sObj.optString("businessName", "پروتئین سما"),
                    slogan = sObj.optString("slogan", "پروتئین سما، انتخاب مطمئن شما"),
                    ownerName = sObj.optString("ownerName", ""),
                    phone = sObj.optString("phone", ""),
                    address = sObj.optString("address", ""),
                    invoiceFooterNote = sObj.optString("invoiceFooterNote", ""),
                    invoicePrefix = sObj.optString("invoicePrefix", "PS"),
                    nextInvoiceSeq = sObj.optInt("nextInvoiceSeq", 1001),
                    nextPurchaseSeq = sObj.optInt("nextPurchaseSeq", 2001),
                    nextPaymentSeq = sObj.optInt("nextPaymentSeq", 3001),
                    initialCashBalance = sObj.optLong("initialCashBalance", 0L),
                    initialBankBalance = sObj.optLong("initialBankBalance", 0L)
                )

                val parties = parseArray(root.getJSONArray("parties")) { o ->
                    PartyEntity(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        shopName = o.optString("shopName", ""),
                        phone = o.optString("phone", ""),
                        address = o.optString("address", ""),
                        type = PartyType.valueOf(o.getString("type")),
                        openingBalance = o.optLong("openingBalance", 0L),
                        notes = o.optString("notes", ""),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                }

                val products = parseArray(root.getJSONArray("products")) { o ->
                    ProductEntity(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        category = ProductCategory.valueOf(o.getString("category")),
                        unit = o.optString("unit", "کیلوگرم"),
                        purchasePrice = o.optLong("purchasePrice", 0L),
                        salePrice = o.optLong("salePrice", 0L),
                        initialStockKg = o.optDouble("initialStockKg", 0.0),
                        minStockWarningKg = o.optDouble("minStockWarningKg", 15.0),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                }

                val invoices = parseArray(root.getJSONArray("sales_invoices")) { o ->
                    SalesInvoiceEntity(
                        id = o.getLong("id"),
                        invoiceNumber = o.getString("invoiceNumber"),
                        customerId = o.getLong("customerId"),
                        customerNameSnapshot = o.getString("customerNameSnapshot"),
                        shopNameSnapshot = o.optString("shopNameSnapshot", ""),
                        phoneSnapshot = o.optString("phoneSnapshot", ""),
                        addressSnapshot = o.optString("addressSnapshot", ""),
                        jalaliDate = o.getString("jalaliDate"),
                        epochMillis = o.optLong("epochMillis", System.currentTimeMillis()),
                        subtotal = o.getLong("subtotal"),
                        discount = o.optLong("discount", 0L),
                        extraCost = o.optLong("extraCost", 0L),
                        invoiceTotal = o.getLong("invoiceTotal"),
                        previousBalance = o.optLong("previousBalance", 0L),
                        finalPayable = o.getLong("finalPayable"),
                        amountPaid = o.optLong("amountPaid", 0L),
                        paymentMethod = PaymentMethod.valueOf(o.optString("paymentMethod", PaymentMethod.CASH.name)),
                        remainingDebt = o.getLong("remainingDebt"),
                        notes = o.optString("notes", ""),
                        clientRequestId = if (o.isNull("clientRequestId")) null else o.optString("clientRequestId"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                }

                val items = parseArray(root.getJSONArray("sales_invoice_items")) { o ->
                    SalesInvoiceItemEntity(
                        id = o.getLong("id"),
                        invoiceId = o.getLong("invoiceId"),
                        productId = o.getLong("productId"),
                        productNameSnapshot = o.getString("productNameSnapshot"),
                        quantityKg = o.getDouble("quantityKg"),
                        unitPrice = o.getLong("unitPrice"),
                        unitCostSnapshot = o.optLong("unitCostSnapshot", 0L),
                        lineTotal = o.getLong("lineTotal")
                    )
                }

                val purchases = parseArray(root.getJSONArray("purchases")) { o ->
                    PurchaseEntity(
                        id = o.getLong("id"),
                        purchaseNumber = o.getString("purchaseNumber"),
                        supplierId = o.getLong("supplierId"),
                        productId = o.getLong("productId"),
                        jalaliDate = o.getString("jalaliDate"),
                        epochMillis = o.optLong("epochMillis", System.currentTimeMillis()),
                        quantityKg = o.getDouble("quantityKg"),
                        unitPrice = o.getLong("unitPrice"),
                        totalCost = o.getLong("totalCost"),
                        amountPaid = o.optLong("amountPaid", 0L),
                        paymentMethod = PaymentMethod.valueOf(o.optString("paymentMethod", PaymentMethod.BANK_TRANSFER.name)),
                        remainingPayable = o.getLong("remainingPayable"),
                        notes = o.optString("notes", ""),
                        clientRequestId = if (o.isNull("clientRequestId")) null else o.optString("clientRequestId"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                }

                val payments = parseArray(root.getJSONArray("payments")) { o ->
                    PaymentEntity(
                        id = o.getLong("id"),
                        referenceNumber = o.getString("referenceNumber"),
                        partyId = o.getLong("partyId"),
                        type = PaymentType.valueOf(o.getString("type")),
                        method = PaymentMethod.valueOf(o.optString("method", PaymentMethod.CARD_TO_CARD.name)),
                        amount = o.getLong("amount"),
                        jalaliDate = o.getString("jalaliDate"),
                        epochMillis = o.optLong("epochMillis", System.currentTimeMillis()),
                        description = o.optString("description", ""),
                        clientRequestId = if (o.isNull("clientRequestId")) null else o.optString("clientRequestId"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                }

                // Atomic replace inside a single SQLite transaction
                db.withTransaction {
                    db.salesInvoiceDao().deleteAllItems()
                    db.salesInvoiceDao().deleteAllInvoices()
                    db.purchaseDao().deleteAll()
                    db.paymentDao().deleteAll()
                    db.productDao().deleteAll()
                    db.partyDao().deleteAll()

                    db.partyDao().insertAll(parties)
                    db.productDao().insertAll(products)
                    db.salesInvoiceDao().insertAllInvoices(invoices)
                    db.salesInvoiceDao().insertAllItems(items)
                    db.purchaseDao().insertAll(purchases)
                    db.paymentDao().insertAll(payments)
                    db.settingsDao().saveSettings(settings)
                }
            }
        }

    private fun <T> parseArray(arr: JSONArray, mapper: (JSONObject) -> T): List<T> {
        val list = ArrayList<T>(arr.length())
        for (i in 0 until arr.length()) {
            list.add(mapper(arr.getJSONObject(i)))
        }
        return list
    }
}
