package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.*
import com.example.data.repository.AccountingRepository
import com.example.data.repository.DraftInvoiceItem
import com.example.data.repository.RepoResult
import com.example.util.BackupManager
import com.example.util.PersianDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProteinSamaAccountingTest {

    private lateinit var context: Context
    private lateinit var db: ProteinSamaDatabase
    private lateinit var repo: AccountingRepository
    private lateinit var tempDbFile: File

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        tempDbFile = File(context.cacheDir, "test_protein_sama_${System.nanoTime()}.db")
        db = Room.databaseBuilder(context, ProteinSamaDatabase::class.java, tempDbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        repo = AccountingRepository(db)
    }

    @After
    fun teardown() {
        db.close()
        tempDbFile.delete()
    }

    @Test
    fun `sales invoice create edit delete updates balance and inventory accurately`() = runBlocking {
        repo.saveSettings(
            BusinessSettingsEntity(
                businessName = "پروتئین سما",
                initialCashBalance = 1_000_000L,
                initialBankBalance = 2_000_000L
            )
        )
        val customerId = (repo.saveParty(
            PartyEntity(name = "علی تستی", type = PartyType.CUSTOMER, openingBalance = 500_000L)
        ) as RepoResult.Success).data
        val productId = (repo.saveProduct(
            ProductEntity(
                name = "ران گوساله",
                category = ProductCategory.BEEF,
                purchasePrice = 400_000L,
                salePrice = 500_000L,
                initialStockKg = 20.0
            )
        ) as RepoResult.Success).data

        val today = PersianDate.todayString()
        // Create invoice: 5.5 kg * 500,000 = 2,750,000 - discount 50,000 + extraCost 100,000 = 2,800,000
        // Previous balance = 500,000 -> finalPayable = 3,300,000; paid = 1,000,000 (cash) -> debt = 2,300,000
        val invId = (repo.saveSalesInvoice(
            editingInvoiceId = null,
            customerId = customerId,
            jalaliDate = today,
            epochMillis = 1000L,
            items = listOf(DraftInvoiceItem(productId, "ران گوساله", 5.5, 500_000L)),
            discount = 50_000L,
            extraCost = 100_000L,
            amountPaid = 1_000_000L,
            paymentMethod = PaymentMethod.CASH,
            notes = "تست اول",
            clientRequestId = "req-1"
        ) as RepoResult.Success).data

        val saved = repo.getInvoiceWithItems(invId)!!
        assertEquals(2_750_000L, saved.invoice.subtotal)
        assertEquals(2_800_000L, saved.invoice.invoiceTotal)
        assertEquals(500_000L, saved.invoice.previousBalance)
        assertEquals(3_300_000L, saved.invoice.finalPayable)
        assertEquals(2_300_000L, saved.invoice.remainingDebt)
        assertEquals(14.5, repo.inventoryRows.first().first().currentStockKg, 0.001)

        // Duplicate request ID blocked cleanly
        val dup = repo.saveSalesInvoice(
            editingInvoiceId = null,
            customerId = customerId,
            jalaliDate = today,
            epochMillis = 1001L,
            items = listOf(DraftInvoiceItem(productId, "ران گوساله", 1.0, 500_000L)),
            discount = 0L,
            amountPaid = 0L,
            notes = "تکراری",
            clientRequestId = "req-1"
        )
        assertTrue(dup is RepoResult.Error)

        // Edit invoice must NOT double-count previous balance!
        val editRes = repo.saveSalesInvoice(
            editingInvoiceId = invId,
            customerId = customerId,
            jalaliDate = today,
            epochMillis = 1000L,
            items = listOf(DraftInvoiceItem(productId, "ران گوساله", 4.0, 500_000L)),
            discount = 0L,
            extraCost = 0L,
            amountPaid = 1_000_000L,
            paymentMethod = PaymentMethod.CARD_TO_CARD,
            notes = "ویرایش شده"
        )
        assertTrue(editRes is RepoResult.Success)
        val edited = repo.getInvoiceWithItems(invId)!!
        assertEquals(500_000L, edited.invoice.previousBalance)
        assertEquals(2_000_000L, edited.invoice.invoiceTotal)
        assertEquals(1_500_000L, edited.invoice.remainingDebt)
        assertEquals(16.0, repo.inventoryRows.first().first().currentStockKg, 0.001)

        // Gross profit: 4kg * (500,000 - 400,000) = 400,000
        val summary = repo.financialSummary(today).first()
        assertEquals(400_000L, summary.grossProfit)
        assertEquals(1_000_000L, summary.cashBalance) // switched to CARD_TO_CARD!
        assertEquals(3_000_000L, summary.bankBalance) // initial 2M + 1M

        // Delete restores stock and customer balance
        repo.deleteSalesInvoice(invId)
        assertEquals(20.0, repo.inventoryRows.first().first().currentStockKg, 0.001)
        assertEquals(500_000L, repo.partyBalances.first().first().customerReceivable)
    }

    @Test
    fun `purchase updates stock and supplier balance and payment blocks duplicates`() = runBlocking {
        val supplierId = (repo.saveParty(
            PartyEntity(name = "تأمین‌کننده تست", type = PartyType.SUPPLIER, openingBalance = 0L)
        ) as RepoResult.Success).data
        val productId = (repo.saveProduct(
            ProductEntity(name = "ران مرغ", category = ProductCategory.CHICKEN, purchasePrice = 90_000L, initialStockKg = 10.0)
        ) as RepoResult.Success).data

        val today = PersianDate.todayString()
        val pId = (repo.savePurchase(
            editingId = null,
            supplierId = supplierId,
            productId = productId,
            jalaliDate = today,
            epochMillis = 2000L,
            quantityKg = 25.25,
            unitPrice = 100_000L,
            amountPaid = 525_000L,
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            notes = "خرید تستی"
        ) as RepoResult.Success).data

        assertEquals(35.25, repo.inventoryRows.first().first().currentStockKg, 0.001)
        assertEquals(2_000_000L, repo.partyBalances.first().first().supplierPayable)

        // Pay supplier
        val payRes = repo.savePayment(
            partyId = supplierId,
            type = PaymentType.PAY_TO_SUPPLIER,
            method = PaymentMethod.CASH,
            amount = 1_000_000L,
            jalaliDate = today,
            epochMillis = 2100L,
            description = "تسویه جزئی",
            clientRequestId = "pay-1"
        )
        assertTrue(payRes is RepoResult.Success)
        assertEquals(1_000_000L, repo.partyBalances.first().first().supplierPayable)

        // Same payment within 30s must be blocked as duplicate
        val dupPay = repo.savePayment(
            partyId = supplierId,
            type = PaymentType.PAY_TO_SUPPLIER,
            method = PaymentMethod.CASH,
            amount = 1_000_000L,
            jalaliDate = today,
            epochMillis = 2101L,
            description = "تکراری",
            clientRequestId = "pay-2"
        )
        assertTrue(dupPay is RepoResult.Error)

        // Deleting purchase rolls back stock
        repo.deletePurchase(pId)
        assertEquals(10.0, repo.inventoryRows.first().first().currentStockKg, 0.001)
    }

    @Test
    fun `backup export restore preserves data and rejects corrupt json without wiping db`() = runBlocking {
        repo.saveParty(PartyEntity(name = "مشتری ماندگار", type = PartyType.CUSTOMER, openingBalance = 750_000L))
        val backupJson = BackupManager.exportToJson(db)
        assertTrue(backupJson.contains("PROTEIN_SAMA_BACKUP"))

        // Corrupt JSON must fail AND preserve existing data!
        val corruptResult = BackupManager.restoreFromJson(db, "{not-valid-json")
        assertTrue(corruptResult.isFailure)
        assertEquals(1, repo.parties.first().size)

        // Clear and restore valid backup
        db.partyDao().deleteAll()
        assertEquals(0, repo.parties.first().size)
        val okResult = BackupManager.restoreFromJson(db, backupJson)
        assertTrue(okResult.isSuccess)
        assertEquals("مشتری ماندگار", repo.parties.first().first().name)
        assertEquals(750_000L, repo.parties.first().first().openingBalance)

        // Re-open database file to confirm true SQLite persistence across app restarts
        db.close()
        val reopenedDb = Room.databaseBuilder(context, ProteinSamaDatabase::class.java, tempDbFile.absolutePath)
            .allowMainThreadQueries()
            .build()
        assertEquals("مشتری ماندگار", reopenedDb.partyDao().getAllParties().first().name)
        reopenedDb.close()
    }
}
