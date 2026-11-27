package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.R
import com.example.model.BuildingProfile
import com.example.model.ExpenseCategory
import com.example.model.FilingStatus
import com.example.model.MonthlyExpense
import com.example.model.PdfAccentTheme
import com.example.model.PdfTemplateStyle
import com.example.model.RecordSource
import com.example.model.TaxFilingRecord
import com.example.model.TaxRegime
import com.example.model.UnitMonthlyRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class BuildingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun handleStreamError(error: Throwable, operation: OperationType, path: String, uid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operation, path)
        }
        throw error
    }

    fun observeBuildingProfile(userId: String): Flow<BuildingProfile> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/building_profile/default"
        emitAll(
            db.collection("users").document(userId)
                .collection("building_profile").document("default")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            BuildingProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: BuildingProfile(userId = userId)
                    } else {
                        BuildingProfile(userId = userId)
                    }
                }
                .catch { handleStreamError(it, OperationType.GET, path, userId) }
        )
    }

    fun observeUnitRecords(userId: String): Flow<List<UnitMonthlyRecord>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/unit_records"
        emitAll(
            db.collection("users").document(userId)
                .collection("unit_records")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UnitMonthlyRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareByDescending<UnitMonthlyRecord> { it.year }.thenByDescending { it.month }.thenBy { it.unitCode })
                }
                .catch { handleStreamError(it, OperationType.LIST, path, userId) }
        )
    }

    fun observeExpenses(userId: String): Flow<List<MonthlyExpense>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/monthly_expenses"
        emitAll(
            db.collection("users").document(userId)
                .collection("monthly_expenses")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MonthlyExpense::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareByDescending<MonthlyExpense> { it.year }.thenByDescending { it.month }.thenBy { it.category })
                }
                .catch { handleStreamError(it, OperationType.LIST, path, userId) }
        )
    }

    fun observeTaxRecords(userId: String): Flow<List<TaxFilingRecord>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/tax_records"
        emitAll(
            db.collection("users").document(userId)
                .collection("tax_records")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TaxFilingRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.fiscalYear }
                }
                .catch { handleStreamError(it, OperationType.LIST, path, userId) }
        )
    }

    suspend fun saveBuildingProfile(profile: BuildingProfile): Result<Unit> {
        var docPath = "users/unauthenticated/building_profile/default"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("building_profile").document("default")
            docPath = docRef.path

            val buildingNum = profile.buildingNumber.trim().take(40)
            val subtitle = profile.buildingSubtitle.trim().take(160)
            val currency = profile.currencyCode.trim().ifEmpty { "PKR" }.take(10)
            val templateStyle = PdfTemplateStyle.safeValueOf(profile.templateStyle).name
            val accentTheme = PdfAccentTheme.safeValueOf(profile.accentTheme).name
            val footerNote = profile.footerNote.trim().take(240)
            val sheetUrl = profile.googleSheetUrl.trim().take(1000)

            val existingSnap = docRef.get().await()
            if (!existingSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "buildingNumber" to buildingNum,
                    "buildingSubtitle" to subtitle,
                    "currencyCode" to currency,
                    "templateStyle" to templateStyle,
                    "accentTheme" to accentTheme,
                    "showLogo" to profile.showLogo,
                    "showSignatures" to profile.showSignatures,
                    "showKpiSummary" to profile.showKpiSummary,
                    "footerNote" to footerNote,
                    "googleSheetUrl" to sheetUrl,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf(
                    "buildingNumber" to buildingNum,
                    "buildingSubtitle" to subtitle,
                    "currencyCode" to currency,
                    "templateStyle" to templateStyle,
                    "accentTheme" to accentTheme,
                    "showLogo" to profile.showLogo,
                    "showSignatures" to profile.showSignatures,
                    "showKpiSummary" to profile.showKpiSummary,
                    "footerNote" to footerNote,
                    "googleSheetUrl" to sheetUrl,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertUnitRecord(record: UnitMonthlyRecord): Result<Unit> {
        var docPath = "users/unauthenticated/unit_records"
        return try {
            val uid = requireUserId()
            val cleanUnit = record.unitCode.trim().take(40)
            val cleanTenant = record.tenantName.trim().take(120)
            require(cleanUnit.isNotEmpty()) { "Unit number is required." }
            require(cleanTenant.isNotEmpty()) { "Tenant name is required." }
            require(record.year in 2000..2100) { "Year must be between 2000 and 2100." }
            require(record.month in 1..12) { "Month must be between 1 and 12." }

            val colRef = db.collection("users").document(uid).collection("unit_records")
            val isUpdate = record.id.isNotBlank() && isValidDocId(record.id)
            val docRef = if (isUpdate) colRef.document(record.id) else colRef.document()
            docPath = docRef.path

            val safeFloor = record.floor.trim().take(40)
            val safeContact = record.tenantContact.trim().take(80)
            val safeLease = record.leaseRef.trim().take(60)
            val safeNotes = record.notes.trim().take(500)
            val safeSource = RecordSource.safeValueOf(record.source).name

            if (isUpdate) {
                docRef.update(
                    mapOf(
                        "unitCode" to cleanUnit,
                        "floor" to safeFloor,
                        "tenantName" to cleanTenant,
                        "tenantContact" to safeContact,
                        "leaseRef" to safeLease,
                        "year" to record.year,
                        "month" to record.month,
                        "rentBilled" to record.rentBilled.coerceAtLeast(0.0),
                        "rentCollected" to record.rentCollected.coerceAtLeast(0.0),
                        "utilityBilled" to record.utilityBilled.coerceAtLeast(0.0),
                        "utilityRecovered" to record.utilityRecovered.coerceAtLeast(0.0),
                        "otherIncomeBilled" to record.otherIncomeBilled.coerceAtLeast(0.0),
                        "otherIncomeCollected" to record.otherIncomeCollected.coerceAtLeast(0.0),
                        "openingArrears" to record.openingArrears.coerceAtLeast(0.0),
                        "notes" to safeNotes,
                        "source" to safeSource,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "unitCode" to cleanUnit,
                        "floor" to safeFloor,
                        "tenantName" to cleanTenant,
                        "tenantContact" to safeContact,
                        "leaseRef" to safeLease,
                        "year" to record.year,
                        "month" to record.month,
                        "rentBilled" to record.rentBilled.coerceAtLeast(0.0),
                        "rentCollected" to record.rentCollected.coerceAtLeast(0.0),
                        "utilityBilled" to record.utilityBilled.coerceAtLeast(0.0),
                        "utilityRecovered" to record.utilityRecovered.coerceAtLeast(0.0),
                        "otherIncomeBilled" to record.otherIncomeBilled.coerceAtLeast(0.0),
                        "otherIncomeCollected" to record.otherIncomeCollected.coerceAtLeast(0.0),
                        "openingArrears" to record.openingArrears.coerceAtLeast(0.0),
                        "notes" to safeNotes,
                        "source" to safeSource,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertUnitRecordsBatch(records: List<UnitMonthlyRecord>): Result<Int> {
        var colPath = "users/unauthenticated/unit_records"
        return try {
            val uid = requireUserId()
            if (records.isEmpty()) return Result.success(0)
            val colRef = db.collection("users").document(uid).collection("unit_records")
            colPath = colRef.path

            val existingIds = colRef.get().await().documents.map { it.id }.toSet()
            val deduplicated = records.associateBy { deterministicRecordId(it) }.values.toList()

            deduplicated.chunked(400).forEach { chunk ->
                val batch = db.batch()
                for (rec in chunk) {
                    val docId = deterministicRecordId(rec)
                    val docRef = colRef.document(docId)
                    val cleanUnit = rec.unitCode.trim().ifEmpty { "UNIT" }.take(40)
                    val cleanTenant = rec.tenantName.trim().ifEmpty { "Tenant" }.take(120)
                    val safeSource = RecordSource.safeValueOf(rec.source).name

                    if (existingIds.contains(docId)) {
                        batch.update(
                            docRef,
                            mapOf(
                                "unitCode" to cleanUnit,
                                "floor" to rec.floor.trim().take(40),
                                "tenantName" to cleanTenant,
                                "tenantContact" to rec.tenantContact.trim().take(80),
                                "leaseRef" to rec.leaseRef.trim().take(60),
                                "year" to rec.year.coerceIn(2000, 2100),
                                "month" to rec.month.coerceIn(1, 12),
                                "rentBilled" to rec.rentBilled.coerceAtLeast(0.0),
                                "rentCollected" to rec.rentCollected.coerceAtLeast(0.0),
                                "utilityBilled" to rec.utilityBilled.coerceAtLeast(0.0),
                                "utilityRecovered" to rec.utilityRecovered.coerceAtLeast(0.0),
                                "otherIncomeBilled" to rec.otherIncomeBilled.coerceAtLeast(0.0),
                                "otherIncomeCollected" to rec.otherIncomeCollected.coerceAtLeast(0.0),
                                "openingArrears" to rec.openingArrears.coerceAtLeast(0.0),
                                "notes" to rec.notes.trim().take(500),
                                "source" to safeSource,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        batch.set(
                            docRef,
                            mapOf(
                                "userId" to uid,
                                "unitCode" to cleanUnit,
                                "floor" to rec.floor.trim().take(40),
                                "tenantName" to cleanTenant,
                                "tenantContact" to rec.tenantContact.trim().take(80),
                                "leaseRef" to rec.leaseRef.trim().take(60),
                                "year" to rec.year.coerceIn(2000, 2100),
                                "month" to rec.month.coerceIn(1, 12),
                                "rentBilled" to rec.rentBilled.coerceAtLeast(0.0),
                                "rentCollected" to rec.rentCollected.coerceAtLeast(0.0),
                                "utilityBilled" to rec.utilityBilled.coerceAtLeast(0.0),
                                "utilityRecovered" to rec.utilityRecovered.coerceAtLeast(0.0),
                                "otherIncomeBilled" to rec.otherIncomeBilled.coerceAtLeast(0.0),
                                "otherIncomeCollected" to rec.otherIncomeCollected.coerceAtLeast(0.0),
                                "openingArrears" to rec.openingArrears.coerceAtLeast(0.0),
                                "notes" to rec.notes.trim().take(500),
                                "source" to safeSource,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                batch.commit().await()
            }
            Result.success(deduplicated.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, colPath)
            Result.failure(e)
        }
    }

    suspend fun deleteUnitRecord(recordId: String): Result<Unit> {
        var docPath = "users/unauthenticated/unit_records/$recordId"
        return try {
            val uid = requireUserId()
            require(recordId.isNotBlank() && isValidDocId(recordId)) { "Invalid record ID." }
            val docRef = db.collection("users").document(uid)
                .collection("unit_records").document(recordId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addExpense(expense: MonthlyExpense): Result<Unit> {
        var docPath = "users/unauthenticated/monthly_expenses"
        return try {
            val uid = requireUserId()
            val cleanDesc = expense.description.trim().take(200)
            require(cleanDesc.isNotEmpty()) { "Expense description is required." }
            require(expense.year in 2000..2100)
            require(expense.month in 1..12)
            val docRef = db.collection("users").document(uid)
                .collection("monthly_expenses").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "year" to expense.year,
                    "month" to expense.month,
                    "category" to ExpenseCategory.safeValueOf(expense.category).name,
                    "description" to cleanDesc,
                    "amount" to expense.amount.coerceAtLeast(0.0),
                    "vendor" to expense.vendor.trim().take(120),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(expenseId: String): Result<Unit> {
        var docPath = "users/unauthenticated/monthly_expenses/$expenseId"
        return try {
            val uid = requireUserId()
            require(expenseId.isNotBlank() && isValidDocId(expenseId))
            val docRef = db.collection("users").document(uid)
                .collection("monthly_expenses").document(expenseId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveTaxRecord(record: TaxFilingRecord): Result<Unit> {
        val docId = "FY_${record.fiscalYear.coerceIn(2000, 2100)}"
        var docPath = "users/unauthenticated/tax_records/$docId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("tax_records").document(docId)
            docPath = docRef.path

            val safeRegime = TaxRegime.safeValueOf(record.taxRegime).name
            val safeStatus = FilingStatus.safeValueOf(record.filingStatus).name
            val existingSnap = docRef.get().await()

            if (!existingSnap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "fiscalYear" to record.fiscalYear.coerceIn(2000, 2100),
                        "taxpayerName" to record.taxpayerName.trim().take(120),
                        "taxIdNumber" to record.taxIdNumber.trim().take(60),
                        "taxRegime" to safeRegime,
                        "includeUtilityRecoveryInGross" to record.includeUtilityRecoveryInGross,
                        "statutoryRepairRatePercent" to record.statutoryRepairRatePercent.coerceIn(0.0, 100.0),
                        "taxRatePercent" to record.taxRatePercent.coerceIn(0.0, 100.0),
                        "municipalPropertyTax" to record.municipalPropertyTax.coerceAtLeast(0.0),
                        "insuranceAndAdminDeduction" to record.insuranceAndAdminDeduction.coerceAtLeast(0.0),
                        "depreciationDeduction" to record.depreciationDeduction.coerceAtLeast(0.0),
                        "otherAllowableDeductions" to record.otherAllowableDeductions.coerceAtLeast(0.0),
                        "advanceTaxWithheld" to record.advanceTaxWithheld.coerceAtLeast(0.0),
                        "filingStatus" to safeStatus,
                        "filingReference" to record.filingReference.trim().take(80),
                        "notes" to record.notes.trim().take(1000),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "fiscalYear" to record.fiscalYear.coerceIn(2000, 2100),
                        "taxpayerName" to record.taxpayerName.trim().take(120),
                        "taxIdNumber" to record.taxIdNumber.trim().take(60),
                        "taxRegime" to safeRegime,
                        "includeUtilityRecoveryInGross" to record.includeUtilityRecoveryInGross,
                        "statutoryRepairRatePercent" to record.statutoryRepairRatePercent.coerceIn(0.0, 100.0),
                        "taxRatePercent" to record.taxRatePercent.coerceIn(0.0, 100.0),
                        "municipalPropertyTax" to record.municipalPropertyTax.coerceAtLeast(0.0),
                        "insuranceAndAdminDeduction" to record.insuranceAndAdminDeduction.coerceAtLeast(0.0),
                        "depreciationDeduction" to record.depreciationDeduction.coerceAtLeast(0.0),
                        "otherAllowableDeductions" to record.otherAllowableDeductions.coerceAtLeast(0.0),
                        "advanceTaxWithheld" to record.advanceTaxWithheld.coerceAtLeast(0.0),
                        "filingStatus" to safeStatus,
                        "filingReference" to record.filingReference.trim().take(80),
                        "notes" to record.notes.trim().take(1000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun loadSampleBuildingDataset(year: Int, month: Int): Result<Int> {
        val sampleUnits = listOf(
            UnitMonthlyRecord(
                unitCode = "G-01", floor = "Ground", tenantName = "National Commercial Bank",
                tenantContact = "+92-300-8210440", leaseRef = "SLB-G01-2026",
                year = year, month = month, rentBilled = 320000.0, rentCollected = 320000.0,
                utilityBilled = 68000.0, utilityRecovered = 68000.0,
                otherIncomeBilled = 25000.0, otherIncomeCollected = 25000.0,
                openingArrears = 0.0, notes = "Signage + ATM kiosk fee included", source = RecordSource.MANUAL.name
            ),
            UnitMonthlyRecord(
                unitCode = "G-02", floor = "Ground", tenantName = "Metro Pharmacy & Diagnostics",
                tenantContact = "+92-321-9044120", leaseRef = "SLB-G02-2026",
                year = year, month = month, rentBilled = 185000.0, rentCollected = 185000.0,
                utilityBilled = 42000.0, utilityRecovered = 35000.0,
                otherIncomeBilled = 10000.0, otherIncomeCollected = 10000.0,
                openingArrears = 12000.0, notes = "Partial HVAC utility recovery pending", source = RecordSource.MANUAL.name
            ),
            UnitMonthlyRecord(
                unitCode = "101", floor = "1st Floor", tenantName = "A.K. Chartered Accountants",
                tenantContact = "+92-333-4119082", leaseRef = "SLB-101-2026",
                year = year, month = month, rentBilled = 145000.0, rentCollected = 145000.0,
                utilityBilled = 29000.0, utilityRecovered = 29000.0,
                otherIncomeBilled = 8000.0, otherIncomeCollected = 8000.0,
                openingArrears = 0.0, notes = "Reserved basement parking (2 slots)", source = RecordSource.MANUAL.name
            ),
            UnitMonthlyRecord(
                unitCode = "102", floor = "1st Floor", tenantName = "Crescent Logistics Corp",
                tenantContact = "+92-345-5521900", leaseRef = "SLB-102-2026",
                year = year, month = month, rentBilled = 160000.0, rentCollected = 110000.0,
                utilityBilled = 34000.0, utilityRecovered = 20000.0,
                otherIncomeBilled = 12000.0, otherIncomeCollected = 0.0,
                openingArrears = 35000.0, notes = "Promise to clear balance by 5th", source = RecordSource.MANUAL.name
            ),
            UnitMonthlyRecord(
                unitCode = "201", floor = "2nd Floor", tenantName = "Horizon IT Solutions",
                tenantContact = "+92-301-7788310", leaseRef = "SLB-201-2026",
                year = year, month = month, rentBilled = 210000.0, rentCollected = 210000.0,
                utilityBilled = 54000.0, utilityRecovered = 54000.0,
                otherIncomeBilled = 18000.0, otherIncomeCollected = 18000.0,
                openingArrears = 0.0, notes = "Rooftop fiber conduit fee", source = RecordSource.MANUAL.name
            ),
            UnitMonthlyRecord(
                unitCode = "301", floor = "3rd Floor", tenantName = "Apex Law Associates",
                tenantContact = "+92-312-6612098", leaseRef = "SLB-301-2026",
                year = year, month = month, rentBilled = 175000.0, rentCollected = 0.0,
                utilityBilled = 31000.0, utilityRecovered = 0.0,
                otherIncomeBilled = 5000.0, otherIncomeCollected = 0.0,
                openingArrears = 85000.0, notes = "Overdue notice issued", source = RecordSource.MANUAL.name
            )
        )

        val result = upsertUnitRecordsBatch(sampleUnits)
        if (result.isSuccess) {
            addExpense(
                MonthlyExpense(
                    year = year,
                    month = month,
                    category = ExpenseCategory.UTILITY_OUTFLOW.name,
                    description = "Grid Electricity & Standby Generator Diesel",
                    amount = 215000.0,
                    vendor = "Power Utility / Fuel Supply"
                )
            )
            addExpense(
                MonthlyExpense(
                    year = year,
                    month = month,
                    category = ExpenseCategory.MAINTENANCE.name,
                    description = "Elevator AMC & HVAC Chiller Servicing",
                    amount = 78000.0,
                    vendor = "Vertical Systems Engineering"
                )
            )
            addExpense(
                MonthlyExpense(
                    year = year,
                    month = month,
                    category = ExpenseCategory.STAFF_SECURITY.name,
                    description = "Building Guards & Janitorial Payroll",
                    amount = 112000.0,
                    vendor = "SafeGuard Facilities"
                )
            )
        }
        return result
    }

    private fun isValidDocId(id: String): Boolean =
        id.length in 1..128 && id.all { it.isLetterOrDigit() || it == '_' || it == '-' }

    private fun deterministicRecordId(record: UnitMonthlyRecord): String {
        val unitSanitized = record.unitCode.trim()
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .ifEmpty { "UNIT" }
            .take(60)
        return "Y${record.year}_M${record.month.toString().padStart(2, '0')}_$unitSanitized"
            .take(128)
    }
}

object LogoStorage {
    private const val LOGO_FILENAME = "custom_building_logo.png"

    fun loadBuildingLogoBitmap(context: Context): Bitmap? {
        val customFile = File(context.filesDir, LOGO_FILENAME)
        if (customFile.exists()) {
            BitmapFactory.decodeFile(customFile.absolutePath)?.let { return it }
        }
        return BitmapFactory.decodeResource(context.resources, R.drawable.img_state_life_logo)
    }

    fun hasCustomLogo(context: Context): Boolean = File(context.filesDir, LOGO_FILENAME).exists()

    suspend fun saveCustomLogoFromUri(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@withContext false

            val maxDim = 512
            val scale = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height, 1f)
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                bitmap
            }
            val outFile = File(context.filesDir, LOGO_FILENAME)
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.PNG, 95, fos)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun resetToDefaultLogo(context: Context) {
        val customFile = File(context.filesDir, LOGO_FILENAME)
        if (customFile.exists()) customFile.delete()
    }
}
