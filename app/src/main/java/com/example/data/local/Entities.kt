package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ProjectStatus(val label: String) {
    AKTIF("Aktif"),
    SELESAI("Selesai"),
    ARSIP("Arsip");

    companion object {
        fun fromString(value: String): ProjectStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: AKTIF
    }
}

@Entity(
    tableName = "projects",
    indices = [Index(value = ["project_code"], unique = true)]
)
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "project_id")
    val projectId: Long = 0L,

    @ColumnInfo(name = "project_name")
    val projectName: String,

    @ColumnInfo(name = "project_code")
    val projectCode: String,

    @ColumnInfo(name = "description")
    val description: String = "",

    @ColumnInfo(name = "responsible_person")
    val responsiblePerson: String = "",

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "status")
    val status: String = ProjectStatus.AKTIF.name,

    @ColumnInfo(name = "duplicate_attempts")
    val duplicateAttempts: Int = 0
) {
    val statusEnum: ProjectStatus
        get() = ProjectStatus.fromString(status)
}

data class ProjectWithStats(
    @Embedded val project: ProjectEntity,
    @ColumnInfo(name = "record_count") val recordCount: Int
)

@Entity(
    tableName = "nik_records",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["project_id"],
            childColumns = ["project_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["project_id", "nik"], unique = true),
        Index(value = ["project_id"]),
        Index(value = ["created_at"])
    ]
)
data class NikRecordEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "project_id")
    val projectId: Long,

    @ColumnInfo(name = "nik")
    val nik: String,

    @ColumnInfo(name = "nama")
    val nama: String,

    @ColumnInfo(name = "keterangan")
    val keterangan: String = "",

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "created_by")
    val createdBy: String = "Petugas"
)

enum class ActivityActionType(val label: String) {
    INPUT_BERHASIL("Input Berhasil"),
    DUPLIKAT_DITOLAK("Duplikat Ditolak"),
    FORMAT_INVALID("Format Tidak Valid"),
    UBAH_DATA("Ubah Data"),
    HAPUS_DATA("Hapus Data"),
    IMPORT_EXCEL("Import File"),
    EXPORT_DATA("Ekspor Data"),
    BUAT_PROYEK("Buat Proyek"),
    UBAH_PROYEK("Ubah Proyek"),
    SELESAI_PROYEK("Proyek Selesai"),
    ARSIP_PROYEK("Arsip Proyek"),
    AKTIFKAN_PROYEK("Aktifkan Proyek"),
    HAPUS_PROYEK("Hapus Proyek"),
    BACKUP("Backup Terenkripsi"),
    RESTORE("Restore Backup"),
    KEAMANAN("Keamanan & Retensi");

    companion object {
        fun fromString(value: String): ActivityActionType =
            entries.firstOrNull { it.name == value } ?: KEAMANAN
    }
}

@Entity(
    tableName = "activity_logs",
    indices = [Index(value = ["project_id"]), Index(value = ["timestamp"])]
)
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,

    @ColumnInfo(name = "project_id")
    val projectId: Long? = null,

    @ColumnInfo(name = "project_name")
    val projectName: String = "",

    @ColumnInfo(name = "action_type")
    val actionType: String,

    @ColumnInfo(name = "actor")
    val actor: String = "Petugas",

    @ColumnInfo(name = "detail")
    val detail: String,

    @ColumnInfo(name = "masked_nik")
    val maskedNik: String? = null,

    @ColumnInfo(name = "timestamp")
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int = 1,

    @ColumnInfo(name = "active_project_id")
    val activeProjectId: Long? = null,

    @ColumnInfo(name = "pin_enabled")
    val pinEnabled: Boolean = false,

    @ColumnInfo(name = "pin_hash")
    val pinHash: String = "",

    @ColumnInfo(name = "pin_salt")
    val pinSalt: String = "",

    @ColumnInfo(name = "mask_nik_in_list")
    val maskNikInList: Boolean = true,

    @ColumnInfo(name = "default_officer_name")
    val defaultOfficerName: String = "Petugas",

    @ColumnInfo(name = "retention_days")
    val retentionDays: Int = 0, // 0 = permanen

    @ColumnInfo(name = "lock_on_background")
    val lockOnBackground: Boolean = false,

    @ColumnInfo(name = "export_masked_nik")
    val exportMaskedNik: Boolean = false,

    @ColumnInfo(name = "last_backup_at")
    val lastBackupAt: Long? = null
)
