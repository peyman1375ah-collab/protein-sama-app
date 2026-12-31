package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class SalesInvoiceWithItems(
    @Embedded val invoice: SalesInvoiceEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "invoiceId"
    )
    val items: List<SalesInvoiceItemEntity>
)

@Dao
interface PartyDao {
    @Query("SELECT * FROM parties ORDER BY name ASC")
    fun observeAll(): Flow<List<PartyEntity>>

    @Query("SELECT * FROM parties WHERE id = :id")
    suspend fun getById(id: Long): PartyEntity?

    @Query("SELECT * FROM parties")
    suspend fun getAllParties(): List<PartyEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(party: PartyEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(parties: List<PartyEntity>)

    @Update
    suspend fun update(party: PartyEntity)

    @Delete
    suspend fun delete(party: PartyEntity)

    @Query("DELETE FROM parties")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM sales_invoices WHERE customerId = :partyId")
    suspend fun countInvoicesForParty(partyId: Long): Int

    @Query("SELECT COUNT(*) FROM purchases WHERE supplierId = :partyId")
    suspend fun countPurchasesForParty(partyId: Long): Int

    @Query("SELECT COUNT(*) FROM payments WHERE partyId = :partyId")
    suspend fun countPaymentsForParty(partyId: Long): Int
}

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY category ASC, name ASC")
    fun observeAll(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getById(id: Long): ProductEntity?

    @Query("SELECT * FROM products")
    suspend fun getAllProducts(): List<ProductEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(product: ProductEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(products: List<ProductEntity>)

    @Update
    suspend fun update(product: ProductEntity)

    @Delete
    suspend fun delete(product: ProductEntity)

    @Query("DELETE FROM products")
    suspend fun deleteAll()

    @Query("UPDATE products SET purchasePrice = :price WHERE id = :productId")
    suspend fun updatePurchasePrice(productId: Long, price: Long)

    @Query("SELECT COUNT(*) FROM sales_invoice_items WHERE productId = :productId")
    suspend fun countInvoiceItemsForProduct(productId: Long): Int

    @Query("SELECT COUNT(*) FROM purchases WHERE productId = :productId")
    suspend fun countPurchasesForProduct(productId: Long): Int
}

@Dao
interface SalesInvoiceDao {
    @Transaction
    @Query("SELECT * FROM sales_invoices ORDER BY epochMillis DESC, id DESC")
    fun observeAllWithItems(): Flow<List<SalesInvoiceWithItems>>

    @Transaction
    @Query("SELECT * FROM sales_invoices WHERE id = :invoiceId")
    suspend fun getByIdWithItems(invoiceId: Long): SalesInvoiceWithItems?

    @Query("SELECT * FROM sales_invoice_items")
    fun observeAllItems(): Flow<List<SalesInvoiceItemEntity>>

    @Query("SELECT * FROM sales_invoices WHERE customerId = :customerId")
    suspend fun getInvoicesForCustomer(customerId: Long): List<SalesInvoiceEntity>

    @Query("SELECT * FROM sales_invoices")
    suspend fun getAllInvoices(): List<SalesInvoiceEntity>

    @Query("SELECT * FROM sales_invoice_items")
    suspend fun getAllItems(): List<SalesInvoiceItemEntity>

    @Query("SELECT COUNT(*) FROM sales_invoices WHERE clientRequestId = :reqId")
    suspend fun countByClientRequestId(reqId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertInvoice(invoice: SalesInvoiceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllInvoices(invoices: List<SalesInvoiceEntity>)

    @Update
    suspend fun updateInvoice(invoice: SalesInvoiceEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertItems(items: List<SalesInvoiceItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllItems(items: List<SalesInvoiceItemEntity>)

    @Query("DELETE FROM sales_invoice_items WHERE invoiceId = :invoiceId")
    suspend fun deleteItemsByInvoiceId(invoiceId: Long)

    @Query("DELETE FROM sales_invoice_items")
    suspend fun deleteAllItems()

    @Query("DELETE FROM sales_invoices WHERE id = :invoiceId")
    suspend fun deleteInvoiceById(invoiceId: Long)

    @Query("DELETE FROM sales_invoices")
    suspend fun deleteAllInvoices()
}

@Dao
interface PurchaseDao {
    @Query("SELECT * FROM purchases ORDER BY epochMillis DESC, id DESC")
    fun observeAll(): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases WHERE id = :id")
    suspend fun getById(id: Long): PurchaseEntity?

    @Query("SELECT * FROM purchases WHERE supplierId = :supplierId")
    suspend fun getPurchasesForSupplier(supplierId: Long): List<PurchaseEntity>

    @Query("SELECT * FROM purchases")
    suspend fun getAllPurchases(): List<PurchaseEntity>

    @Query("SELECT COUNT(*) FROM purchases WHERE clientRequestId = :reqId")
    suspend fun countByClientRequestId(reqId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(purchase: PurchaseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(purchases: List<PurchaseEntity>)

    @Update
    suspend fun update(purchase: PurchaseEntity)

    @Query("DELETE FROM purchases WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM purchases")
    suspend fun deleteAll()
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments ORDER BY epochMillis DESC, id DESC")
    fun observeAll(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE partyId = :partyId AND type = :type")
    suspend fun getPaymentsForPartyByType(partyId: Long, type: PaymentType): List<PaymentEntity>

    @Query("SELECT * FROM payments")
    suspend fun getAllPayments(): List<PaymentEntity>

    @Query("SELECT COUNT(*) FROM payments WHERE clientRequestId = :reqId")
    suspend fun countByClientRequestId(reqId: String): Int

    @Query("SELECT COUNT(*) FROM payments WHERE partyId = :partyId AND type = :type AND amount = :amount AND jalaliDate = :date AND createdAt >= :sinceMillis")
    suspend fun countRecentDuplicate(partyId: Long, type: PaymentType, amount: Long, date: String, sinceMillis: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(payment: PaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(payments: List<PaymentEntity>)

    @Update
    suspend fun update(payment: PaymentEntity)

    @Query("DELETE FROM payments WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM payments")
    suspend fun deleteAll()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM business_settings WHERE id = 1")
    fun observeSettings(): Flow<BusinessSettingsEntity?>

    @Query("SELECT * FROM business_settings WHERE id = 1")
    suspend fun getSettings(): BusinessSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: BusinessSettingsEntity)
}
