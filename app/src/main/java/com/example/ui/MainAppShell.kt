package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.signOut
import com.example.data.UiState
import com.example.export.PdfReportType
import com.example.model.BuildingProfile
import com.example.model.UnitMonthlyRecord
import com.example.viewmodel.BuildingViewModel

enum class AppDestination(val labelRes: Int, val icon: ImageVector) {
    OVERVIEW(R.string.tab_overview, Icons.Default.Dashboard),
    LEDGER(R.string.tab_ledger, Icons.Default.Apartment),
    STATEMENTS(R.string.tab_reports, Icons.Default.Assessment),
    TAX_EXPORT(R.string.tab_tax_export, Icons.Default.AccountBalance)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppShell(
    viewModel: BuildingViewModel,
    currentUserId: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val unitRecordsState by viewModel.unitRecordsState.collectAsStateWithLifecycle()
    val expensesState by viewModel.expensesState.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val availableFloors by viewModel.availableFloors.collectAsStateWithLifecycle()
    val filteredRecords by viewModel.filteredMonthRecords.collectAsStateWithLifecycle()
    val monthlySummary by viewModel.monthlySummary.collectAsStateWithLifecycle()
    val yearlyStatement by viewModel.yearlyStatement.collectAsStateWithLifecycle()
    val activeTaxRecord by viewModel.activeTaxRecord.collectAsStateWithLifecycle()
    val taxComputation by viewModel.taxComputation.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val sheetPreview by viewModel.sheetPreview.collectAsStateWithLifecycle()
    val pdfPreviewPages by viewModel.pdfPreviewPages.collectAsStateWithLifecycle()
    val logoVersion by viewModel.logoVersion.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(AppDestination.OVERVIEW) }
    var editingRecord by remember { mutableStateOf<UnitMonthlyRecord?>(null) }
    var showAddRecordDialog by remember { mutableStateOf(false) }
    var showAddExpenseDialog by remember { mutableStateOf(false) }
    var showSheetSyncDialog by remember { mutableStateOf(false) }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val profile = (profileState as? UiState.Success)?.data ?: BuildingProfile(userId = currentUserId)
    val allExpenses = (expensesState as? UiState.Success)?.data.orEmpty()
    val currentMonthExpenses = remember(allExpenses, filters.selectedYear, filters.selectedMonth) {
        allExpenses.filter { it.year == filters.selectedYear && it.month == filters.selectedMonth }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = profile.formattedBuildingHeading(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    actions = {
                        IconButton(
                            onClick = { showSheetSyncDialog = true },
                            modifier = Modifier.testTag("topbar_sync_sheet_btn")
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = "Sync Google Sheet")
                        }
                        IconButton(
                            onClick = { signOut(credentialManager, scope) },
                            modifier = Modifier.testTag("sign_out_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = stringResource(R.string.sign_out))
                        }
                    }
                )
            },
            bottomBar = {
                if (!isWide) {
                    NavigationBar {
                        AppDestination.entries.forEach { dest ->
                            NavigationBarItem(
                                selected = currentTab == dest,
                                onClick = { currentTab = dest },
                                icon = { Icon(dest.icon, contentDescription = stringResource(dest.labelRes)) },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentTab == AppDestination.LEDGER) {
                    FloatingActionButton(
                        onClick = {
                            editingRecord = null
                            showAddRecordDialog = true
                        },
                        modifier = Modifier.testTag("fab_add_unit")
                    ) {
                        Icon(Icons.Default.ReceiptLong, contentDescription = "Add Unit Record")
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWide) {
                    NavigationRail {
                        AppDestination.entries.forEach { dest ->
                            NavigationRailItem(
                                selected = currentTab == dest,
                                onClick = { currentTab = dest },
                                icon = { Icon(dest.icon, contentDescription = stringResource(dest.labelRes)) },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("rail_${dest.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    if (isBusy) {
                        LinearProgressIndicator(
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    }

                    when (val recState = unitRecordsState) {
                        is UiState.Loading -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                        is UiState.Error -> {
                            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Unable to load building ledger: ${recState.message}",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        is UiState.Success -> {
                            when (currentTab) {
                                AppDestination.OVERVIEW -> OverviewScreen(
                                    profile = profile,
                                    summary = monthlySummary,
                                    records = filteredRecords,
                                    logoVersion = logoVersion,
                                    isWideLayout = isWide,
                                    onPreviousMonth = {
                                        viewModel.updateFilters { f ->
                                            if (f.selectedMonth == 1) f.copy(selectedYear = f.selectedYear - 1, selectedMonth = 12)
                                            else f.copy(selectedMonth = f.selectedMonth - 1)
                                        }
                                    },
                                    onNextMonth = {
                                        viewModel.updateFilters { f ->
                                            if (f.selectedMonth == 12) f.copy(selectedYear = f.selectedYear + 1, selectedMonth = 1)
                                            else f.copy(selectedMonth = f.selectedMonth + 1)
                                        }
                                    },
                                    onOpenSheetSync = { showSheetSyncDialog = true },
                                    onAddUnitRecord = {
                                        editingRecord = null
                                        showAddRecordDialog = true
                                    },
                                    onLoadSampleData = { viewModel.loadSampleDataset() },
                                    onExportMonthlyPdf = {
                                        viewModel.generateAndPreviewPdf(context, PdfReportType.MONTHLY_UNIT_REPORT, false)
                                    },
                                    onExportExcel = { viewModel.exportAndShareExcel(context) },
                                    onNavigateToLedger = { currentTab = AppDestination.LEDGER }
                                )

                                AppDestination.LEDGER -> UnitLedgerScreen(
                                    profile = profile,
                                    filters = filters,
                                    availableFloors = availableFloors,
                                    records = filteredRecords,
                                    summary = monthlySummary,
                                    onUpdateFilters = viewModel::updateFilters,
                                    onAddRecord = {
                                        editingRecord = null
                                        showAddRecordDialog = true
                                    },
                                    onEditRecord = { rec ->
                                        editingRecord = rec
                                        showAddRecordDialog = true
                                    },
                                    onDeleteRecord = viewModel::deleteUnitRecord,
                                    onOpenSheetSync = { showSheetSyncDialog = true },
                                    onExportMonthlyPdf = {
                                        viewModel.generateAndPreviewPdf(context, PdfReportType.MONTHLY_UNIT_REPORT, false)
                                    }
                                )

                                AppDestination.STATEMENTS -> StatementsScreen(
                                    profile = profile,
                                    selectedYear = filters.selectedYear,
                                    selectedMonth = filters.selectedMonth,
                                    monthlySummary = monthlySummary,
                                    yearlyStatement = yearlyStatement,
                                    monthExpenses = currentMonthExpenses,
                                    onChangeYear = { y ->
                                        viewModel.updateFilters { it.copy(selectedYear = y.coerceIn(2000, 2100)) }
                                    },
                                    onAddExpense = { showAddExpenseDialog = true },
                                    onDeleteExpense = viewModel::deleteExpense,
                                    onGeneratePdf = { type, print ->
                                        viewModel.generateAndPreviewPdf(context, type, print)
                                    },
                                    onExportExcel = { viewModel.exportAndShareExcel(context) }
                                )

                                AppDestination.TAX_EXPORT -> TaxAndExportScreen(
                                    profile = profile,
                                    taxRecord = activeTaxRecord,
                                    taxComputation = taxComputation,
                                    logoVersion = logoVersion,
                                    onSaveProfile = viewModel::saveBuildingProfile,
                                    onSaveTaxRecord = viewModel::saveTaxRecord,
                                    onUpdateCustomLogo = { uri -> viewModel.updateCustomLogo(context, uri) },
                                    onResetLogo = { viewModel.resetLogo(context) },
                                    onGeneratePdf = { type, print ->
                                        viewModel.generateAndPreviewPdf(context, type, print)
                                    },
                                    onExportExcel = { viewModel.exportAndShareExcel(context) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddRecordDialog) {
        UnitRecordEditorDialog(
            initial = editingRecord,
            defaultYear = filters.selectedYear,
            defaultMonth = filters.selectedMonth,
            currencyCode = profile.currencyCode.ifBlank { "PKR" },
            onDismiss = { showAddRecordDialog = false },
            onSave = { rec ->
                viewModel.upsertUnitRecord(rec)
                showAddRecordDialog = false
            }
        )
    }

    if (showAddExpenseDialog) {
        ExpenseEditorDialog(
            year = filters.selectedYear,
            month = filters.selectedMonth,
            onDismiss = { showAddExpenseDialog = false },
            onSave = { exp ->
                viewModel.addExpense(exp)
                showAddExpenseDialog = false
            }
        )
    }

    if (showSheetSyncDialog) {
        GoogleSheetSyncDialog(
            initialUrl = profile.googleSheetUrl,
            preview = sheetPreview,
            currencyCode = profile.currencyCode.ifBlank { "PKR" },
            onDismiss = {
                viewModel.dismissSheetPreview()
                showSheetSyncDialog = false
            },
            onFetchGoogleSheet = { url -> viewModel.fetchGoogleSheetPreview(url) },
            onImportFileUri = { uri -> viewModel.importSpreadsheetUri(context, uri) },
            onDownloadTemplate = { viewModel.shareCsvTemplate(context) },
            onConfirmImport = {
                viewModel.confirmSheetImport()
                showSheetSyncDialog = false
            },
            onDiscardPreview = { viewModel.dismissSheetPreview() }
        )
    }

    if (pdfPreviewPages.isNotEmpty()) {
        A4PdfPreviewDialog(
            pages = pdfPreviewPages,
            buildingHeading = profile.formattedBuildingHeading(),
            onDismiss = { viewModel.clearPdfPreview() },
            onPrintA4 = { viewModel.printLatestPdf(context) },
            onSharePdf = { viewModel.shareLatestPdf(context) }
        )
    }
}
