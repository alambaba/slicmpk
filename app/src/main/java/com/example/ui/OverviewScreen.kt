package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LogoStorage
import com.example.model.BuildingProfile
import com.example.model.FinancialCalculations
import com.example.model.MonthlySummary
import com.example.model.UnitMonthlyRecord
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.FinanceCollected
import com.example.ui.theme.FinanceOutstanding
import com.example.ui.theme.GoldSecondary
import com.example.ui.theme.SlateTertiary

@Composable
fun OverviewScreen(
    profile: BuildingProfile,
    summary: MonthlySummary,
    records: List<UnitMonthlyRecord>,
    logoVersion: Int,
    isWideLayout: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenSheetSync: () -> Unit,
    onAddUnitRecord: () -> Unit,
    onLoadSampleData: () -> Unit,
    onExportMonthlyPdf: () -> Unit,
    onExportExcel: () -> Unit,
    onNavigateToLedger: () -> Unit
) {
    val context = LocalContext.current
    val logoBitmap = remember(logoVersion) { LogoStorage.loadBuildingLogoBitmap(context) }
    val currency = profile.currencyCode.ifBlank { "PKR" }
    val overdueUnits = remember(records) {
        records.filter { it.closingOutstanding > 0.01 }.sortedByDescending { it.closingOutstanding }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 960.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                BuildingBannerCard(
                    profile = profile,
                    logoBitmap = logoBitmap,
                    year = summary.year,
                    month = summary.month,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth
                )
            }

            item {
                RevenueHeroCard(
                    summary = summary,
                    currency = currency,
                    isWideLayout = isWideLayout
                )
            }

            item {
                QuickActionsRow(
                    onOpenSheetSync = onOpenSheetSync,
                    onAddUnitRecord = onAddUnitRecord,
                    onExportMonthlyPdf = onExportMonthlyPdf,
                    onExportExcel = onExportExcel
                )
            }

            if (records.isEmpty()) {
                item {
                    EmptyBuildingStateCard(
                        onOpenSheetSync = onOpenSheetSync,
                        onAddUnitRecord = onAddUnitRecord,
                        onLoadSampleData = onLoadSampleData
                    )
                }
            } else {
                item {
                    RevenueMixChartCard(summary = summary, currency = currency)
                }

                item {
                    OutstandingWatchlistCard(
                        overdueUnits = overdueUnits,
                        currency = currency,
                        onViewAll = onNavigateToLedger
                    )
                }
            }
        }
    }
}

@Composable
private fun BuildingBannerCard(
    profile: BuildingProfile,
    logoBitmap: android.graphics.Bitmap?,
    year: Int,
    month: Int,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (logoBitmap != null) {
                    Image(
                        bitmap = logoBitmap.asImageBitmap(),
                        contentDescription = "State Life Building Logo",
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        contentScale = ContentScale.Crop
                    )
                }
                Column {
                    Text(
                        text = profile.formattedBuildingHeading(),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = profile.buildingSubtitle.ifBlank { "Commercial Revenue & Tax Ledger" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPreviousMonth, modifier = Modifier.testTag("prev_month_btn")) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous Month"
                        )
                    }
                    Text(
                        text = "${FinancialCalculations.shortMonthName(month)} $year",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    IconButton(onClick = onNextMonth, modifier = Modifier.testTag("next_month_btn")) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next Month"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RevenueHeroCard(
    summary: MonthlySummary,
    currency: String,
    isWideLayout: Boolean
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            EmeraldPrimary,
                            Color(0xFF0A392B),
                            Color(0xFF154738)
                        )
                    )
                )
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            text = "TOTAL REVENUE COLLECTED (${FinancialCalculations.shortMonthName(summary.month).uppercase()})",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFBFE6D5)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = FinancialCalculations.formatMoney(summary.totalCollected, currency),
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text("EOM Outstanding", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFD8D6))
                            Text(
                                text = FinancialCalculations.formatCompactMoney(summary.closingOutstanding, currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFFFDFDC)
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Collection Efficiency (${summary.unitCount} active units)",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD7EDE3)
                        )
                        Text(
                            text = "${String.format(java.util.Locale.US, "%.1f", summary.collectionRatePercent)}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (summary.collectionRatePercent / 100.0).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = Color(0xFFE8BF6A),
                        trackColor = Color.White.copy(alpha = 0.2f)
                    )
                }

                if (isWideLayout) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HeroMetricTile("Rent Collected", FinancialCalculations.formatMoney(summary.rentCollected, currency), "Billed ${FinancialCalculations.formatCompactMoney(summary.rentBilled, currency)}", Modifier.weight(1f))
                        HeroMetricTile("Utility Recovered", FinancialCalculations.formatMoney(summary.utilityRecovered, currency), "Billed ${FinancialCalculations.formatCompactMoney(summary.utilityBilled, currency)}", Modifier.weight(1f))
                        HeroMetricTile("Other Income", FinancialCalculations.formatMoney(summary.otherIncomeCollected, currency), "Billed ${FinancialCalculations.formatCompactMoney(summary.otherIncomeBilled, currency)}", Modifier.weight(1f))
                        HeroMetricTile("Net Operating Income", FinancialCalculations.formatMoney(summary.netOperatingIncome, currency), "After ${FinancialCalculations.formatCompactMoney(summary.totalExpenses, currency)} exp", Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HeroMetricTile("Rent Collected", FinancialCalculations.formatCompactMoney(summary.rentCollected, currency), "Billed ${FinancialCalculations.formatCompactMoney(summary.rentBilled, currency)}", Modifier.weight(1f))
                            HeroMetricTile("Utility Recovered", FinancialCalculations.formatCompactMoney(summary.utilityRecovered, currency), "Billed ${FinancialCalculations.formatCompactMoney(summary.utilityBilled, currency)}", Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HeroMetricTile("Other Income", FinancialCalculations.formatCompactMoney(summary.otherIncomeCollected, currency), "Billed ${FinancialCalculations.formatCompactMoney(summary.otherIncomeBilled, currency)}", Modifier.weight(1f))
                            HeroMetricTile("Net Income", FinancialCalculations.formatCompactMoney(summary.netOperatingIncome, currency), "Exp ${FinancialCalculations.formatCompactMoney(summary.totalExpenses, currency)}", Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricTile(label: String, value: String, sub: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.12f)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFCDE5DA))
            Spacer(Modifier.height(2.dp))
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = Color(0xFFB5D6C7))
        }
    }
}

@Composable
private fun QuickActionsRow(
    onOpenSheetSync: () -> Unit,
    onAddUnitRecord: () -> Unit,
    onExportMonthlyPdf: () -> Unit,
    onExportExcel: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Accounting Actions", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onOpenSheetSync,
                modifier = Modifier.weight(1f).testTag("overview_sync_sheet_btn"),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Google Sheet", maxLines = 1)
            }
            FilledTonalButton(
                onClick = onAddUnitRecord,
                modifier = Modifier.weight(1f).testTag("overview_add_unit_btn"),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add Unit", maxLines = 1)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onExportMonthlyPdf,
                modifier = Modifier.weight(1f).testTag("overview_a4_pdf_btn"),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("A4 PDF Report", maxLines = 1)
            }
            OutlinedButton(
                onClick = onExportExcel,
                modifier = Modifier.weight(1f).testTag("overview_excel_btn"),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Icon(Icons.Default.TableView, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Excel (.xlsx)", maxLines = 1)
            }
        }
    }
}

@Composable
private fun RevenueMixChartCard(summary: MonthlySummary, currency: String) {
    val total = summary.totalCollected.coerceAtLeast(1.0)
    val rentShare = (summary.rentCollected / total).toFloat()
    val utilShare = (summary.utilityRecovered / total).toFloat()
    val otherShare = (summary.otherIncomeCollected / total).toFloat()

    Card(shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Revenue Composition (${FinancialCalculations.monthName(summary.month)})", style = MaterialTheme.typography.titleMedium)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            ) {
                val w = size.width
                val h = size.height
                val rentW = w * rentShare
                val utilW = w * utilShare
                val otherW = (w - rentW - utilW).coerceAtLeast(0f)

                drawRoundRect(
                    color = Color(0xFFE6ECE9),
                    topLeft = Offset.Zero,
                    size = Size(w, h),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                if (rentW > 0f) {
                    drawRect(color = FinanceCollected, topLeft = Offset(0f, 0f), size = Size(rentW, h))
                }
                if (utilW > 0f) {
                    drawRect(color = SlateTertiary, topLeft = Offset(rentW, 0f), size = Size(utilW, h))
                }
                if (otherW > 0f && summary.otherIncomeCollected > 0.0) {
                    drawRect(color = GoldSecondary, topLeft = Offset(rentW + utilW, 0f), size = Size(otherW, h))
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                LegendPill("Rent", FinancialCalculations.formatCompactMoney(summary.rentCollected, currency), FinanceCollected)
                LegendPill("Utilities", FinancialCalculations.formatCompactMoney(summary.utilityRecovered, currency), SlateTertiary)
                LegendPill("Other", FinancialCalculations.formatCompactMoney(summary.otherIncomeCollected, currency), GoldSecondary)
            }
        }
    }
}

@Composable
private fun LegendPill(title: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Column {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun OutstandingWatchlistCard(
    overdueUnits: List<UnitMonthlyRecord>,
    currency: String,
    onViewAll: () -> Unit
) {
    Card(shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.WarningAmber, contentDescription = null, tint = FinanceOutstanding)
                    Text("End-of-Month Outstanding (${overdueUnits.size})", style = MaterialTheme.typography.titleMedium)
                }
                androidx.compose.material3.TextButton(onClick = onViewAll) { Text("View Ledger") }
            }

            if (overdueUnits.isEmpty()) {
                Text(
                    text = "All active units are settled for this month with zero outstanding balance.",
                    style = MaterialTheme.typography.bodySmall,
                    color = FinanceCollected
                )
            } else {
                overdueUnits.take(4).forEach { unit ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${unit.unitCode} • ${unit.tenantName}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Rent Bal: ${FinancialCalculations.formatCompactMoney(unit.rentOutstanding, currency)} | Util Bal: ${FinancialCalculations.formatCompactMoney(unit.utilityOutstanding, currency)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = FinancialCalculations.formatMoney(unit.closingOutstanding, currency),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = FinanceOutstanding
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyBuildingStateCard(
    onOpenSheetSync: () -> Unit,
    onAddUnitRecord: () -> Unit,
    onLoadSampleData: () -> Unit
) {
    Card(shape = RoundedCornerShape(20.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(id = R.string.empty_records_title),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = stringResource(id = R.string.empty_records_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onOpenSheetSync) { Text("Sync Google Sheet") }
                OutlinedButton(onClick = onAddUnitRecord) { Text("Add Unit") }
            }
            androidx.compose.material3.TextButton(
                onClick = onLoadSampleData,
                modifier = Modifier.testTag("load_sample_building_data_btn")
            ) {
                Text("Load Sample State Life Building Dataset")
            }
        }
    }
}
