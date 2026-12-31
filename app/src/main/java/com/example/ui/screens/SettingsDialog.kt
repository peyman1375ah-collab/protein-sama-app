package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.BusinessSettingsEntity
import com.example.ui.components.NumericTextField
import com.example.ui.theme.*
import com.example.util.PersianDate

@Composable
fun BusinessSettingsDialog(
    settings: BusinessSettingsEntity,
    onDismiss: () -> Unit,
    onSave: (BusinessSettingsEntity) -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit
) {
    var businessName by remember { mutableStateOf(settings.businessName) }
    var slogan by remember { mutableStateOf(settings.slogan) }
    var ownerName by remember { mutableStateOf(settings.ownerName) }
    var phone by remember { mutableStateOf(settings.phone) }
    var address by remember { mutableStateOf(settings.address) }
    var footerNote by remember { mutableStateOf(settings.invoiceFooterNote) }
    var prefix by remember { mutableStateOf(settings.invoicePrefix) }
    var initialCashText by remember { mutableStateOf(settings.initialCashBalance.toString()) }
    var initialBankText by remember { mutableStateOf(settings.initialBankBalance.toString()) }

    // Bank details displayed on invoices
    var bankAccountOwner by remember { mutableStateOf(settings.bankAccountOwner) }
    var bankCardNumber by remember { mutableStateOf(settings.bankCardNumber) }
    var bankShebaNumber by remember { mutableStateOf(settings.bankShebaNumber) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = SamaWhite) {
            LazyColumn(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text("تنظیمات و پشتیبان‌گیری", style = MaterialTheme.typography.titleLarge, color = SamaInk)
                    Text(
                        "این اطلاعات در سربرگ فاکتورهای PDF و چاپی نمایش داده می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SamaMuted
                    )
                }

                // Backup & Restore Offline JSON Buttons
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SamaLimeSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "پشتیبان‌گیری و بازیابی اطلاعات (آفلاین)",
                                style = MaterialTheme.typography.labelLarge,
                                color = SamaLimeForest,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onBackup,
                                    colors = ButtonDefaults.buttonColors(containerColor = SamaLimeForest),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("backup_json_btn")
                                ) {
                                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("پشتیبان‌گیری", style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = onRestore,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("restore_json_btn")
                                ) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, tint = SamaRed, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("بازیابی", style = MaterialTheme.typography.labelMedium, color = SamaRed)
                                }
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = businessName,
                        onValueChange = { businessName = it },
                        label = { Text("نام کسب‌وکار") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = slogan,
                        onValueChange = { slogan = it },
                        label = { Text("شعار روی فاکتور") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it },
                        label = { Text("نام مالک / مدیر") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("شماره تماس") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("آدرس کسب‌وکار") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    Text(
                        "اطلاعات بانکی درج‌شده در فاکتور",
                        style = MaterialTheme.typography.titleMedium,
                        color = SamaInk,
                        fontWeight = FontWeight.Bold
                    )
                }
                item {
                    OutlinedTextField(
                        value = bankAccountOwner,
                        onValueChange = { bankAccountOwner = it },
                        label = { Text("نام صاحب حساب") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = bankCardNumber,
                        onValueChange = { bankCardNumber = it.filter(Char::isDigit).take(16) },
                        label = { Text("شماره کارت بانکی") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = bankShebaNumber,
                        onValueChange = {
                            bankShebaNumber = it.uppercase()
                                .filter { character -> character.isLetterOrDigit() }
                                .take(26)
                        },
                        label = { Text("شماره شبا (با IR)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    OutlinedTextField(
                        value = prefix,
                        onValueChange = { prefix = it.take(5) },
                        label = { Text("پیشوند شماره فاکتور (مثلاً PS)") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    NumericTextField(
                        value = initialCashText,
                        onValueChange = { initialCashText = it },
                        label = "موجودی اولیه صندوق (نقدی)",
                        suffix = "تومان"
                    )
                }
                item {
                    NumericTextField(
                        value = initialBankText,
                        onValueChange = { initialBankText = it },
                        label = "موجودی اولیه حساب‌های بانکی",
                        suffix = "تومان"
                    )
                }
                item {
                    OutlinedTextField(
                        value = footerNote,
                        onValueChange = { footerNote = it },
                        label = { Text("یادداشت پایین فاکتور") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("انصراف", color = SamaMuted)
                        }
                        Button(
                            onClick = {
                                onSave(
                                    settings.copy(
                                        businessName = businessName.trim().ifBlank { "پروتئین سما" },
                                        slogan = slogan.trim().ifBlank { "پروتئین سما، انتخاب مطمئن شما" },
                                        ownerName = ownerName.trim(),
                                        phone = phone.trim(),
                                        address = address.trim(),
                                        invoiceFooterNote = footerNote.trim(),
                                        invoicePrefix = prefix.trim().ifBlank { "PS" },
                                        initialCashBalance = PersianDate.parseLongSmart(initialCashText),
                                        initialBankBalance = PersianDate.parseLongSmart(initialBankText),
                                        bankAccountOwner = bankAccountOwner.trim(),
                                        bankCardNumber = bankCardNumber.filter(Char::isDigit),
                                        bankShebaNumber = bankShebaNumber.uppercase()
                                            .filter { it.isLetterOrDigit() }
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SamaRed),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("ذخیره تنظیمات")
                        }
                    }
                }
            }
        }
    }
}
