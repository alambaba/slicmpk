package com.example.sheets

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.example.model.RecordSource
import com.example.model.UnitMonthlyRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

data class SheetImportPreview(
    val sourceLabel: String,
    val detectedHeaders: List<String>,
    val records: List<UnitMonthlyRecord>,
    val skippedRows: Int
)

object SpreadsheetSyncEngine {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun buildGoogleSheetCsvExportUrl(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.contains("output=csv") || trimmed.contains("format=csv")) return trimmed

        val idRegex = Regex("/spreadsheets/d/([a-zA-Z0-9-_]+)")
        val match = idRegex.find(trimmed)
        val sheetId = match?.groupValues?.getOrNull(1)
            ?: if (trimmed.matches(Regex("^[a-zA-Z0-9-_]{20,}$"))) trimmed else null

        if (sheetId == null) return null

        val gidMatch = Regex("[?#&]gid=([0-9]+)").find(trimmed)
        val gid = gidMatch?.groupValues?.getOrNull(1)
        return if (gid != null) {
            "https://docs.google.com/spreadsheets/d/$sheetId/export?format=csv&gid=$gid"
        } else {
            "https://docs.google.com/spreadsheets/d/$sheetId/export?format=csv"
        }
    }

    suspend fun fetchFromGoogleSheetUrl(
        rawUrlOrId: String,
        defaultYear: Int,
        defaultMonth: Int
    ): Result<SheetImportPreview> = withContext(Dispatchers.IO) {
        try {
            val exportUrl = buildGoogleSheetCsvExportUrl(rawUrlOrId)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Invalid Google Sheet URL or Spreadsheet ID.")
                )
            val request = Request.Builder()
                .url(exportUrl)
                .header("User-Agent", "StateLifeLedger/1.0")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "Google Sheet returned HTTP ${response.code}. Ensure link sharing is set to 'Anyone with the link can view', or export as .xlsx/.csv and import locally."
                        )
                    )
                }
                val contentType = response.header("Content-Type").orEmpty()
                val body = response.body?.string().orEmpty()
                if (contentType.contains("text/html", ignoreCase = true) ||
                    body.trimStart().startsWith("<!DOCTYPE html", ignoreCase = true)
                ) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "This Google Sheet requires sign-in permissions. Set sharing to 'Anyone with the link can view' or download as .xlsx / .csv and import directly."
                        )
                    )
                }
                val rows = parseCsvRows(body)
                Result.success(
                    mapRowsToUnitRecords(
                        rows = rows,
                        defaultYear = defaultYear,
                        defaultMonth = defaultMonth,
                        source = RecordSource.GOOGLE_SHEET,
                        sourceLabel = "Google Sheet Sync"
                    )
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        defaultYear: Int,
        defaultMonth: Int
    ): Result<SheetImportPreview> = withContext(Dispatchers.IO) {
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("Could not read selected file."))

            val isZipXlsx = bytes.size >= 4 &&
                bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

            val rows = if (isZipXlsx) {
                parseXlsxFirstSheet(ByteArrayInputStream(bytes))
            } else {
                parseCsvRows(bytes.toString(Charsets.UTF_8))
            }

            if (rows.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("The selected spreadsheet is empty."))
            }

            Result.success(
                mapRowsToUnitRecords(
                    rows = rows,
                    defaultYear = defaultYear,
                    defaultMonth = defaultMonth,
                    source = RecordSource.EXCEL_IMPORT,
                    sourceLabel = if (isZipXlsx) "Excel (.xlsx) Import" else "CSV / Sheet Export"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun parseCsvRows(rawText: String): List<List<String>> {
        val text = rawText.removePrefix("\uFEFF")
        if (text.isBlank()) return emptyList()
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < text.length && text[i + 1] == '"') {
                            cell.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        cell.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == ',' -> {
                    currentRow.add(cell.toString().trim())
                    cell.clear()
                }
                ch == '\r' -> {
                    // ignore CR, handle LF
                }
                ch == '\n' -> {
                    currentRow.add(cell.toString().trim())
                    cell.clear()
                    if (currentRow.any { it.isNotEmpty() }) {
                        rows.add(currentRow)
                    }
                    currentRow = mutableListOf()
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(cell.toString().trim())
            if (currentRow.any { it.isNotEmpty() }) {
                rows.add(currentRow)
            }
        }
        return rows
    }

    fun parseXlsxFirstSheet(input: InputStream): List<List<String>> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStringsXml(it) } ?: emptyList()
        val sheetBytes = entries["xl/worksheets/sheet1.xml"]
            ?: entries.entries.firstOrNull { it.key.startsWith("xl/worksheets/sheet") && it.key.endsWith(".xml") }?.value
            ?: return emptyList()

        return parseWorksheetXml(sheetBytes, sharedStrings)
    }

    private fun parseSharedStringsXml(bytes: ByteArray): List<String> {
        val strings = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var inSi = false
        var inText = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "si" -> {
                        inSi = true
                        current.clear()
                    }
                    "t" -> if (inSi) inText = true
                }
                XmlPullParser.TEXT -> if (inSi && inText) current.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "t" -> inText = false
                    "si" -> {
                        inSi = false
                        strings.add(current.toString())
                    }
                }
            }
            event = parser.next()
        }
        return strings
    }

    private fun parseWorksheetXml(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")

        var currentRow = mutableMapOf<Int, String>()
        var currentColIndex = -1
        var currentCellType = ""
        var inValue = false
        var inInlineString = false
        val textBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> currentRow = mutableMapOf()
                    "c" -> {
                        val ref = parser.getAttributeValue(null, "r")
                        currentColIndex = if (ref != null) columnIndexFromCellRef(ref) else (currentRow.keys.maxOrNull() ?: -1) + 1
                        currentCellType = parser.getAttributeValue(null, "t").orEmpty()
                        textBuf.clear()
                    }
                    "v" -> {
                        inValue = true
                        textBuf.clear()
                    }
                    "is" -> {
                        inInlineString = true
                        textBuf.clear()
                    }
                }
                XmlPullParser.TEXT -> if (inValue || inInlineString) textBuf.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v" -> {
                        inValue = false
                        val raw = textBuf.toString().trim()
                        val resolved = if (currentCellType == "s") {
                            val idx = raw.toIntOrNull()
                            if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else raw
                        } else {
                            raw
                        }
                        if (currentColIndex >= 0) currentRow[currentColIndex] = resolved
                    }
                    "is" -> {
                        inInlineString = false
                        if (currentColIndex >= 0) currentRow[currentColIndex] = textBuf.toString().trim()
                    }
                    "row" -> {
                        if (currentRow.isNotEmpty()) {
                            val maxCol = currentRow.keys.maxOrNull() ?: 0
                            val dense = (0..maxCol).map { currentRow[it].orEmpty() }
                            if (dense.any { it.isNotBlank() }) rows.add(dense)
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnIndexFromCellRef(ref: String): Int {
        var col = 0
        for (ch in ref) {
            if (ch in 'A'..'Z') {
                col = col * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                col = col * 26 + (ch - 'a' + 1)
            } else {
                break
            }
        }
        return (col - 1).coerceAtLeast(0)
    }

    fun mapRowsToUnitRecords(
        rows: List<List<String>>,
        defaultYear: Int,
        defaultMonth: Int,
        source: RecordSource,
        sourceLabel: String
    ): SheetImportPreview {
        if (rows.isEmpty()) {
            return SheetImportPreview(sourceLabel, emptyList(), emptyList(), 0)
        }
        val headers = rows.first()
        val normalized = headers.map { it.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "") }

        fun findCol(vararg candidates: String): Int {
            for (cand in candidates) {
                val idx = normalized.indexOfFirst { it == cand || it.contains(cand) }
                if (idx >= 0) return idx
            }
            return -1
        }

        val unitIdx = findCol("unitcode", "unitno", "unit", "suite", "shop", "office")
        val floorIdx = findCol("floor", "level", "wing")
        val tenantIdx = findCol("tenantname", "tenant", "occupant", "party", "company")
        val contactIdx = findCol("contact", "phone", "mobile")
        val leaseIdx = findCol("leaseref", "lease", "contract")
        val yearIdx = findCol("year", "fiscalyear")
        val monthIdx = findCol("month", "period")
        val rentBilledIdx = findCol("rentbilled", "monthlyrent", "rentdue", "rent")
        val rentPaidIdx = findCol("rentcollected", "rentpaid", "rentreceived")
        val utilBilledIdx = findCol("utilitybilled", "utilitiesbilled", "utilitydue", "utility", "utilities")
        val utilRecIdx = findCol("utilityrecovered", "utilitypaid", "utilitycollected", "utilitiesrecovered")
        val otherBilledIdx = findCol("otherincomebilled", "otherbilled", "otherincome", "miscincome")
        val otherPaidIdx = findCol("otherincomecollected", "othercollected", "otherpaid")
        val arrearsIdx = findCol("openingarrears", "arrears", "openingbalance", "previousdues")
        val notesIdx = findCol("notes", "remarks", "comment")

        val records = mutableListOf<UnitMonthlyRecord>()
        var skipped = 0

        for (rIdx in 1 until rows.size) {
            val row = rows[rIdx]
            fun cell(idx: Int): String = if (idx in row.indices) row[idx].trim() else ""
            fun money(idx: Int): Double = cell(idx)
                .replace(Regex("[^0-9.-]"), "")
                .toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

            val unitCode = cell(unitIdx)
            val tenantName = cell(tenantIdx)
            if (unitCode.isEmpty() && tenantName.isEmpty()) {
                skipped++
                continue
            }

            val parsedYear = cell(yearIdx).toIntOrNull()?.takeIf { it in 2000..2100 } ?: defaultYear
            val parsedMonth = parseMonthCell(cell(monthIdx)) ?: defaultMonth

            val rBilled = money(rentBilledIdx)
            val rCollected = if (rentPaidIdx >= 0) money(rentPaidIdx) else rBilled
            val uBilled = money(utilBilledIdx)
            val uRecovered = if (utilRecIdx >= 0) money(utilRecIdx) else uBilled
            val oBilled = money(otherBilledIdx)
            val oCollected = if (otherPaidIdx >= 0) money(otherPaidIdx) else oBilled

            records.add(
                UnitMonthlyRecord(
                    unitCode = unitCode.ifEmpty { "UNIT-$rIdx" },
                    floor = cell(floorIdx),
                    tenantName = tenantName.ifEmpty { "Unit $unitCode Tenant" },
                    tenantContact = cell(contactIdx),
                    leaseRef = cell(leaseIdx),
                    year = parsedYear,
                    month = parsedMonth,
                    rentBilled = rBilled,
                    rentCollected = rCollected,
                    utilityBilled = uBilled,
                    utilityRecovered = uRecovered,
                    otherIncomeBilled = oBilled,
                    otherIncomeCollected = oCollected,
                    openingArrears = money(arrearsIdx),
                    notes = cell(notesIdx),
                    source = source.name
                )
            )
        }

        return SheetImportPreview(
            sourceLabel = sourceLabel,
            detectedHeaders = headers,
            records = records,
            skippedRows = skipped
        )
    }

    private fun parseMonthCell(raw: String): Int? {
        val cleaned = raw.trim().lowercase(Locale.US)
        if (cleaned.isEmpty()) return null
        cleaned.toIntOrNull()?.let { if (it in 1..12) return it }
        return when {
            cleaned.startsWith("jan") -> 1
            cleaned.startsWith("feb") -> 2
            cleaned.startsWith("mar") -> 3
            cleaned.startsWith("apr") -> 4
            cleaned.startsWith("may") -> 5
            cleaned.startsWith("jun") -> 6
            cleaned.startsWith("jul") -> 7
            cleaned.startsWith("aug") -> 8
            cleaned.startsWith("sep") -> 9
            cleaned.startsWith("oct") -> 10
            cleaned.startsWith("nov") -> 11
            cleaned.startsWith("dec") -> 12
            else -> null
        }
    }

    fun generateSampleCsvTemplate(year: Int, month: Int): String {
        return buildString {
            appendLine("Unit Code,Floor,Tenant Name,Contact,Lease Ref,Year,Month,Rent Billed,Rent Collected,Utility Billed,Utility Recovered,Other Income Billed,Other Income Collected,Opening Arrears,Notes")
            appendLine("G-01,Ground,National Commercial Bank,+92-300-8210440,SLB-G01,$year,$month,320000,320000,68000,68000,25000,25000,0,ATM & signage fee")
            appendLine("101,1st Floor,A.K. Chartered Accountants,+92-333-4119082,SLB-101,$year,$month,145000,145000,29000,29000,8000,8000,0,Parking included")
            appendLine("102,1st Floor,Crescent Logistics Corp,+92-345-5521900,SLB-102,$year,$month,160000,110000,34000,20000,12000,0,35000,Partial utility & rent paid")
        }
    }
}
