package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlin.math.roundToLong

data class DraftInvoiceItem(
    val productId: Long,
    val productName: String,
    val quantityKg: Double,
    val unitPrice: Long
) {
    val safeQuantityKg: Double get() = ((quantityKg * 1000.0).roundToLong() / 1000.0)
    val lineTotal: Long get() = (safeQuantityKg * unitPrice).roundToLong()
}

data class InventoryRow(
    val product: ProductEntity,
    val purchasedKg: Double,
    val soldKg: Double,
    val currentStockKg: Double,
    val inventoryValue: Long
) {
    val isNegative: Boolean get() = currentStockKg < -0.0001
    val isLow: Boolean get() = !isNegative && currentStockKg <= product.minStockWarningKg
}

data class PartyBalanceSummary(
    val party: PartyEntity,
    val customerReceivable: Long,
    val supplierPayable: Long
)

data class FinancialSummary(
    val todaySales: Long,
    val todayInvoiceCount: Int,
    val monthSales: Long,
    val monthInvoiceCount: Int,
    val totalCustomerReceivables: Long,
    val totalSupplierPayables: Long,
    val totalSales: Long,
    val totalPurchases: Long,
    val totalCollections: Long,
    val totalPayments: Long,
    val cashBalance: Long,
    val bankBalance: Long,
    val grossProfit: Long,
    val inventoryValue: Long,
    val negativeStockCount: Int,
    val lowStockCount: Int
) {
    val totalLiquidBalance: Long get() = cashBalance + bankBalance
}

sealed class RepoResult<out T> {
    data class Success<T>(val data: T) : RepoResult<T>()
    data class Error(val messageFa: String) : RepoResult<Nothing>()
}

data class LedgerEntry(
    val id: String,
    val date: String,
    val epochMillis: Long,
    val title: String,
    val subtitle: String,
    val deltaAmount: Long, // positive = debt/payable grows, negative = settled
    val kind: LedgerKind
)

enum class LedgerKind {
    OPENING, SALES_INVOICE, PURCHASE, PAYMENT_RECEIVED, PAYMENT_PAID
}

/**
 * Clean MVVM Repository backed by Room SQLite with atomic database transactions.
 * Structured cleanly for future cloud sync / multi-user backup extensions.
 */
class AccountingRepository(private val db: ProteinSamaDatabase) {
    private val partyDao = db.partyDao()
    private val productDao = db.productDao()
    private val invoiceDao = db.salesInvoiceDao()
    private val purchaseDao = db.purchaseDao()
    private val paymentDao = db.paymentDao()
    private val settingsDao = db.settingsDao()

    val parties: Flow<List<PartyEntity>> = partyDao.observeAll()
    val products: Flow<List<ProductEntity>> = productDao.observeAll()
    val invoices: Flow<List<SalesInvoiceWithItems>> = invoiceDao.observeAllWithItems()
    val invoiceItems: Flow<List<SalesInvoiceItemEntity>> = invoiceDao.observeAllItems()
    val purchases: Flow<List<PurchaseEntity>> = purchaseDao.observeAll()
    val payments: Flow<List<PaymentEntity>> = paymentDao.observeAll()
    val settings: Flow<BusinessSettingsEntity?> = settingsDao.observeSettings()

    val inventoryRows: Flow<List<InventoryRow>> = combine(
        products, purchases, invoiceItems
    ) { prods, purchs, items ->
        val purchasedMap = purchs.groupBy { it.productId }
            .mapValues { (_, list) -> list.sumOf { it.quantityKg } }
        val soldMap = items.groupBy { it.productId }
            .mapValues { (_, list) -> list.sumOf { it.quantityKg } }

        prods.map { p ->
            val bought = purchasedMap[p.id] ?: 0.0
            val sold = soldMap[p.id] ?: 0.0
            val current = ((p.initialStockKg + bought - sold) * 1000.0).roundToLong() / 1000.0
            val value = (current.coerceAtLeast(0.0) * p.purchasePrice).roundToLong()
            InventoryRow(
                product = p,
                purchasedKg = bought,
                soldKg = sold,
                currentStockKg = current,
                inventoryValue = value
            )
        }
    }

    val partyBalances: Flow<List<PartyBalanceSummary>> = combine(
        parties, invoices, purchases, payments
    ) { partyList, invoiceList, purchaseList, paymentList ->
        val invByCustomer = invoiceList.groupBy { it.invoice.customerId }
        val purchBySupplier = purchaseList.groupBy { it.supplierId }
        val payByParty = paymentList.groupBy { it.partyId }

        partyList.map { party ->
            val custOpening = if (party.type == PartyType.CUSTOMER || party.type == PartyType.BOTH) {
                party.openingBalance
            } else 0L
            val suppOpening = if (party.type == PartyType.SUPPLIER) {
                party.openingBalance
            } else 0L

            val invNet = invByCustomer[party.id]?.sumOf { it.invoice.invoiceTotal - it.invoice.amountPaid } ?: 0L
            val recvPayments = payByParty[party.id]
                ?.filter { it.type == PaymentType.RECEIVE_FROM_CUSTOMER }
                ?.sumOf { it.amount } ?: 0L

            val purchNet = purchBySupplier[party.id]?.sumOf { it.totalCost - it.amountPaid } ?: 0L
            val paidPayments = payByParty[party.id]
                ?.filter { it.type == PaymentType.PAY_TO_SUPPLIER }
                ?.sumOf { it.amount } ?: 0L

            PartyBalanceSummary(
                party = party,
                customerReceivable = custOpening + invNet - recvPayments,
                supplierPayable = suppOpening + purchNet - paidPayments
            )
        }
    }

    fun financialSummary(todayJalali: String): Flow<FinancialSummary> = combine(
        partyBalances, invoices, purchases, payments, inventoryRows, settings
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val balances = args[0] as List<PartyBalanceSummary>
        @Suppress("UNCHECKED_CAST")
        val invList = args[1] as List<SalesInvoiceWithItems>
        @Suppress("UNCHECKED_CAST")
        val purchList = args[2] as List<PurchaseEntity>
        @Suppress("UNCHECKED_CAST")
        val payList = args[3] as List<PaymentEntity>
        @Suppress("UNCHECKED_CAST")
        val invRows = args[4] as List<InventoryRow>
        val sett = args[5] as BusinessSettingsEntity?

        val monthPrefix = todayJalali.take(7) // yyyy/MM
        val todayInvoices = invList.filter { it.invoice.jalaliDate == todayJalali }
        val monthInvoices = invList.filter { it.invoice.jalaliDate.startsWith(monthPrefix) }

        val totalSales = invList.sumOf { it.invoice.invoiceTotal }
        val totalPurchases = purchList.sumOf { it.totalCost }

        // Separate Cash vs Bank balances accurately
        val invCashIn = invList.filter { it.invoice.paymentMethod == PaymentMethod.CASH }.sumOf { it.invoice.amountPaid }
        val invBankIn = invList.filter { it.invoice.paymentMethod != PaymentMethod.CASH }.sumOf { it.invoice.amountPaid }
        val payCashIn = payList.filter { it.type == PaymentType.RECEIVE_FROM_CUSTOMER && it.method == PaymentMethod.CASH }.sumOf { it.amount }
        val payBankIn = payList.filter { it.type == PaymentType.RECEIVE_FROM_CUSTOMER && it.method != PaymentMethod.CASH }.sumOf { it.amount }

        val purchCashOut = purchList.filter { it.paymentMethod == PaymentMethod.CASH }.sumOf { it.amountPaid }
        val purchBankOut = purchList.filter { it.paymentMethod != PaymentMethod.CASH }.sumOf { it.amountPaid }
        val payCashOut = payList.filter { it.type == PaymentType.PAY_TO_SUPPLIER && it.method == PaymentMethod.CASH }.sumOf { it.amount }
        val payBankOut = payList.filter { it.type == PaymentType.PAY_TO_SUPPLIER && it.method != PaymentMethod.CASH }.sumOf { it.amount }

        val totalCollections = invCashIn + invBankIn + payCashIn + payBankIn
        val totalPayments = purchCashOut + purchBankOut + payCashOut + payBankOut

        val cashBalance = (sett?.initialCashBalance ?: 0L) + invCashIn + payCashIn - purchCashOut - payCashOut
        val bankBalance = (sett?.initialBankBalance ?: 0L) + invBankIn + payBankIn - purchBankOut - payBankOut

        // Gross profit using unitCostSnapshot (falling back to product's latest purchasePrice for older v1 rows)
        val prodCostMap = invRows.associate { it.product.id to it.product.purchasePrice }
        val totalItemRevenue = invList.sumOf { iw -> iw.items.sumOf { it.lineTotal } }
        val totalItemCost = invList.sumOf { iw ->
            iw.items.sumOf { item ->
                val costPerKg = if (item.unitCostSnapshot > 0L) item.unitCostSnapshot else (prodCostMap[item.productId] ?: 0L)
                (item.quantityKg * costPerKg).roundToLong()
            }
        }
        val totalDiscounts = invList.sumOf { it.invoice.discount }
        val grossProfit = (totalItemRevenue - totalDiscounts) - totalItemCost

        FinancialSummary(
            todaySales = todayInvoices.sumOf { it.invoice.invoiceTotal },
            todayInvoiceCount = todayInvoices.size,
            monthSales = monthInvoices.sumOf { it.invoice.invoiceTotal },
            monthInvoiceCount = monthInvoices.size,
            totalCustomerReceivables = balances.sumOf { it.customerReceivable.coerceAtLeast(0L) },
            totalSupplierPayables = balances.sumOf { it.supplierPayable.coerceAtLeast(0L) },
            totalSales = totalSales,
            totalPurchases = totalPurchases,
            totalCollections = totalCollections,
            totalPayments = totalPayments,
            cashBalance = cashBalance,
            bankBalance = bankBalance,
            grossProfit = grossProfit,
            inventoryValue = invRows.sumOf { it.inventoryValue },
            negativeStockCount = invRows.count { it.isNegative },
            lowStockCount = invRows.count { it.isLow }
        )
    }

    suspend fun computeCustomerPreviousBalance(customerId: Long, excludeInvoiceId: Long? = null): Long {
        val party = partyDao.getById(customerId) ?: return 0L
        val opening = if (party.type == PartyType.CUSTOMER || party.type == PartyType.BOTH) {
            party.openingBalance
        } else 0L
        val invNet = invoiceDao.getInvoicesForCustomer(customerId)
            .filter { excludeInvoiceId == null || it.id != excludeInvoiceId }
            .sumOf { it.invoiceTotal - it.amountPaid }
        val recvPayments = paymentDao.getPaymentsForPartyByType(customerId, PaymentType.RECEIVE_FROM_CUSTOMER)
            .sumOf { it.amount }
        return opening + invNet - recvPayments
    }

    suspend fun saveSalesInvoice(
        editingInvoiceId: Long?,
        customerId: Long,
        jalaliDate: String,
        epochMillis: Long,
        items: List<DraftInvoiceItem>,
        discount: Long,
        extraCost: Long = 0L,
        amountPaid: Long,
        paymentMethod: PaymentMethod = PaymentMethod.CASH,
        notes: String,
        clientRequestId: String? = null
    ): RepoResult<Long> {
        if (items.isEmpty()) return RepoResult.Error("حداقل یک کالا باید به فاکتور اضافه شود.")
        if (items.any { it.safeQuantityKg <= 0.0 || it.unitPrice <= 0L }) {
            return RepoResult.Error("مقدار و قیمت تمام ردیف‌ها باید بزرگتر از صفر باشد.")
        }

        return try {
            val savedId = db.withTransaction {
                if (editingInvoiceId == null && !clientRequestId.isNullOrBlank()) {
                    if (invoiceDao.countByClientRequestId(clientRequestId) > 0) {
                        throw IllegalStateException("این فاکتور قبلاً ثبت شده است (جلوگیری از ثبت تکراری).")
                    }
                }
                val customer = partyDao.getById(customerId)
                    ?: throw IllegalStateException("مشتری انتخاب‌شده یافت نشد.")
                val currentSettings = settingsDao.getSettings() ?: BusinessSettingsEntity()

                val subtotal = items.sumOf { it.lineTotal }
                val safeDiscount = discount.coerceIn(0L, subtotal)
                val safeExtraCost = extraCost.coerceAtLeast(0L)
                val invoiceTotal = subtotal - safeDiscount + safeExtraCost
                val previousBalance = computeCustomerPreviousBalance(customerId, excludeInvoiceId = editingInvoiceId)
                val finalPayable = invoiceTotal + previousBalance
                val remainingDebt = finalPayable - amountPaid

                val now = System.currentTimeMillis()
                val invoiceId: Long
                if (editingInvoiceId == null) {
                    val number = "${currentSettings.invoicePrefix}-${currentSettings.nextInvoiceSeq}"
                    invoiceId = invoiceDao.insertInvoice(
                        SalesInvoiceEntity(
                            invoiceNumber = number,
                            customerId = customer.id,
                            customerNameSnapshot = customer.name,
                            shopNameSnapshot = customer.shopName,
                            phoneSnapshot = customer.phone,
                            addressSnapshot = customer.address,
                            jalaliDate = jalaliDate,
                            epochMillis = epochMillis,
                            subtotal = subtotal,
                            discount = safeDiscount,
                            extraCost = safeExtraCost,
                            invoiceTotal = invoiceTotal,
                            previousBalance = previousBalance,
                            finalPayable = finalPayable,
                            amountPaid = amountPaid,
                            paymentMethod = paymentMethod,
                            remainingDebt = remainingDebt,
                            notes = notes.trim(),
                            clientRequestId = clientRequestId,
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                    settingsDao.saveSettings(
                        currentSettings.copy(nextInvoiceSeq = currentSettings.nextInvoiceSeq + 1)
                    )
                } else {
                    val existing = invoiceDao.getByIdWithItems(editingInvoiceId)?.invoice
                        ?: throw IllegalStateException("فاکتور مورد نظر یافت نشد.")
                    invoiceDao.updateInvoice(
                        existing.copy(
                            customerId = customer.id,
                            customerNameSnapshot = customer.name,
                            shopNameSnapshot = customer.shopName,
                            phoneSnapshot = customer.phone,
                            addressSnapshot = customer.address,
                            jalaliDate = jalaliDate,
                            epochMillis = epochMillis,
                            subtotal = subtotal,
                            discount = safeDiscount,
                            extraCost = safeExtraCost,
                            invoiceTotal = invoiceTotal,
                            previousBalance = previousBalance,
                            finalPayable = finalPayable,
                            amountPaid = amountPaid,
                            paymentMethod = paymentMethod,
                            remainingDebt = remainingDebt,
                            notes = notes.trim(),
                            updatedAt = now
                        )
                    )
                    invoiceDao.deleteItemsByInvoiceId(editingInvoiceId)
                    invoiceId = editingInvoiceId
                }

                // Store unitCostSnapshot at sale time so gross profit stays historically accurate
                val entityItems = items.map { draft ->
                    val currentCost = productDao.getById(draft.productId)?.purchasePrice ?: 0L
                    SalesInvoiceItemEntity(
                        invoiceId = invoiceId,
                        productId = draft.productId,
                        productNameSnapshot = draft.productName,
                        quantityKg = draft.safeQuantityKg,
                        unitPrice = draft.unitPrice,
                        unitCostSnapshot = currentCost,
                        lineTotal = draft.lineTotal
                    )
                }
                invoiceDao.insertItems(entityItems)
                invoiceId
            }
            RepoResult.Success(savedId)
        } catch (e: Exception) {
            RepoResult.Error(e.message ?: "خطا در ذخیره فاکتور فروش")
        }
    }

    suspend fun deleteSalesInvoice(invoiceId: Long): RepoResult<Unit> = try {
        db.withTransaction {
            invoiceDao.deleteInvoiceById(invoiceId)
        }
        RepoResult.Success(Unit)
    } catch (e: Exception) {
        RepoResult.Error("امکان حذف فاکتور وجود ندارد.")
    }

    suspend fun getInvoiceWithItems(invoiceId: Long): SalesInvoiceWithItems? =
        invoiceDao.getByIdWithItems(invoiceId)

    suspend fun savePurchase(
        editingId: Long?,
        supplierId: Long,
        productId: Long,
        jalaliDate: String,
        epochMillis: Long,
        quantityKg: Double,
        unitPrice: Long,
        amountPaid: Long,
        paymentMethod: PaymentMethod = PaymentMethod.BANK_TRANSFER,
        notes: String,
        clientRequestId: String? = null
    ): RepoResult<Long> {
        val safeQty = ((quantityKg * 100.0).roundToLong() / 100.0)
        if (safeQty <= 0.0 || unitPrice <= 0L) {
            return RepoResult.Error("مقدار و قیمت خرید باید بزرگتر از صفر باشد.")
        }
        return try {
            val id = db.withTransaction {
                if (editingId == null && !clientRequestId.isNullOrBlank()) {
                    if (purchaseDao.countByClientRequestId(clientRequestId) > 0) {
                        throw IllegalStateException("این خرید قبلاً ثبت شده است (جلوگیری از ثبت تکراری).")
                    }
                }
                val totalCost = (safeQty * unitPrice).roundToLong()
                val remaining = totalCost - amountPaid
                val currentSettings = settingsDao.getSettings() ?: BusinessSettingsEntity()

                val savedId = if (editingId == null) {
                    val number = "PR-${currentSettings.nextPurchaseSeq}"
                    val newId = purchaseDao.insert(
                        PurchaseEntity(
                            purchaseNumber = number,
                            supplierId = supplierId,
                            productId = productId,
                            jalaliDate = jalaliDate,
                            epochMillis = epochMillis,
                            quantityKg = safeQty,
                            unitPrice = unitPrice,
                            totalCost = totalCost,
                            amountPaid = amountPaid,
                            paymentMethod = paymentMethod,
                            remainingPayable = remaining,
                            notes = notes.trim(),
                            clientRequestId = clientRequestId
                        )
                    )
                    settingsDao.saveSettings(
                        currentSettings.copy(nextPurchaseSeq = currentSettings.nextPurchaseSeq + 1)
                    )
                    newId
                } else {
                    val old = purchaseDao.getById(editingId)
                    purchaseDao.update(
                        PurchaseEntity(
                            id = editingId,
                            purchaseNumber = old?.purchaseNumber ?: "PR-$editingId",
                            supplierId = supplierId,
                            productId = productId,
                            jalaliDate = jalaliDate,
                            epochMillis = epochMillis,
                            quantityKg = safeQty,
                            unitPrice = unitPrice,
                            totalCost = totalCost,
                            amountPaid = amountPaid,
                            paymentMethod = paymentMethod,
                            remainingPayable = remaining,
                            notes = notes.trim(),
                            clientRequestId = old?.clientRequestId,
                            createdAt = old?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                    editingId
                }
                productDao.updatePurchasePrice(productId, unitPrice)
                savedId
            }
            RepoResult.Success(id)
        } catch (e: Exception) {
            RepoResult.Error(e.message ?: "خطا در ثبت خرید")
        }
    }

    suspend fun deletePurchase(id: Long): RepoResult<Unit> = try {
        db.withTransaction { purchaseDao.deleteById(id) }
        RepoResult.Success(Unit)
    } catch (e: Exception) {
        RepoResult.Error("امکان حذف سند خرید وجود ندارد.")
    }

    suspend fun savePayment(
        partyId: Long,
        type: PaymentType,
        method: PaymentMethod,
        amount: Long,
        jalaliDate: String,
        epochMillis: Long,
        description: String,
        clientRequestId: String? = null,
        allowDuplicateCheckOverride: Boolean = false
    ): RepoResult<Long> {
        if (amount <= 0L) return RepoResult.Error("مبلغ باید بزرگتر از صفر باشد.")
        return try {
            val id = db.withTransaction {
                if (!clientRequestId.isNullOrBlank() && paymentDao.countByClientRequestId(clientRequestId) > 0) {
                    throw IllegalStateException("این تراکنش قبلاً ثبت شده است (جلوگیری از ثبت تکراری).")
                }
                if (!allowDuplicateCheckOverride) {
                    val thirtySecondsAgo = System.currentTimeMillis() - 30_000L
                    if (paymentDao.countRecentDuplicate(partyId, type, amount, jalaliDate, thirtySecondsAgo) > 0) {
                        throw IllegalStateException("تراکنش مشابهی همین الان ثبت شده است. برای جلوگیری از ثبت دوباره متوقف شد.")
                    }
                }
                val currentSettings = settingsDao.getSettings() ?: BusinessSettingsEntity()
                val prefix = if (type == PaymentType.RECEIVE_FROM_CUSTOMER) "RC" else "PY"
                val ref = "$prefix-${currentSettings.nextPaymentSeq}"
                val newId = paymentDao.insert(
                    PaymentEntity(
                        referenceNumber = ref,
                        partyId = partyId,
                        type = type,
                        method = method,
                        amount = amount,
                        jalaliDate = jalaliDate,
                        epochMillis = epochMillis,
                        description = description.trim(),
                        clientRequestId = clientRequestId
                    )
                )
                settingsDao.saveSettings(
                    currentSettings.copy(nextPaymentSeq = currentSettings.nextPaymentSeq + 1)
                )
                newId
            }
            RepoResult.Success(id)
        } catch (e: Exception) {
            RepoResult.Error(e.message ?: "خطا در ثبت تراکنش")
        }
    }

    suspend fun deletePayment(id: Long): RepoResult<Unit> = try {
        db.withTransaction { paymentDao.deleteById(id) }
        RepoResult.Success(Unit)
    } catch (e: Exception) {
        RepoResult.Error("امکان حذف سند دریافت/پرداخت وجود ندارد.")
    }

    suspend fun saveParty(party: PartyEntity): RepoResult<Long> {
        if (party.name.isBlank()) return RepoResult.Error("نام شخص الزامی است.")
        return try {
            val id = if (party.id == 0L) {
                partyDao.insert(party.copy(name = party.name.trim(), shopName = party.shopName.trim()))
            } else {
                partyDao.update(party.copy(name = party.name.trim(), shopName = party.shopName.trim()))
                party.id
            }
            RepoResult.Success(id)
        } catch (e: Exception) {
            RepoResult.Error("خطا در ذخیره اطلاعات شخص")
        }
    }

    suspend fun deleteParty(party: PartyEntity): RepoResult<Unit> = try {
        db.withTransaction {
            val used = partyDao.countInvoicesForParty(party.id) +
                partyDao.countPurchasesForParty(party.id) +
                partyDao.countPaymentsForParty(party.id)
            if (used > 0) {
                throw IllegalStateException("این شخص دارای تراکنش ثبت‌شده است و امکان حذف آن وجود ندارد.")
            }
            partyDao.delete(party)
        }
        RepoResult.Success(Unit)
    } catch (e: Exception) {
        RepoResult.Error(e.message ?: "خطا در حذف شخص")
    }

    suspend fun saveProduct(product: ProductEntity): RepoResult<Long> {
        if (product.name.isBlank()) return RepoResult.Error("نام کالا الزامی است.")
        return try {
            val id = if (product.id == 0L) {
                productDao.insert(product.copy(name = product.name.trim()))
            } else {
                productDao.update(product.copy(name = product.name.trim()))
                product.id
            }
            RepoResult.Success(id)
        } catch (e: Exception) {
            RepoResult.Error("خطا در ذخیره اطلاعات کالا")
        }
    }

    suspend fun deleteProduct(product: ProductEntity): RepoResult<Unit> = try {
        db.withTransaction {
            val used = productDao.countInvoiceItemsForProduct(product.id) +
                productDao.countPurchasesForProduct(product.id)
            if (used > 0) {
                throw IllegalStateException("این کالا در فاکتور یا خرید استفاده شده و امکان حذف آن نیست.")
            }
            productDao.delete(product)
        }
        RepoResult.Success(Unit)
    } catch (e: Exception) {
        RepoResult.Error(e.message ?: "خطا در حذف کالا")
    }

    suspend fun saveSettings(settings: BusinessSettingsEntity): RepoResult<Unit> = try {
        settingsDao.saveSettings(settings.copy(id = 1))
        RepoResult.Success(Unit)
    } catch (e: Exception) {
        RepoResult.Error("خطا در ذخیره تنظیمات")
    }
}
