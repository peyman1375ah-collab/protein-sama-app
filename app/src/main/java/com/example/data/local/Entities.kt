package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

enum class PartyType(val titleFa: String) {
    CUSTOMER("مشتری"),
    SUPPLIER("تأمین‌کننده"),
    BOTH("مشتری و تأمین‌کننده")
}

enum class ProductCategory(val titleFa: String) {
    CHICKEN("مرغ و ماکیان"),
    BEEF("گوشت گوساله"),
    LAMB("گوشت گوسفند"),
    OTHER("سایر فرآورده‌ها")
}

enum class PaymentType(val titleFa: String) {
    RECEIVE_FROM_CUSTOMER("دریافت از مشتری"),
    PAY_TO_SUPPLIER("پرداخت به تأمین‌کننده")
}

enum class PaymentMethod(val titleFa: String) {
    CASH("نقدی"),
    CARD_TO_CARD("کارت به کارت"),
    POS("دستگاه کارتخوان"),
    BANK_TRANSFER("حواله بانکی"),
    CHECK("چک")
}

class AppConverters {
    @TypeConverter fun fromPartyType(v: PartyType): String = v.name
    @TypeConverter fun toPartyType(v: String): PartyType = PartyType.valueOf(v)

    @TypeConverter fun fromProductCategory(v: ProductCategory): String = v.name
    @TypeConverter fun toProductCategory(v: String): ProductCategory = ProductCategory.valueOf(v)

    @TypeConverter fun fromPaymentType(v: PaymentType): String = v.name
    @TypeConverter fun toPaymentType(v: String): PaymentType = PaymentType.valueOf(v)

    @TypeConverter fun fromPaymentMethod(v: PaymentMethod): String = v.name
    @TypeConverter fun toPaymentMethod(v: String): PaymentMethod = PaymentMethod.valueOf(v)
}

@Entity(tableName = "parties")
data class PartyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val shopName: String = "",
    val phone: String = "",
    val address: String = "",
    val type: PartyType = PartyType.CUSTOMER,
    val openingBalance: Long = 0L,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: ProductCategory = ProductCategory.CHICKEN,
    val unit: String = "کیلوگرم",
    val purchasePrice: Long = 0L,
    val salePrice: Long = 0L,
    val initialStockKg: Double = 0.0,
    val minStockWarningKg: Double = 20.0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sales_invoices",
    foreignKeys = [
        ForeignKey(
            entity = PartyEntity::class,
            parentColumns = ["id"],
            childColumns = ["customerId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["invoiceNumber"], unique = true),
        Index(value = ["customerId"]),
        Index(value = ["jalaliDate"])
    ]
)
data class SalesInvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceNumber: String,
    val customerId: Long,
    val customerNameSnapshot: String,
    val shopNameSnapshot: String = "",
    val phoneSnapshot: String = "",
    val addressSnapshot: String = "",
    val jalaliDate: String,
    val epochMillis: Long = System.currentTimeMillis(),
    val subtotal: Long,
    val discount: Long = 0L,
    val extraCost: Long = 0L,
    val invoiceTotal: Long,
    val previousBalance: Long = 0L,
    val finalPayable: Long,
    val amountPaid: Long = 0L,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val remainingDebt: Long,
    val notes: String = "",
    val clientRequestId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "sales_invoice_items",
    foreignKeys = [
        ForeignKey(
            entity = SalesInvoiceEntity::class,
            parentColumns = ["id"],
            childColumns = ["invoiceId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["invoiceId"]),
        Index(value = ["productId"])
    ]
)
data class SalesInvoiceItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceId: Long,
    val productId: Long,
    val productNameSnapshot: String,
    val quantityKg: Double,
    val unitPrice: Long,
    val unitCostSnapshot: Long = 0L,
    val lineTotal: Long
)

@Entity(
    tableName = "purchases",
    foreignKeys = [
        ForeignKey(
            entity = PartyEntity::class,
            parentColumns = ["id"],
            childColumns = ["supplierId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["purchaseNumber"], unique = true),
        Index(value = ["supplierId"]),
        Index(value = ["productId"]),
        Index(value = ["jalaliDate"])
    ]
)
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseNumber: String,
    val supplierId: Long,
    val productId: Long,
    val jalaliDate: String,
    val epochMillis: Long = System.currentTimeMillis(),
    val quantityKg: Double,
    val unitPrice: Long,
    val totalCost: Long,
    val amountPaid: Long = 0L,
    val paymentMethod: PaymentMethod = PaymentMethod.BANK_TRANSFER,
    val remainingPayable: Long,
    val notes: String = "",
    val clientRequestId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "payments",
    foreignKeys = [
        ForeignKey(
            entity = PartyEntity::class,
            parentColumns = ["id"],
            childColumns = ["partyId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["referenceNumber"], unique = true),
        Index(value = ["partyId"]),
        Index(value = ["jalaliDate"])
    ]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val referenceNumber: String,
    val partyId: Long,
    val type: PaymentType,
    val method: PaymentMethod = PaymentMethod.CARD_TO_CARD,
    val amount: Long,
    val jalaliDate: String,
    val epochMillis: Long = System.currentTimeMillis(),
    val description: String = "",
    val clientRequestId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "business_settings")
data class BusinessSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val businessName: String = "پروتئین سما",
    val slogan: String = "پروتئین سما، انتخاب مطمئن شما",
    val ownerName: String = "مدیریت پروتئین سما",
    val phone: String = "۰۹۱۲۱۲۳۴۵۶۷",
    val address: String = "تهران، میدان بهمن، بازار گوشت، غرفه ۱۲",
    val invoiceFooterNote: String = "با تشکر از خرید شما — اجناس پروتئینی با رعایت کامل زنجیره سرد تحویل داده شد.",
    val invoicePrefix: String = "PS",
    val nextInvoiceSeq: Int = 1001,
    val nextPurchaseSeq: Int = 2001,
    val nextPaymentSeq: Int = 3001,
    val initialCashBalance: Long = 0L,
    val initialBankBalance: Long = 0L,
    val bankAccountOwner: String = "پیمان احمدی",
    val bankCardNumber: String = "5047061157750619",
    val bankShebaNumber: String = "IR320610000007001028458103"
)
