package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.LogoStorage
import com.example.export.PdfReportType
import com.example.model.BuildingProfile
import com.example.model.FilingStatus
import com.example.model.FinancialCalculations
import com.example.model.PdfAccentTheme
import com.example.model.PdfTemplateStyle
import com.example.model.TaxComputationSummary
import com.example.model.TaxFilingRecord
import com.example.model.TaxRegime
import com.example.ui.theme.FinanceCollected
import com.example.ui.theme.FinanceOutstanding

@Composable
fun TaxAndExportScreen(
    profile: BuildingProfile,
    taxRecord: TaxFilingRecord,
    taxComputation: TaxComputationSummary,
    logoVersion: Int,
    onSaveProfile: (BuildingProfile) -> Unit,
    onSaveTaxRecord: (TaxFilingRecord) -> Unit,
    onUpdateCustomLogo: (android.net.Uri) -> Unit,
    onResetLogo: () -> Unit,
    onGeneratePdf: (PdfReportType, Boolean) -> Unit,
    onExportExcel: () -> Unit
) {
    var showTemplateStudio by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 960.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !showTemplateStudio,
                        onClick = { showTemplateStudio = false },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("subtab_tax_filing")
                    ) { Text("Tax Filing Module") }
                    SegmentedButton(
                        selected = showTemplateStudio,
                        onClick = { showTemplateStudio = true },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("subtab_pdf_template")
                    ) { Text("A4 PDF & Logo Studio") }
                }
            }

            if (!showTemplateStudio) {
                item {
                    TaxFilingSection(
                        profile = profile,
                        taxRecord = taxRecord,
                        computation = taxComputation,
                        onSaveTaxRecord = onSaveTaxRecord,
                        onGenerateTaxPdf = { print -> onGeneratePdf(PdfReportType.TAX_FILING_SCHEDULE, print) },
                        onExportExcel = onExportExcel
                    )
                }
            } else {
                item {
                    PdfTemplateAndLogoSection(
                        profile = profile,
                        logoVersion = logoVersion,
                        onSaveProfile = onSaveProfile,
                        onUpdateCustomLogo = onUpdateCustomLogo,
                        onResetLogo = onResetLogo,
                        onGeneratePdf = onGeneratePdf,
                        onExportExcel = onExportExcel
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaxFilingSection(
    profile: BuildingProfile,
    taxRecord: TaxFilingRecord,
    computation: TaxComputationSummary,
    onSaveTaxRecord: (TaxFilingRecord) -> Unit,
    onGenerateTaxPdf: (Boolean) -> Unit,
    onExportExcel: () -> Unit
) {
    val currency = profile.currencyCode.ifBlank { "PKR" }
    val isLocked = FilingStatus.safeValueOf(taxRecord.filingStatus) == FilingStatus.FILED

    var taxpayerName by remember(taxRecord) { mutableStateOf(taxRecord.taxpayerName) }
    var taxIdNumber by remember(taxRecord) { mutableStateOf(taxRecord.taxIdNumber) }
    var regime by remember(taxRecord) { mutableStateOf(TaxRegime.safeValueOf(taxRecord.taxRegime)) }
    var includeUtil by remember(taxRecord) { mutableStateOf(taxRecord.includeUtilityRecoveryInGross) }
    var repairRate by remember(taxRecord) { mutableStateOf(taxRecord.statutoryRepairRatePercent.toString()) }
    var taxRate by remember(taxRecord) { mutableStateOf(taxRecord.taxRatePercent.toString()) }
    var municipalTax by remember(taxRecord) { mutableStateOf(taxRecord.municipalPropertyTax.toLong().toString()) }
    var insuranceAdmin by remember(taxRecord) { mutableStateOf(taxRecord.insuranceAndAdminDeduction.toLong().toString()) }
    var depreciation by remember(taxRecord) { mutableStateOf(taxRecord.depreciationDeduction.toLong().toString()) }
    var otherDed by remember(taxRecord) { mutableStateOf(taxRecord.otherAllowableDeductions.toLong().toString()) }
    var advanceWht by remember(taxRecord) { mutableStateOf(taxRecord.advanceTaxWithheld.toLong().toString()) }
    var status by remember(taxRecord) { mutableStateOf(FilingStatus.safeValueOf(taxRecord.filingStatus)) }
    var filingRef by remember(taxRecord) { mutableStateOf(taxRecord.filingReference) }
    var notes by remember(taxRecord) { mutableStateOf(taxRecord.notes) }

    var regimeExpanded by remember { mutableStateOf(false) }
    var statusExpanded by remember { mutableStateOf(false) }

    val draftRecord = taxRecord.copy(
        taxpayerName = taxpayerName,
        taxIdNumber = taxIdNumber,
        taxRegime = regime.name,
        includeUtilityRecoveryInGross = includeUtil,
        statutoryRepairRatePercent = repairRate.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 20.0,
        taxRatePercent = taxRate.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 25.0,
        municipalPropertyTax = municipalTax.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
        insuranceAndAdminDeduction = insuranceAdmin.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
        depreciationDeduction = depreciation.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
        otherAllowableDeductions = otherDed.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
        advanceTaxWithheld = advanceWht.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
        filingStatus = status.name,
        filingReference = filingRef,
        notes = notes
    )
    val liveComputation = remember(draftRecord, computation) {
        val yearlyMock = com.example.model.YearlyStatementSummary(
            year = computation.fiscalYear,
            months = emptyList(),
            annualRentBilled = 0.0,
            annualRentCollected = computation.annualRentCollected,
            annualUtilityBilled = 0.0,
            annualUtilityRecovered = computation.annualUtilityRecovered,
            annualOtherBilled = 0.0,
            annualOtherCollected = computation.annualOtherIncomeCollected,
            annualTotalRevenue = 0.0,
            annualTotalExpenses = 0.0,
            annualNetOperatingIncome = 0.0,
            yearEndOutstanding = 0.0,
            annualExpensesByCategory = emptyMap()
        )
        FinancialCalculations.computeTaxSummary(yearlyMock, draftRecord)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Annual Tax Computation (FY ${computation.fiscalYear})", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                        Text(profile.formattedBuildingHeading(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (isLocked) {
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Lock, contentDescription = "Filed and Locked", modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("FILED", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TaxSummaryLine("Gross Taxable Property Receipts", FinancialCalculations.formatMoney(liveComputation.grossTaxableReceipts, currency))
                        TaxSummaryLine("Total Allowable Deductions", FinancialCalculations.formatMoney(liveComputation.totalDeductions, currency))
                        TaxSummaryLine("Net Taxable Income", FinancialCalculations.formatMoney(liveComputation.netTaxableIncome, currency))
                        TaxSummaryLine("Gross Tax Liability (${draftRecord.taxRatePercent}%)", FinancialCalculations.formatMoney(liveComputation.grossTaxLiability, currency))
                        TaxSummaryLine("Less: Advance / WHT Credit", FinancialCalculations.formatMoney(liveComputation.advanceTaxWithheld, currency))
                        HorizontalDivider()
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = if (liveComputation.netTaxPayable > 0) "NET TAX PAYABLE" else "NET TAX REFUNDABLE",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = FinancialCalculations.formatMoney(
                                    if (liveComputation.netTaxPayable > 0) liveComputation.netTaxPayable else liveComputation.netTaxRefundable,
                                    currency
                                ),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (liveComputation.netTaxPayable > 0) FinanceOutstanding else FinanceCollected
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onGenerateTaxPdf(false) }, modifier = Modifier.weight(1f).testTag("tax_preview_pdf_btn")) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tax A4 PDF", maxLines = 1)
                    }
                    FilledTonalButton(onClick = { onGenerateTaxPdf(true) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Print A4", maxLines = 1)
                    }
                    OutlinedButton(onClick = onExportExcel, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Excel", maxLines = 1)
                    }
                }
            }
        }

        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Taxpayer Profile & Deductions", style = MaterialTheme.typography.titleMedium)

                OutlinedTextField(
                    value = taxpayerName,
                    onValueChange = { taxpayerName = it },
                    enabled = !isLocked,
                    label = { Text("Taxpayer / Building Entity Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = taxIdNumber,
                    onValueChange = { taxIdNumber = it },
                    enabled = !isLocked,
                    label = { Text("Tax Registration / NTN / EIN") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                ExposedDropdownMenuBox(
                    expanded = regimeExpanded && !isLocked,
                    onExpandedChange = { if (!isLocked) regimeExpanded = !regimeExpanded }
                ) {
                    OutlinedTextField(
                        value = regime.label,
                        onValueChange = {},
                        readOnly = true,
                        enabled = !isLocked,
                        label = { Text("Tax Regime") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = regimeExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = regimeExpanded, onDismissRequest = { regimeExpanded = false }) {
                        TaxRegime.entries.forEach { item ->
                            DropdownMenuItem(text = { Text(item.label) }, onClick = { regime = item; regimeExpanded = false })
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Include Utility Recovery in Gross", style = MaterialTheme.typography.titleSmall)
                        Text("Off = treated as pass-through reimbursement", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = includeUtil, onCheckedChange = { if (!isLocked) includeUtil = it }, enabled = !isLocked)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MoneyField("Repairs Allowance %", repairRate, { if (!isLocked) repairRate = it }, Modifier.weight(1f))
                    MoneyField("Tax Rate %", taxRate, { if (!isLocked) taxRate = it }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MoneyField("Municipal / Prop. Tax", municipalTax, { if (!isLocked) municipalTax = it }, Modifier.weight(1f))
                    MoneyField("Insurance & Admin", insuranceAdmin, { if (!isLocked) insuranceAdmin = it }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MoneyField("Depreciation", depreciation, { if (!isLocked) depreciation = it }, Modifier.weight(1f))
                    MoneyField("Other Deductions", otherDed, { if (!isLocked) otherDed = it }, Modifier.weight(1f))
                }
                MoneyField("Advance / WHT Deducted by Tenants", advanceWht, { if (!isLocked) advanceWht = it }, Modifier.fillMaxWidth())

                ExposedDropdownMenuBox(
                    expanded = statusExpanded && !isLocked,
                    onExpandedChange = { if (!isLocked) statusExpanded = !statusExpanded }
                ) {
                    OutlinedTextField(
                        value = status.label,
                        onValueChange = {},
                        readOnly = true,
                        enabled = !isLocked,
                        label = { Text("Filing Status") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusExpanded) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = statusExpanded, onDismissRequest = { statusExpanded = false }) {
                        FilingStatus.entries.forEach { st ->
                            DropdownMenuItem(text = { Text(st.label) }, onClick = { status = st; statusExpanded = false })
                        }
                    }
                }

                OutlinedTextField(
                    value = filingRef,
                    onValueChange = { filingRef = it },
                    enabled = !isLocked,
                    label = { Text("Filing Reference / Challan No.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    enabled = !isLocked,
                    label = { Text("Auditor / Tax Return Notes") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = { onSaveTaxRecord(draftRecord) },
                    enabled = !isLocked,
                    modifier = Modifier.fillMaxWidth().testTag("save_tax_record_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isLocked) "Tax Record Filed & Locked" else "Save Annual Tax Record")
                }
            }
        }
    }
}

@Composable
private fun PdfTemplateAndLogoSection(
    profile: BuildingProfile,
    logoVersion: Int,
    onSaveProfile: (BuildingProfile) -> Unit,
    onUpdateCustomLogo: (android.net.Uri) -> Unit,
    onResetLogo: () -> Unit,
    onGeneratePdf: (PdfReportType, Boolean) -> Unit,
    onExportExcel: () -> Unit
) {
    val context = LocalContext.current
    val logoBitmap = remember(logoVersion) { LogoStorage.loadBuildingLogoBitmap(context) }
    val hasCustom = remember(logoVersion) { LogoStorage.hasCustomLogo(context) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onUpdateCustomLogo(uri)
    }

    var buildingNum by remember(profile) { mutableStateOf(profile.buildingNumber) }
    var subtitle by remember(profile) { mutableStateOf(profile.buildingSubtitle) }
    var currencyCode by remember(profile) { mutableStateOf(profile.currencyCode) }
    var templateStyle by remember(profile) { mutableStateOf(PdfTemplateStyle.safeValueOf(profile.templateStyle)) }
    var accentTheme by remember(profile) { mutableStateOf(PdfAccentTheme.safeValueOf(profile.accentTheme)) }
    var showLogo by remember(profile) { mutableStateOf(profile.showLogo) }
    var showSignatures by remember(profile) { mutableStateOf(profile.showSignatures) }
    var showKpi by remember(profile) { mutableStateOf(profile.showKpiSummary) }
    var footerNote by remember(profile) { mutableStateOf(profile.footerNote) }

    val draftProfile = profile.copy(
        buildingNumber = buildingNum,
        buildingSubtitle = subtitle,
        currencyCode = currencyCode,
        templateStyle = templateStyle.name,
        accentTheme = accentTheme.name,
        showLogo = showLogo,
        showSignatures = showSignatures,
        showKpiSummary = showKpi,
        footerNote = footerNote
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("A4 Header & Logo Integration", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (logoBitmap != null && showLogo) {
                            Image(
                                bitmap = logoBitmap.asImageBitmap(),
                                contentDescription = "Building PDF Logo",
                                modifier = Modifier.size(56.dp).clip(CircleShape).background(Color.White),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = draftProfile.formattedBuildingHeading(),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(accentTheme.primaryArgb)
                            )
                            Text(
                                text = subtitle.ifBlank { "Commercial Tower" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            logoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("pick_custom_logo_btn")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload Building Logo")
                    }
                    if (hasCustom) {
                        TextButton(onClick = onResetLogo) {
                            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Default")
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = buildingNum,
                        onValueChange = { buildingNum = it },
                        label = { Text("Building No ( )") },
                        placeholder = { Text("e.g. 9") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("building_number_input")
                    )
                    OutlinedTextField(
                        value = currencyCode,
                        onValueChange = { currencyCode = it.uppercase().take(6) },
                        label = { Text("Currency") },
                        placeholder = { Text("PKR / USD") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Building Subtitle / Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = footerNote,
                    onValueChange = { footerNote = it },
                    label = { Text("A4 Footer Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("PDF Template Layout", style = MaterialTheme.typography.titleSmall)
                PdfTemplateStyle.entries.forEach { st ->
                    val selected = templateStyle == st
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { templateStyle = st }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(st.label, style = MaterialTheme.typography.titleSmall)
                                Text(st.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (selected) Icon(Icons.Default.Check, contentDescription = "Selected template")
                        }
                    }
                }

                Text("Print Accent Theme", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PdfAccentTheme.entries.forEach { theme ->
                        val selected = accentTheme == theme
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { accentTheme = theme }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(theme.primaryArgb))
                                    .then(
                                        if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.secondary, CircleShape)
                                        else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) Icon(Icons.Default.Check, contentDescription = theme.label, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(theme.label.split(" ").first(), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                TemplateToggle("Include Building Logo on A4 Header", showLogo) { showLogo = it }
                TemplateToggle("Include KPI Summary Strip", showKpi) { showKpi = it }
                TemplateToggle("Include Accountant & Manager Signatures", showSignatures) { showSignatures = it }

                Button(
                    onClick = { onSaveProfile(draftProfile) },
                    modifier = Modifier.fillMaxWidth().testTag("save_template_settings_btn")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Template Settings")
                }
            }
        }

        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Generate A4 PDF & Excel Exports", style = MaterialTheme.typography.titleMedium)
                PdfReportType.entries.forEach { type ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(type.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { onGeneratePdf(type, false) }) {
                                Text("Preview")
                            }
                            FilledTonalButton(onClick = { onGeneratePdf(type, true) }) {
                                Text("Print A4")
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp)
                }
                Button(
                    onClick = onExportExcel,
                    modifier = Modifier.fillMaxWidth().testTag("export_full_excel_btn")
                ) {
                    Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export Complete Multi-Sheet Excel (.xlsx)")
                }
            }
        }
    }
}

@Composable
private fun TemplateToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun TaxSummaryLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
    }
}
