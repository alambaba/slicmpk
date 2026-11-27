package com.example.export

import android.content.Context
import com.example.model.BuildingProfile
import com.example.model.ExpenseCategory
import com.example.model.FinancialCalculations
import com.example.model.MonthlySummary
import com.example.model.TaxComputationSummary
import com.example.model.TaxFilingRecord
import com.example.model.UnitMonthlyRecord
import com.example.model.YearlyStatementSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExcelExporter {

    sealed interface CellVal {
        data class Text(val value: String) : CellVal
        data class Num(val value: Double) : CellVal
    }

    suspend fun exportFinancialWorkbook(
        context: Context,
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
        val fileName = "StateLife_Building_Report_${year}_${month.toString().padStart(2, '0')}.xlsx"
        val outFile = File(exportDir, fileName)

        val currency = profile.currencyCode.ifBlank { "PKR" }
        val heading = profile.formattedBuildingHeading()
        val monthLabel = "${FinancialCalculations.monthName(month)} $year"

        val sheet1Rows = buildList {
            add(listOf(CellVal.Text(heading)))
            add(listOf(CellVal.Text("Monthly Unit & Tenant Revenue Summary — $monthLabel ($currency)")))
            add(emptyList())
            add(
                listOf(
                    CellVal.Text("Unit"),
                    CellVal.Text("Floor"),
                    CellVal.Text("Tenant Name"),
                    CellVal.Text("Lease Ref"),
                    CellVal.Text("Opening Arrears"),
                    CellVal.Text("Rent Billed"),
                    CellVal.Text("Rent Collected"),
                    CellVal.Text("Utility Billed"),
                    CellVal.Text("Utility Recovered"),
                    CellVal.Text("Other Income Billed"),
                    CellVal.Text("Other Income Collected"),
                    CellVal.Text("Total Collected"),
                    CellVal.Text("Closing Outstanding"),
                    CellVal.Text("Status"),
                    CellVal.Text("Notes")
                )
            )
            filteredRecords.forEach { rec ->
                add(
                    listOf(
                        CellVal.Text(rec.unitCode),
                        CellVal.Text(rec.floor),
                        CellVal.Text(rec.tenantName),
                        CellVal.Text(rec.leaseRef),
                        CellVal.Num(rec.openingArrears),
                        CellVal.Num(rec.rentBilled),
                        CellVal.Num(rec.rentCollected),
                        CellVal.Num(rec.utilityBilled),
                        CellVal.Num(rec.utilityRecovered),
                        CellVal.Num(rec.otherIncomeBilled),
                        CellVal.Num(rec.otherIncomeCollected),
                        CellVal.Num(rec.totalCollectedThisMonth),
                        CellVal.Num(rec.closingOutstanding),
                        CellVal.Text(rec.paymentStatus.label),
                        CellVal.Text(rec.notes)
                    )
                )
            }
            add(
                listOf(
                    CellVal.Text("TOTAL"),
                    CellVal.Text("${filteredRecords.size} Units"),
                    CellVal.Text(""),
                    CellVal.Text(""),
                    CellVal.Num(monthlySummary.openingArrears),
                    CellVal.Num(monthlySummary.rentBilled),
                    CellVal.Num(monthlySummary.rentCollected),
                    CellVal.Num(monthlySummary.utilityBilled),
                    CellVal.Num(monthlySummary.utilityRecovered),
                    CellVal.Num(monthlySummary.otherIncomeBilled),
                    CellVal.Num(monthlySummary.otherIncomeCollected),
                    CellVal.Num(monthlySummary.totalCollected),
                    CellVal.Num(monthlySummary.closingOutstanding),
                    CellVal.Text("${String.format(java.util.Locale.US, "%.1f", monthlySummary.collectionRatePercent)}%"),
                    CellVal.Text("")
                )
            )
        }

        val sheet2Rows = buildList {
            add(listOf(CellVal.Text(heading)))
            add(listOf(CellVal.Text("Monthly Income Statement ($monthLabel) & Yearly Statement ($year) — $currency")))
            add(emptyList())
            add(listOf(CellVal.Text("MONTHLY INCOME STATEMENT ($monthLabel)"), CellVal.Text("Amount ($currency)")))
            add(listOf(CellVal.Text("Rent Collected"), CellVal.Num(monthlySummary.rentCollected)))
            add(listOf(CellVal.Text("Utility Recovered"), CellVal.Num(monthlySummary.utilityRecovered)))
            add(listOf(CellVal.Text("Other Commercial Income"), CellVal.Num(monthlySummary.otherIncomeCollected)))
            add(listOf(CellVal.Text("Total Operating Revenue Collected"), CellVal.Num(monthlySummary.totalCollected)))
            ExpenseCategory.entries.forEach { cat ->
                add(listOf(CellVal.Text("Expense: ${cat.label}"), CellVal.Num(monthlySummary.expensesByCategory[cat] ?: 0.0)))
            }
            add(listOf(CellVal.Text("Total Operating Expenses"), CellVal.Num(monthlySummary.totalExpenses)))
            add(listOf(CellVal.Text("Net Operating Income (Month)"), CellVal.Num(monthlySummary.netOperatingIncome)))
            add(listOf(CellVal.Text("End-of-Month Tenant Outstanding"), CellVal.Num(monthlySummary.closingOutstanding)))
            add(emptyList())
            add(
                listOf(
                    CellVal.Text("YEARLY STATEMENT ($year)"),
                    CellVal.Text("Rent Collected"),
                    CellVal.Text("Utility Recovered"),
                    CellVal.Text("Other Income"),
                    CellVal.Text("Total Revenue"),
                    CellVal.Text("Expenses"),
                    CellVal.Text("Net Operating Income"),
                    CellVal.Text("Month-End Outstanding")
                )
            )
            yearlySummary.months.forEach { mRow ->
                add(
                    listOf(
                        CellVal.Text(FinancialCalculations.monthName(mRow.month)),
                        CellVal.Num(mRow.rentCollected),
                        CellVal.Num(mRow.utilityRecovered),
                        CellVal.Num(mRow.otherIncomeCollected),
                        CellVal.Num(mRow.totalRevenue),
                        CellVal.Num(mRow.totalExpenses),
                        CellVal.Num(mRow.netOperatingIncome),
                        CellVal.Num(mRow.closingOutstanding)
                    )
                )
            }
            add(
                listOf(
                    CellVal.Text("ANNUAL TOTAL"),
                    CellVal.Num(yearlySummary.annualRentCollected),
                    CellVal.Num(yearlySummary.annualUtilityRecovered),
                    CellVal.Num(yearlySummary.annualOtherCollected),
                    CellVal.Num(yearlySummary.annualTotalRevenue),
                    CellVal.Num(yearlySummary.annualTotalExpenses),
                    CellVal.Num(yearlySummary.annualNetOperatingIncome),
                    CellVal.Num(yearlySummary.yearEndOutstanding)
                )
            )
        }

        val sheet3Rows = buildList {
            add(listOf(CellVal.Text(heading)))
            add(listOf(CellVal.Text("Annual Tax Filing Record — FY $year ($currency)")))
            add(emptyList())
            add(listOf(CellVal.Text("Taxpayer Name"), CellVal.Text(taxRecord.taxpayerName)))
            add(listOf(CellVal.Text("Tax ID / NTN"), CellVal.Text(taxRecord.taxIdNumber)))
            add(listOf(CellVal.Text("Tax Regime"), CellVal.Text(taxRecord.taxRegime)))
            add(listOf(CellVal.Text("Filing Status"), CellVal.Text(taxRecord.filingStatus)))
            add(listOf(CellVal.Text("Filing Reference"), CellVal.Text(taxRecord.filingReference)))
            add(emptyList())
            add(listOf(CellVal.Text("Tax Schedule Line Item"), CellVal.Text("Amount ($currency)")))
            add(listOf(CellVal.Text("Annual Rent Collected"), CellVal.Num(taxComputation.annualRentCollected)))
            add(listOf(CellVal.Text("Annual Utility Recovered (Info / Pass-through)"), CellVal.Num(taxComputation.annualUtilityRecovered)))
            add(listOf(CellVal.Text("Annual Other Income Collected"), CellVal.Num(taxComputation.annualOtherIncomeCollected)))
            add(listOf(CellVal.Text("Gross Taxable Receipts"), CellVal.Num(taxComputation.grossTaxableReceipts)))
            add(listOf(CellVal.Text("Statutory Repairs Allowance (${taxRecord.statutoryRepairRatePercent}%)"), CellVal.Num(taxComputation.statutoryRepairsAllowance)))
            add(listOf(CellVal.Text("Municipal & Property Tax"), CellVal.Num(taxComputation.municipalPropertyTax)))
            add(listOf(CellVal.Text("Insurance & Administration"), CellVal.Num(taxComputation.insuranceAndAdminDeduction)))
            add(listOf(CellVal.Text("Depreciation Allowance"), CellVal.Num(taxComputation.depreciationDeduction)))
            add(listOf(CellVal.Text("Other Allowable Deductions"), CellVal.Num(taxComputation.otherAllowableDeductions)))
            add(listOf(CellVal.Text("Total Deductions"), CellVal.Num(taxComputation.totalDeductions)))
            add(listOf(CellVal.Text("Net Taxable Income"), CellVal.Num(taxComputation.netTaxableIncome)))
            add(listOf(CellVal.Text("Gross Tax Liability (${taxRecord.taxRatePercent}%)"), CellVal.Num(taxComputation.grossTaxLiability)))
            add(listOf(CellVal.Text("Advance / Withholding Tax Credit"), CellVal.Num(taxComputation.advanceTaxWithheld)))
            add(listOf(CellVal.Text("Net Tax Payable"), CellVal.Num(taxComputation.netTaxPayable)))
            add(listOf(CellVal.Text("Net Tax Refundable"), CellVal.Num(taxComputation.netTaxRefundable)))
        }

        writeXlsxArchive(
            outFile = outFile,
            sheets = listOf(
                "Unit Summary" to sheet1Rows,
                "Income Statements" to sheet2Rows,
                "Tax Filing" to sheet3Rows
            )
        )
        outFile
    }

    private fun writeXlsxArchive(
        outFile: File,
        sheets: List<Pair<String, List<List<CellVal>>>>
    ) {
        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun putEntry(name: String, xml: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(xml.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            val sheetOverrides = sheets.indices.joinToString("\n") { idx ->
                """  <Override PartName="/xl/worksheets/sheet${idx + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
            }
            putEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
$sheetOverrides
</Types>"""
            )

            putEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )

            val sheetEntries = sheets.mapIndexed { idx, (title, _) ->
                """    <sheet name="${escapeXml(title)}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>"""
            }.joinToString("\n")
            putEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
$sheetEntries
  </sheets>
</workbook>"""
            )

            val workbookRels = sheets.indices.joinToString("\n") { idx ->
                """  <Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${idx + 1}.xml"/>"""
            }
            putEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
$workbookRels
  <Relationship Id="rId${sheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )

            putEntry(
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF0E4D3A"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFE6F2EC"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="3">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="4" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
  </cellXfs>
</styleSheet>"""
            )

            sheets.forEachIndexed { idx, (_, rows) ->
                putEntry("xl/worksheets/sheet${idx + 1}.xml", buildSheetXml(rows))
            }
        }
    }

    private fun buildSheetXml(rows: List<List<CellVal>>): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIdx, row ->
            val rowNum = rIdx + 1
            sb.append("""<row r="$rowNum">""")
            row.forEachIndexed { cIdx, cell ->
                val ref = "${colLetters(cIdx)}$rowNum"
                val isHeaderRow = rIdx == 0 || rIdx == 3
                when (cell) {
                    is CellVal.Text -> {
                        val styleAttr = if (isHeaderRow) """ s="1"""" else ""
                        sb.append("""<c r="$ref" t="inlineStr"$styleAttr><is><t>${escapeXml(cell.value)}</t></is></c>""")
                    }
                    is CellVal.Num -> {
                        sb.append("""<c r="$ref" s="2"><v>${cell.value}</v></c>""")
                    }
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun colLetters(index: Int): String {
        var idx = index
        val sb = StringBuilder()
        while (idx >= 0) {
            sb.insert(0, ('A' + (idx % 26)))
            idx = idx / 26 - 1
        }
        return sb.toString()
    }

    private fun escapeXml(input: String): String =
        input.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
