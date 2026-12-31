package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.example.util.PersianDate

@Database(
    entities = [
        PartyEntity::class,
        ProductEntity::class,
        SalesInvoiceEntity::class,
        SalesInvoiceItemEntity::class,
        PurchaseEntity::class,
        PaymentEntity::class,
        BusinessSettingsEntity::class
    ],
    version = 3,
    exportSchema = false
)
@TypeConverters(AppConverters::class)
abstract class ProteinSamaDatabase : RoomDatabase() {
    abstract fun partyDao(): PartyDao
    abstract fun productDao(): ProductDao
    abstract fun salesInvoiceDao(): SalesInvoiceDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun paymentDao(): PaymentDao
    abstract fun settingsDao(): SettingsDao

    companion object {
        @Volatile
        private var INSTANCE: ProteinSamaDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sales_invoices ADD COLUMN extraCost INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sales_invoices ADD COLUMN paymentMethod TEXT NOT NULL DEFAULT 'CASH'")
                db.execSQL("ALTER TABLE sales_invoices ADD COLUMN clientRequestId TEXT")
                db.execSQL("ALTER TABLE sales_invoice_items ADD COLUMN unitCostSnapshot INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE purchases ADD COLUMN paymentMethod TEXT NOT NULL DEFAULT 'BANK_TRANSFER'")
                db.execSQL("ALTER TABLE purchases ADD COLUMN clientRequestId TEXT")
                db.execSQL("ALTER TABLE payments ADD COLUMN clientRequestId TEXT")
                db.execSQL("ALTER TABLE business_settings ADD COLUMN slogan TEXT NOT NULL DEFAULT 'پروتئین سما، انتخاب مطمئن شما'")
                db.execSQL("ALTER TABLE business_settings ADD COLUMN initialBankBalance INTEGER NOT NULL DEFAULT 0")

                // Backfill unitCostSnapshot from products' current purchasePrice for existing historical items.
                db.execSQL(
                    """
                    UPDATE sales_invoice_items
                    SET unitCostSnapshot = COALESCE(
                        (SELECT purchasePrice FROM products WHERE products.id = sales_invoice_items.productId),
                        0
                    )
                    WHERE unitCostSnapshot = 0
                    """.trimIndent()
                )
            }
        }

        /**
         * Adds bank details to existing business settings without deleting
         * any customer, supplier, product, invoice, purchase or payment data.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE business_settings ADD COLUMN bankAccountOwner TEXT NOT NULL DEFAULT 'پیمان احمدی'"
                )
                db.execSQL(
                    "ALTER TABLE business_settings ADD COLUMN bankCardNumber TEXT NOT NULL DEFAULT '5047061157750619'"
                )
                db.execSQL(
                    "ALTER TABLE business_settings ADD COLUMN bankShebaNumber TEXT NOT NULL DEFAULT 'IR320610000007001028458103'"
                )
            }
        }

        fun getInstance(context: Context): ProteinSamaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ProteinSamaDatabase::class.java,
                    "protein_sama_accounting.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .addCallback(SeedCallback())
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }

    private class SeedCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            CoroutineScope(Dispatchers.IO).launch {
                val instance = INSTANCE ?: return@launch
                seedInitialSampleData(instance)
            }
        }
    }
}

private suspend fun seedInitialSampleData(db: ProteinSamaDatabase) {
    val today = PersianDate.todayString()
    val now = System.currentTimeMillis()
    val oneDay = 86_400_000L
    val yesterday = PersianDate.fromMillis(now - oneDay)
    val twoDaysAgo = PersianDate.fromMillis(now - 2 * oneDay)

    // Settings
    db.settingsDao().saveSettings(
        BusinessSettingsEntity(
            id = 1,
            businessName = "پروتئین سما",
            slogan = "پروتئین سما، انتخاب مطمئن شما",
            ownerName = "حسین سماواتی",
            phone = "۰۹۱۲۳۴۵۶۷۸۹",
            address = "تهران، بزرگراه بعثت، میدان بهمن، بازار گوشت، غرفه ۲۴",
            invoiceFooterNote = "با تشکر از اعتماد شما — کلیه محصولات با رعایت زنجیره سرد و مجوز دامپزشکی ارسال شده است.",
            invoicePrefix = "PS",
            nextInvoiceSeq = 1004,
            nextPurchaseSeq = 2004,
            nextPaymentSeq = 3004,
            initialCashBalance = 15_000_000L,
            initialBankBalance = 30_000_000L,
            bankAccountOwner = "پیمان احمدی",
            bankCardNumber = "5047061157750619",
            bankShebaNumber = "IR320610000007001028458103"
        )
    )

    // Sample Customers & Suppliers
    val c1 = db.partyDao().insert(
        PartyEntity(
            name = "مهدی رضایی",
            shopName = "پروتئین بهار",
            phone = "۰۹۱۲۱۱۱۲۲۳۳",
            address = "خیابان شریعتی، نرسیده به تجریش، پلاک ۱۲۸",
            type = PartyType.CUSTOMER,
            openingBalance = 4_500_000L,
            notes = "تسویه هفتگی روزهای سه‌شنبه"
        )
    )
    val c2 = db.partyDao().insert(
        PartyEntity(
            name = "علی اکبری",
            shopName = "رستوران سنتی نگین",
            phone = "۰۹۳۵۴۴۴۵۵۶۶",
            address = "سعادت‌آباد، بلوار سرو شرقی، پلاک ۴۲",
            type = PartyType.CUSTOMER,
            openingBalance = 0L,
            notes = "سفارش جوجه و ران مرغ روزانه"
        )
    )
    val c3 = db.partyDao().insert(
        PartyEntity(
            name = "رضا محمدی",
            shopName = "کبابی و جگرکی گلستان",
            phone = "۰۹۱۰۷۷۷۸۸۹۹",
            address = "میدان انقلاب، خیابان کارگر شمالی، پلاک ۱۵",
            type = PartyType.CUSTOMER,
            openingBalance = 2_800_000L,
            notes = "مشتری گوشت گوسفندی و قلوه‌گاه"
        )
    )
    val s1 = db.partyDao().insert(
        PartyEntity(
            name = "شرکت طیور سپیددشت",
            shopName = "کشتارگاه صنعتی سپیددشت",
            phone = "۰۲۱۵۵۵۶۶۷۷۷",
            address = "جاده ساوه، شهرک صنعتی، فاز ۲",
            type = PartyType.SUPPLIER,
            openingBalance = 12_000_000L,
            notes = "تأمین‌کننده اصلی مرغ کشتار روز"
        )
    )
    val s2 = db.partyDao().insert(
        PartyEntity(
            name = "کشتارگاه دام ممتاز",
            shopName = "تأمین گوشت ممتاز",
            phone = "۰۲۱۳۳۳۴۴۵۵۵",
            address = "ورامین، منطقه صنعتی چرم‌شهر",
            type = PartyType.SUPPLIER,
            openingBalance = 8_500_000L,
            notes = "گوشت گرم گوساله و گوسفند"
        )
    )

    // Sample Products
    val pChickenWhole = db.productDao().insert(
        ProductEntity(
            name = "مرغ کامل کشتار روز",
            category = ProductCategory.CHICKEN,
            purchasePrice = 89_000L,
            salePrice = 96_000L,
            initialStockKg = 180.0,
            minStockWarningKg = 50.0
        )
    )
    val pChickenFillet = db.productDao().insert(
        ProductEntity(
            name = "سینه مرغ بی‌استخوان",
            category = ProductCategory.CHICKEN,
            purchasePrice = 178_000L,
            salePrice = 195_000L,
            initialStockKg = 65.0,
            minStockWarningKg = 25.0
        )
    )
    val pChickenThigh = db.productDao().insert(
        ProductEntity(
            name = "ران مرغ سایز متوسط",
            category = ProductCategory.CHICKEN,
            purchasePrice = 98_000L,
            salePrice = 110_000L,
            initialStockKg = 90.0,
            minStockWarningKg = 30.0
        )
    )
    val pBeef = db.productDao().insert(
        ProductEntity(
            name = "ران گوساله ممتاز",
            category = ProductCategory.BEEF,
            purchasePrice = 445_000L,
            salePrice = 490_000L,
            initialStockKg = 40.0,
            minStockWarningKg = 15.0
        )
    )
    val pBeefShoulder = db.productDao().insert(
        ProductEntity(
            name = "سردست گوساله بدون استخوان",
            category = ProductCategory.BEEF,
            purchasePrice = 425_000L,
            salePrice = 470_000L,
            initialStockKg = 32.0,
            minStockWarningKg = 15.0
        )
    )
    val pLamb = db.productDao().insert(
        ProductEntity(
            name = "ران و سردست گوسفندی ممتاز",
            category = ProductCategory.LAMB,
            purchasePrice = 560_000L,
            salePrice = 615_000L,
            initialStockKg = 18.0,
            minStockWarningKg = 15.0
        )
    )
    val pMinced = db.productDao().insert(
        ProductEntity(
            name = "گوشت چرخ‌کرده مخلوط گوساله و گوسفند",
            category = ProductCategory.OTHER,
            purchasePrice = 410_000L,
            salePrice = 455_000L,
            initialStockKg = 25.0,
            minStockWarningKg = 10.0
        )
    )

    // Sample Purchases
    db.purchaseDao().insert(
        PurchaseEntity(
            purchaseNumber = "PR-2001",
            supplierId = s1,
            productId = pChickenWhole,
            jalaliDate = twoDaysAgo,
            epochMillis = now - 2 * oneDay,
            quantityKg = 200.0,
            unitPrice = 89_000L,
            totalCost = 17_800_000L,
            amountPaid = 12_000_000L,
            remainingPayable = 5_800_000L,
            notes = "تحویل سردخانه صبح زود"
        )
    )
    db.purchaseDao().insert(
        PurchaseEntity(
            purchaseNumber = "PR-2002",
            supplierId = s1,
            productId = pChickenFillet,
            jalaliDate = yesterday,
            epochMillis = now - oneDay,
            quantityKg = 50.0,
            unitPrice = 178_000L,
            totalCost = 8_900_000L,
            amountPaid = 8_900_000L,
            remainingPayable = 0L,
            notes = "تسویه نقدی پای بار"
        )
    )
    db.purchaseDao().insert(
        PurchaseEntity(
            purchaseNumber = "PR-2003",
            supplierId = s2,
            productId = pBeef,
            jalaliDate = today,
            epochMillis = now - 3_600_000L * 4,
            quantityKg = 35.0,
            unitPrice = 445_000L,
            totalCost = 15_575_000L,
            amountPaid = 7_000_000L,
            remainingPayable = 8_575_000L,
            notes = "گوشت گرم بسته‌بندی وکیوم"
        )
    )

    // Sample Sales Invoices
    val inv1Id = db.salesInvoiceDao().insertInvoice(
        SalesInvoiceEntity(
            invoiceNumber = "PS-1001",
            customerId = c1,
            customerNameSnapshot = "مهدی رضایی",
            shopNameSnapshot = "پروتئین بهار",
            phoneSnapshot = "۰۹۱۲۱۱۱۲۲۳۳",
            addressSnapshot = "خیابان شریعتی، نرسیده به تجریش، پلاک ۱۲۸",
            jalaliDate = yesterday,
            epochMillis = now - oneDay,
            subtotal = 14_349_000L,
            discount = 349_000L,
            extraCost = 0L,
            invoiceTotal = 14_000_000L,
            previousBalance = 4_500_000L,
            finalPayable = 18_500_000L,
            amountPaid = 10_000_000L,
            paymentMethod = PaymentMethod.CARD_TO_CARD,
            remainingDebt = 8_500_000L,
            notes = "ارسال با خودرو یخچال‌دار"
        )
    )
    db.salesInvoiceDao().insertItems(
        listOf(
            SalesInvoiceItemEntity(
                invoiceId = inv1Id,
                productId = pChickenWhole,
                productNameSnapshot = "مرغ کامل کشتار روز",
                quantityKg = 80.0,
                unitPrice = 96_000L,
                unitCostSnapshot = 89_000L,
                lineTotal = 7_680_000L
            ),
            SalesInvoiceItemEntity(
                invoiceId = inv1Id,
                productId = pChickenFillet,
                productNameSnapshot = "سینه مرغ بی‌استخوان",
                quantityKg = 34.2,
                unitPrice = 195_000L,
                unitCostSnapshot = 178_000L,
                lineTotal = 6_669_000L
            )
        )
    )

    val inv2Id = db.salesInvoiceDao().insertInvoice(
        SalesInvoiceEntity(
            invoiceNumber = "PS-1002",
            customerId = c2,
            customerNameSnapshot = "علی اکبری",
            shopNameSnapshot = "رستوران سنتی نگین",
            phoneSnapshot = "۰۹۳۵۴۴۴۵۵۶۶",
            addressSnapshot = "سعادت‌آباد، بلوار سرو شرقی، پلاک ۴۲",
            jalaliDate = today,
            epochMillis = now - 3_600_000L * 2,
            subtotal = 15_250_000L,
            discount = 250_000L,
            extraCost = 0L,
            invoiceTotal = 15_000_000L,
            previousBalance = 0L,
            finalPayable = 15_000_000L,
            amountPaid = 12_000_000L,
            paymentMethod = PaymentMethod.POS,
            remainingDebt = 3_000_000L,
            notes = "تحویل ساعت ۸ صبح آشپزخانه"
        )
    )
    db.salesInvoiceDao().insertItems(
        listOf(
            SalesInvoiceItemEntity(
                invoiceId = inv2Id,
                productId = pChickenThigh,
                productNameSnapshot = "ران مرغ سایز متوسط",
                quantityKg = 50.0,
                unitPrice = 110_000L,
                unitCostSnapshot = 98_000L,
                lineTotal = 5_500_000L
            ),
            SalesInvoiceItemEntity(
                invoiceId = inv2Id,
                productId = pChickenFillet,
                productNameSnapshot = "سینه مرغ بی‌استخوان",
                quantityKg = 50.0,
                unitPrice = 195_000L,
                unitCostSnapshot = 178_000L,
                lineTotal = 9_750_000L
            )
        )
    )

    val inv3Id = db.salesInvoiceDao().insertInvoice(
        SalesInvoiceEntity(
            invoiceNumber = "PS-1003",
            customerId = c3,
            customerNameSnapshot = "رضا محمدی",
            shopNameSnapshot = "کبابی و جگرکی گلستان",
            phoneSnapshot = "۰۹۱۰۷۷۷۸۸۹۹",
            addressSnapshot = "میدان انقلاب، خیابان کارگر شمالی، پلاک ۱۵",
            jalaliDate = today,
            epochMillis = now - 1_800_000L,
            subtotal = 11_773_800L,
            discount = 0L,
            extraCost = 0L,
            invoiceTotal = 11_773_800L,
            previousBalance = 2_800_000L,
            finalPayable = 14_573_800L,
            amountPaid = 8_000_000L,
            paymentMethod = PaymentMethod.CASH,
            remainingDebt = 6_573_800L,
            notes = "سفارش ویژه آخر هفته"
        )
    )
    db.salesInvoiceDao().insertItems(
        listOf(
            SalesInvoiceItemEntity(
                invoiceId = inv3Id,
                productId = pLamb,
                productNameSnapshot = "ران و سردست گوسفندی ممتاز",
                quantityKg = 10.0,
                unitPrice = 615_000L,
                unitCostSnapshot = 560_000L,
                lineTotal = 6_150_000L
            ),
            SalesInvoiceItemEntity(
                invoiceId = inv3Id,
                productId = pMinced,
                productNameSnapshot = "گوشت چرخ‌کرده مخلوط گوساله و گوسفند",
                quantityKg = 12.36,
                unitPrice = 455_000L,
                unitCostSnapshot = 410_000L,
                lineTotal = 5_623_800L
            )
        )
    )

    // Sample Payments
    db.paymentDao().insert(
        PaymentEntity(
            referenceNumber = "RC-3001",
            partyId = c1,
            type = PaymentType.RECEIVE_FROM_CUSTOMER,
            method = PaymentMethod.CARD_TO_CARD,
            amount = 3_500_000L,
            jalaliDate = today,
            epochMillis = now - 3_600_000L,
            description = "واریز علی‌الحساب بابت فاکتور PS-1001"
        )
    )
    db.paymentDao().insert(
        PaymentEntity(
            referenceNumber = "PY-3002",
            partyId = s1,
            type = PaymentType.PAY_TO_SUPPLIER,
            method = PaymentMethod.BANK_TRANSFER,
            amount = 6_000_000L,
            jalaliDate = yesterday,
            epochMillis = now - oneDay + 7_200_000L,
            description = "تسویه بخشی از بدهی کشتارگاه"
        )
    )
    db.paymentDao().insert(
        PaymentEntity(
            referenceNumber = "RC-3003",
            partyId = c3,
            type = PaymentType.RECEIVE_FROM_CUSTOMER,
            method = PaymentMethod.POS,
            amount = 1_500_000L,
            jalaliDate = today,
            epochMillis = now - 900_000L,
            description = "دریافت از طریق کارتخوان"
        )
    )
}
