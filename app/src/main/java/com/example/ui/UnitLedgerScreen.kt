package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.BuildingProfile
import com.example.model.FinancialCalculations
import com.example.model.MonthlySummary
import com.example.model.PaymentStatusFilter
import com.example.model.ReportFilterState
import com.example.model.RevenueCategoryFilter
import com.example.model.UnitMonthlyRecord
import com.example.ui.theme.FinanceCollected
import com.example.ui.theme.FinanceCollectedBg
import com.example.ui.theme.FinanceOutstanding
import com.example.ui.theme.FinanceOutstandingBg
import com.example.ui.theme.FinanceWarning
import com.example.ui.theme.FinanceWarningBg

@Composable
fun UnitLedgerScreen(
    profile: BuildingProfile,
    filters: ReportFilterState,
    availableFloors: List<String>,
    records: List<UnitMonthlyRecord>,
    summary: MonthlySummary,
    onUpdateFilters: ((ReportFilterState) -> ReportFilterState) -> Unit,
    onAddRecord: () -> Unit,
    onEditRecord: (UnitMonthlyRecord) -> Unit,
    onDeleteRecord: (String) -> Unit,
    onOpenSheetSync: () -> Unit,
    onExportMonthlyPdf: () -> Unit
) {
    val currency = profile.currencyCode.ifBlank { "PKR" }
    var tableMode by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LedgerFilterHeader(
                    filters = filters,
                    availableFloors = availableFloors,
                    tableMode = tableMode,
                    onToggleTableMode = { tableMode = it },
                    onUpdateFilters = onUpdateFilters,
                    onAddRecord = onAddRecord,
                    onOpenSheetSync = onOpenSheetSync,
                    onExportMonthlyPdf = onExportMonthlyPdf
                )
            }

            item {
                LedgerSummaryStrip(summary = summary, currency = currency)
            }

            if (records.isEmpty()) {
                item {
                    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("No Matching Unit Records", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Adjust your month, floor, status, or category filters, or sync from Google Sheets.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else if (tableMode) {
                item {
                    UnitLedgerTableCard(
                        records = records,
                        summary = summary,
                        currency = currency,
                        onEditRecord = onEditRecord
                    )
                }
            } else {
                items(records, key = { it.id.ifBlank { "${it.unitCode}_${it.month}_${it.year}" } }) { rec ->
                    UnitTenantSummaryCard(
                        record = rec,
                        currency = currency,
                        onEdit = { onEditRecord(rec) },
                        onDelete = { if (rec.id.isNotBlank()) onDeleteRecord(rec.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LedgerFilterHeader(
    filters: ReportFilterState,
    availableFloors: List<String>,
    tableMode: Boolean,
    onToggleTableMode: (Boolean) -> Unit,
    onUpdateFilters: ((ReportFilterState) -> ReportFilterState) -> Unit,
    onAddRecord: () -> Unit,
    onOpenSheetSync: () -> Unit,
    onExportMonthlyPdf: () -> Unit
) {
    Card(shape = RoundedCornerShape(18.dp)) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${FinancialCalculations.monthName(filters.selectedMonth)} ${filters.selectedYear} Unit Roster",
                    style = MaterialTheme.typography.titleLarge
                )
                SingleChoiceSegmentedButtonRow {
                    SegmentedButton(
                        selected = !tableMode,
                        onClick = { onToggleTableMode(false) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        icon = { Icon(Icons.Default.ViewAgenda, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    ) { Text("Cards") }
                    SegmentedButton(
                        selected = tableMode,
                        onClick = { onToggleTableMode(true) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        icon = { Icon(Icons.Default.TableRows, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    ) { Text("Table") }
                }
            }

            OutlinedTextField(
                value = filters.searchQuery,
                onValueChange = { q -> onUpdateFilters { it.copy(searchQuery = q) } },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search units") },
                placeholder = { Text("Search unit no, tenant, or floor...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("ledger_search_input")
            )

            // Month selector strip
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items((1..12).toList()) { m ->
                    FilterChip(
                        selected = filters.selectedMonth == m,
                        onClick = { onUpdateFilters { it.copy(selectedMonth = m) } },
                        label = { Text(FinancialCalculations.shortMonthName(m)) }
                    )
                }
            }

            // Status & Category Filters
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(PaymentStatusFilter.entries) { status ->
                    FilterChip(
                        selected = filters.statusFilter == status,
                        onClick = { onUpdateFilters { it.copy(statusFilter = status) } },
                        label = { Text(status.label) }
                    )
                }
                items(RevenueCategoryFilter.entries.filter { it != RevenueCategoryFilter.ALL }) { cat ->
                    FilterChip(
                        selected = filters.categoryFilter == cat,
                        onClick = {
                            onUpdateFilters {
                                it.copy(categoryFilter = if (it.categoryFilter == cat) RevenueCategoryFilter.ALL else cat)
                            }
                        },
                        label = { Text(cat.label) }
                    )
                }
                items(availableFloors.filter { it != "ALL" }) { floor ->
                    FilterChip(
                        selected = filters.floorFilter.equals(floor, ignoreCase = true),
                        onClick = {
                            onUpdateFilters {
                                it.copy(floorFilter = if (it.floorFilter.equals(floor, ignoreCase = true)) "ALL" else floor)
                            }
                        },
                        label = { Text(floor) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onAddRecord,
                    modifier = Modifier.weight(1f).testTag("ledger_add_unit_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Unit", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenSheetSync,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sheet Sync", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onExportMonthlyPdf,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("A4 PDF", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun LedgerSummaryStrip(summary: MonthlySummary, currency: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CompactStatChip("Units", "${summary.unitCount}", MaterialTheme.colorScheme.primary)
        CompactStatChip("Rent Rec.", FinancialCalculations.formatCompactMoney(summary.rentCollected, currency), FinanceCollected)
        CompactStatChip("Utility Rec.", FinancialCalculations.formatCompactMoney(summary.utilityRecovered, currency), MaterialTheme.colorScheme.tertiary)
        CompactStatChip("Other Inc.", FinancialCalculations.formatCompactMoney(summary.otherIncomeCollected, currency), MaterialTheme.colorScheme.secondary)
        CompactStatChip("EOM Outst.", FinancialCalculations.formatCompactMoney(summary.closingOutstanding, currency), FinanceOutstanding)
    }
}

@Composable
private fun CompactStatChip(label: String, value: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = accent)
        }
    }
}

@Composable
private fun UnitTenantSummaryCard(
    record: UnitMonthlyRecord,
    currency: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val (statusColor, statusBg) = when (record.paymentStatus) {
        PaymentStatusFilter.PAID -> FinanceCollected to FinanceCollectedBg
        PaymentStatusFilter.PARTIAL -> FinanceWarning to FinanceWarningBg
        else -> FinanceOutstanding to FinanceOutstandingBg
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = record.unitCode,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Column {
                        Text(record.tenantName, style = MaterialTheme.typography.titleMedium)
                        val meta = listOfNotNull(
                            record.floor.takeIf { it.isNotBlank() },
                            record.leaseRef.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Surface(shape = RoundedCornerShape(8.dp), color = statusBg) {
                    Text(
                        text = record.paymentStatus.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UnitMetricCol("Rent", record.rentCollected, record.rentBilled, currency, Modifier.weight(1f))
                UnitMetricCol("Utility Rec.", record.utilityRecovered, record.utilityBilled, currency, Modifier.weight(1f))
                UnitMetricCol("Other Inc.", record.otherIncomeCollected, record.otherIncomeBilled, currency, Modifier.weight(1f))
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("End-of-Month Outstanding", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = FinancialCalculations.formatMoney(record.closingOutstanding, currency),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (record.closingOutstanding > 0.01) FinanceOutstanding else FinanceCollected
                    )
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_unit_${record.unitCode}")) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit unit ${record.unitCode}")
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_unit_${record.unitCode}")) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete unit ${record.unitCode}", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun UnitMetricCol(
    title: String,
    collected: Double,
    billed: Double,
    currency: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = FinancialCalculations.formatCompactMoney(collected, currency),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "of ${FinancialCalculations.formatCompactMoney(billed, currency)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun UnitLedgerTableCard(
    records: List<UnitMonthlyRecord>,
    summary: MonthlySummary,
    currency: String,
    onEditRecord: (UnitMonthlyRecord) -> Unit
) {
    Card(shape = RoundedCornerShape(16.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp))
                    .padding(vertical = 8.dp, horizontal = 6.dp)
            ) {
                TableCell("Unit", 64.dp, true, Color.White)
                TableCell("Tenant", 160.dp, true, Color.White)
                TableCell("Rent Paid", 94.dp, true, Color.White, TextAlign.End)
                TableCell("Util Rec.", 94.dp, true, Color.White, TextAlign.End)
                TableCell("Other Inc.", 86.dp, true, Color.White, TextAlign.End)
                TableCell("Collected", 96.dp, true, Color.White, TextAlign.End)
                TableCell("EOM Outst.", 98.dp, true, Color.White, TextAlign.End)
            }

            records.forEachIndexed { idx, rec ->
                Row(
                    modifier = Modifier
                        .background(if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f) else Color.Transparent)
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TableCell(rec.unitCode, 64.dp, true, MaterialTheme.colorScheme.primary)
                    TableCell(rec.tenantName, 160.dp, false, MaterialTheme.colorScheme.onSurface)
                    TableCell(FinancialCalculations.formatCompactMoney(rec.rentCollected, currency), 94.dp, false, MaterialTheme.colorScheme.onSurface, TextAlign.End)
                    TableCell(FinancialCalculations.formatCompactMoney(rec.utilityRecovered, currency), 94.dp, false, MaterialTheme.colorScheme.onSurface, TextAlign.End)
                    TableCell(FinancialCalculations.formatCompactMoney(rec.otherIncomeCollected, currency), 86.dp, false, MaterialTheme.colorScheme.onSurface, TextAlign.End)
                    TableCell(FinancialCalculations.formatCompactMoney(rec.totalCollectedThisMonth, currency), 96.dp, true, FinanceCollected, TextAlign.End)
                    TableCell(
                        FinancialCalculations.formatCompactMoney(rec.closingOutstanding, currency),
                        98.dp,
                        true,
                        if (rec.closingOutstanding > 0.01) FinanceOutstanding else FinanceCollected,
                        TextAlign.End
                    )
                    IconButton(onClick = { onEditRecord(rec) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit ${rec.unitCode}", modifier = Modifier.size(16.dp))
                    }
                }
                HorizontalDivider(thickness = 0.5.dp)
            }

            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                    .padding(vertical = 8.dp, horizontal = 6.dp)
            ) {
                TableCell("TOTAL", 64.dp, true, MaterialTheme.colorScheme.primary)
                TableCell("${records.size} Units", 160.dp, true, MaterialTheme.colorScheme.primary)
                TableCell(FinancialCalculations.formatCompactMoney(summary.rentCollected, currency), 94.dp, true, MaterialTheme.colorScheme.primary, TextAlign.End)
                TableCell(FinancialCalculations.formatCompactMoney(summary.utilityRecovered, currency), 94.dp, true, MaterialTheme.colorScheme.primary, TextAlign.End)
                TableCell(FinancialCalculations.formatCompactMoney(summary.otherIncomeCollected, currency), 86.dp, true, MaterialTheme.colorScheme.primary, TextAlign.End)
                TableCell(FinancialCalculations.formatCompactMoney(summary.totalCollected, currency), 96.dp, true, MaterialTheme.colorScheme.primary, TextAlign.End)
                TableCell(FinancialCalculations.formatCompactMoney(summary.closingOutstanding, currency), 98.dp, true, FinanceOutstanding, TextAlign.End)
            }
        }
    }
}

@Composable
private fun TableCell(
    text: String,
    width: Dp,
    bold: Boolean,
    color: Color,
    align: TextAlign = TextAlign.Start
) {
    Text(
        text = text,
        style = if (bold) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodySmall,
        color = color,
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}
