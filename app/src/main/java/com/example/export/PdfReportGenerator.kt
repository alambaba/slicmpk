package com.example.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.LogoStorage
import com.example.model.BuildingProfile
import com.example.model.ExpenseCategory
import com.example.model.FinancialCalculations
import com.example.model.MonthlySummary
import com.example.model.PdfAccentTheme
import com.example.model.PdfTemplateStyle
import com.example.model.TaxComputationSummary
import com.example.model.TaxFilingRecord
import com.example.model.UnitMonthlyRecord
import com.example.model.YearlyStatementSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PdfReportType(val title: String) {
    MONTHLY_UNIT_REPORT("Monthly Rent, Utility Recovery & Unit Tenant Summary"),
    MONTHLY_INCOME_STATEMENT("Monthly Statement of Income & Expenditure"),
    YEARLY_STATEMENT("Annual Consolidated Financial Statement"),
    TAX_FILING_SCHEDULE("Annual Property Tax Filing & Computation"),
    FULL_ACCOUNTING_PACK("Complete Commercial Building Accounting Pack")
}

object PdfReportGenerator {
    // Standard ISO A4 size in PostScript points (72 DPI): 595 x 842
    private const val A4_WIDTH = 595
    private const val A4_HEIGHT = 842
    private const val MARGIN_X = 32f
    private const val MARGIN_TOP = 30f
    private const val MARGIN_BOTTOM = 42f
    private const val CONTENT_WIDTH = A4_WIDTH - 2 * MARGIN_X

    suspend fun generateA4Pdf(
        context: Context,
        reportType: PdfReportType,
        profile: BuildingProfile,
        year: Int,
        month: Int,
        filteredRecords: List<UnitMonthlyRecord>,
        monthlySummary: MonthlySummary,
        yearlySummary: YearlyStatementSummary,
        taxRecord: TaxFilingRecord,
        taxComputation: TaxComputationSummary
    ): File = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = "StateLife_A4_${reportType.name}_${year}_${month.toString().padStart(2, '0')}.pdf"
        val outFile = File(exportDir, fileName)

        val logoBitmap = if (profile.showLogo) LogoStorage.loadBuildingLogoBitmap(context) else null
        val style = PdfTemplateStyle.safeValueOf(profile.templateStyle)
        val theme = PdfAccentTheme.safeValueOf(profile.accentTheme)
        val currency = profile.currencyCode.ifBlank { "PKR" }

        val pdf = PdfDocument()
        val writer = A4PageWriter(
            pdf = pdf,
            profile = profile,
            style = style,
            theme = theme,
            logoBitmap = logoBitmap,
            reportTitle = reportType.title,
            periodLabel = when (reportType) {
                PdfReportType.YEARLY_STATEMENT, PdfReportType.TAX_FILING_SCHEDULE -> "Fiscal Year $year"
                else -> "${FinancialCalculations.monthName(month)} $year"
            }
        )

        try {
            writer.startNewPage()

            if (reportType == PdfReportType.MONTHLY_UNIT_REPORT || reportType == PdfReportType.FULL_ACCOUNTING_PACK) {
                drawMonthlyUnitReport(writer, filteredRecords, monthlySummary, currency, style)
            }
            if (reportType == PdfReportType.MONTHLY_INCOME_STATEMENT || reportType == PdfReportType.FULL_ACCOUNTING_PACK) {
                if (reportType == PdfReportType.FULL_ACCOUNTING_PACK) writer.startNewPage()
                drawMonthlyIncomeStatement(writer, monthlySummary, currency)
            }
            if (reportType == PdfReportType.YEARLY_STATEMENT || reportType == PdfReportType.FULL_ACCOUNTING_PACK) {
                if (reportType == PdfReportType.FULL_ACCOUNTING_PACK) writer.startNewPage()
                drawYearlyStatement(writer, yearlySummary, currency)
            }
            if (reportType == PdfReportType.TAX_FILING_SCHEDULE || reportType == PdfReportType.FULL_ACCOUNTING_PACK) {
                if (reportType == PdfReportType.FULL_ACCOUNTING_PACK) writer.startNewPage()
                drawTaxSchedule(writer, taxRecord, taxComputation, currency)
            }

            if (profile.showSignatures) {
                writer.drawSignatureBlock()
            }
            writer.finishCurrentPage()

            FileOutputStream(outFile).use { fos ->
                pdf.writeTo(fos)
            }
        } finally {
            pdf.close()
        }

        outFile
    }

    private fun drawMonthlyUnitReport(
        w: A4PageWriter,
        records: List<UnitMonthlyRecord>,
        summary: MonthlySummary,
        currency: String,
        style: PdfTemplateStyle
    ) {
        if (w.profile.showKpiSummary) {
            w.drawKpiStrip(
                listOf(
                    "Rent Collected" to FinancialCalculations.formatMoney(summary.rentCollected, currency),
                    "Utility Recovered" to FinancialCalculations.formatMoney(summary.utilityRecovered, currency),
                    "Other Income" to FinancialCalculations.formatMoney(summary.otherIncomeCollected, currency),
                    "EOM Outstanding" to FinancialCalculations.formatMoney(summary.closingOutstanding, currency)
                )
            )
        }

        w.drawSectionHeading("Monthly Tenant & Unit Summary (${records.size} Units)")

        val colWidths = if (style == PdfTemplateStyle.COMPACT_AUDIT) {
            floatArrayOf(46f, 108f, 62f, 62f, 62f, 62f, 64f, 65f)
        } else {
            floatArrayOf(48f, 114f, 62f, 62f, 58f, 58f, 64f, 65f)
        }
        val headers = listOf("Unit", "Tenant / Floor", "Rent Bill", "Rent Paid", "Util Rec.", "Other Inc.", "Collected", "EOM Outst.")
        val rowHeight = if (style == PdfTemplateStyle.COMPACT_AUDIT) 20f else 24f

        w.drawTableHeader(headers, colWidths)

        if (records.isEmpty()) {
            w.drawEmptyNotice("No unit records match the selected month and filters.")
            return
        }

        records.forEachIndexed { idx, rec ->
            w.ensureSpace(rowHeight + 8f) {
                w.drawTableHeader(headers, colWidths)
            }
            val tenantLine = if (rec.floor.isNotBlank()) "${rec.tenantName} (${rec.floor})" else rec.tenantName
            w.drawTableRow(
                cells = listOf(
                    rec.unitCode,
                    tenantLine,
                    numStr(rec.rentBilled),
                    numStr(rec.rentCollected),
                    numStr(rec.utilityRecovered),
                    numStr(rec.otherIncomeCollected),
                    numStr(rec.totalCollectedThisMonth),
                    numStr(rec.closingOutstanding)
                ),
                colWidths = colWidths,
                rowHeight = rowHeight,
                shaded = idx % 2 == 1,
                rightAlignFrom = 2,
                highlightLastCol = rec.closingOutstanding > 0.01
            )
        }

        w.ensureSpace(26f)
        w.drawTableTotalRow(
            cells = listOf(
                "TOTAL",
                "${records.size} Units",
                numStr(summary.rentBilled),
                numStr(summary.rentCollected),
                numStr(summary.utilityRecovered),
                numStr(summary.otherIncomeCollected),
                numStr(summary.totalCollected),
                numStr(summary.closingOutstanding)
            ),
            colWidths = colWidths,
            rightAlignFrom = 2
        )
    }

    private fun drawMonthlyIncomeStatement(
        w: A4PageWriter,
        summary: MonthlySummary,
        currency: String
    ) {
        w.drawSectionHeading("Monthly Statement of Income & Expenditure (${FinancialCalculations.monthName(summary.month)} ${summary.year})")
        val cols = floatArrayOf(340f, 191f)
        w.drawTableHeader(listOf("Revenue & Expense Line Item", "Amount ($currency)"), cols)

        val lines = listOf(
            "OPERATING REVENUE (COLLECTED)" to null,
            "  Commercial Rent Revenue" to summary.rentCollected,
            "  Utility Recovery (Electric / Water / HVAC)" to summary.utilityRecovered,
            "  Other Building Income (Parking / Signage / Fees)" to summary.otherIncomeCollected,
            "Total Operating Revenue Collected" to summary.totalCollected,
            "OPERATING EXPENDITURE" to null
        ) + ExpenseCategory.entries.map { cat ->
            "  ${cat.label}" to (summary.expensesByCategory[cat] ?: 0.0)
        } + listOf(
            "Total Operating Expenses" to summary.totalExpenses,
            "NET OPERATING INCOME (SURPLUS / DEFICIT)" to summary.netOperatingIncome,
            "RECEIVABLES MEMO: End-of-Month Tenant Outstanding" to summary.closingOutstanding
        )

        lines.forEachIndexed { idx, (label, amount) ->
            w.ensureSpace(22f)
            val isSection = amount == null
            val isTotal = label.startsWith("Total ") || label.startsWith("NET ")
            w.drawKeyValueRow(
                label = label,
                value = amount?.let { FinancialCalculations.formatMoney(it, currency) } ?: "",
                colWidths = cols,
                bold = isSection || isTotal,
                shaded = isTotal || idx % 2 == 1
            )
        }
    }

    private fun drawYearlyStatement(
        w: A4PageWriter,
        yearly: YearlyStatementSummary,
        currency: String
    ) {
        if (w.profile.showKpiSummary) {
            w.drawKpiStrip(
                listOf(
                    "Annual Revenue" to FinancialCalculations.formatMoney(yearly.annualTotalRevenue, currency),
                    "Annual Rent" to FinancialCalculations.formatMoney(yearly.annualRentCollected, currency),
                    "Annual Expenses" to FinancialCalculations.formatMoney(yearly.annualTotalExpenses, currency),
                    "Annual Net Income" to FinancialCalculations.formatMoney(yearly.annualNetOperatingIncome, currency)
                )
            )
        }

        w.drawSectionHeading("Yearly Financial Statement — Fiscal Year ${yearly.year} ($currency)")
        val cols = floatArrayOf(74f, 76f, 74f, 70f, 78f, 78f, 81f)
        val headers = listOf("Month", "Rent Paid", "Util Rec.", "Other Inc.", "Total Rev.", "Expenses", "Net Income")
        w.drawTableHeader(headers, cols)

        yearly.months.forEachIndexed { idx, row ->
            w.ensureSpace(22f) { w.drawTableHeader(headers, cols) }
            w.drawTableRow(
                cells = listOf(
                    FinancialCalculations.monthName(row.month),
                    numStr(row.rentCollected),
                    numStr(row.utilityRecovered),
                    numStr(row.otherIncomeCollected),
                    numStr(row.totalRevenue),
                    numStr(row.totalExpenses),
                    numStr(row.netOperatingIncome)
                ),
                colWidths = cols,
                rowHeight = 20f,
                shaded = idx % 2 == 1,
                rightAlignFrom = 1,
                highlightLastCol = row.netOperatingIncome < 0
            )
        }

        w.ensureSpace(24f)
        w.drawTableTotalRow(
            cells = listOf(
                "ANNUAL",
                numStr(yearly.annualRentCollected),
                numStr(yearly.annualUtilityRecovered),
                numStr(yearly.annualOtherCollected),
                numStr(yearly.annualTotalRevenue),
                numStr(yearly.annualTotalExpenses),
                numStr(yearly.annualNetOperatingIncome)
            ),
            colWidths = cols,
            rightAlignFrom = 1
        )
    }

    private fun drawTaxSchedule(
        w: A4PageWriter,
        taxRecord: TaxFilingRecord,
        comp: TaxComputationSummary,
        currency: String
    ) {
        w.drawSectionHeading("Annual Tax Filing Record & Computation — FY ${comp.fiscalYear}")
        val cols = floatArrayOf(340f, 191f)
        w.drawTableHeader(listOf("Taxpayer / Statutory Schedule Item", "Value / Amount ($currency)"), cols)

        val rows = listOf(
            "Taxpayer / Building Entity" to taxRecord.taxpayerName,
            "Tax Registration / NTN" to taxRecord.taxIdNumber.ifBlank { "Not Specified" },
            "Tax Regime" to com.example.model.TaxRegime.safeValueOf(taxRecord.taxRegime).label,
            "Filing Status & Reference" to "${com.example.model.FilingStatus.safeValueOf(taxRecord.filingStatus).label} ${taxRecord.filingReference}",
            "Annual Rent Collected" to FinancialCalculations.formatMoney(comp.annualRentCollected, currency),
            "Utility Recovery (${if (taxRecord.includeUtilityRecoveryInGross) "Included in Gross" else "Pass-Through Excluded"})" to FinancialCalculations.formatMoney(comp.annualUtilityRecovered, currency),
            "Other Commercial Property Income" to FinancialCalculations.formatMoney(comp.annualOtherIncomeCollected, currency),
            "Gross Taxable Property Receipts" to FinancialCalculations.formatMoney(comp.grossTaxableReceipts, currency),
            "Less: Statutory Repairs Allowance (${taxRecord.statutoryRepairRatePercent}%)" to FinancialCalculations.formatMoney(comp.statutoryRepairsAllowance, currency),
            "Less: Municipal & Property Tax Paid" to FinancialCalculations.formatMoney(comp.municipalPropertyTax, currency),
            "Less: Insurance & Admin Deductions" to FinancialCalculations.formatMoney(comp.insuranceAndAdminDeduction, currency),
            "Less: Depreciation Allowance" to FinancialCalculations.formatMoney(comp.depreciationDeduction, currency),
            "Less: Other Allowable Deductions" to FinancialCalculations.formatMoney(comp.otherAllowableDeductions, currency),
            "Total Allowable Deductions" to FinancialCalculations.formatMoney(comp.totalDeductions, currency),
            "NET TAXABLE PROPERTY INCOME" to FinancialCalculations.formatMoney(comp.netTaxableIncome, currency),
            "Gross Tax Liability (@ ${taxRecord.taxRatePercent}%)" to FinancialCalculations.formatMoney(comp.grossTaxLiability, currency),
            "Less: Advance / WHT Deducted by Tenants" to FinancialCalculations.formatMoney(comp.advanceTaxWithheld, currency),
            "NET TAX PAYABLE" to FinancialCalculations.formatMoney(comp.netTaxPayable, currency)
        )

        rows.forEachIndexed { idx, (label, value) ->
            w.ensureSpace(22f)
            val isBold = label.startsWith("Gross Taxable") || label.startsWith("Total ") || label.startsWith("NET ")
            w.drawKeyValueRow(label, value, cols, bold = isBold, shaded = isBold || idx % 2 == 1)
        }
    }

    private fun numStr(v: Double): String = String.format(Locale.US, "%,.0f", v)

    private class A4PageWriter(
        private val pdf: PdfDocument,
        val profile: BuildingProfile,
        private val style: PdfTemplateStyle,
        private val theme: PdfAccentTheme,
        private val logoBitmap: Bitmap?,
        private val reportTitle: String,
        private val periodLabel: String
    ) {
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var y = MARGIN_TOP
        private var pageNumber = 0
        private val generatedStamp = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date())

        private val primaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.primaryArgb }
        private val secondaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.secondaryArgb }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18201D")
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#18201D")
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5B6862")
            textSize = 8f
        }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD4CF")
            strokeWidth = 0.7f
            this.style = Paint.Style.STROKE
        }
        private val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F3F6F4")
            this.style = Paint.Style.FILL
        }

        fun startNewPage() {
            finishCurrentPage()
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageNumber).create()
            currentPage = pdf.startPage(info)
            canvas = currentPage?.canvas
            y = MARGIN_TOP
            drawPageHeader()
        }

        fun finishCurrentPage() {
            val c = canvas ?: return
            drawPageFooter(c)
            pdf.finishPage(currentPage)
            currentPage = null
            canvas = null
        }

        fun ensureSpace(neededHeight: Float, onNewPage: (() -> Unit)? = null) {
            if (y + neededHeight > A4_HEIGHT - MARGIN_BOTTOM) {
                startNewPage()
                onNewPage?.invoke()
            }
        }

        private fun drawPageHeader() {
            val c = canvas ?: return
            val heading = profile.formattedBuildingHeading()
            val subtitle = profile.buildingSubtitle.ifBlank { "Commercial Building Revenue & Financial Ledger" }

            when (style) {
                PdfTemplateStyle.EXECUTIVE_CLASSIC -> {
                    val logoSize = 46f
                    if (logoBitmap != null) {
                        val dst = RectF(MARGIN_X, y, MARGIN_X + logoSize, y + logoSize)
                        c.drawBitmap(logoBitmap, null, dst, null)
                    }
                    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = theme.primaryArgb
                        textSize = 17f
                        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                    }
                    c.drawText(heading, A4_WIDTH / 2f, y + 18f, titlePaint)
                    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#4B5752")
                        textSize = 9.5f
                        textAlign = Paint.Align.CENTER
                    }
                    c.drawText(subtitle, A4_WIDTH / 2f, y + 32f, subPaint)
                    val repPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = theme.secondaryArgb
                        textSize = 10f
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                    }
                    c.drawText("$reportTitle  |  $periodLabel", A4_WIDTH / 2f, y + 46f, repPaint)

                    y += 56f
                    c.drawLine(MARGIN_X, y, A4_WIDTH - MARGIN_X, y, primaryPaint.apply { strokeWidth = 2f })
                    y += 3f
                    c.drawLine(MARGIN_X, y, A4_WIDTH - MARGIN_X, y, secondaryPaint.apply { strokeWidth = 0.8f })
                    y += 14f
                }

                PdfTemplateStyle.MODERN_MINIMAL -> {
                    val bandH = 54f
                    c.drawRoundRect(
                        RectF(MARGIN_X, y, A4_WIDTH - MARGIN_X, y + bandH),
                        6f, 6f, primaryPaint
                    )
                    var textStartX = MARGIN_X + 12f
                    if (logoBitmap != null) {
                        val logoBox = RectF(MARGIN_X + 8f, y + 7f, MARGIN_X + 48f, y + 47f)
                        c.drawBitmap(logoBitmap, null, logoBox, null)
                        textStartX = MARGIN_X + 58f
                    }
                    val whiteTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        textSize = 15f
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#E3ECE7")
                        textSize = 9f
                    }
                    c.drawText(heading, textStartX, y + 22f, whiteTitle)
                    c.drawText("$reportTitle • $periodLabel", textStartX, y + 38f, whiteSub)
                    y += bandH + 14f
                }

                PdfTemplateStyle.COMPACT_AUDIT -> {
                    if (logoBitmap != null) {
                        c.drawBitmap(logoBitmap, null, RectF(MARGIN_X, y, MARGIN_X + 30f, y + 30f), null)
                    }
                    val startX = if (logoBitmap != null) MARGIN_X + 36f else MARGIN_X
                    val headP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = theme.primaryArgb
                        textSize = 13f
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    c.drawText("$heading — $reportTitle", startX, y + 13f, headP)
                    c.drawText("$subtitle | Period: $periodLabel", startX, y + 26f, mutedPaint)
                    y += 34f
                    c.drawLine(MARGIN_X, y, A4_WIDTH - MARGIN_X, y, primaryPaint.apply { strokeWidth = 1.2f })
                    y += 10f
                }
            }
        }

        private fun drawPageFooter(c: Canvas) {
            val footerY = A4_HEIGHT - 24f
            c.drawLine(MARGIN_X, footerY - 10f, A4_WIDTH - MARGIN_X, footerY - 10f, borderPaint)
            val note = profile.footerNote.ifBlank { "State Life Building Financial Statement" }
            c.drawText(note, MARGIN_X, footerY, mutedPaint)
            val rightText = "Generated $generatedStamp  |  A4 Page $pageNumber"
            val rightPaint = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
            c.drawText(rightText, A4_WIDTH - MARGIN_X, footerY, rightPaint)
        }

        fun drawKpiStrip(items: List<Pair<String, String>>) {
            val c = canvas ?: return
            ensureSpace(52f)
            val gap = 8f
            val cardW = (CONTENT_WIDTH - gap * (items.size - 1)) / items.size
            val cardH = 40f
            items.forEachIndexed { idx, (label, value) ->
                val left = MARGIN_X + idx * (cardW + gap)
                val rect = RectF(left, y, left + cardW, y + cardH)
                c.drawRoundRect(rect, 4f, 4f, shadePaint)
                c.drawRoundRect(rect, 4f, 4f, borderPaint)
                c.drawText(label, left + 8f, y + 14f, mutedPaint)
                val valPaint = Paint(boldPaint).apply {
                    color = theme.primaryArgb
                    textSize = 10f
                }
                c.drawText(value, left + 8f, y + 30f, valPaint)
            }
            y += cardH + 12f
        }

        fun drawSectionHeading(title: String) {
            val c = canvas ?: return
            ensureSpace(28f)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.primaryArgb
                textSize = 11.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            c.drawText(title, MARGIN_X, y + 12f, p)
            y += 18f
        }

        fun drawTableHeader(headers: List<String>, colWidths: FloatArray) {
            val c = canvas ?: return
            val h = 22f
            c.drawRect(MARGIN_X, y, MARGIN_X + colWidths.sum(), y + h, primaryPaint)
            val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 8f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            var x = MARGIN_X
            headers.forEachIndexed { idx, text ->
                val cw = colWidths[idx]
                c.drawText(ellipsize(text, hp, cw - 6f), x + 4f, y + 14f, hp)
                x += cw
            }
            y += h
        }

        fun drawTableRow(
            cells: List<String>,
            colWidths: FloatArray,
            rowHeight: Float,
            shaded: Boolean,
            rightAlignFrom: Int,
            highlightLastCol: Boolean = false
        ) {
            val c = canvas ?: return
            val totalW = colWidths.sum()
            if (shaded) {
                c.drawRect(MARGIN_X, y, MARGIN_X + totalW, y + rowHeight, shadePaint)
            }
            c.drawRect(MARGIN_X, y, MARGIN_X + totalW, y + rowHeight, borderPaint)

            var x = MARGIN_X
            cells.forEachIndexed { idx, raw ->
                val cw = colWidths[idx]
                val p = Paint(textPaint).apply {
                    textSize = 8f
                    if (highlightLastCol && idx == cells.lastIndex) {
                        color = Color.parseColor("#B3261E")
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    textAlign = if (idx >= rightAlignFrom) Paint.Align.RIGHT else Paint.Align.LEFT
                }
                val clipped = ellipsize(raw, p, cw - 6f)
                val drawX = if (idx >= rightAlignFrom) x + cw - 4f else x + 4f
                c.drawText(clipped, drawX, y + rowHeight * 0.65f, p)
                x += cw
            }
            y += rowHeight
        }

        fun drawTableTotalRow(cells: List<String>, colWidths: FloatArray, rightAlignFrom: Int) {
            val c = canvas ?: return
            val h = 22f
            val totalW = colWidths.sum()
            val bg = Paint().apply { color = Color.parseColor("#E3EFE9") }
            c.drawRect(MARGIN_X, y, MARGIN_X + totalW, y + h, bg)
            c.drawRect(MARGIN_X, y, MARGIN_X + totalW, y + h, borderPaint)
            var x = MARGIN_X
            cells.forEachIndexed { idx, raw ->
                val cw = colWidths[idx]
                val p = Paint(boldPaint).apply {
                    textSize = 8.2f
                    color = theme.primaryArgb
                    textAlign = if (idx >= rightAlignFrom) Paint.Align.RIGHT else Paint.Align.LEFT
                }
                val drawX = if (idx >= rightAlignFrom) x + cw - 4f else x + 4f
                c.drawText(ellipsize(raw, p, cw - 6f), drawX, y + 14.5f, p)
                x += cw
            }
            y += h + 10f
        }

        fun drawKeyValueRow(
            label: String,
            value: String,
            colWidths: FloatArray,
            bold: Boolean,
            shaded: Boolean
        ) {
            val c = canvas ?: return
            val h = 20f
            val totalW = colWidths.sum()
            if (shaded) {
                c.drawRect(MARGIN_X, y, MARGIN_X + totalW, y + h, shadePaint)
            }
            c.drawRect(MARGIN_X, y, MARGIN_X + totalW, y + h, borderPaint)
            val leftP = if (bold) Paint(boldPaint).apply { textSize = 8.5f; color = theme.primaryArgb } else Paint(textPaint).apply { textSize = 8.5f }
            val rightP = Paint(leftP).apply { textAlign = Paint.Align.RIGHT }
            c.drawText(ellipsize(label, leftP, colWidths[0] - 8f), MARGIN_X + 5f, y + 13.5f, leftP)
            c.drawText(ellipsize(value, rightP, colWidths[1] - 8f), MARGIN_X + totalW - 5f, y + 13.5f, rightP)
            y += h
        }

        fun drawEmptyNotice(msg: String) {
            val c = canvas ?: return
            ensureSpace(32f)
            c.drawRect(MARGIN_X, y, MARGIN_X + CONTENT_WIDTH, y + 28f, borderPaint)
            c.drawText(msg, MARGIN_X + 10f, y + 17f, mutedPaint)
            y += 36f
        }

        fun drawSignatureBlock() {
            val c = canvas ?: return
            ensureSpace(64f)
            y += 18f
            val labels = listOf("Prepared By (Accountant)", "Verified By (Auditor)", "Approved By (Building Manager)")
            val slotW = CONTENT_WIDTH / 3f
            labels.forEachIndexed { idx, label ->
                val x1 = MARGIN_X + idx * slotW + 10f
                val x2 = MARGIN_X + (idx + 1) * slotW - 10f
                c.drawLine(x1, y + 22f, x2, y + 22f, borderPaint)
                val p = Paint(mutedPaint).apply { textAlign = Paint.Align.CENTER; textSize = 7.8f }
                c.drawText(label, (x1 + x2) / 2f, y + 34f, p)
            }
            y += 44f
        }

        private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
            if (paint.measureText(text) <= maxWidth) return text
            var end = text.length
            while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
                end--
            }
            return if (end <= 1) text.take(1) else text.substring(0, end) + "…"
        }
    }
}
