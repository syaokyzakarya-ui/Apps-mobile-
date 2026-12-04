package com.example.domain

import com.example.data.local.NikRecordEntity

enum class NikStatusColor {
    GREEN,  // NIK 16 digit valid & belum tercatat di proyek aktif
    RED,    // NIK sudah tercatat di proyek aktif (duplikat)
    YELLOW  // Format tidak sesuai atau pemeriksaan database gagal
}

data class NikCheckResult(
    val inputNik: String,
    val normalizedNik: String,
    val color: NikStatusColor,
    val title: String,
    val message: String,
    val existingRecord: NikRecordEntity? = null
)

object NikValidator {

    private val NIK_REGEX = Regex("^\\d{16}$")

    fun normalize(raw: String): String = raw.trim()

    fun validateFormat(raw: String): FormatValidation {
        val trimmed = normalize(raw)
        if (trimmed.isEmpty()) {
            return FormatValidation.Invalid("NIK belum diisi.")
        }
        if (trimmed.any { !it.isDigit() }) {
            return FormatValidation.Invalid("Format tidak sesuai: NIK hanya boleh berisi angka 0–9.")
        }
        if (trimmed.length != 16) {
            return FormatValidation.Invalid(
                "Format tidak sesuai: NIK harus tepat 16 digit (saat ini ${trimmed.length} digit)."
            )
        }
        if (!NIK_REGEX.matches(trimmed)) {
            return FormatValidation.Invalid("Format NIK tidak valid.")
        }
        return FormatValidation.Valid(trimmed)
    }

    sealed class FormatValidation {
        data class Valid(val nik: String) : FormatValidation()
        data class Invalid(val reason: String) : FormatValidation()
    }
}
