package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.max

enum class PdfTemplateStyle(val label: String, val subtitle: String) {
    EXECUTIVE_CLASSIC("Executive Classic", "Centered crest, serif title, bordered accounting grid"),
    MODERN_MINIMAL("Modern Minimal", "Left-aligned brand strip, clean zebra ledger rows"),
    COMPACT_AUDIT("Compact Audit Grid", "High-density multi-column schedule for large buildings");

    companion object {
        fun safeValueOf(raw: String): PdfTemplateStyle =
            entries.firstOrNull { it.name == raw } ?: EXECUTIVE_CLASSIC
    }
}

enum class PdfAccentTheme(val label: String, val primaryArgb: Int, val secondaryArgb: Int) {
    EMERALD_GOLD("Emerald & Gold", 0xFF0E4D3A.toInt(), 0xFF9C7016.toInt()),
    NAVY_SLATE("Navy & Slate", 0xFF16324F.toInt(), 0xFF3E6B89.toInt()),
    CHARCOAL("Charcoal Monochrome", 0xFF222629.toInt(), 0xFF5A6268.toInt()),
    BURGUNDY("Burgundy Corporate", 0xFF6B1D2F.toInt(), 0xFF9A6B32.toInt());

    companion object {
        fun safeValueOf(raw: String): PdfAccentTheme =
            entries.firstOrNull { it.name == raw } ?: EMERALD_GOLD
    }
}

enum class RecordSource(val label: String) {
    MANUAL("Manual Entry"),
    GOOGLE_SHEET("Google Sheet"),
    EXCEL_IMPORT("Excel / CSV");

    companion object {
        fun safeValueOf(raw: String): RecordSource =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

enum class ExpenseCategory(val label: String) {
    UTILITY_OUTFLOW("Utility Outflow (Grid / Water / Fuel)"),
    MAINTENANCE("Building Maintenance & Repairs"),
    STAFF_SECURITY("Staff, Janitorial & Security"),
    ADMIN_INSURANCE("Admin, Legal & Insurance"),
    PROPERTY_TAX("Municipal & Property Tax"),
    OTHER_EXPENSE("Other Operating Expense");

    companion object {
        fun safeValueOf(raw: String): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER_EXPENSE
    }
}

enum class TaxRegime(val label: String) {
    CORPORATE_PROPERTY("Corporate Commercial Property"),
    INDIVIDUAL_AOP("Individual / AOP Rental Income"),
    STANDARD_COMMERCIAL("Standard Commercial Assessment");

    companion object {
        fun safeValueOf(raw: String): TaxRegime =
            entries.firstOrNull { it.name == raw } ?: CORPORATE_PROPERTY
    }
}

enum class FilingStatus(val label: String) {
    DRAFT("Draft"),
    UNDER_REVIEW("Under Review"),
    FILED("Filed (Locked)");

    companion object {
        fun safeValueOf(raw: String): FilingStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class PaymentStatusFilter(val label: String) {
    ALL("All Status"),
    PAID("Paid"),
    PARTIAL("Partial"),
    OUTSTANDING("Outstanding")
}

enum class RevenueCategoryFilter(val label: String) {
    ALL("All Income"),
    RENT("Rent"),
    UTILITY("Utility Recovery"),
    OTHER("Other Income")
}

@Keep
@IgnoreExtraProperties
data class BuildingProfile(
    @DocumentId val id: String = "default",
    val userId: String = "",
    val buildingNumber: String = "",
    val buildingSubtitle: String = "Commercial Tower & Business Complex",
    val currencyCode: String = "PKR",
    val templateStyle: String = PdfTemplateStyle.EXECUTIVE_CLASSIC.name,
    val accentTheme: String = PdfAccentTheme.EMERALD_GOLD.name,
    val showLogo: Boolean = true,
    val showSignatures: Boolean = true,
    val showKpiSummary: Boolean = true,
    val footerNote: String = "Official Building Accounting Statement",
    val googleSheetUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun formattedBuildingHeading(): String {
        val num = buildingNumber.trim()
        return if (num.isEmpty()) "State Life Building No ( )" else "State Life Building No ($num)"
    }
}

@Keep
@IgnoreExtraProperties
data class UnitMonthlyRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val unitCode: String = "",
    val floor: String = "",
    val tenantName: String = "",
    val tenantContact: String = "",
    val leaseRef: String = "",
    val year: Int = 2026,
    val month: Int = 11,
    val rentBilled: Double = 0.0,
    val rentCollected: Double = 0.0,
    val utilityBilled: Double = 0.0,
    val utilityRecovered: Double = 0.0,
    val otherIncomeBilled: Double = 0.0,
    val otherIncomeCollected: Double = 0.0,
    val openingArrears: Double = 0.0,
    val notes: String = "",
    val source: String = RecordSource.MANUAL.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalBilledThisMonth: Double
        get() = rentBilled + utilityBilled + otherIncomeBilled

    val totalCollectedThisMonth: Double
        get() = rentCollected + utilityRecovered + otherIncomeCollected

    val totalPayableIncludingArrears: Double
        get() = openingArrears + totalBilledThisMonth

    val closingOutstanding: Double
        get() = max(0.0, totalPayableIncludingArrears - totalCollectedThisMonth)

    val rentOutstanding: Double
        get() = max(0.0, rentBilled - rentCollected)

    val utilityOutstanding: Double
        get() = max(0.0, utilityBilled - utilityRecovered)

    val otherOutstanding: Double
        get() = max(0.0, otherIncomeBilled - otherIncomeCollected)

    val paymentStatus: PaymentStatusFilter
        get() = when {
            closingOutstanding <= 0.01 -> PaymentStatusFilter.PAID
            totalCollectedThisMonth > 0.01 -> PaymentStatusFilter.PARTIAL
            else -> PaymentStatusFilter.OUTSTANDING
        }
}

@Keep
@IgnoreExtraProperties
data class MonthlyExpense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val year: Int = 2026,
    val month: Int = 11,
    val category: String = ExpenseCategory.MAINTENANCE.name,
    val description: String = "",
    val amount: Double = 0.0,
    val vendor: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TaxFilingRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fiscalYear: Int = 2026,
    val taxpayerName: String = "State Life Building Commercial Account",
    val taxIdNumber: String = "",
    val taxRegime: String = TaxRegime.CORPORATE_PROPERTY.name,
    val includeUtilityRecoveryInGross: Boolean = false,
    val statutoryRepairRatePercent: Double = 20.0,
    val taxRatePercent: Double = 25.0,
    val municipalPropertyTax: Double = 0.0,
    val insuranceAndAdminDeduction: Double = 0.0,
    val depreciationDeduction: Double = 0.0,
    val otherAllowableDeductions: Double = 0.0,
    val advanceTaxWithheld: Double = 0.0,
    val filingStatus: String = FilingStatus.DRAFT.name,
    val filingReference: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ReportFilterState(
    val selectedYear: Int = 2026,
    val selectedMonth: Int = 11,
    val floorFilter: String = "ALL",
    val statusFilter: PaymentStatusFilter = PaymentStatusFilter.ALL,
    val categoryFilter: RevenueCategoryFilter = RevenueCategoryFilter.ALL,
    val searchQuery: String = ""
)

data class MonthlySummary(
    val year: Int,
    val month: Int,
    val unitCount: Int,
    val rentBilled: Double,
    val rentCollected: Double,
    val utilityBilled: Double,
    val utilityRecovered: Double,
    val otherIncomeBilled: Double,
    val otherIncomeCollected: Double,
    val openingArrears: Double,
    val totalBilled: Double,
    val totalCollected: Double,
    val closingOutstanding: Double,
    val expensesByCategory: Map<ExpenseCategory, Double>,
    val totalExpenses: Double,
    val netOperatingIncome: Double,
    val collectionRatePercent: Double
)

data class YearlyMonthRow(
    val month: Int,
    val rentCollected: Double,
    val utilityRecovered: Double,
    val otherIncomeCollected: Double,
    val totalRevenue: Double,
    val totalExpenses: Double,
    val netOperatingIncome: Double,
    val closingOutstanding: Double,
    val unitCount: Int
)

data class YearlyStatementSummary(
    val year: Int,
    val months: List<YearlyMonthRow>,
    val annualRentBilled: Double,
    val annualRentCollected: Double,
    val annualUtilityBilled: Double,
    val annualUtilityRecovered: Double,
    val annualOtherBilled: Double,
    val annualOtherCollected: Double,
    val annualTotalRevenue: Double,
    val annualTotalExpenses: Double,
    val annualNetOperatingIncome: Double,
    val yearEndOutstanding: Double,
    val annualExpensesByCategory: Map<ExpenseCategory, Double>
)

data class TaxComputationSummary(
    val fiscalYear: Int,
    val annualRentCollected: Double,
    val annualUtilityRecovered: Double,
    val annualOtherIncomeCollected: Double,
    val grossTaxableReceipts: Double,
    val statutoryRepairsAllowance: Double,
    val municipalPropertyTax: Double,
    val insuranceAndAdminDeduction: Double,
    val depreciationDeduction: Double,
    val otherAllowableDeductions: Double,
    val totalDeductions: Double,
    val netTaxableIncome: Double,
    val grossTaxLiability: Double,
    val advanceTaxWithheld: Double,
    val netTaxPayable: Double,
    val netTaxRefundable: Double
)

object FinancialCalculations {
    private val monthNames = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    private val shortMonthNames = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    fun monthName(month: Int): String = monthNames.getOrElse(month - 1) { "Month $month" }
    fun shortMonthName(month: Int): String = shortMonthNames.getOrElse(month - 1) { "M$month" }

    fun formatMoney(amount: Double, currencyCode: String): String {
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 0
            maximumFractionDigits = 0
        }
        val sign = if (amount < 0) "-" else ""
        val code = currencyCode.trim().ifEmpty { "PKR" }
        return "$sign$code ${nf.format(kotlin.math.abs(amount))}"
    }

    fun formatCompactMoney(amount: Double, currencyCode: String): String {
        val code = currencyCode.trim().ifEmpty { "PKR" }
        val abs = kotlin.math.abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            abs >= 1_000_000.0 -> "$sign$code ${String.format(Locale.US, "%.2fM", abs / 1_000_000.0)}"
            abs >= 1_000.0 -> "$sign$code ${String.format(Locale.US, "%.1fK", abs / 1_000.0)}"
            else -> formatMoney(amount, code)
        }
    }

    fun computeMonthlySummary(
        year: Int,
        month: Int,
        records: List<UnitMonthlyRecord>,
        expenses: List<MonthlyExpense>
    ): MonthlySummary {
        val rentBilled = records.sumOf { it.rentBilled }
        val rentCollected = records.sumOf { it.rentCollected }
        val utilityBilled = records.sumOf { it.utilityBilled }
        val utilityRecovered = records.sumOf { it.utilityRecovered }
        val otherBilled = records.sumOf { it.otherIncomeBilled }
        val otherCollected = records.sumOf { it.otherIncomeCollected }
        val openingArrears = records.sumOf { it.openingArrears }
        val totalBilled = records.sumOf { it.totalBilledThisMonth }
        val totalCollected = records.sumOf { it.totalCollectedThisMonth }
        val closingOutstanding = records.sumOf { it.closingOutstanding }

        val monthExpenses = expenses.filter { it.year == year && it.month == month }
        val expensesByCat = ExpenseCategory.entries.associateWith { cat ->
            monthExpenses.filter { ExpenseCategory.safeValueOf(it.category) == cat }.sumOf { it.amount }
        }
        val totalExpenses = monthExpenses.sumOf { it.amount }
        val netIncome = totalCollected - totalExpenses
        val totalDue = openingArrears + totalBilled
        val collectionRate = if (totalDue > 0.0) (totalCollected / totalDue) * 100.0 else 100.0

        return MonthlySummary(
            year = year,
            month = month,
            unitCount = records.size,
            rentBilled = rentBilled,
            rentCollected = rentCollected,
            utilityBilled = utilityBilled,
            utilityRecovered = utilityRecovered,
            otherIncomeBilled = otherBilled,
            otherIncomeCollected = otherCollected,
            openingArrears = openingArrears,
            totalBilled = totalBilled,
            totalCollected = totalCollected,
            closingOutstanding = closingOutstanding,
            expensesByCategory = expensesByCat,
            totalExpenses = totalExpenses,
            netOperatingIncome = netIncome,
            collectionRatePercent = collectionRate.coerceIn(0.0, 100.0)
        )
    }

    fun computeYearlyStatement(
        year: Int,
        allRecords: List<UnitMonthlyRecord>,
        allExpenses: List<MonthlyExpense>
    ): YearlyStatementSummary {
        val yearRecords = allRecords.filter { it.year == year }
        val yearExpenses = allExpenses.filter { it.year == year }

        val monthRows = (1..12).map { m ->
            val mRecs = yearRecords.filter { it.month == m }
            val mExps = yearExpenses.filter { it.month == m }
            val rent = mRecs.sumOf { it.rentCollected }
            val util = mRecs.sumOf { it.utilityRecovered }
            val other = mRecs.sumOf { it.otherIncomeCollected }
            val rev = rent + util + other
            val exp = mExps.sumOf { it.amount }
            YearlyMonthRow(
                month = m,
                rentCollected = rent,
                utilityRecovered = util,
                otherIncomeCollected = other,
                totalRevenue = rev,
                totalExpenses = exp,
                netOperatingIncome = rev - exp,
                closingOutstanding = mRecs.sumOf { it.closingOutstanding },
                unitCount = mRecs.size
            )
        }

        val lastPopulatedMonth = monthRows.lastOrNull { it.unitCount > 0 }?.closingOutstanding ?: 0.0
        val expensesByCat = ExpenseCategory.entries.associateWith { cat ->
            yearExpenses.filter { ExpenseCategory.safeValueOf(it.category) == cat }.sumOf { it.amount }
        }

        val totalRev = monthRows.sumOf { it.totalRevenue }
        val totalExp = monthRows.sumOf { it.totalExpenses }

        return YearlyStatementSummary(
            year = year,
            months = monthRows,
            annualRentBilled = yearRecords.sumOf { it.rentBilled },
            annualRentCollected = yearRecords.sumOf { it.rentCollected },
            annualUtilityBilled = yearRecords.sumOf { it.utilityBilled },
            annualUtilityRecovered = yearRecords.sumOf { it.utilityRecovered },
            annualOtherBilled = yearRecords.sumOf { it.otherIncomeBilled },
            annualOtherCollected = yearRecords.sumOf { it.otherIncomeCollected },
            annualTotalRevenue = totalRev,
            annualTotalExpenses = totalExp,
            annualNetOperatingIncome = totalRev - totalExp,
            yearEndOutstanding = lastPopulatedMonth,
            annualExpensesByCategory = expensesByCat
        )
    }

    fun computeTaxSummary(
        yearly: YearlyStatementSummary,
        taxRecord: TaxFilingRecord
    ): TaxComputationSummary {
        val rent = yearly.annualRentCollected
        val util = yearly.annualUtilityRecovered
        val other = yearly.annualOtherCollected
        val grossReceipts = rent + other + if (taxRecord.includeUtilityRecoveryInGross) util else 0.0
        val statutoryAllowance = grossReceipts * (taxRecord.statutoryRepairRatePercent.coerceIn(0.0, 100.0) / 100.0)
        val totalDeductions = statutoryAllowance +
            taxRecord.municipalPropertyTax +
            taxRecord.insuranceAndAdminDeduction +
            taxRecord.depreciationDeduction +
            taxRecord.otherAllowableDeductions
        val netTaxable = max(0.0, grossReceipts - totalDeductions)
        val grossTax = netTaxable * (taxRecord.taxRatePercent.coerceIn(0.0, 100.0) / 100.0)
        val netPayable = max(0.0, grossTax - taxRecord.advanceTaxWithheld)
        val netRefundable = max(0.0, taxRecord.advanceTaxWithheld - grossTax)

        return TaxComputationSummary(
            fiscalYear = yearly.year,
            annualRentCollected = rent,
            annualUtilityRecovered = util,
            annualOtherIncomeCollected = other,
            grossTaxableReceipts = grossReceipts,
            statutoryRepairsAllowance = statutoryAllowance,
            municipalPropertyTax = taxRecord.municipalPropertyTax,
            insuranceAndAdminDeduction = taxRecord.insuranceAndAdminDeduction,
            depreciationDeduction = taxRecord.depreciationDeduction,
            otherAllowableDeductions = taxRecord.otherAllowableDeductions,
            totalDeductions = totalDeductions,
            netTaxableIncome = netTaxable,
            grossTaxLiability = grossTax,
            advanceTaxWithheld = taxRecord.advanceTaxWithheld,
            netTaxPayable = netPayable,
            netTaxRefundable = netRefundable
        )
    }
}
