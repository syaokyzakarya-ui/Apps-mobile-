package com.example.domain

import android.util.Xml
import com.example.data.local.NikRecordEntity
import com.example.data.local.ProjectEntity
import com.example.security.KeystoreManager
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class RawSpreadsheetRow(
    val rowNumber: Int,
    val rawNik: String,
    val nama: String,
    val keterangan: String
)

enum class ExcelRowStatus(val label: String) {
    NEW_VALID("Data Baru"),
    DUPLICATE_IN_DB("Duplikat DB"),
    DUPLICATE_IN_FILE("Duplikat File"),
    INVALID_FORMAT("Format Salah")
}

data class ExcelRowAudit(
    val rowNumber: Int,
    val rawNik: String,
    val normalizedNik: String,
    val nama: String,
    val keterangan: String,
    val status: ExcelRowStatus,
    val reason: String
)

data class ExcelImportPreview(
    val fileName: String,
    val totalRows: Int,
    val validNewCount: Int,
    val duplicateInDbCount: Int,
    val duplicateInFileCount: Int,
    val invalidFormatCount: Int,
    val rows: List<ExcelRowAudit>
) {
    val totalDuplicateCount: Int get() = duplicateInDbCount + duplicateInFileCount
    val totalNeedsReviewCount: Int get() = totalDuplicateCount + invalidFormatCount
    val validRows: List<ExcelRowAudit> get() = rows.filter { it.status == ExcelRowStatus.NEW_VALID }
}

/**
 * Pure-Kotlin XLSX & CSV parser and exporter using Android's built-in Zip and XmlPullParser.
 */
object SpreadsheetEngine {

    fun parseAndInspect(
        inputStream: InputStream,
        fileName: String,
        existingNiksInProject: Set<String>
    ): ExcelImportPreview {
        val bytes = inputStream.readBytes()
        val lowerName = fileName.lowercase(Locale.ROOT)
        val rawRows = when {
            lowerName.endsWith(".xlsx") || isZipSignature(bytes) -> parseXlsx(bytes)
            lowerName.endsWith(".xls") -> throw IllegalArgumentException(
                "Format .xls lama tidak didukung. Simpan ulang sebagai .xlsx atau .csv."
            )
            else -> parseCsv(bytes)
        }
        return inspectRows(fileName, rawRows, existingNiksInProject)
    }

    fun inspectRows(
        fileName: String,
        rawRows: List<RawSpreadsheetRow>,
        existingNiksInProject: Set<String>
    ): ExcelImportPreview {
        val seenInFile = mutableMapOf<String, Int>()
        val audited = mutableListOf<ExcelRowAudit>()
        var validCount = 0
        var dupDbCount = 0
        var dupFileCount = 0
        var invalidCount = 0

        for (row in rawRows) {
            val cleanNik = cleanNikCell(row.rawNik)
            val cleanName = row.nama.trim().ifBlank { "Tanpa Nama" }
            val cleanNote = row.keterangan.trim()

            when (val validation = NikValidator.validateFormat(cleanNik)) {
                is NikValidator.FormatValidation.Invalid -> {
                    invalidCount++
                    audited += ExcelRowAudit(
                        rowNumber = row.rowNumber,
                        rawNik = row.rawNik,
                        normalizedNik = cleanNik,
                        nama = cleanName,
                        keterangan = cleanNote,
                        status = ExcelRowStatus.INVALID_FORMAT,
                        reason = validation.reason
                    )
                }
                is NikValidator.FormatValidation.Valid -> {
                    val nik = validation.nik
                    if (existingNiksInProject.contains(nik)) {
                        dupDbCount++
                        audited += ExcelRowAudit(
                            rowNumber = row.rowNumber,
                            rawNik = row.rawNik,
                            normalizedNik = nik,
                            nama = cleanName,
                            keterangan = cleanNote,
                            status = ExcelRowStatus.DUPLICATE_IN_DB,
                            reason = "NIK sudah tercatat di database proyek aktif."
                        )
                    } else {
                        val firstRow = seenInFile[nik]
                        if (firstRow != null) {
                            dupFileCount++
                            audited += ExcelRowAudit(
                                rowNumber = row.rowNumber,
                                rawNik = row.rawNik,
                                normalizedNik = nik,
                                nama = cleanName,
                                keterangan = cleanNote,
                                status = ExcelRowStatus.DUPLICATE_IN_FILE,
                                reason = "NIK berulang dalam file (pertama di baris $firstRow)."
                            )
                        } else {
                            seenInFile[nik] = row.rowNumber
                            validCount++
                            audited += ExcelRowAudit(
                                rowNumber = row.rowNumber,
                                rawNik = row.rawNik,
                                normalizedNik = nik,
                                nama = cleanName,
                                keterangan = cleanNote,
                                status = ExcelRowStatus.NEW_VALID,
                                reason = "Valid (16 digit), siap disimpan."
                            )
                        }
                    }
                }
            }
        }

        return ExcelImportPreview(
            fileName = fileName,
            totalRows = rawRows.size,
            validNewCount = validCount,
            duplicateInDbCount = dupDbCount,
            duplicateInFileCount = dupFileCount,
            invalidFormatCount = invalidCount,
            rows = audited
        )
    }

    private fun isZipSignature(bytes: ByteArray): Boolean =
        bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

    private fun cleanNikCell(raw: String): String {
        var s = raw.trim()
        // Strip Excel text formula wrapper e.g. ="5201000000000001", =5201000000000001, or '5201000000000001
        if (s.startsWith("=\"") && s.endsWith("\"") && s.length >= 3) {
            s = s.substring(2, s.length - 1).trim()
        } else if (s.startsWith("=") && s.length > 1) {
            s = s.substring(1).trim().removeSurrounding("\"")
        } else if (s.startsWith("'") && s.length > 1) {
            s = s.substring(1).trim()
        }
        return s
    }

    internal fun parseCsv(bytes: ByteArray): List<RawSpreadsheetRow> {
        val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
        val lines = BufferedReader(InputStreamReader(ByteArrayInputStream(text.toByteArray(Charsets.UTF_8))))
            .readLines()
            .filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()

        val delimiter = detectCsvDelimiter(lines.first())
        val parsedLines = lines.map { splitCsvLine(it, delimiter) }
        return mapRowsWithHeaderDetection(parsedLines)
    }

    private fun detectCsvDelimiter(firstLine: String): Char {
        val candidates = listOf(';', ',', '\t')
        return candidates.maxByOrNull { delim -> firstLine.count { it == delim } } ?: ','
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val cells = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                    sb.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (ch == delimiter && !inQuotes) {
                cells += sb.toString()
                sb.clear()
            } else {
                sb.append(ch)
            }
            i++
        }
        cells += sb.toString()
        return cells
    }

    internal fun parseXlsx(bytes: ByteArray): List<RawSpreadsheetRow> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    entries[entry.name] = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
        val sheetBytes = entries["xl/worksheets/sheet1.xml"]
            ?: entries.entries.firstOrNull {
                it.key.startsWith("xl/worksheets/sheet") && it.key.endsWith(".xml")
            }?.value
            ?: throw IllegalArgumentException("Worksheet Excel (.xlsx) tidak ditemukan dalam file.")

        val tableRows = parseWorksheetXml(sheetBytes, sharedStrings)
        return mapRowsWithHeaderDetection(tableRows)
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val strings = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var inSi = false
        var inT = false
        val current = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "si" -> {
                            inSi = true
                            current.clear()
                        }
                        "t" -> if (inSi) inT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inSi && inT) current.append(parser.text ?: "")
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t" -> inT = false
                        "si" -> {
                            strings += current.toString()
                            inSi = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return strings
    }

    private fun parseWorksheetXml(
        xmlBytes: ByteArray,
        sharedStrings: List<String>
    ): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        var currentRow = mutableMapOf<Int, String>()
        var inRow = false
        var currentColIndex = -1
        var currentCellType = ""
        var inValue = false
        var inInlineText = false
        val valueBuilder = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> {
                            inRow = true
                            currentRow = mutableMapOf()
                        }
                        "c" -> if (inRow) {
                            val cellRef = parser.getAttributeValue(null, "r") ?: ""
                            currentColIndex = columnRefToIndex(cellRef).takeIf { it >= 0 }
                                ?: (currentRow.keys.maxOrNull()?.plus(1) ?: 0)
                            currentCellType = parser.getAttributeValue(null, "t") ?: ""
                            valueBuilder.clear()
                        }
                        "v" -> if (inRow && currentColIndex >= 0) {
                            inValue = true
                            valueBuilder.clear()
                        }
                        "t" -> if (inRow && currentColIndex >= 0 && currentCellType == "inlineStr") {
                            inInlineText = true
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inValue || inInlineText) {
                        valueBuilder.append(parser.text ?: "")
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> inValue = false
                        "t" -> inInlineText = false
                        "c" -> if (inRow && currentColIndex >= 0) {
                            val raw = valueBuilder.toString()
                            val resolved = when (currentCellType) {
                                "s" -> {
                                    val idx = raw.trim().toIntOrNull()
                                    if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                                }
                                "inlineStr", "str", "b" -> raw
                                else -> formatNumericCell(raw)
                            }
                            if (resolved.isNotBlank()) {
                                currentRow[currentColIndex] = resolved
                            }
                            currentColIndex = -1
                        }
                        "row" -> if (inRow) {
                            if (currentRow.isNotEmpty()) {
                                val maxCol = currentRow.keys.maxOrNull() ?: 0
                                val rowList = (0..maxCol).map { currentRow[it] ?: "" }
                                if (rowList.any { it.isNotBlank() }) {
                                    rows += rowList
                                }
                            }
                            inRow = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun columnRefToIndex(cellRef: String): Int {
        var col = 0
        var hasLetters = false
        for (ch in cellRef) {
            if (ch in 'A'..'Z' || ch in 'a'..'z') {
                hasLetters = true
                col = col * 26 + (ch.uppercaseChar() - 'A' + 1)
            } else {
                break
            }
        }
        return if (hasLetters) col - 1 else -1
    }

    private fun formatNumericCell(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return try {
            val bd = BigDecimal(trimmed)
            val stripped = bd.stripTrailingZeros()
            if (stripped.scale() <= 0) {
                stripped.toBigInteger().toString()
            } else {
                bd.toPlainString()
            }
        } catch (_: Exception) {
            trimmed
        }
    }

    private fun mapRowsWithHeaderDetection(tableRows: List<List<String>>): List<RawSpreadsheetRow> {
        if (tableRows.isEmpty()) return emptyList()
        val firstRow = tableRows.first()
        val lowerCells = firstRow.map { it.trim().lowercase(Locale.ROOT) }
        val nikHeaderIdx = lowerCells.indexOfFirst { it == "nik" || it.contains("nomor nik") || it.contains("no nik") }
        val nameHeaderIdx = lowerCells.indexOfFirst { it == "nama" || it.contains("nama") }
        val noteHeaderIdx = lowerCells.indexOfFirst {
            it == "keterangan" || it.contains("catatan") || it.contains("ket")
        }

        val hasHeader = nikHeaderIdx >= 0 || nameHeaderIdx >= 0 ||
            lowerCells.firstOrNull()?.contains("nik") == true

        val nikCol = if (nikHeaderIdx >= 0) nikHeaderIdx else 0
        val nameCol = if (nameHeaderIdx >= 0) nameHeaderIdx else 1
        val noteCol = if (noteHeaderIdx >= 0) noteHeaderIdx else 2

        val startIdx = if (hasHeader) 1 else 0
        val result = mutableListOf<RawSpreadsheetRow>()
        for (i in startIdx until tableRows.size) {
            val cells = tableRows[i]
            val nik = cells.getOrElse(nikCol) { "" }
            val nama = cells.getOrElse(nameCol) { "" }
            val ket = cells.getOrElse(noteCol) { "" }
            if (nik.isBlank() && nama.isBlank() && ket.isBlank()) continue
            result += RawSpreadsheetRow(
                rowNumber = i + 1, // 1-based spreadsheet row number
                rawNik = nik,
                nama = nama,
                keterangan = ket
            )
        }
        return result
    }

    fun exportCsv(
        project: ProjectEntity,
        records: List<NikRecordEntity>,
        maskNik: Boolean
    ): ByteArray {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale("id", "ID"))
        val sb = StringBuilder()
        sb.append('\uFEFF') // UTF-8 BOM for clean Excel opening
        sb.appendLine("Proyek,Kode Proyek,NIK,Nama,Keterangan,Petugas,Waktu Pencatatan")
        for (rec in records) {
            val nikOut = if (maskNik) KeystoreManager.maskNik(rec.nik) else rec.nik
            val line = listOf(
                escapeCsv(project.projectName),
                escapeCsv(project.projectCode),
                escapeCsv(nikOut),
                escapeCsv(rec.nama),
                escapeCsv(rec.keterangan),
                escapeCsv(rec.createdBy),
                escapeCsv(dateFormat.format(Date(rec.createdAt)))
            ).joinToString(",")
            sb.appendLine(line)
        }
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun exportXlsx(
        project: ProjectEntity,
        records: List<NikRecordEntity>,
        maskNik: Boolean
    ): ByteArray {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale("id", "ID"))
        val allRows = mutableListOf<List<String>>()
        allRows += listOf("NIK", "Nama", "Keterangan", "Petugas", "Waktu Pencatatan", "Kode Proyek", "Nama Proyek")
        for (rec in records) {
            val nikOut = if (maskNik) KeystoreManager.maskNik(rec.nik) else rec.nik
            allRows += listOf(
                nikOut,
                rec.nama,
                rec.keterangan,
                rec.createdBy,
                dateFormat.format(Date(rec.createdAt)),
                project.projectCode,
                project.projectName
            )
        }
        return buildMinimalXlsx(allRows)
    }

    fun buildSampleTemplateCsv(): ByteArray {
        val sb = StringBuilder()
        sb.append('\uFEFF')
        sb.appendLine("NIK,Nama,Keterangan")
        sb.appendLine("5201000000000001,Data Contoh A,Pendataan Tahap 1")
        sb.appendLine("5201000000000002,Data Contoh B,Pendataan Tahap 1")
        sb.appendLine("5201000000000001,Data Contoh Duplikat,Contoh baris duplikat dalam file")
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    fun buildSampleTemplateXlsx(): ByteArray {
        val rows = listOf(
            listOf("NIK", "Nama", "Keterangan"),
            listOf("5201000000000001", "Data Contoh A", "Pendataan Tahap 1"),
            listOf("5201000000000002", "Data Contoh B", "Pendataan Tahap 1"),
            listOf("5201000000000001", "Data Contoh Duplikat", "Contoh baris duplikat dalam file")
        )
        return buildMinimalXlsx(rows)
    }

    /**
     * Generates a standards-compliant Office Open XML (.xlsx) file with inline string cells
     * so 16-digit NIKs always remain exact text without scientific-notation truncation.
     */
    internal fun buildMinimalXlsx(rows: List<List<String>>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            writeZipEntry(
                zos,
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
            )
            writeZipEntry(
                zos,
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            writeZipEntry(
                zos,
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )
            writeZipEntry(
                zos,
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Data NIK" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""
            )
            writeZipEntry(
                zos,
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><name val="Calibri"/></font>
  </fonts>
  <fills count="2">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
  </fills>
  <borders count="1">
    <border><left/><right/><top/><bottom/><diagonal/></border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="49" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/>
    <xf numFmtId="49" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1" applyNumberFormat="1"/>
  </cellXfs>
</styleSheet>"""
            )

            val sheetXml = StringBuilder()
            sheetXml.append(
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetData>"""
            )
            rows.forEachIndexed { rIdx, rowCells ->
                val rowNum = rIdx + 1
                val styleId = if (rIdx == 0) 1 else 0
                sheetXml.append("<row r=\"$rowNum\">")
                rowCells.forEachIndexed { cIdx, cellVal ->
                    val colLetter = indexToColumnLetter(cIdx)
                    val ref = "$colLetter$rowNum"
                    sheetXml.append("<c r=\"$ref\" s=\"$styleId\" t=\"inlineStr\"><is><t>")
                    sheetXml.append(escapeXml(cellVal))
                    sheetXml.append("</t></is></c>")
                }
                sheetXml.append("</row>")
            }
            sheetXml.append("</sheetData></worksheet>")
            writeZipEntry(zos, "xl/worksheets/sheet1.xml", sheetXml.toString())
        }
        return baos.toByteArray()
    }

    private fun indexToColumnLetter(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun escapeXml(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    private fun writeZipEntry(zos: ZipOutputStream, name: String, content: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }
}
