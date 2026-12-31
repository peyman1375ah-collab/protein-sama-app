package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.repository.*
import com.example.util.BackupManager
import com.example.util.InvoicePdfExporter
import com.example.util.PersianDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

sealed class AppDestination {
    data object Dashboard : AppDestination()
    data object Invoices : AppDestination()
    data class InvoiceEditor(val invoiceId: Long? = null) : AppDestination()
    data class InvoiceDetail(val invoiceId: Long) : AppDestination()
    data object Purchases : AppDestination()
    data object Payments : AppDestination()
    data object Parties : AppDestination()
    data class PartyDetail(val partyId: Long) : AppDestination()
    data object Inventory : AppDestination()
    data object Reports : AppDestination()
}

data class UiMessage(val id: Long = System.nanoTime(), val text: String, val isError: Boolean = false)

class ProteinSamaViewModel(application: Application) : AndroidViewModel(application) {
    private val db = ProteinSamaDatabase.getInstance(application)
    val repository = AccountingRepository(db)

    val todayJalali: String = PersianDate.todayString()

    val parties: StateFlow<List<PartyEntity>> = repository.parties
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val products: StateFlow<List<ProductEntity>> = repository.products
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val invoices: StateFlow<List<SalesInvoiceWithItems>> = repository.invoices
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val purchases: StateFlow<List<PurchaseEntity>> = repository.purchases
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val payments: StateFlow<List<PaymentEntity>> = repository.payments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val inventoryRows: StateFlow<List<InventoryRow>> = repository.inventoryRows
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val partyBalances: StateFlow<List<PartyBalanceSummary>> = repository.partyBalances
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<BusinessSettingsEntity> = repository.settings
        .map { it ?: BusinessSettingsEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BusinessSettingsEntity())

    val financialSummary: StateFlow<FinancialSummary> = repository.financialSummary(todayJalali)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            FinancialSummary(
    0, 0, 0, 0, 0, 0, 0,
    0, 0, 0, 0, 0, 0, 0,
    0, 0, 0, 0, 0, 0, 0
)
        )

    private val _message = MutableStateFlow<UiMessage?>(null)
    val message: StateFlow<UiMessage?> = _message.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    private fun showSuccess(text: String) {
        _message.value = UiMessage(text = text, isError = false)
    }

    private fun showError(text: String) {
        _message.value = UiMessage(text = text, isError = true)
    }

    suspend fun getCustomerPreviousBalance(customerId: Long, excludeInvoiceId: Long? = null): Long =
        repository.computeCustomerPreviousBalance(customerId, excludeInvoiceId)

    fun saveInvoice(
        editingInvoiceId: Long?,
        customerId: Long,
        jalaliDate: String,
        epochMillis: Long,
        items: List<DraftInvoiceItem>,
        discount: Long,
        extraCost: Long,
        amountPaid: Long,
        paymentMethod: PaymentMethod,
        notes: String,
        onSaved: (Long) -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                when (val res = repository.saveSalesInvoice(
                    editingInvoiceId = editingInvoiceId,
                    customerId = customerId,
                    jalaliDate = jalaliDate,
                    epochMillis = epochMillis,
                    items = items,
                    discount = discount,
                    extraCost = extraCost,
                    amountPaid = amountPaid,
                    paymentMethod = paymentMethod,
                    notes = notes,
                    clientRequestId = if (editingInvoiceId == null) UUID.randomUUID().toString() else null
                )) {
                    is RepoResult.Success -> {
                        showSuccess(if (editingInvoiceId == null) "فاکتور فروش با موفقیت ثبت شد." else "تغییرات فاکتور ذخیره شد.")
                        onSaved(res.data)
                    }
                    is RepoResult.Error -> showError(res.messageFa)
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deleteInvoice(invoiceId: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = repository.deleteSalesInvoice(invoiceId)) {
                is RepoResult.Success -> {
                    showSuccess("فاکتور فروش حذف شد و موجودی و حساب مشتری اصلاح گردید.")
                    onDeleted()
                }
                is RepoResult.Error -> showError(res.messageFa)
            }
        }
    }

    fun savePurchase(
        editingId: Long?,
        supplierId: Long,
        productId: Long,
        jalaliDate: String,
        epochMillis: Long,
        quantityKg: Double,
        unitPrice: Long,
        amountPaid: Long,
        paymentMethod: PaymentMethod,
        notes: String,
        onSaved: () -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                when (val res = repository.savePurchase(
                    editingId = editingId,
                    supplierId = supplierId,
                    productId = productId,
                    jalaliDate = jalaliDate,
                    epochMillis = epochMillis,
                    quantityKg = quantityKg,
                    unitPrice = unitPrice,
                    amountPaid = amountPaid,
                    paymentMethod = paymentMethod,
                    notes = notes,
                    clientRequestId = if (editingId == null) UUID.randomUUID().toString() else null
                )) {
                    is RepoResult.Success -> {
                        showSuccess("خرید ثبت شد و موجودی انبار به‌روزرسانی گردید.")
                        onSaved()
                    }
                    is RepoResult.Error -> showError(res.messageFa)
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deletePurchase(id: Long) {
        viewModelScope.launch {
            when (val res = repository.deletePurchase(id)) {
                is RepoResult.Success -> showSuccess("سند خرید حذف و موجودی اصلاح شد.")
                is RepoResult.Error -> showError(res.messageFa)
            }
        }
    }

    fun savePayment(
        partyId: Long,
        type: PaymentType,
        method: PaymentMethod,
        amount: Long,
        jalaliDate: String,
        epochMillis: Long,
        description: String,
        onSaved: () -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                when (val res = repository.savePayment(
                    partyId = partyId,
                    type = type,
                    method = method,
                    amount = amount,
                    jalaliDate = jalaliDate,
                    epochMillis = epochMillis,
                    description = description,
                    clientRequestId = UUID.randomUUID().toString()
                )) {
                    is RepoResult.Success -> {
                        val label = if (type == PaymentType.RECEIVE_FROM_CUSTOMER) "دریافت وجه" else "پرداخت وجه"
                        showSuccess("$label با موفقیت ثبت شد و مانده حساب به‌روز شد.")
                        onSaved()
                    }
                    is RepoResult.Error -> showError(res.messageFa)
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deletePayment(id: Long) {
        viewModelScope.launch {
            when (val res = repository.deletePayment(id)) {
                is RepoResult.Success -> showSuccess("سند حذف و مانده حساب اصلاح شد.")
                is RepoResult.Error -> showError(res.messageFa)
            }
        }
    }

    fun saveParty(party: PartyEntity, onSaved: () -> Unit) {
        viewModelScope.launch {
            when (val res = repository.saveParty(party)) {
                is RepoResult.Success -> {
                    showSuccess("اطلاعات شخص ذخیره شد.")
                    onSaved()
                }
                is RepoResult.Error -> showError(res.messageFa)
            }
        }
    }

    fun deleteParty(party: PartyEntity, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            when (val res = repository.deleteParty(party)) {
                is RepoResult.Success -> {
                    showSuccess("شخص حذف شد.")
                    onDeleted()
                }
                is RepoResult.Error -> showError(res.messageFa)
            }
        }
    }

    fun saveProduct(product: ProductEntity, onSaved: () -> Unit) {
        viewModelScope.launch {
            when (val res = repository.saveProduct(product)) {
                is RepoResult.Success -> {
                    showSuccess("اطلاعات کالا ذخیره شد.")
                    onSaved()
                }
                is RepoResult.Error -> showError(res.messageFa)
            }
        }
    }

    fun deleteProduct(product: ProductEntity) {
        viewModelScope.launch {
            when (val res = repository.deleteProduct(product)) {
                is RepoResult.Success -> showSuccess("کالا از انبار حذف شد.")
                is RepoResult.Error -> showError(res.messageFa)
            }
        }
    }

    fun saveSettings(newSettings: BusinessSettingsEntity, onSaved: () -> Unit) {
        viewModelScope.launch {
            when (val res = repository.saveSettings(newSettings)) {
                is RepoResult.Success -> {
                    showSuccess("تنظیمات کسب‌وکار ذخیره شد.")
                    onSaved()
                }
                is RepoResult.Error -> showError(res.messageFa)
            }
        }
    }

    fun exportBackupToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val json = BackupManager.exportToJson(db)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("دسترسی به مسیر ذخیره‌سازی ناموفق بود.")
                }
                showSuccess("نسخه پشتیبان با موفقیت ذخیره شد.")
            } catch (e: Exception) {
                showError(e.message ?: "خطا در تهیه نسخه پشتیبان")
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun restoreBackupFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val json = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: throw IllegalStateException("امکان خواندن فایل پشتیبان وجود ندارد.")
                }
                val result = BackupManager.restoreFromJson(db, json)
                result.onSuccess {
                    showSuccess("اطلاعات از نسخه پشتیبان با موفقیت بازیابی شد.")
                }.onFailure { err ->
                    showError("بازیابی ناموفق بود (اطلاعات قبلی حفظ شد): ${err.message ?: "فایل نامعتبر"}")
                }
            } catch (e: Exception) {
                showError("خطا در خواندن فایل پشتیبان (اطلاعات قبلی حفظ شد).")
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun exportAndShareInvoicePdf(context: Context, invoiceWithItems: SalesInvoiceWithItems) {
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val file = InvoicePdfExporter.generateInvoicePdf(context, invoiceWithItems, settings.value)
                InvoicePdfExporter.shareFile(context, file, "application/pdf", "اشتراک‌گذاری فاکتور PDF")
            } catch (e: Exception) {
                showError("خطا در تولید فایل PDF فاکتور")
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun printInvoicePdf(context: Context, invoiceWithItems: SalesInvoiceWithItems) {
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val file = InvoicePdfExporter.generateInvoicePdf(context, invoiceWithItems, settings.value)
                InvoicePdfExporter.printPdfFile(
                    context,
                    file,
                    "فاکتور_${invoiceWithItems.invoice.invoiceNumber}"
                )
            } catch (e: Exception) {
                showError("خطا در ارسال فاکتور به چاپگر")
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun exportAndShareInvoiceImage(context: Context, invoiceWithItems: SalesInvoiceWithItems) {
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val file = InvoicePdfExporter.generateInvoiceImage(context, invoiceWithItems, settings.value)
                InvoicePdfExporter.shareFile(context, file, "image/png", "اشتراک‌گذاری تصویر فاکتور")
            } catch (e: Exception) {
                showError("خطا در ساخت تصویر فاکتور")
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun exportAndShareFinancialReport(context: Context) {
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val file = InvoicePdfExporter.generateFinancialReportPdf(context, financialSummary.value, settings.value)
                InvoicePdfExporter.shareFile(context, file, "application/pdf", "اشتراک‌گذاری گزارش مالی PDF")
            } catch (e: Exception) {
                showError("خطا در تولید PDF گزارش مالی")
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun printFinancialReport(context: Context) {
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val file = InvoicePdfExporter.generateFinancialReportPdf(context, financialSummary.value, settings.value)
                InvoicePdfExporter.printPdfFile(context, file, "گزارش_مالی_پروتئین_سما")
            } catch (e: Exception) {
                showError("خطا در چاپ گزارش مالی")
            } finally {
                _isExporting.value = false
            }
        }
    }
}
