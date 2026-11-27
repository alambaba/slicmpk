package com.example.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.ExpenseCategory
import com.example.model.FinancialCalculations
import com.example.model.MonthlyExpense
import com.example.model.RecordSource
import com.example.model.UnitMonthlyRecord
import com.example.sheets.SheetImportPreview

@Composable
fun UnitRecordEditorDialog(
    initial: UnitMonthlyRecord?,
    defaultYear: Int,
    defaultMonth: Int,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (UnitMonthlyRecord) -> Unit
) {
    var unitCode by remember { mutableStateOf(initial?.unitCode ?: "") }
    var floor by remember { mutableStateOf(initial?.floor ?: "") }
    var tenantName by remember { mutableStateOf(initial?.tenantName ?: "") }
    var tenantContact by remember { mutableStateOf(initial?.tenantContact ?: "") }
    var leaseRef by remember { mutableStateOf(initial?.leaseRef ?: "") }
    var yearStr by remember { mutableStateOf((initial?.year ?: defaultYear).toString()) }
    var monthStr by remember { mutableStateOf((initial?.month ?: defaultMonth).toString()) }
    var rentBilled by remember { mutableStateOf(initial?.rentBilled?.toCleanInput() ?: "") }
    var rentCollected by remember { mutableStateOf(initial?.rentCollected?.toCleanInput() ?: "") }
    var utilityBilled by remember { mutableStateOf(initial?.utilityBilled?.toCleanInput() ?: "") }
    var utilityRecovered by remember { mutableStateOf(initial?.utilityRecovered?.toCleanInput() ?: "") }
    var otherBilled by remember { mutableStateOf(initial?.otherIncomeBilled?.toCleanInput() ?: "") }
    var otherCollected by remember { mutableStateOf(initial?.otherIncomeCollected?.toCleanInput() ?: "") }
    var openingArrears by remember { mutableStateOf(initial?.openingArrears?.toCleanInput() ?: "0") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val rB = rentBilled.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val rC = rentCollected.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val uB = utilityBilled.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val uC = utilityRecovered.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val oB = otherBilled.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val oC = otherCollected.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val openA = openingArrears.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val previewOutstanding = (openA + rB + uB + oB - rC - uC - oC).coerceAtLeast(0.0)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 720.dp),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (initial == null) "Add Unit Monthly Ledger" else "Edit Unit ${initial.unitCode}",
                        style = MaterialTheme.typography.titleLarge
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close editor")
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = unitCode,
                            onValueChange = { unitCode = it },
                            label = { Text("Unit / Suite *") },
                            placeholder = { Text("e.g. G-01") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("unit_code_input")
                        )
                        OutlinedTextField(
                            value = floor,
                            onValueChange = { floor = it },
                            label = { Text("Floor") },
                            placeholder = { Text("Ground") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = tenantName,
                        onValueChange = { tenantName = it },
                        label = { Text("Tenant / Business Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("tenant_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = tenantContact,
                            onValueChange = { tenantContact = it },
                            label = { Text("Contact") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = leaseRef,
                            onValueChange = { leaseRef = it },
                            label = { Text("Lease Ref") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = yearStr,
                            onValueChange = { yearStr = it.filter { c -> c.isDigit() }.take(4) },
                            label = { Text("Year") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = monthStr,
                            onValueChange = { monthStr = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Month (1-12)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MoneyField("Rent Billed", rentBilled, { rentBilled = it }, Modifier.weight(1f))
                        MoneyField("Rent Collected", rentCollected, { rentCollected = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MoneyField("Utility Billed", utilityBilled, { utilityBilled = it }, Modifier.weight(1f))
                        MoneyField("Utility Recovered", utilityRecovered, { utilityRecovered = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MoneyField("Other Inc. Billed", otherBilled, { otherBilled = it }, Modifier.weight(1f))
                        MoneyField("Other Inc. Paid", otherCollected, { otherCollected = it }, Modifier.weight(1f))
                    }
                    MoneyField("Opening Arrears (Prev. Month)", openingArrears, { openingArrears = it }, Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes / Remarks") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Closing Outstanding (EOM)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = FinancialCalculations.formatMoney(previewOutstanding, currencyCode),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (previewOutstanding > 0.01) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (validationError != null) {
                        Text(
                            text = validationError ?: "",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val y = yearStr.toIntOrNull()
                            val m = monthStr.toIntOrNull()
                            when {
                                unitCode.isBlank() -> validationError = "Please enter a unit number."
                                tenantName.isBlank() -> validationError = "Please enter the tenant name."
                                y == null || y !in 2000..2100 -> validationError = "Enter a valid year (2000-2100)."
                                m == null || m !in 1..12 -> validationError = "Enter a valid month (1-12)."
                                else -> {
                                    onSave(
                                        UnitMonthlyRecord(
                                            id = initial?.id ?: "",
                                            userId = initial?.userId ?: "",
                                            unitCode = unitCode.trim(),
                                            floor = floor.trim(),
                                            tenantName = tenantName.trim(),
                                            tenantContact = tenantContact.trim(),
                                            leaseRef = leaseRef.trim(),
                                            year = y,
                                            month = m,
                                            rentBilled = rB,
                                            rentCollected = rC,
                                            utilityBilled = uB,
                                            utilityRecovered = uC,
                                            otherIncomeBilled = oB,
                                            otherIncomeCollected = oC,
                                            openingArrears = openA,
                                            notes = notes.trim(),
                                            source = initial?.source ?: RecordSource.MANUAL.name,
                                            createdAt = initial?.createdAt
                                        )
                                    )
                                }
                            }
                        },
                        modifier = Modifier.testTag("save_unit_record_button")
                    ) {
                        Text("Save Record")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseEditorDialog(
    year: Int,
    month: Int,
    onDismiss: () -> Unit,
    onSave: (MonthlyExpense) -> Unit
) {
    var category by remember { mutableStateOf(ExpenseCategory.MAINTENANCE) }
    var expanded by remember { mutableStateOf(false) }
    var description by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var vendor by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Operating Expense (${FinancialCalculations.shortMonthName(month)} $year)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded }
                ) {
                    OutlinedTextField(
                        value = category.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Expense Category") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        ExpenseCategory.entries.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.label) },
                                onClick = {
                                    category = cat
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                MoneyField("Amount *", amountStr, { amountStr = it }, Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = vendor,
                    onValueChange = { vendor = it },
                    label = { Text("Vendor / Payee") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull()
                    if (description.isBlank()) {
                        error = "Description is required."
                    } else if (amt == null || amt < 0) {
                        error = "Enter a valid non-negative amount."
                    } else {
                        onSave(
                            MonthlyExpense(
                                year = year,
                                month = month,
                                category = category.name,
                                description = description.trim(),
                                amount = amt,
                                vendor = vendor.trim()
                            )
                        )
                    }
                }
            ) { Text("Add Expense") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun GoogleSheetSyncDialog(
    initialUrl: String,
    preview: SheetImportPreview?,
    currencyCode: String,
    onDismiss: () -> Unit,
    onFetchGoogleSheet: (String) -> Unit,
    onImportFileUri: (android.net.Uri) -> Unit,
    onDownloadTemplate: () -> Unit,
    onConfirmImport: () -> Unit,
    onDiscardPreview: () -> Unit
) {
    var sheetUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportFileUri(uri)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Google Sheets & Excel Import", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close sync dialog")
                    }
                }

                if (preview == null) {
                    Text(
                        text = "Paste a Google Sheets link (shared as 'Anyone with the link can view') or import an .xlsx / .csv file exported from Google Sheets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = sheetUrl,
                        onValueChange = { sheetUrl = it },
                        label = { Text("Google Sheet URL or Spreadsheet ID") },
                        placeholder = { Text("https://docs.google.com/spreadsheets/d/...") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("google_sheet_url_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onFetchGoogleSheet(sheetUrl) },
                            enabled = sheetUrl.isNotBlank(),
                            modifier = Modifier.weight(1f).testTag("fetch_google_sheet_button")
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sync Google Sheet")
                        }
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                filePicker.launch(
                                    arrayOf(
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "application/octet-stream",
                                        "*/*"
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("pick_spreadsheet_file_button")
                        ) {
                            Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import .xlsx / .csv")
                        }
                        OutlinedButton(
                            onClick = onDownloadTemplate,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sheet Template")
                        }
                    }
                } else {
                    Text(
                        text = "${preview.sourceLabel}: ${preview.records.size} units ready (${preview.skippedRows} skipped)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(preview.records) { rec ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${rec.unitCode} • ${rec.tenantName}", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${FinancialCalculations.shortMonthName(rec.month)} ${rec.year} | Rent: ${FinancialCalculations.formatMoney(rec.rentCollected, currencyCode)} | Util: ${FinancialCalculations.formatMoney(rec.utilityRecovered, currencyCode)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "Out: ${FinancialCalculations.formatCompactMoney(rec.closingOutstanding, currencyCode)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (rec.closingOutstanding > 0.01) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDiscardPreview) { Text("Back") }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onConfirmImport,
                            modifier = Modifier.testTag("confirm_sheet_import_button")
                        ) {
                            Text("Import ${preview.records.size} Records")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun A4PdfPreviewDialog(
    pages: List<Bitmap>,
    buildingHeading: String,
    onDismiss: () -> Unit,
    onPrintA4: () -> Unit,
    onSharePdf: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    tonalElevation = 3.dp,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = "Close A4 Preview")
                            }
                            Column {
                                Text("A4 Print Preview", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "$buildingHeading • ${pages.size} page(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = onSharePdf,
                                modifier = Modifier.testTag("share_pdf_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Share")
                            }
                            Button(
                                onClick = onPrintA4,
                                modifier = Modifier.testTag("print_a4_pdf_button")
                            ) {
                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Print A4")
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    items(pages) { bmp ->
                        Card(
                            shape = RoundedCornerShape(4.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(595f / 842f)
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "A4 PDF Page Preview",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MoneyField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { next ->
            if (next.isEmpty() || next.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                onValueChange(next)
            }
        },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier
    )
}

private fun Double.toCleanInput(): String {
    return if (this % 1.0 == 0.0) this.toLong().toString() else this.toString()
}
