package com.example.domain

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.example.data.local.ActivityActionType
import com.example.data.local.ActivityLogEntity
import com.example.data.local.NikDatabase
import com.example.data.local.NikRecordEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectStatus
import com.example.data.local.ProjectWithStats
import com.example.data.local.SettingsEntity
import com.example.security.KeystoreManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

data class BatchImportCommitResult(
    val savedCount: Int,
    val rejectedDuplicateCount: Int,
    val rejectedInvalidCount: Int
)

data class RestoreSummary(
    val projectsRestored: Int,
    val recordsRestored: Int,
    val logsRestored: Int
)

class NikRepository(private val database: NikDatabase) {

    private val projectDao = database.projectDao()
    private val nikDao = database.nikRecordDao()
    private val logDao = database.activityLogDao()
    private val settingsDao = database.settingsDao()

    // Guarantees safe concurrent single/batch inserts alongside DB UNIQUE(project_id, nik)
    private val writeMutex = Mutex()

    fun observeAllProjectsWithStats(): Flow<List<ProjectWithStats>> =
        projectDao.observeAllProjectsWithStats()

    fun observeRecordsByProject(projectId: Long): Flow<List<NikRecordEntity>> =
        nikDao.observeRecordsByProject(projectId)

    fun observeLogsByProject(projectId: Long): Flow<List<ActivityLogEntity>> =
        logDao.observeLogsByProject(projectId)

    fun observeRecentLogs(limit: Int = 200): Flow<List<ActivityLogEntity>> =
        logDao.observeRecentLogs(limit)

    fun observeTotalRecordsCount(): Flow<Int> = nikDao.observeTotalRecordsCount()

    fun observeDistinctNikCount(): Flow<Int> = nikDao.observeDistinctNikCount()

    fun observeSettings(): Flow<SettingsEntity> =
        settingsDao.observeSettings().map { it ?: SettingsEntity() }

    suspend fun ensureInitialized(): SettingsEntity {
        val existing = settingsDao.getSettingsOnce()
        if (existing != null) return existing
        val initial = SettingsEntity()
        settingsDao.upsertSettings(initial)
        return initial
    }

    suspend fun getSettingsOnce(): SettingsEntity =
        settingsDao.getSettingsOnce() ?: SettingsEntity().also { settingsDao.upsertSettings(it) }

    suspend fun createProject(
        name: String,
        description: String,
        responsiblePerson: String,
        actor: String
    ): ProjectEntity = writeMutex.withLock {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Nama proyek tidak boleh kosong." }

        return database.withTransaction {
            val nextNumber = projectDao.getMaxProjectId() + 1L
            val code = String.format("PRJ-%03d", nextNumber)
            val entity = ProjectEntity(
                projectName = cleanName,
                projectCode = code,
                description = description.trim(),
                responsiblePerson = responsiblePerson.trim().ifBlank { actor },
                createdAt = System.currentTimeMillis(),
                status = ProjectStatus.AKTIF.name,
                duplicateAttempts = 0
            )
            val newId = projectDao.insertProject(entity)
            val created = entity.copy(projectId = newId)

            val settings = getSettingsOnce()
            settingsDao.upsertSettings(settings.copy(activeProjectId = newId))

            logDao.insertLog(
                ActivityLogEntity(
                    projectId = newId,
                    projectName = created.projectName,
                    actionType = ActivityActionType.BUAT_PROYEK.name,
                    actor = actor,
                    detail = "Proyek baru $code dibuat & diaktifkan (database kosong)."
                )
            )
            created
        }
    }

    suspend fun activateProject(projectId: Long, actor: String) = writeMutex.withLock {
        val project = projectDao.getProjectById(projectId) ?: return@withLock
        val settings = getSettingsOnce()
        settingsDao.upsertSettings(settings.copy(activeProjectId = projectId))
        logDao.insertLog(
            ActivityLogEntity(
                projectId = project.projectId,
                projectName = project.projectName,
                actionType = ActivityActionType.AKTIFKAN_PROYEK.name,
                actor = actor,
                detail = "Membuka & mengaktifkan proyek ${project.projectCode}."
            )
        )
    }

    suspend fun updateProject(
        projectId: Long,
        name: String,
        description: String,
        responsiblePerson: String,
        actor: String
    ) = writeMutex.withLock {
        val existing = projectDao.getProjectById(projectId) ?: return@withLock
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Nama proyek tidak boleh kosong." }
        val updated = existing.copy(
            projectName = cleanName,
            description = description.trim(),
            responsiblePerson = responsiblePerson.trim()
        )
        projectDao.updateProject(updated)
        logDao.insertLog(
            ActivityLogEntity(
                projectId = projectId,
                projectName = cleanName,
                actionType = ActivityActionType.UBAH_PROYEK.name,
                actor = actor,
                detail = "Memperbarui detail proyek ${existing.projectCode}."
            )
        )
    }

    suspend fun updateProjectStatus(
        projectId: Long,
        status: ProjectStatus,
        actor: String
    ) = writeMutex.withLock {
        val existing = projectDao.getProjectById(projectId) ?: return@withLock
        projectDao.updateProjectStatus(projectId, status.name)
        val action = when (status) {
            ProjectStatus.SELESAI -> ActivityActionType.SELESAI_PROYEK
            ProjectStatus.ARSIP -> ActivityActionType.ARSIP_PROYEK
            ProjectStatus.AKTIF -> ActivityActionType.AKTIFKAN_PROYEK
        }
        logDao.insertLog(
            ActivityLogEntity(
                projectId = projectId,
                projectName = existing.projectName,
                actionType = action.name,
                actor = actor,
                detail = "Status proyek ${existing.projectCode} diubah menjadi ${status.label}."
            )
        )
    }

    suspend fun deleteProject(projectId: Long, actor: String) = writeMutex.withLock {
        database.withTransaction {
            val existing = projectDao.getProjectById(projectId) ?: return@withTransaction
            val count = nikDao.getRecordsByProjectOnce(projectId).size
            projectDao.deleteProjectById(projectId)

            val settings = getSettingsOnce()
            if (settings.activeProjectId == projectId) {
                val remaining = projectDao.getAllProjectsOnce().firstOrNull()
                settingsDao.upsertSettings(settings.copy(activeProjectId = remaining?.projectId))
            }

            logDao.insertLog(
                ActivityLogEntity(
                    projectId = null,
                    projectName = existing.projectName,
                    actionType = ActivityActionType.HAPUS_PROYEK.name,
                    actor = actor,
                    detail = "Proyek ${existing.projectCode} (${existing.projectName}) beserta $count data NIK dihapus."
                )
            )
        }
    }

    /**
     * Checks a single NIK against the active project database (Green / Red / Yellow).
     */
    suspend fun checkNik(projectId: Long?, rawNik: String): NikCheckResult {
        val normalized = NikValidator.normalize(rawNik)
        when (val validation = NikValidator.validateFormat(normalized)) {
            is NikValidator.FormatValidation.Invalid -> {
                return NikCheckResult(
                    inputNik = rawNik,
                    normalizedNik = normalized,
                    color = NikStatusColor.YELLOW,
                    title = "Format Tidak Sesuai",
                    message = validation.reason
                )
            }
            is NikValidator.FormatValidation.Valid -> {
                if (projectId == null) {
                    return NikCheckResult(
                        inputNik = rawNik,
                        normalizedNik = validation.nik,
                        color = NikStatusColor.YELLOW,
                        title = "Belum Ada Proyek Aktif",
                        message = "Pilih atau buat proyek terlebih dahulu sebelum memeriksa database."
                    )
                }
                return try {
                    val existing = nikDao.findByProjectAndNik(projectId, validation.nik)
                    if (existing != null) {
                        NikCheckResult(
                            inputNik = rawNik,
                            normalizedNik = validation.nik,
                            color = NikStatusColor.RED,
                            title = "NIK Sudah Tercatat (Duplikat)",
                            message = "NIK sudah terdaftar atas nama ${existing.nama} pada proyek aktif.",
                            existingRecord = existing
                        )
                    } else {
                        NikCheckResult(
                            inputNik = rawNik,
                            normalizedNik = validation.nik,
                            color = NikStatusColor.GREEN,
                            title = "NIK Belum Tercatat",
                            message = "NIK 16 digit valid dan belum ditemukan di proyek aktif. Siap disimpan."
                        )
                    }
                } catch (e: Exception) {
                    NikCheckResult(
                        inputNik = rawNik,
                        normalizedNik = validation.nik,
                        color = NikStatusColor.YELLOW,
                        title = "Pemeriksaan Database Gagal",
                        message = "Terjadi kendala saat memeriksa database lokal: ${e.message ?: "Error"}"
                    )
                }
            }
        }
    }

    /**
     * Safely inserts a manual NIK record inside a Mutex + DB Transaction + UNIQUE(project_id, nik).
     */
    suspend fun insertManualNik(
        projectId: Long,
        rawNik: String,
        nama: String,
        keterangan: String,
        actor: String
    ): NikCheckResult = writeMutex.withLock {
        val project = projectDao.getProjectById(projectId)
            ?: return@withLock NikCheckResult(
                inputNik = rawNik,
                normalizedNik = NikValidator.normalize(rawNik),
                color = NikStatusColor.YELLOW,
                title = "Proyek Tidak Ditemukan",
                message = "Proyek aktif tidak tersedia di database."
            )

        val cleanActor = actor.trim().ifBlank { "Petugas" }
        val normalized = NikValidator.normalize(rawNik)
        val validation = NikValidator.validateFormat(normalized)
        if (validation is NikValidator.FormatValidation.Invalid) {
            logDao.insertLog(
                ActivityLogEntity(
                    projectId = projectId,
                    projectName = project.projectName,
                    actionType = ActivityActionType.FORMAT_INVALID.name,
                    actor = cleanActor,
                    detail = "Input ditolak (${validation.reason}).",
                    maskedNik = KeystoreManager.maskNik(normalized)
                )
            )
            return@withLock NikCheckResult(
                inputNik = rawNik,
                normalizedNik = normalized,
                color = NikStatusColor.YELLOW,
                title = "Format Tidak Sesuai",
                message = validation.reason
            )
        }

        val validNik = (validation as NikValidator.FormatValidation.Valid).nik
        val cleanName = nama.trim()
        if (cleanName.isEmpty()) {
            return@withLock NikCheckResult(
                inputNik = rawNik,
                normalizedNik = validNik,
                color = NikStatusColor.YELLOW,
                title = "Nama Belum Diisi",
                message = "Masukkan nama pemilik data sebelum menyimpan."
            )
        }

        return@withLock database.withTransaction {
            val existing = nikDao.findByProjectAndNik(projectId, validNik)
            if (existing != null) {
                projectDao.incrementDuplicateAttempts(projectId, 1)
                logDao.insertLog(
                    ActivityLogEntity(
                        projectId = projectId,
                        projectName = project.projectName,
                        actionType = ActivityActionType.DUPLIKAT_DITOLAK.name,
                        actor = cleanActor,
                        detail = "Percobaan input NIK duplikat ditolak (tercatat a.n. ${existing.nama}).",
                        maskedNik = KeystoreManager.maskNik(validNik)
                    )
                )
                return@withTransaction NikCheckResult(
                    inputNik = rawNik,
                    normalizedNik = validNik,
                    color = NikStatusColor.RED,
                    title = "Duplikat Ditolak",
                    message = "NIK sudah tercatat di proyek ${project.projectCode} a.n. ${existing.nama}.",
                    existingRecord = existing
                )
            }

            try {
                val record = NikRecordEntity(
                    projectId = projectId,
                    nik = validNik,
                    nama = cleanName,
                    keterangan = keterangan.trim(),
                    createdAt = System.currentTimeMillis(),
                    createdBy = cleanActor
                )
                val newId = nikDao.insertRecord(record)
                logDao.insertLog(
                    ActivityLogEntity(
                        projectId = projectId,
                        projectName = project.projectName,
                        actionType = ActivityActionType.INPUT_BERHASIL.name,
                        actor = cleanActor,
                        detail = "Menyimpan data baru a.n. $cleanName.",
                        maskedNik = KeystoreManager.maskNik(validNik)
                    )
                )
                NikCheckResult(
                    inputNik = rawNik,
                    normalizedNik = validNik,
                    color = NikStatusColor.GREEN,
                    title = "Data Berhasil Disimpan",
                    message = "NIK valid dan berhasil dicatat ke ${project.projectCode}.",
                    existingRecord = record.copy(id = newId)
                )
            } catch (_: SQLiteConstraintException) {
                projectDao.incrementDuplicateAttempts(projectId, 1)
                val collision = nikDao.findByProjectAndNik(projectId, validNik)
                logDao.insertLog(
                    ActivityLogEntity(
                        projectId = projectId,
                        projectName = project.projectName,
                        actionType = ActivityActionType.DUPLIKAT_DITOLAK.name,
                        actor = cleanActor,
                        detail = "Benturan input bersamaan dicegah oleh indeks unik database.",
                        maskedNik = KeystoreManager.maskNik(validNik)
                    )
                )
                NikCheckResult(
                    inputNik = rawNik,
                    normalizedNik = validNik,
                    color = NikStatusColor.RED,
                    title = "Duplikat Ditolak",
                    message = "NIK sudah tercatat di proyek aktif.",
                    existingRecord = collision
                )
            }
        }
    }

    suspend fun getExistingNiksSet(projectId: Long): Set<String> =
        nikDao.getAllNiksInProject(projectId).toHashSet()

    /**
     * Commits only validated NEW_VALID rows from an inspected Excel/CSV preview.
     * Re-verifies uniqueness inside a DB transaction so concurrent writes never collide.
     */
    suspend fun commitExcelImport(
        projectId: Long,
        preview: ExcelImportPreview,
        actor: String
    ): BatchImportCommitResult = writeMutex.withLock {
        val project = projectDao.getProjectById(projectId)
            ?: throw IllegalStateException("Proyek aktif tidak ditemukan.")
        val cleanActor = actor.trim().ifBlank { "Petugas" }

        return@withLock database.withTransaction {
            val currentDbNiks = nikDao.getAllNiksInProject(projectId).toHashSet()
            val toInsert = mutableListOf<NikRecordEntity>()
            var extraCollisionCount = 0
            val now = System.currentTimeMillis()

            for (row in preview.validRows) {
                if (currentDbNiks.contains(row.normalizedNik)) {
                    extraCollisionCount++
                } else {
                    currentDbNiks.add(row.normalizedNik)
                    toInsert += NikRecordEntity(
                        projectId = projectId,
                        nik = row.normalizedNik,
                        nama = row.nama,
                        keterangan = row.keterangan,
                        createdAt = now,
                        createdBy = cleanActor
                    )
                }
            }

            if (toInsert.isNotEmpty()) {
                nikDao.insertRecords(toInsert)
            }

            val totalRejectedDup = preview.totalDuplicateCount + extraCollisionCount
            if (totalRejectedDup > 0) {
                projectDao.incrementDuplicateAttempts(projectId, totalRejectedDup)
            }

            logDao.insertLog(
                ActivityLogEntity(
                    projectId = projectId,
                    projectName = project.projectName,
                    actionType = ActivityActionType.IMPORT_EXCEL.name,
                    actor = cleanActor,
                    detail = "Import '${preview.fileName}': ${toInsert.size} data baru disimpan, " +
                        "$totalRejectedDup duplikat ditolak, ${preview.invalidFormatCount} format salah."
                )
            )

            BatchImportCommitResult(
                savedCount = toInsert.size,
                rejectedDuplicateCount = totalRejectedDup,
                rejectedInvalidCount = preview.invalidFormatCount
            )
        }
    }

    suspend fun updateNikRecord(
        recordId: Long,
        nama: String,
        keterangan: String,
        actor: String
    ) = writeMutex.withLock {
        val existing = nikDao.getById(recordId) ?: return@withLock
        val project = projectDao.getProjectById(existing.projectId)
        val cleanName = nama.trim().ifBlank { existing.nama }
        nikDao.updateRecord(existing.copy(nama = cleanName, keterangan = keterangan.trim()))
        logDao.insertLog(
            ActivityLogEntity(
                projectId = existing.projectId,
                projectName = project?.projectName ?: "",
                actionType = ActivityActionType.UBAH_DATA.name,
                actor = actor,
                detail = "Memperbarui data a.n. $cleanName.",
                maskedNik = KeystoreManager.maskNik(existing.nik)
            )
        )
    }

    suspend fun deleteNikRecord(recordId: Long, actor: String) = writeMutex.withLock {
        val existing = nikDao.getById(recordId) ?: return@withLock
        val project = projectDao.getProjectById(existing.projectId)
        nikDao.deleteRecordById(recordId)
        logDao.insertLog(
            ActivityLogEntity(
                projectId = existing.projectId,
                projectName = project?.projectName ?: "",
                actionType = ActivityActionType.HAPUS_DATA.name,
                actor = actor,
                detail = "Menghapus data NIK a.n. ${existing.nama}.",
                maskedNik = KeystoreManager.maskNik(existing.nik)
            )
        )
    }

    suspend fun getRecordsForExport(projectId: Long): Pair<ProjectEntity, List<NikRecordEntity>>? {
        val project = projectDao.getProjectById(projectId) ?: return null
        val records = nikDao.getRecordsByProjectOnce(projectId)
        return project to records
    }

    suspend fun logExportEvent(projectId: Long, formatLabel: String, count: Int, actor: String) {
        val project = projectDao.getProjectById(projectId) ?: return
        logDao.insertLog(
            ActivityLogEntity(
                projectId = projectId,
                projectName = project.projectName,
                actionType = ActivityActionType.EXPORT_DATA.name,
                actor = actor,
                detail = "Ekspor $count data NIK ke format $formatLabel."
            )
        )
    }

    suspend fun updateSecuritySettings(
        maskNikInList: Boolean? = null,
        lockOnBackground: Boolean? = null,
        exportMaskedNik: Boolean? = null,
        retentionDays: Int? = null,
        defaultOfficerName: String? = null,
        actor: String = "Petugas"
    ) = writeMutex.withLock {
        val current = getSettingsOnce()
        val updated = current.copy(
            maskNikInList = maskNikInList ?: current.maskNikInList,
            lockOnBackground = lockOnBackground ?: current.lockOnBackground,
            exportMaskedNik = exportMaskedNik ?: current.exportMaskedNik,
            retentionDays = retentionDays ?: current.retentionDays,
            defaultOfficerName = defaultOfficerName?.trim()?.ifBlank { current.defaultOfficerName }
                ?: current.defaultOfficerName
        )
        settingsDao.upsertSettings(updated)
        logDao.insertLog(
            ActivityLogEntity(
                actionType = ActivityActionType.KEAMANAN.name,
                actor = actor,
                detail = "Memperbarui pengaturan keamanan & privasi aplikasi."
            )
        )
    }

    suspend fun setPin(pin: String, actor: String) = writeMutex.withLock {
        val salt = KeystoreManager.generateSaltBase64()
        val hash = KeystoreManager.hashPin(pin, salt)
        val current = getSettingsOnce()
        settingsDao.upsertSettings(
            current.copy(pinEnabled = true, pinHash = hash, pinSalt = salt)
        )
        logDao.insertLog(
            ActivityLogEntity(
                actionType = ActivityActionType.KEAMANAN.name,
                actor = actor,
                detail = "PIN keamanan aplikasi diaktifkan / diperbarui."
            )
        )
    }

    suspend fun disablePin(actor: String) = writeMutex.withLock {
        val current = getSettingsOnce()
        settingsDao.upsertSettings(
            current.copy(pinEnabled = false, pinHash = "", pinSalt = "", lockOnBackground = false)
        )
        logDao.insertLog(
            ActivityLogEntity(
                actionType = ActivityActionType.KEAMANAN.name,
                actor = actor,
                detail = "PIN keamanan aplikasi dinonaktifkan."
            )
        )
    }

    suspend fun verifyPin(pin: String): Boolean {
        val settings = getSettingsOnce()
        return KeystoreManager.verifyPin(pin, settings.pinSalt, settings.pinHash)
    }

    suspend fun runRetentionCleanup(days: Int, actor: String): Int = writeMutex.withLock {
        if (days <= 0) return@withLock 0
        val cutoff = System.currentTimeMillis() - (days.toLong() * 24L * 60L * 60L * 1000L)
        return@withLock database.withTransaction {
            val deletedRecords = nikDao.deleteRecordsOlderThan(cutoff)
            logDao.deleteLogsOlderThan(cutoff)
            logDao.insertLog(
                ActivityLogEntity(
                    actionType = ActivityActionType.KEAMANAN.name,
                    actor = actor,
                    detail = "Pembersihan retensi (> $days hari): $deletedRecords data NIK kedaluwarsa dihapus."
                )
            )
            deletedRecords
        }
    }

    suspend fun createBackupPayloadJson(actor: String): String = writeMutex.withLock {
        val projects = projectDao.getAllProjectsOnce()
        val records = nikDao.getAllRecordsOnce()
        val logs = logDao.getAllLogsOnce()
        val settings = getSettingsOnce()

        val root = JSONObject().apply {
            put("schema_version", 1)
            put("exported_at", System.currentTimeMillis())
            put("active_project_id", settings.activeProjectId ?: JSONObject.NULL)
            put("mask_nik_in_list", settings.maskNikInList)
            put("retention_days", settings.retentionDays)
            put("default_officer_name", settings.defaultOfficerName)
            put("export_masked_nik", settings.exportMaskedNik)

            put("projects", JSONArray().apply {
                projects.forEach { p ->
                    put(JSONObject().apply {
                        put("project_id", p.projectId)
                        put("project_name", p.projectName)
                        put("project_code", p.projectCode)
                        put("description", p.description)
                        put("responsible_person", p.responsiblePerson)
                        put("created_at", p.createdAt)
                        put("status", p.status)
                        put("duplicate_attempts", p.duplicateAttempts)
                    })
                }
            })

            put("nik_records", JSONArray().apply {
                records.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("project_id", r.projectId)
                        put("nik", r.nik)
                        put("nama", r.nama)
                        put("keterangan", r.keterangan)
                        put("created_at", r.createdAt)
                        put("created_by", r.createdBy)
                    })
                }
            })

            put("activity_logs", JSONArray().apply {
                logs.forEach { l ->
                    put(JSONObject().apply {
                        put("project_id", l.projectId ?: JSONObject.NULL)
                        put("project_name", l.projectName)
                        put("action_type", l.actionType)
                        put("actor", l.actor)
                        put("detail", l.detail)
                        put("masked_nik", l.maskedNik ?: JSONObject.NULL)
                        put("timestamp", l.timestamp)
                    })
                }
            })
        }

        val now = System.currentTimeMillis()
        settingsDao.upsertSettings(settings.copy(lastBackupAt = now))
        logDao.insertLog(
            ActivityLogEntity(
                actionType = ActivityActionType.BACKUP.name,
                actor = actor,
                detail = "Membuat backup terenkripsi (${projects.size} proyek, ${records.size} data NIK)."
            )
        )
        root.toString()
    }

    suspend fun restoreFromBackupJson(
        jsonPayload: String,
        actor: String
    ): RestoreSummary = writeMutex.withLock {
        val root = JSONObject(jsonPayload)
        val projectsArr = root.getJSONArray("projects")
        val recordsArr = root.getJSONArray("nik_records")
        val logsArr = root.optJSONArray("activity_logs") ?: JSONArray()

        return@withLock database.withTransaction {
            nikDao.deleteAllRecords()
            projectDao.deleteAllProjects()
            logDao.deleteAllLogs()

            var restoredProjects = 0
            for (i in 0 until projectsArr.length()) {
                val obj = projectsArr.getJSONObject(i)
                val entity = ProjectEntity(
                    projectId = obj.getLong("project_id"),
                    projectName = obj.getString("project_name"),
                    projectCode = obj.getString("project_code"),
                    description = obj.optString("description", ""),
                    responsiblePerson = obj.optString("responsible_person", ""),
                    createdAt = obj.getLong("created_at"),
                    status = obj.optString("status", ProjectStatus.AKTIF.name),
                    duplicateAttempts = obj.optInt("duplicate_attempts", 0)
                )
                projectDao.insertProject(entity)
                restoredProjects++
            }

            val restoredRecordsList = mutableListOf<NikRecordEntity>()
            for (i in 0 until recordsArr.length()) {
                val obj = recordsArr.getJSONObject(i)
                restoredRecordsList += NikRecordEntity(
                    id = obj.getLong("id"),
                    projectId = obj.getLong("project_id"),
                    nik = obj.getString("nik"),
                    nama = obj.getString("nama"),
                    keterangan = obj.optString("keterangan", ""),
                    createdAt = obj.getLong("created_at"),
                    createdBy = obj.optString("created_by", "Petugas")
                )
            }
            if (restoredRecordsList.isNotEmpty()) {
                nikDao.insertRecords(restoredRecordsList)
            }

            val restoredLogsList = mutableListOf<ActivityLogEntity>()
            for (i in 0 until logsArr.length()) {
                val obj = logsArr.getJSONObject(i)
                val pid = if (obj.isNull("project_id")) null else obj.getLong("project_id")
                val masked = if (obj.isNull("masked_nik")) null else obj.getString("masked_nik")
                restoredLogsList += ActivityLogEntity(
                    projectId = pid,
                    projectName = obj.optString("project_name", ""),
                    actionType = obj.getString("action_type"),
                    actor = obj.optString("actor", "Petugas"),
                    detail = obj.getString("detail"),
                    maskedNik = masked,
                    timestamp = obj.getLong("timestamp")
                )
            }
            if (restoredLogsList.isNotEmpty()) {
                logDao.insertLogs(restoredLogsList)
            }

            val currentSettings = getSettingsOnce()
            val savedActiveId = if (root.isNull("active_project_id")) {
                projectDao.getAllProjectsOnce().firstOrNull()?.projectId
            } else {
                root.getLong("active_project_id")
            }
            settingsDao.upsertSettings(
                currentSettings.copy(
                    activeProjectId = savedActiveId,
                    maskNikInList = root.optBoolean("mask_nik_in_list", currentSettings.maskNikInList),
                    retentionDays = root.optInt("retention_days", currentSettings.retentionDays),
                    defaultOfficerName = root.optString(
                        "default_officer_name",
                        currentSettings.defaultOfficerName
                    ),
                    exportMaskedNik = root.optBoolean(
                        "export_masked_nik",
                        currentSettings.exportMaskedNik
                    )
                )
            )

            logDao.insertLog(
                ActivityLogEntity(
                    actionType = ActivityActionType.RESTORE.name,
                    actor = actor,
                    detail = "Restore backup berhasil ($restoredProjects proyek, ${restoredRecordsList.size} data NIK)."
                )
            )

            RestoreSummary(
                projectsRestored = restoredProjects,
                recordsRestored = restoredRecordsList.size,
                logsRestored = restoredLogsList.size
            )
        }
    }
}
