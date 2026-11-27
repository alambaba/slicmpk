package com.example

import com.example.model.BuildingProfile
import com.example.model.ExpenseCategory
import com.example.model.FinancialCalculations
import com.example.model.MonthlyExpense
import com.example.model.RecordSource
import com.example.model.TaxFilingRecord
import com.example.model.UnitMonthlyRecord
import com.example.sheets.SpreadsheetSyncEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildingLedgerUnitTest {

    @Test
    fun unitMonthlyRecord_computesClosingOutstandingAccurately() {
        val rec = UnitMonthlyRecord(
            unitCode = "G-01",
            tenantName = "Bank Branch",
            year = 2026,
            month = 11,
            rentBilled = 200000.0,
            rentCollected = 180000.0,
            utilityBilled = 50000.0,
            utilityRecovered = 40000.0,
            otherIncomeBilled = 10000.0,
            otherIncomeCollected = 10000.0,
            openingArrears = 15000.0
        )
        assertEquals(260000.0, rec.totalBilledThisMonth, 0.01)
        assertEquals(230000.0, rec.totalCollectedThisMonth, 0.01)
        assertEquals(45000.0, rec.closingOutstanding, 0.01)
    }

    @Test
    fun monthlyAndYearlyAndTaxComputations_matchAccountingTotals() {
        val records = listOf(
            UnitMonthlyRecord(
                unitCode = "101", tenantName = "Alpha Co", year = 2026, month = 11,
                rentBilled = 100000.0, rentCollected = 100000.0,
                utilityBilled = 20000.0, utilityRecovered = 20000.0,
                otherIncomeBilled = 5000.0, otherIncomeCollected = 5000.0
            ),
            UnitMonthlyRecord(
                unitCode = "102", tenantName = "Beta Co", year = 2026, month = 11,
                rentBilled = 100000.0, rentCollected = 50000.0,
                utilityBilled = 20000.0, utilityRecovered = 10000.0,
                otherIncomeBilled = 5000.0, otherIncomeCollected = 0.0
            )
        )
        val expenses = listOf(
            MonthlyExpense(
                year = 2026, month = 11,
                category = ExpenseCategory.MAINTENANCE.name,
                description = "Elevator service",
                amount = 35000.0
            )
        )
        val monthly = FinancialCalculations.computeMonthlySummary(2026, 11, records, expenses)
        assertEquals(150000.0, monthly.rentCollected, 0.01)
        assertEquals(30000.0, monthly.utilityRecovered, 0.01)
        assertEquals(5000.0, monthly.otherIncomeCollected, 0.01)
        assertEquals(185000.0, monthly.totalCollected, 0.01)
        assertEquals(65000.0, monthly.closingOutstanding, 0.01)
        assertEquals(150000.0, monthly.netOperatingIncome, 0.01)

        val yearly = FinancialCalculations.computeYearlyStatement(2026, records, expenses)
        assertEquals(185000.0, yearly.annualTotalRevenue, 0.01)

        val taxRecord = TaxFilingRecord(
            fiscalYear = 2026,
            includeUtilityRecoveryInGross = false,
            statutoryRepairRatePercent = 20.0,
            taxRatePercent = 25.0,
            municipalPropertyTax = 10000.0,
            advanceTaxWithheld = 15000.0
        )
        val taxComp = FinancialCalculations.computeTaxSummary(yearly, taxRecord)
        // Gross = 150,000 + 5,000 = 155,000; 20% repairs = 31,000; + 10,000 = 41,000 deductions
        // Net taxable = 114,000; 25% tax = 28,500; minus 15,000 WHT = 13,500 payable
        assertEquals(155000.0, taxComp.grossTaxableReceipts, 0.01)
        assertEquals(114000.0, taxComp.netTaxableIncome, 0.01)
        assertEquals(13500.0, taxComp.netTaxPayable, 0.01)
    }

    @Test
    fun googleSheetUrlBuilder_andCsvMapper_parseCorrectly() {
        val exportUrl = SpreadsheetSyncEngine.buildGoogleSheetCsvExportUrl(
            "https://docs.google.com/spreadsheets/d/1BxiMVs0XRA5nFMdKvBdBZjgmUUqptlbs74OgvE2upms/edit#gid=12345"
        )
        assertEquals(
            "https://docs.google.com/spreadsheets/d/1BxiMVs0XRA5nFMdKvBdBZjgmUUqptlbs74OgvE2upms/export?format=csv&gid=12345",
            exportUrl
        )

        val csv = SpreadsheetSyncEngine.generateSampleCsvTemplate(2026, 11)
        val rows = SpreadsheetSyncEngine.parseCsvRows(csv)
        val preview = SpreadsheetSyncEngine.mapRowsToUnitRecords(
            rows = rows,
            defaultYear = 2026,
            defaultMonth = 11,
            source = RecordSource.GOOGLE_SHEET,
            sourceLabel = "Test"
        )
        assertEquals(3, preview.records.size)
        assertEquals("G-01", preview.records.first().unitCode)
        assertTrue(preview.records.last().closingOutstanding > 0.0)
    }

    @Test
    fun buildingProfileHeading_formatsStateLifeBuildingNo() {
        val emptyNum = BuildingProfile(buildingNumber = "")
        assertEquals("State Life Building No ( )", emptyNum.formattedBuildingHeading())

        val withNum = BuildingProfile(buildingNumber = "9")
        assertEquals("State Life Building No (9)", withNum.formattedBuildingHeading())
    }
}
