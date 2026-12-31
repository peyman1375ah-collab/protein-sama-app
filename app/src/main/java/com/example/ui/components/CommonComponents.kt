package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.*
import com.example.util.PersianDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SamaTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = SamaCreamLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = SamaGoldLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            navigationIcon = {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("top_bar_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "بازگشت",
                            tint = SamaGoldBright
                        )
                    }
                }
            },
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = SamaBurgundy,
                scrolledContainerColor = SamaBurgundyDeep,
                actionIconContentColor = SamaGoldBright
            )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(SamaGoldRibbonGradient)
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50.dp))
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .testTag("search_input"),
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = SamaMuted) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "جستجو", tint = SamaMuted) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "پاک کردن", tint = SamaMuted)
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = SamaRed,
            unfocusedBorderColor = SamaOutline,
            focusedContainerColor = SamaWhite,
            unfocusedContainerColor = SamaWhite
        )
    )
}

@Composable
fun NumericTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    suffix: String? = null,
    isDecimal: Boolean = false,
    modifier: Modifier = Modifier,
    supportingText: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            val filtered = raw.filter { ch ->
                ch.isDigit() || ch in '۰'..'۹' || ch in '٠'..'٩' ||
                    (isDecimal && (ch == '.' || ch == '٫')) || ch == ',' || ch == '٬'
            }
            onValueChange(filtered)
        },
        label = { Text(label, style = MaterialTheme.typography.bodySmall) },
        suffix = suffix?.let { s -> { Text(s, style = MaterialTheme.typography.labelMedium, color = SamaMuted) } },
        supportingText = supportingText?.let { s -> { Text(s, style = MaterialTheme.typography.labelSmall, color = SamaLimeForest) } },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isDecimal) KeyboardType.Decimal else KeyboardType.Number
        ),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = SamaRed,
            unfocusedBorderColor = SamaOutline,
            focusedContainerColor = SamaWhite,
            unfocusedContainerColor = SamaWhite
        ),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(SamaLimeContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SamaLimeForest,
                modifier = Modifier.size(34.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = SamaInk)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = SamaMuted)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(containerColor = SamaRed),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleMedium, color = SamaInk) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium, color = SamaMuted) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = SamaRed),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("بله، حذف شود")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف", color = SamaMuted)
            }
        },
        containerColor = SamaWhite,
        shape = RoundedCornerShape(20.dp)
    )
}

@Composable
fun JalaliDateSelectorRow(
    jalaliDate: String,
    onDateSelected: (String, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showPicker by remember { mutableStateOf(false) }
    val parts = remember(jalaliDate) { PersianDate.parseJalali(jalaliDate) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { showPicker = true }
            .testTag("jalali_date_selector"),
        shape = RoundedCornerShape(14.dp),
        color = SamaWhite,
        border = BorderStroke(1.dp, SamaOutline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SamaLimeContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "انتخاب تاریخ",
                        tint = SamaLimeForest,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("تاریخ شمسی", style = MaterialTheme.typography.labelSmall, color = SamaMuted)
                    Text(
                        PersianDate.toPersianDigits(jalaliDate),
                        style = MaterialTheme.typography.titleSmall,
                        color = SamaInk
                    )
                }
            }
            Text(
                parts.formatPersianLong(),
                style = MaterialTheme.typography.labelMedium,
                color = SamaRed
            )
        }
    }

    if (showPicker) {
        JalaliDatePickerDialog(
            initialDate = jalaliDate,
            onDismiss = { showPicker = false },
            onConfirm = { newDate, millis ->
                onDateSelected(newDate, millis)
                showPicker = false
            }
        )
    }
}

@Composable
fun JalaliDatePickerDialog(
    initialDate: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Long) -> Unit
) {
    val initial = remember(initialDate) { PersianDate.parseJalali(initialDate) }
    var year by remember { mutableIntStateOf(initial.year) }
    var month by remember { mutableIntStateOf(initial.month) }
    var day by remember { mutableIntStateOf(initial.day) }

    val maxDay = PersianDate.daysInJalaliMonth(year, month)
    if (day > maxDay) day = maxDay

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = SamaWhite,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    "انتخاب تاریخ شمسی",
                    style = MaterialTheme.typography.titleLarge,
                    color = SamaInk
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "${PersianDate.toPersianDigits(day.toString())} ${PersianDate.monthNames[month - 1]} ${PersianDate.toPersianDigits(year.toString())}",
                    style = MaterialTheme.typography.titleMedium,
                    color = SamaRed
                )
                Spacer(Modifier.height(18.dp))

                DateStepperRow(
                    label = "سال",
                    valueText = PersianDate.toPersianDigits(year.toString()),
                    onMinus = { if (year > 1390) year-- },
                    onPlus = { if (year < 1420) year++ }
                )
                Spacer(Modifier.height(10.dp))
                DateStepperRow(
                    label = "ماه",
                    valueText = "${PersianDate.toPersianDigits(month.toString())} - ${PersianDate.monthNames[month - 1]}",
                    onMinus = { month = if (month <= 1) 12 else month - 1 },
                    onPlus = { month = if (month >= 12) 1 else month + 1 }
                )
                Spacer(Modifier.height(10.dp))
                DateStepperRow(
                    label = "روز",
                    valueText = PersianDate.toPersianDigits(day.toString()),
                    onMinus = { day = if (day <= 1) maxDay else day - 1 },
                    onPlus = { day = if (day >= maxDay) 1 else day + 1 }
                )

                Spacer(Modifier.height(14.dp))
                TextButton(
                    onClick = {
                        val today = PersianDate.todayParts()
                        year = today.year
                        month = today.month
                        day = today.day
                    },
                    modifier = Modifier.align(Alignment.Start)
                ) {
                    Text("برو به امروز", color = SamaLimeForest, fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(8.dp))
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
                            val str = "${year}/${month.toString().padStart(2, '0')}/${day.toString().padStart(2, '0')}"
                            val millis = PersianDate.jalaliToMillis(year, month, day)
                            onConfirm(str, millis)
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = SamaRed),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("تأیید")
                    }
                }
            }
        }
    }
}

@Composable
private fun DateStepperRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SamaBackground)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = SamaMuted,
            modifier = Modifier.padding(start = 8.dp)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onMinus) {
                Icon(Icons.Default.Remove, contentDescription = "کم کردن", tint = SamaRed)
            }
            Text(
                valueText,
                style = MaterialTheme.typography.titleSmall,
                color = SamaInk,
                modifier = Modifier.widthIn(min = 78.dp),
                maxLines = 1
            )
            IconButton(onClick = onPlus) {
                Icon(Icons.Default.Add, contentDescription = "اضافه کردن", tint = SamaLimeForest)
            }
        }
    }
}
