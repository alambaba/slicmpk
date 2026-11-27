package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BuildingRepository
import com.example.data.LogoStorage
import com.example.data.UiState
import com.example.export.ExcelExporter
import com.example.export.PdfReportGenerator
import com.example.export.PdfReportType
import com.example.export.PrintAndShareHelper
import com.example.model.BuildingProfile
import com.example.model.FinancialCalculations
import com.example.model.MonthlyExpense
import com.example.model.MonthlySummary
import com.example.model.PaymentStatusFilter
import com.example.model.ReportFilterState
import com.example.model.RevenueCategoryFilter
import com.example.model.TaxComputationSummary
import com.example.model.TaxFilingRecord
import com.example.model.UnitMonthlyRecord
import com.example.model.YearlyStatementSummary
import com.example.sheets.SheetImportPreview
import com.example.sheets.SpreadsheetSyncEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class BuildingViewModel(
    private val repository: BuildingRepository,
    private val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "BuildingVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }

    private fun handleFlowCatch(label: String, error: Throwable): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing $label", rootError)
        return UiState.Error(rootError.message ?: "Failed to load $label")
    }

    val profileState: StateFlow<UiState<BuildingProfile>> = repository.observeBuildingProfile(currentUserId)
        .map<BuildingProfile, UiState<BuildingProfile>> { UiState.Success(it) }
        .catch { emit(handleFlowCatch("building profile", it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val unitRecordsState: StateFlow<UiState<List<UnitMonthlyRecord>>> = repository.observeUnitRecords(currentUserId)
        .map<List<UnitMonthlyRecord>, UiState<List<UnitMonthlyRecord>>> { UiState.Success(it) }
        .catch { emit(handleFlowCatch("unit records", it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val expensesState: StateFlow<UiState<List<MonthlyExpense>>> = repository.observeExpenses(currentUserId)
        .map<List<MonthlyExpense>, UiState<List<MonthlyExpense>>> { UiState.Success(it) }
        .catch { emit(handleFlowCatch("expenses", it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    val taxRecordsState: StateFlow<UiState<List<TaxFilingRecord>>> = repository.observeTaxRecords(currentUserId)
        .map<List<TaxFilingRecord>, UiState<List<TaxFilingRecord>>> { UiState.Success(it) }
        .catch { emit(handleFlowCatch("tax records", it)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

    private val _filters = MutableStateFlow(ReportFilterState())
    val filters: StateFlow<ReportFilterState> = _filters.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _sheetPreview = MutableStateFlow<SheetImportPreview?>(null)
    val sheetPreview: StateFlow<SheetImportPreview?> = _sheetPreview.asStateFlow()

    private val _pdfPreviewPages = MutableStateFlow<List<Bitmap>>(emptyList())
    val pdfPreviewPages: StateFlow<List<Bitmap>> = _pdfPreviewPages.asStateFlow()

    private val _latestGeneratedPdf = MutableStateFlow<File?>(null)
    val latestGeneratedPdf: StateFlow<File?> = _latestGeneratedPdf.asStateFlow()

    private val _logoVersion = MutableStateFlow(0)
    val logoVersion: StateFlow<Int> = _logoVersion.asStateFlow()

    val availableFloors: StateFlow<List<String>> = unitRecordsState.map { state ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        listOf("ALL") + list.map { it.floor.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), listOf("ALL"))

    val filteredMonthRecords: StateFlow<List<UnitMonthlyRecord>> = combine(unitRecordsState, _filters) { state, f ->
        val all = (state as? UiState.Success)?.data.orEmpty()
        all.filter { rec ->
            rec.year == f.selectedYear &&
                rec.month == f.selectedMonth &&
                (f.floorFilter == "ALL" || rec.floor.equals(f.floorFilter, ignoreCase = true)) &&
                (f.statusFilter == PaymentStatusFilter.ALL || rec.paymentStatus == f.statusFilter) &&
                (when (f.categoryFilter) {
                    RevenueCategoryFilter.ALL -> true
                    RevenueCategoryFilter.RENT -> rec.rentBilled > 0 || rec.rentCollected > 0
                    RevenueCategoryFilter.UTILITY -> rec.utilityBilled > 0 || rec.utilityRecovered > 0
                    RevenueCategoryFilter.OTHER -> rec.otherIncomeBilled > 0 || rec.otherIncomeCollected > 0
                }) &&
                (f.searchQuery.isBlank() ||
                    rec.unitCode.contains(f.searchQuery, ignoreCase = true) ||
                    rec.tenantName.contains(f.searchQuery, ignoreCase = true) ||
                    rec.floor.contains(f.searchQuery, ignoreCase = true))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val monthlySummary: StateFlow<MonthlySummary> = combine(filteredMonthRecords, expensesState, _filters) { recs, expState, f ->
        val expenses = (expState as? UiState.Success)?.data.orEmpty()
        FinancialCalculations.computeMonthlySummary(f.selectedYear, f.selectedMonth, recs, expenses)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        FinancialCalculations.computeMonthlySummary(2026, 11, emptyList(), emptyList())
    )

    val yearlyStatement: StateFlow<YearlyStatementSummary> = combine(unitRecordsState, expensesState, _filters) { recState, expState, f ->
        val recs = (recState as? UiState.Success)?.data.orEmpty()
        val exps = (expState as? UiState.Success)?.data.orEmpty()
        FinancialCalculations.computeYearlyStatement(f.selectedYear, recs, exps)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        FinancialCalculations.computeYearlyStatement(2026, emptyList(), emptyList())
    )

    val activeTaxRecord: StateFlow<TaxFilingRecord> = combine(taxRecordsState, _filters) { taxState, f ->
        val list = (taxState as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.fiscalYear == f.selectedYear } ?: TaxFilingRecord(
            userId = currentUserId,
            fiscalYear = f.selectedYear
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        TaxFilingRecord(userId = currentUserId, fiscalYear = 2026)
    )

    val taxComputation: StateFlow<TaxComputationSummary> = combine(yearlyStatement, activeTaxRecord) { yearly, tax ->
        FinancialCalculations.computeTaxSummary(yearly, tax)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        FinancialCalculations.computeTaxSummary(
            FinancialCalculations.computeYearlyStatement(2026, emptyList(), emptyList()),
            TaxFilingRecord(userId = currentUserId, fiscalYear = 2026)
        )
    )

    fun updateFilters(transform: (ReportFilterState) -> ReportFilterState) {
        _filters.update(transform)
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun dismissSheetPreview() {
        _sheetPreview.value = null
    }

    fun clearPdfPreview() {
        _pdfPreviewPages.value = emptyList()
    }

    fun saveBuildingProfile(profile: BuildingProfile) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveBuildingProfile(profile)
            _isBusy.value = false
            _statusMessage.value = if (res.isSuccess) {
                "Building profile & PDF template saved."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to save profile."
            }
        }
    }

    fun upsertUnitRecord(record: UnitMonthlyRecord) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.upsertUnitRecord(record)
            _isBusy.value = false
            _statusMessage.value = if (res.isSuccess) {
                "Saved unit ${record.unitCode} (${record.tenantName})."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to save unit record."
            }
        }
    }

    fun deleteUnitRecord(recordId: String) {
        viewModelScope.launch {
            val res = repository.deleteUnitRecord(recordId)
            _statusMessage.value = if (res.isSuccess) "Unit record removed." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun addExpense(expense: MonthlyExpense) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addExpense(expense)
            _isBusy.value = false
            _statusMessage.value = if (res.isSuccess) "Operating expense recorded." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun deleteExpense(expenseId: String) {
        viewModelScope.launch {
            val res = repository.deleteExpense(expenseId)
            _statusMessage.value = if (res.isSuccess) "Expense deleted." else res.exceptionOrNull()?.localizedMessage
        }
    }

    fun saveTaxRecord(record: TaxFilingRecord) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveTaxRecord(record)
            _isBusy.value = false
            _statusMessage.value = if (res.isSuccess) {
                "FY ${record.fiscalYear} tax record saved (${record.filingStatus})."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Could not update tax record."
            }
        }
    }

    fun loadSampleDataset() {
        val f = _filters.value
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.loadSampleBuildingDataset(f.selectedYear, f.selectedMonth)
            _isBusy.value = false
            _statusMessage.value = if (res.isSuccess) {
                "Loaded ${res.getOrNull() ?: 0} sample building units for ${FinancialCalculations.monthName(f.selectedMonth)} ${f.selectedYear}."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Failed to load sample dataset."
            }
        }
    }

    fun fetchGoogleSheetPreview(rawUrl: String) {
        val f = _filters.value
        viewModelScope.launch {
            _isBusy.value = true
            val currentProfile = (profileState.value as? UiState.Success)?.data ?: BuildingProfile(userId = currentUserId)
            if (rawUrl.isNotBlank() && rawUrl != currentProfile.googleSheetUrl) {
                repository.saveBuildingProfile(currentProfile.copy(googleSheetUrl = rawUrl))
            }
            val result = SpreadsheetSyncEngine.fetchFromGoogleSheetUrl(rawUrl, f.selectedYear, f.selectedMonth)
            _isBusy.value = false
            result.onSuccess { preview ->
                if (preview.records.isEmpty()) {
                    _statusMessage.value = "No valid unit rows found in Google Sheet."
                } else {
                    _sheetPreview.value = preview
                }
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Google Sheet sync failed."
            }
        }
    }

    fun importSpreadsheetUri(context: Context, uri: Uri) {
        val f = _filters.value
        viewModelScope.launch {
            _isBusy.value = true
            val result = SpreadsheetSyncEngine.importFromUri(context, uri, f.selectedYear, f.selectedMonth)
            _isBusy.value = false
            result.onSuccess { preview ->
                if (preview.records.isEmpty()) {
                    _statusMessage.value = "No unit rows detected in the selected file."
                } else {
                    _sheetPreview.value = preview
                }
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Spreadsheet import failed."
            }
        }
    }

    fun confirmSheetImport() {
        val preview = _sheetPreview.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.upsertUnitRecordsBatch(preview.records)
            _isBusy.value = false
            _sheetPreview.value = null
            _statusMessage.value = if (res.isSuccess) {
                "Imported ${res.getOrNull() ?: preview.records.size} records from ${preview.sourceLabel}."
            } else {
                res.exceptionOrNull()?.localizedMessage ?: "Import failed."
            }
        }
    }

    fun updateCustomLogo(context: Context, uri: Uri) {
        viewModelScope.launch {
            val ok = LogoStorage.saveCustomLogoFromUri(context, uri)
            if (ok) {
                _logoVersion.update { it + 1 }
                _statusMessage.value = "Custom building logo updated for A4 PDF headers."
            } else {
                _statusMessage.value = "Could not load selected logo image."
            }
        }
    }

    fun resetLogo(context: Context) {
        LogoStorage.resetToDefaultLogo(context)
        _logoVersion.update { it + 1 }
        _statusMessage.value = "Restored default State Life Building logo."
    }

    fun generateAndPreviewPdf(context: Context, reportType: PdfReportType, printImmediately: Boolean = false) {
        val profile = (profileState.value as? UiState.Success)?.data ?: BuildingProfile(userId = currentUserId)
        val f = _filters.value
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val pdfFile = PdfReportGenerator.generateA4Pdf(
                    context = context,
                    reportType = reportType,
                    profile = profile,
                    year = f.selectedYear,
                    month = f.selectedMonth,
                    filteredRecords = filteredMonthRecords.value,
                    monthlySummary = monthlySummary.value,
                    yearlySummary = yearlyStatement.value,
                    taxRecord = activeTaxRecord.value,
                    taxComputation = taxComputation.value
                )
                _latestGeneratedPdf.value = pdfFile
                if (printImmediately) {
                    _isBusy.value = false
                    PrintAndShareHelper.printA4Pdf(context, pdfFile, "${profile.formattedBuildingHeading()} - ${reportType.title}")
                } else {
                    val pages = PrintAndShareHelper.renderPdfPagesForPreview(pdfFile)
                    _pdfPreviewPages.value = pages
                    _isBusy.value = false
                }
            } catch (e: Exception) {
                _isBusy.value = false
                _statusMessage.value = e.localizedMessage ?: "Failed to generate A4 PDF."
            }
        }
    }

    fun shareLatestPdf(context: Context) {
        val file = _latestGeneratedPdf.value ?: return
        PrintAndShareHelper.shareFile(context, file, "application/pdf", "Share A4 PDF Report")
    }

    fun printLatestPdf(context: Context) {
        val file = _latestGeneratedPdf.value ?: return
        val profile = (profileState.value as? UiState.Success)?.data ?: BuildingProfile(userId = currentUserId)
        PrintAndShareHelper.printA4Pdf(context, file, "${profile.formattedBuildingHeading()} A4 Statement")
    }

    fun exportAndShareExcel(context: Context) {
        val profile = (profileState.value as? UiState.Success)?.data ?: BuildingProfile(userId = currentUserId)
        val f = _filters.value
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val xlsxFile = ExcelExporter.exportFinancialWorkbook(
                    context = context,
                    profile = profile,
                    year = f.selectedYear,
                    month = f.selectedMonth,
                    filteredRecords = filteredMonthRecords.value,
                    monthlySummary = monthlySummary.value,
                    yearlySummary = yearlyStatement.value,
                    taxRecord = activeTaxRecord.value,
                    taxComputation = taxComputation.value
                )
                _isBusy.value = false
                PrintAndShareHelper.shareFile(
                    context = context,
                    file = xlsxFile,
                    mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    chooserTitle = "Export Excel Workbook (.xlsx)"
                )
            } catch (e: Exception) {
                _isBusy.value = false
                _statusMessage.value = e.localizedMessage ?: "Excel export failed."
            }
        }
    }

    fun shareCsvTemplate(context: Context) {
        val f = _filters.value
        viewModelScope.launch {
            try {
                val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val file = File(exportDir, "StateLife_GoogleSheet_Template.csv")
                file.writeText(SpreadsheetSyncEngine.generateSampleCsvTemplate(f.selectedYear, f.selectedMonth))
                PrintAndShareHelper.shareFile(context, file, "text/csv", "Share Google Sheets Import Template (.csv)")
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Failed to create template."
            }
        }
    }
}
