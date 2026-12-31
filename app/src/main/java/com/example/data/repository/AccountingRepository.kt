package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.*
import com.example.util.PersianDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlin.math.roundToLong

data class DraftInvoiceItem(
    val productId: Long,
    val productName: String,
    val quantityKg: Double,
    val unitPrice: Long
) {
    // تمام وزن‌های فاکتور با دقت دو رقم اعشار نگهداری می‌شوند.
    val safeQuantityKg: Double
        get() = ((quantityKg * 100.0).roundToLong() / 100.0)

    val lineTotal: Long
        get() = (safeQuantityKg * unitPrice).roundToLong()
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
    val weekSales: Long,
    val weekInvoiceCount: Int,
    val monthSales: Long,
    val monthInvoiceCount: Int,
    val yearSales: Long,
    val yearInvoiceCount: Int,
    val totalCustomerReceivables: Long,
    val totalCustomerCredits: Long,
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
    val deltaAmount: Long,
    val kind: LedgerKind
)

enum class LedgerKind {
    OPENING, SALES_INVOICE, PURCHASE, PAYMENT_RECEIVED, PAYMENT_PAID
}

/**
 * Repository محلی برنامه پروتئین سما بر پایه Room.
 * اطلاعات فقط روی همین دستگاه نگهداری می‌شوند.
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

        prods.map { product ->
            val boughtRaw = purchasedMap[product.id] ?: 0.0
            val soldRaw = soldMap[product.id] ?: 0.0
            val bought = roundKg(boughtRaw)
            val sold = roundKg(soldRaw)
            val current = roundKg(product.initialStockKg + boughtRaw - soldRaw)
            val value = (current.coerceAtLeast(0.0) * product.purchasePrice).roundToLong()

            InventoryRow(
                product = product,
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
            val customerOpening =
                if (party.type == PartyType.CUSTOMER || party.type == PartyType.BOTH) {
                    party.openingBalance
                } else 0L

            val supplierOpening =
                if (party.type == PartyType.SUPPLIER) party.openingBalance else 0L

            val invoiceNet = invByCustomer[party.id]
                ?.sumOf { it.invoice.invoiceTotal - it.invoice.amountPaid } ?: 0L

            val receivedPayments = payByParty[party.id]
                ?.filter { it.type == PaymentType.RECEIVE_FROM_CUSTOMER }
                ?.sumOf { it.amount } ?: 0L

            val purchaseNet = purchBySupplier[party.id]
                ?.sumOf { it.totalCost - it.amountPaid } ?: 0L

            val paidPayments = payByParty[party.id]
                ?.filter { it.type == PaymentType.PAY_TO_SUPPLIER }
                ?.sumOf { it.amount } ?: 0L

            // مانده منفی مشتری، اعتبار اوست و عمداً حذف یا صفر نمی‌شود.
            PartyBalanceSummary(
                party = party,
                customerReceivable = customerOpening + invoiceNet - receivedPayments,
                supplierPayable = supplierOpening + purchaseNet - paidPayments
            )
        }
    }

    fun financialSummary(todayJalali: String): Flow<FinancialSummary> = combine(
        partyBalances, invoices, purchases, payments, inventoryRows, settings
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val balances = args[0] as List<PartyBalanceSummary>
        @Suppress("UNCHECKED_CAST")
        val invoiceList = args[1] as List<SalesInvoiceWithItems>
        @Suppress("UNCHECKED_CAST")
        val purchaseList = args[2] as List<PurchaseEntity>
        @Suppress("UNCHECKED_CAST")
        val paymentList = args[3] as List<PaymentEntity>
        @Suppress("UNCHECKED_CAST")
        val inventoryList = args[4] as List<InventoryRow>
        val businessSettings = args[5] as BusinessSettingsEntity?

        val normalizedToday = normalizeJalaliDate(todayJalali)
        val weekStart = normalizeJalaliDate(PersianDate.startOfJalaliWeek(todayJalali))
        val monthPrefix = normalizedToday.take(7)
        val yearPrefix = normalizedToday.take(4)

        // گزارش فروش بر اساس تاریخ صدور فاکتور است، نه تاریخ دریافت وجه.
        val todayInvoices = invoiceList.filter {
            normalizeJalaliDate(it.invoice.jalaliDate) == normalizedToday
        }
        val weekInvoices = invoiceList.filter {
            val date = normalizeJalaliDate(it.invoice.jalaliDate)
            date >= weekStart && date <= normalizedToday
        }
        val monthInvoices = invoiceList.filter {
            normalizeJalaliDate(it.invoice.jalaliDate).startsWith(monthPrefix)
        }
        val yearInvoices = invoiceList.filter {
            normalizeJalaliDate(it.invoice.jalaliDate).startsWith(yearPrefix)
        }

        val totalSales = invoiceList.sumOf { it.invoice.invoiceTotal }
        val totalPurchases = purchaseList.sumOf { it.totalCost }

        val invoiceCashIn = invoiceList
            .filter { it.invoice.paymentMethod == PaymentMethod.CASH }
            .sumOf { it.invoice.amountPaid }
        val invoiceBankIn = invoiceList
            .filter { it.invoice.paymentMethod != PaymentMethod.CASH }
            .sumOf { it.invoice.amountPaid }

        val paymentCashIn = paymentList
            .filter {
                it.type == PaymentType.RECEIVE_FROM_CUSTOMER &&
                    it.method == PaymentMethod.CASH
            }.sumOf { it.amount }
        val paymentBankIn = paymentList
            .filter {
                it.type == PaymentType.RECEIVE_FROM_CUSTOMER &&
                    it.method != PaymentMethod.CASH
            }.sumOf { it.amount }

        val purchaseCashOut = purchaseList
            .filter { it.paymentMethod == PaymentMethod.CASH }
            .sumOf { it.amountPaid }
        val purchaseBankOut = purchaseList
            .filter { it.paymentMethod != PaymentMethod.CASH }
            .sumOf { it.amountPaid }

        val paymentCashOut = paymentList
            .filter {
                it.type == PaymentType.PAY_TO_SUPPLIER &&
                    it.method == PaymentMethod.CASH
            }.sumOf { it.amount }
        val paymentBankOut = paymentList
            .filter {
                it.type == PaymentType.PAY_TO_SUPPLIER &&
                    it.method != PaymentMethod.CASH
            }.sumOf { it.amount }

        val totalCollections = invoiceCashIn + invoiceBankIn + paymentCashIn + paymentBankIn
        val totalPayments = purchaseCashOut + purchaseBankOut + paymentCashOut + paymentBankOut

        val cashBalance = (businessSettings?.initialCashBalance ?: 0L) +
            invoiceCashIn + paymentCashIn - purchaseCashOut - paymentCashOut
        val bankBalance = (businessSettings?.initialBankBalance ?: 0L) +
            invoiceBankIn + paymentBankIn - purchaseBankOut - paymentBankOut

        val productCostMap = inventoryList.associate {
            it.product.id to it.product.purchasePrice
        }

        val totalItemRevenue = invoiceList.sumOf { invoiceWithItems ->
            invoiceWithItems.items.sumOf { it.lineTotal }
        }
        val totalItemCost = invoiceList.sumOf { invoiceWithItems ->
            invoiceWithItems.items.sumOf { item ->
                val costPerKg = if (item.unitCostSnapshot > 0L) {
                    item.unitCostSnapshot
                } else {
                    productCostMap[item.productId] ?: 0L
                }
                (item.quantityKg * costPerKg).roundToLong()
            }
        }
        val totalDiscounts = invoiceList.sumOf { it.invoice.discount }
        val grossProfit = totalItemRevenue - totalDiscounts - totalItemCost

        FinancialSummary(
            todaySales = todayInvoices.sumOf { it.invoice.invoiceTotal },
            todayInvoiceCount = todayInvoices.size,
            weekSales = weekInvoices.sumOf { it.invoice.invoiceTotal },
            weekInvoiceCount = weekInvoices.size,
            monthSales = monthInvoices.sumOf { it.invoice.invoiceTotal },
            monthInvoiceCount = monthInvoices.size,
            yearSales = yearInvoices.sumOf { it.invoice.invoiceTotal },
            yearInvoiceCount = yearInvoices.size,
            totalCustomerReceivables = balances.sumOf {
                it.customerReceivable.coerceAtLeast(0L)
            },
            totalCustomerCredits = balances.sumOf {
                if (it.customerReceivable < 0L) -it.customerReceivable else 0L
            },
            totalSupplierPayables = balances.sumOf {
                it.supplierPayable.coerceAtLeast(0L)
            },
            totalSales = totalSales,
            totalPurchases = totalPurchases,
            totalCollections = totalCollections,
            totalPayments = totalPayments,
            cashBalance = cashBalance,
            bankBalance = bankBalance,
            grossProfit = grossProfit,
            inventoryValue = inventoryList.sumOf { it.inventoryValue },
            negativeStockCount = inventoryList.count { it.isNegative },
            lowStockCount = inventoryList.count { it.isLow }
        )
    }

    suspend fun computeCustomerPreviousBalance(
        customerId: Long,
        excludeInvoiceId: Long? = null
    ): Long {
        val party = partyDao.getById(customerId) ?: return 0L
        val opening = if (party.type == PartyType.CUSTOMER || party.type == PartyType.BOTH) {
            party.openingBalance
        } else 0L

        val invoiceNet = invoiceDao.getInvoicesForCustomer(customerId)
            .filter { excludeInvoiceId == null || it.id != excludeInvoiceId }
            .sumOf { it.invoiceTotal - it.amountPaid }

        val receivedPayments = paymentDao
            .getPaymentsForPartyByType(customerId, PaymentType.RECEIVE_FROM_CUSTOMER)
            .sumOf { it.amount }

        return opening + invoiceNet - receivedPayments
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
        if (items.isEmpty()) {
            return RepoResult.Error("حداقل یک کالا باید به فاکتور اضافه شود.")
        }
        if (items.any { it.safeQuantityKg <= 0.0 || it.unitPrice <= 0L }) {
            return RepoResult.Error("مقدار و قیمت تمام ردیف‌ها باید بزرگتر از صفر باشد.")
        }
        if (amountPaid < 0L) {
            return RepoResult.Error("مبلغ دریافتی نمی‌تواند منفی باشد.")
        }

        return try {
            val savedId = db.withTransaction {
                if (editingInvoiceId == null && !clientRequestId.isNullOrBlank()) {
                    if (invoiceDao.countByClientRequestId(clientRequestId) > 0) {
                        throw IllegalStateException(
                            "این فاکتور قبلاً ثبت شده است (جلوگیری از ثبت تکراری)."
                        )
                    }
                }

                val customer = partyDao.getById(customerId)
                    ?: throw IllegalStateException("مشتری انتخاب‌شده یافت نشد.")
                val currentSettings = settingsDao.getSettings() ?: BusinessSettingsEntity()

                val subtotal = items.sumOf { it.lineTotal }
                val safeDiscount = discount.coerceIn(0L, subtotal)
                val safeExtraCost = extraCost.coerceAtLeast(0L)
                val invoiceTotal = subtotal - safeDiscount + safeExtraCost
                val previousBalance = computeCustomerPreviousBalance(
                    customerId,
                    excludeInvoiceId = editingInvoiceId
                )
                val finalPayable = invoiceTotal + previousBalance

                // پرداخت بیش از بدهی مجاز است؛ مانده منفی به‌عنوان اعتبار مشتری ثبت می‌شود.
                val remainingDebt = finalPayable - amountPaid

                val now = System.currentTimeMillis()
                val invoiceId: Long

                if (editingInvoiceId == null) {
                    // شماره فاکتور: سال + ماه + روز + شماره ترتیبی همان روز.
                    // برای جلوگیری از تکرار، بیشترین شماره موجود همان روز بررسی می‌شود.
                    val dateDigits = normalizeJalaliDate(jalaliDate).replace("/", "")
                    if (!dateDigits.matches(Regex("""\d{8}"""))) {
                        throw IllegalArgumentException(
                            "تاریخ فاکتور معتبر نیست؛ تاریخ باید به‌صورت سال/ماه/روز باشد."
                        )
                    }

                    val existingInvoices = invoiceDao.observeAllWithItems().first()
                    val dailyPrefix = dateDigits
                    val nextDailySequence = (existingInvoices
                        .asSequence()
                        .map { it.invoice.invoiceNumber }
                        .filter { number ->
                            number.startsWith(dailyPrefix) &&
                                number.length == dailyPrefix.length + 3
                        }
                        .mapNotNull { number ->
                            number.takeLast(3).toIntOrNull()
                        }
                        .maxOrNull() ?: 0) + 1

                    val number = dailyPrefix + nextDailySequence.toString().padStart(3, '0')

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
                        currentSettings.copy(
                            nextInvoiceSeq = currentSettings.nextInvoiceSeq + 1
                        )
                    )
                    invoiceId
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
                    invoiceId
                }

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
        db.withTransaction { invoiceDao.deleteInvoiceById(invoiceId) }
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
        val safeQuantity = roundKg(quantityKg)
        if (safeQuantity <= 0.0 || unitPrice <= 0L) {
            return RepoResult.Error("مقدار خرید و قیمت باید بزرگتر از صفر باشند.")
        }
        if (amountPaid < 0L) {
            return RepoResult.Error("مبلغ پرداختی نمی‌تواند منفی باشد.")
        }

        return try {
            val id = db.withTransaction {
                if (editingId == null && !clientRequestId.isNullOrBlank()) {
                    if (purchaseDao.countByClientRequestId(clientRequestId) > 0) {
                        throw IllegalStateException(
                            "این خرید قبلاً ثبت شده است (جلوگیری از ثبت تکراری)."
                        )
                    }
                }

                val totalCost = (safeQuantity * unitPrice).roundToLong()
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
                            quantityKg = safeQuantity,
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
                        currentSettings.copy(
                            nextPurchaseSeq = currentSettings.nextPurchaseSeq + 1
                        )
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
                            quantityKg = safeQuantity,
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
        if (amount <= 0L) {
            return RepoResult.Error("مبلغ باید بزرگتر از صفر باشد.")
        }

        return try {
            val id = db.withTransaction {
                if (!clientRequestId.isNullOrBlank() &&
                    paymentDao.countByClientRequestId(clientRequestId) > 0
                ) {
                    throw IllegalStateException(
                        "این تراکنش قبلاً ثبت شده است (جلوگیری از ثبت تکراری)."
                    )
                }

                if (!allowDuplicateCheckOverride) {
                    val thirtySecondsAgo = System.currentTimeMillis() - 30_000L
                    if (paymentDao.countRecentDuplicate(
                            partyId, type, amount, jalaliDate, thirtySecondsAgo
                        ) > 0
                    ) {
                        throw IllegalStateException(
                            "تراکنش مشابهی همین الان ثبت شده است. برای جلوگیری از ثبت دوباره متوقف شد."
                        )
                    }
                }

                val currentSettings = settingsDao.getSettings() ?: BusinessSettingsEntity()
                val prefix = if (type == PaymentType.RECEIVE_FROM_CUSTOMER) "RC" else "PY"
                val reference = "$prefix-${currentSettings.nextPaymentSeq}"

                val newId = paymentDao.insert(
                    PaymentEntity(
                        referenceNumber = reference,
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
                    currentSettings.copy(
                        nextPaymentSeq = currentSettings.nextPaymentSeq + 1
                    )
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
                partyDao.insert(
                    party.copy(name = party.name.trim(), shopName = party.shopName.trim())
                )
            } else {
                partyDao.update(
                    party.copy(name = party.name.trim(), shopName = party.shopName.trim())
                )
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
                throw IllegalStateException(
                    "این شخص دارای تراکنش ثبت‌شده است و امکان حذف آن وجود ندارد."
                )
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
                throw IllegalStateException(
                    "این کالا در فاکتور یا خرید استفاده شده و امکان حذف آن نیست."
                )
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

    private fun roundKg(value: Double): Double =
        (value * 100.0).roundToLong() / 100.0

    private fun normalizeJalaliDate(value: String): String {
        val parts = value.trim().replace('-', '/').split('/')
        if (parts.size != 3) return value.trim()
        return "${parts[0].padStart(4, '0')}/${parts[1].padStart(2, '0')}/${parts[2].padStart(2, '0')}"
    }
}
