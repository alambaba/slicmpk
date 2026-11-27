package com.example.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.export.PdfReportType
import com.example.model.BuildingProfile
import com.example.model.ExpenseCategory
import com.example.model.FinancialCalculations
import com.example.model.MonthlyExpense
import com.example.model.MonthlySummary
import com.example.model.YearlyStatementSummary
import com.example.ui.theme.FinanceCollected
import com.example.ui.theme.FinanceOutstanding

@Composable
fun StatementsScreen(
    profile: BuildingProfile,
    selectedYear: Int,
    selectedMonth: Int,
    monthlySummary: MonthlySummary,
    yearlyStatement: YearlyStatementSummary,
    monthExpenses: List<MonthlyExpense>,
    onChangeYear: (Int) -> Unit,
    onAddExpense: () -> Unit,
    onDeleteExpense: (String) -> Unit,
    onGeneratePdf: (PdfReportType, Boolean) -> Unit,
    onExportExcel: () -> Unit
) {
    val currency = profile.currencyCode.ifBlank { "PKR" }
    var isYearlyMode by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 1000.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(shape = RoundedCornerShape(18.dp)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = !isYearlyMode,
                                onClick = { isYearlyMode = false },
                                shape = SegmentedButtonDefaults.itemShape(0, 2),
                                modifier = Modifier.testTag("tab_monthly_statement")
                            ) { Text("Monthly Income") }
                            SegmentedButton(
                                selected = isYearlyMode,
                                onClick = { isYearlyMode = true },
                                shape = SegmentedButtonDefaults.itemShape(1, 2),
                                modifier = Modifier.testTag("tab_yearly_statement")
                            ) { Text("Yearly Statement") }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isYearlyMode) "Fiscal Year $selectedYear"
                                else "${FinancialCalculations.monthName(selectedMonth)} $selectedYear",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onChangeYear(selectedYear - 1) }) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous Year")
                                }
                                Text("$selectedYear", style = MaterialTheme.typography.labelLarge)
                                IconButton(onClick = { onChangeYear(selectedYear + 1) }) {
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next Year")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val repType = if (isYearlyMode) PdfReportType.YEARLY_STATEMENT else PdfReportType.MONTHLY_INCOME_STATEMENT
                            Button(
                                onClick = { onGeneratePdf(repType, false) },
                                modifier = Modifier.weight(1f).testTag("statement_preview_pdf_btn")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Preview A4", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = { onGeneratePdf(repType, true) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Print A4", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onExportExcel,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Excel", maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (!isYearlyMode) {
                item {
                    MonthlyIncomeStatementCard(summary = monthlySummary, currency = currency)
                }
                item {
                    MonthlyExpenseLogCard(
                        expenses = monthExpenses,
                        currency = currency,
                        onAddExpense = onAddExpense,
                        onDeleteExpense = onDeleteExpense
                    )
                }
            } else {
                item {
                    YearlyChartCard(yearly = yearlyStatement, currency = currency)
                }
                item {
                    YearlyStatementTableCard(yearly = yearlyStatement, currency = currency)
                }
            }
        }
    }
}

@Composable
private fun MonthlyIncomeStatementCard(summary: MonthlySummary, currency: String) {
    Card(shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Statement of Income & Expenditure",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "${FinancialCalculations.monthName(summary.month)} ${summary.year}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            HorizontalDivider()

            StatementSectionLabel("OPERATING REVENUE (COLLECTED)")
            StatementRow("Rent Revenue Collected", FinancialCalculations.formatMoney(summary.rentCollected, currency))
            StatementRow("Utility Recovery (Electricity / Water / HVAC)", FinancialCalculations.formatMoney(summary.utilityRecovered, currency))
            StatementRow("Other Commercial Income (Parking / Signage / Fees)", FinancialCalculations.formatMoney(summary.otherIncomeCollected, currency))
            StatementTotalRow("Total Operating Revenue", FinancialCalculations.formatMoney(summary.totalCollected, currency), FinanceCollected)

            Spacer(Modifier.height(4.dp))
            StatementSectionLabel("OPERATING EXPENDITURE")
            ExpenseCategory.entries.forEach { cat ->
                val amt = summary.expensesByCategory[cat] ?: 0.0
                if (amt > 0.0) {
                    StatementRow(cat.label, FinancialCalculations.formatMoney(amt, currency))
                }
            }
            StatementTotalRow("Total Operating Expenses", FinancialCalculations.formatMoney(summary.totalExpenses, currency), MaterialTheme.colorScheme.onSurface)

            HorizontalDivider(thickness = 1.5.dp)
            StatementTotalRow(
                "NET OPERATING INCOME",
                FinancialCalculations.formatMoney(summary.netOperatingIncome, currency),
                if (summary.netOperatingIncome >= 0) FinanceCollected else FinanceOutstanding
            )
            StatementRow(
                "End-of-Month Tenant Outstanding (Receivables)",
                FinancialCalculations.formatMoney(summary.closingOutstanding, currency)
            )
        }
    }
}

@Composable
private fun MonthlyExpenseLogCard(
    expenses: List<MonthlyExpense>,
    currency: String,
    onAddExpense: () -> Unit,
    onDeleteExpense: (String) -> Unit
) {
    Card(shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Building Expenses (${expenses.size})", style = MaterialTheme.typography.titleMedium)
                FilledTonalButton(
                    onClick = onAddExpense,
                    modifier = Modifier.testTag("add_expense_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Expense")
                }
            }

            if (expenses.isEmpty()) {
                Text(
                    "No operating expenses logged for this month.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                expenses.forEach { exp ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exp.description, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${ExpenseCategory.safeValueOf(exp.category).label}${if (exp.vendor.isNotBlank()) " • ${exp.vendor}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                FinancialCalculations.formatMoney(exp.amount, currency),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            IconButton(onClick = { if (exp.id.isNotBlank()) onDeleteExpense(exp.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete expense", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YearlyChartCard(yearly: YearlyStatementSummary, currency: String) {
    val maxVal = yearly.months.maxOfOrNull { maxOf(it.totalRevenue, it.totalExpenses) }?.coerceAtLeast(1.0) ?: 1.0

    Card(shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Annual Revenue (${yearly.year})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(FinancialCalculations.formatCompactMoney(yearly.annualTotalRevenue, currency), style = MaterialTheme.typography.titleLarge, color = FinanceCollected)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Annual Net Income", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        FinancialCalculations.formatCompactMoney(yearly.annualNetOperatingIncome, currency),
                        style = MaterialTheme.typography.titleLarge,
                        color = if (yearly.annualNetOperatingIncome >= 0) MaterialTheme.colorScheme.primary else FinanceOutstanding
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                val barGroupW = size.width / 12f
                val barW = (barGroupW * 0.34f).coerceAtLeast(4f)
                yearly.months.forEachIndexed { idx, row ->
                    val cx = idx * barGroupW + barGroupW * 0.15f
                    val revH = ((row.totalRevenue / maxVal) * (size.height - 16f)).toFloat()
                    val expH = ((row.totalExpenses / maxVal) * (size.height - 16f)).toFloat()

                    drawRect(
                        color = FinanceCollected,
                        topLeft = Offset(cx, size.height - revH),
                        size = Size(barW, revH)
                    )
                    drawRect(
                        color = Color(0xFFB8860B),
                        topLeft = Offset(cx + barW + 2f, size.height - expH),
                        size = Size(barW, expH)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                (1..12).forEach { m ->
                    Text(
                        text = FinancialCalculations.shortMonthName(m).take(1),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun YearlyStatementTableCard(yearly: YearlyStatementSummary, currency: String) {
    Card(shape = RoundedCornerShape(18.dp)) {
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
                YrCell("Month", 84.dp, true, Color.White)
                YrCell("Rent", 94.dp, true, Color.White, TextAlign.End)
                YrCell("Utility Rec.", 94.dp, true, Color.White, TextAlign.End)
                YrCell("Other Inc.", 88.dp, true, Color.White, TextAlign.End)
                YrCell("Total Rev.", 98.dp, true, Color.White, TextAlign.End)
                YrCell("Expenses", 92.dp, true, Color.White, TextAlign.End)
                YrCell("Net Income", 98.dp, true, Color.White, TextAlign.End)
            }

            yearly.months.forEachIndexed { idx, row ->
                Row(
                    modifier = Modifier
                        .background(if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f) else Color.Transparent)
                        .padding(vertical = 7.dp, horizontal = 6.dp)
                ) {
                    YrCell(FinancialCalculations.shortMonthName(row.month), 84.dp, true, MaterialTheme.colorScheme.onSurface)
                    YrCell(FinancialCalculations.formatCompactMoney(row.rentCollected, currency), 94.dp, false, MaterialTheme.colorScheme.onSurface, TextAlign.End)
                    YrCell(FinancialCalculations.formatCompactMoney(row.utilityRecovered, currency), 94.dp, false, MaterialTheme.colorScheme.onSurface, TextAlign.End)
                    YrCell(FinancialCalculations.formatCompactMoney(row.otherIncomeCollected, currency), 88.dp, false, MaterialTheme.colorScheme.onSurface, TextAlign.End)
                    YrCell(FinancialCalculations.formatCompactMoney(row.totalRevenue, currency), 98.dp, true, FinanceCollected, TextAlign.End)
                    YrCell(FinancialCalculations.formatCompactMoney(row.totalExpenses, currency), 92.dp, false, MaterialTheme.colorScheme.onSurface, TextAlign.End)
                    YrCell(
                        FinancialCalculations.formatCompactMoney(row.netOperatingIncome, currency),
                        98.dp,
                        true,
                        if (row.netOperatingIncome >= 0) MaterialTheme.colorScheme.primary else FinanceOutstanding,
                        TextAlign.End
                    )
                }
                HorizontalDivider(thickness = 0.5.dp)
            }

            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                    .padding(vertical = 8.dp, horizontal = 6.dp)
            ) {
                YrCell("ANNUAL", 84.dp, true, MaterialTheme.colorScheme.primary)
                YrCell(FinancialCalculations.formatCompactMoney(yearly.annualRentCollected, currency), 94.dp, true, MaterialTheme.colorScheme.primary, TextAlign.End)
                YrCell(FinancialCalculations.formatCompactMoney(yearly.annualUtilityRecovered, currency), 94.dp, true, MaterialTheme.colorScheme.primary, TextAlign.End)
                YrCell(FinancialCalculations.formatCompactMoney(yearly.annualOtherCollected, currency), 88.dp, true, MaterialTheme.colorScheme.primary, TextAlign.End)
                YrCell(FinancialCalculations.formatCompactMoney(yearly.annualTotalRevenue, currency), 98.dp, true, MaterialTheme.colorScheme.primary, TextAlign.End)
                YrCell(FinancialCalculations.formatCompactMoney(yearly.annualTotalExpenses, currency), 92.dp, true, MaterialTheme.colorScheme.primary, TextAlign.End)
                YrCell(FinancialCalculations.formatCompactMoney(yearly.annualNetOperatingIncome, currency), 98.dp, true, MaterialTheme.colorScheme.primary, TextAlign.End)
            }
        }
    }
}

@Composable
private fun StatementSectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
}

@Composable
private fun StatementRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
    }
}

@Composable
private fun StatementTotalRow(label: String, value: String, color: Color) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = color)
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = color)
        }
    }
}

@Composable
private fun YrCell(text: String, width: Dp, bold: Boolean, color: Color, align: TextAlign = TextAlign.Start) {
    Text(
        text = text,
        style = if (bold) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodySmall,
        color = color,
        textAlign = align,
        maxLines = 1,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}
