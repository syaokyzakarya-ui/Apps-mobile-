package com.example

import com.example.data.local.NikRecordEntity
import com.example.data.local.ProjectEntity
import com.example.domain.ExcelRowStatus
import com.example.domain.NikValidator
import com.example.domain.RawSpreadsheetRow
import com.example.domain.SpreadsheetEngine
import com.example.security.EncryptedBackupCrypto
import com.example.security.KeystoreManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class NikCoreUnitTest {

    @Test
    fun `nik validator accepts 16 digits and rejects invalid formats`() {
        val valid = NikValidator.validateFormat(" 5201000000000001 ")
        assertTrue(valid is NikValidator.FormatValidation.Valid)
        assertEquals("5201000000000001", (valid as NikValidator.FormatValidation.Valid).nik)

        val tooShort = NikValidator.validateFormat("52010000")
        assertTrue(tooShort is NikValidator.FormatValidation.Invalid)

        val nonNumeric = NikValidator.validateFormat("520100000000000A")
        assertTrue(nonNumeric is NikValidator.FormatValidation.Invalid)

        val empty = NikValidator.validateFormat("   ")
        assertTrue(empty is NikValidator.FormatValidation.Invalid)
    }

    @Test
    fun `spreadsheet inspection separates new rows, db duplicates, file duplicates, and invalid formats`() {
        val existingInProject = setOf("5201000000000001")
        val rawRows = listOf(
            RawSpreadsheetRow(2, "5201000000000001", "Duplikat DB", "Ket 1"),
            RawSpreadsheetRow(3, "5201000000000002", "Data Baru", "Ket 2"),
            RawSpreadsheetRow(4, "5201000000000002", "Duplikat File", "Ket 3"),
            RawSpreadsheetRow(5, "12345", "Format Salah", "Ket 4")
        )

        val preview = SpreadsheetEngine.inspectRows("pendataan.xlsx", rawRows, existingInProject)
        assertEquals(4, preview.totalRows)
        assertEquals(1, preview.validNewCount)
        assertEquals(1, preview.duplicateInDbCount)
        assertEquals(1, preview.duplicateInFileCount)
        assertEquals(1, preview.invalidFormatCount)
        assertEquals(2, preview.totalDuplicateCount)

        assertEquals(ExcelRowStatus.DUPLICATE_IN_DB, preview.rows[0].status)
        assertEquals(ExcelRowStatus.NEW_VALID, preview.rows[1].status)
        assertEquals(ExcelRowStatus.DUPLICATE_IN_FILE, preview.rows[2].status)
        assertEquals(ExcelRowStatus.INVALID_FORMAT, preview.rows[3].status)
    }

    @Test
    fun `csv parser handles semicolon delimiter, BOM, and excel formula text`() {
        val csv = "\uFEFFNIK;Nama;Keterangan\n=\"5201000000000001\";\"Budi, S.Kom\";Pendataan\n5201000000000002;Sari;Tahap 1"
        val preview = SpreadsheetEngine.parseAndInspect(
            inputStream = ByteArrayInputStream(csv.toByteArray(Charsets.UTF_8)),
            fileName = "data.csv",
            existingNiksInProject = emptySet()
        )
        assertEquals(2, preview.totalRows)
        assertEquals(2, preview.validNewCount)
        assertEquals("5201000000000001", preview.rows[0].normalizedNik)
        assertEquals("Budi, S.Kom", preview.rows[0].nama)
    }

    @Test
    fun `xlsx export builds valid zip archive containing worksheet and full 16-digit NIK`() {
        val project = ProjectEntity(projectId = 1, projectName = "Desa A", projectCode = "PRJ-001")
        val records = listOf(
            NikRecordEntity(id = 1, projectId = 1, nik = "5201000000000077", nama = "Warga Dummy", keterangan = "RT 01")
        )
        val xlsxBytes = SpreadsheetEngine.exportXlsx(project, records, maskNik = false)
        var sheetXml = ""
        ZipInputStream(ByteArrayInputStream(xlsxBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "xl/worksheets/sheet1.xml") {
                    sheetXml = zis.readBytes().toString(Charsets.UTF_8)
                }
                entry = zis.nextEntry
            }
        }
        assertTrue(sheetXml.contains("5201000000000077"))
        assertTrue(sheetXml.contains("Warga Dummy"))
    }

    @Test
    fun `encrypted backup round-trip succeeds with right password and fails with wrong password`() {
        val payload = "{\"projects\":[{\"project_id\":1,\"project_name\":\"Desa A\"}]}"
        val encrypted = EncryptedBackupCrypto.encryptBackup(payload, "SandiKuat2026")

        val wrong = EncryptedBackupCrypto.decryptBackup(encrypted, "SandiSalah")
        assertTrue(wrong is EncryptedBackupCrypto.DecryptResult.Error)

        val right = EncryptedBackupCrypto.decryptBackup(encrypted, "SandiKuat2026")
        assertTrue(right is EncryptedBackupCrypto.DecryptResult.Success)
        assertEquals(payload, (right as EncryptedBackupCrypto.DecryptResult.Success).jsonPayload)
    }

    @Test
    fun `pin hashing verifies valid pin and masks NIK properly`() {
        val salt = KeystoreManager.generateSaltBase64()
        val hash = KeystoreManager.hashPin("2580", salt)
        assertTrue(KeystoreManager.verifyPin("2580", salt, hash))
        assertFalse(KeystoreManager.verifyPin("0000", salt, hash))

        assertEquals("5201••••••••0001", KeystoreManager.maskNik("5201000000000001"))
    }
}
