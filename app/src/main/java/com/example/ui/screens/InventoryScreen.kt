package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.ProductCategory
import com.example.data.local.ProductEntity
import com.example.data.repository.InventoryRow
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.PersianDate

@Composable
fun InventoryScreen(
    inventoryRows: List<InventoryRow>,
    onBack: () -> Unit,
    onSaveProduct: (ProductEntity) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ProductCategory?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ProductEntity?>(null) }

    val filtered = remember(inventoryRows, query, selectedCategory) {
        val q = query.trim().lowercase()
        inventoryRows.filter { r ->
            (selectedCategory == null || r.product.category == selectedCategory) &&
                (q.isEmpty() || r.product.name.lowercase().contains(q))
        }
    }

    val totalValue = remember(inventoryRows) { inventoryRows.sumOf { it.inventoryValue } }
    val negativeCount = remember(inventoryRows) { inventoryRows.count { it.isNegative } }

    Scaffold(
        topBar = {
            SamaTopBar(
                title = "مدیریت انبار",
                subtitle = "ارزش موجودی: ${PersianDate.formatToman(totalValue)}",
                onBack = onBack
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingProduct = null
                    showDialog = true
                },
                containerColor = SamaBurgundy,
                contentColor = SamaGoldBright,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("fab_new_product")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("کالای جدید", fontWeight = FontWeight.Bold)
            }
        },
        containerColor = SamaCream
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SamaCreamLight)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "جستجوی نام محصول..."
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            label = { Text("همه دسته‌ها") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SamaLimeContainer,
                                selectedLabelColor = SamaLimeForest
                            )
                        )
                    }
                    items(ProductCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.titleFa) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SamaLimeContainer,
                                selectedLabelColor = SamaLimeForest
                            )
                        )
                    }
                }
                if (negativeCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SamaRedContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.WarningAmber, contentDescription = null, tint = SamaRed, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${PersianDate.toPersianDigits(negativeCount.toString())} کالا دارای موجودی منفی موقت است (پس از ثبت خرید اصلاح می‌شود).",
                                style = MaterialTheme.typography.labelSmall,
                                color = SamaOnRedContainer
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.Inventory2,
                    title = "کالایی یافت نشد",
                    subtitle = "محصولات مرغ، گوشت گوساله و گوسفندی خود را اضافه کنید.",
                    actionLabel = "افزودن کالا",
                    onAction = { showDialog = true }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.product.id }) { row ->
                        val p = row.product
                        val statusBg = when {
                            row.isNegative -> SamaRedContainer
                            row.isLow -> SamaAmberSoft
                            else -> SamaLimeContainer
                        }
                        val statusFg = when {
                            row.isNegative -> SamaRed
                            row.isLow -> SamaAmber
                            else -> SamaLimeForest
                        }
                        val statusLabel = when {
                            row.isNegative -> "موجودی منفی موقت"
                            row.isLow -> "موجودی کم"
                            else -> "موجودی مطلوب"
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = SamaWhite,
                            border = BorderStroke(1.dp, if (row.isNegative) SamaRed.copy(alpha = 0.4f) else SamaOutlineSoft)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            StatusPill(text = p.category.titleFa, containerColor = SamaBackground, contentColor = SamaMuted)
                                            StatusPill(text = statusLabel, containerColor = statusBg, contentColor = statusFg)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(p.name, style = MaterialTheme.typography.titleMedium, color = SamaInk)
                                        Text(
                                            "قیمت خرید: ${PersianDate.formatToman(p.purchasePrice)}  |  فروش: ${PersianDate.formatToman(p.salePrice)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SamaMuted
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            editingProduct = p
                                            showDialog = true
                                        }) {
                                            Icon(Icons.Default.Edit, contentDescription = "ویرایش کالا", tint = SamaMuted)
                                        }
                                        IconButton(onClick = { deleteTarget = p }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "حذف کالا", tint = SamaRed)
                                        }
                                    }
                                }

                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = SamaOutlineSoft)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text("خریداری شده", style = MaterialTheme.typography.labelSmall, color = SamaMuted)
                                        Text("${PersianDate.formatKg(row.purchasedKg)} ک", style = MaterialTheme.typography.titleSmall, color = SamaLimeForest)
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("فروخته شده", style = MaterialTheme.typography.labelSmall, color = SamaMuted)
                                        Text("${PersianDate.formatKg(row.soldKg)} ک", style = MaterialTheme.typography.titleSmall, color = SamaRed)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("موجودی فعلی", style = MaterialTheme.typography.labelSmall, color = SamaMuted)
                                        Text(
                                            PersianDate.formatKgWithUnit(row.currentStockKg),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = statusFg
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        ProductFormDialog(
            editing = editingProduct,
            onDismiss = { showDialog = false },
            onConfirm = {
                onSaveProduct(it)
                showDialog = false
            }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteDialog(
            title = "حذف کالا",
            message = "آیا از حذف «${target.name}» مطمئن هستید؟ (فقط کالاهای بدون سابقه فاکتور یا خرید قابل حذف هستند)",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                onDeleteProduct(target)
                deleteTarget = null
            }
        )
    }
}

@Composable
private fun ProductFormDialog(
    editing: ProductEntity?,
    onDismiss: () -> Unit,
    onConfirm: (ProductEntity) -> Unit
) {
    var name by remember { mutableStateOf(editing?.name ?: "") }
    var category by remember { mutableStateOf(editing?.category ?: ProductCategory.CHICKEN) }
    var purchasePriceText by remember { mutableStateOf(editing?.purchasePrice?.toString() ?: "") }
    var salePriceText by remember { mutableStateOf(editing?.salePrice?.toString() ?: "") }
    var initialStockText by remember { mutableStateOf(editing?.initialStockKg?.toString() ?: "0") }
    var minStockText by remember { mutableStateOf(editing?.minStockWarningKg?.toString() ?: "15") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = SamaWhite) {
            LazyColumn(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(if (editing == null) "افزودن کالای جدید" else "ویرایش مشخصات کالا", style = MaterialTheme.typography.titleLarge, color = SamaInk)
                }
                item {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("نام محصول (الزامی)") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ProductCategory.entries) { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.titleFa, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = SamaLimeContainer,
                                    selectedLabelColor = SamaLimeForest
                                )
                            )
                        }
                    }
                }
                item {
                    NumericTextField(value = purchasePriceText, onValueChange = { purchasePriceText = it }, label = "قیمت خرید هر کیلو", suffix = "تومان")
                }
                item {
                    NumericTextField(value = salePriceText, onValueChange = { salePriceText = it }, label = "قیمت فروش پیش‌فرض هر کیلو", suffix = "تومان")
                }
                item {
                    NumericTextField(value = initialStockText, onValueChange = { initialStockText = it }, label = "موجودی اولیه انبار", suffix = "کیلوگرم", isDecimal = true)
                }
                item {
                    NumericTextField(value = minStockText, onValueChange = { minStockText = it }, label = "حد هشدار کمبود موجودی", suffix = "کیلوگرم", isDecimal = true)
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                            Text("انصراف", color = SamaMuted)
                        }
                        Button(
                            onClick = {
                                onConfirm(
                                    ProductEntity(
                                        id = editing?.id ?: 0L,
                                        name = name.trim(),
                                        category = category,
                                        purchasePrice = PersianDate.parseLongSmart(purchasePriceText),
                                        salePrice = PersianDate.parseLongSmart(salePriceText),
                                        initialStockKg = PersianDate.parseDoubleSmart(initialStockText),
                                        minStockWarningKg = PersianDate.parseDoubleSmart(minStockText),
                                        createdAt = editing?.createdAt ?: System.currentTimeMillis()
                                    )
                                )
                            },
                            enabled = name.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = SamaLimeForest),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("ذخیره کالا")
                        }
                    }
                }
            }
        }
    }
}
