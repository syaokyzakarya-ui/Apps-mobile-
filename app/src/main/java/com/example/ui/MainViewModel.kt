package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ActivityLogEntity
import com.example.data.local.NikDatabase
import com.example.data.local.NikRecordEntity
import com.example.data.local.ProjectStatus
import com.example.data.local.ProjectWithStats
import com.example.data.local.SettingsEntity
import com.example.domain.ExcelImportPreview
import com.example.domain.NikCheckResult
import com.example.domain.NikRepository
import com.example.domain.NikStatusColor
import com.example.domain.SpreadsheetEngine
import com.example.security.EncryptedBackupCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MainUiState(
    val isInitialized: Boolean = false,
    val isLocked: Boolean = false,
    val pinError: String? = null,
    val isDatabaseEncrypted: Boolean = false,
    val projects: List<ProjectWithStats> = emptyList(),
    val activeProject: ProjectWithStats? = null,
    val activeRecords: List<NikRecordEntity> = emptyList(),
    val activeProjectLogs: List<ActivityLogEntity> = emptyList(),
    val recentLogs: List<ActivityLogEntity> = emptyList(),
    val totalRecordsAllProjects: Int = 0,
    val distinctNiksAllProjects: Int = 0,
    val totalDuplicateAttemptsAllProjects: Int = 0,
    val settings: SettingsEntity = SettingsEntity(),
    val quickCheckResult: NikCheckResult? = null,
    val manualInputResult: NikCheckResult? = null,
    val manualLiveCheck: NikCheckResult? = null,
    val excelPreview: ExcelImportPreview? = null,
    val isBusy: Boolean = false,
    val snackbarMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    application: Application,
    private val repository: NikRepository
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application,
        NikRepository(NikDatabase.getInstance(application))
    )

    private val isInitializedFlow = MutableStateFlow(false)
    private val isLockedFlow = MutableStateFlow(false)
    private val pinErrorFlow = MutableStateFlow<String?>(null)
    private val quickCheckFlow = MutableStateFlow<NikCheckResult?>(null)
    private val manualResultFlow = MutableStateFlow<NikCheckResult?>(null)
    private val manualLiveCheckFlow = MutableStateFlow<NikCheckResult?>(null)
    private val excelPreviewFlow = MutableStateFlow<ExcelImportPreview?>(null)
    private val isBusyFlow = MutableStateFlow(false)
    private val snackbarFlow = MutableStateFlow<String?>(null)

    private val settingsFlow = repository.observeSettings()
        .stateIn(viewModelScope, SharingStarted.Eagerly, SettingsEntity())

    private val projectsFlow = repository.observeAllProjectsWithStats()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val activeProjectFlow: StateFlow<ProjectWithStats?> =
        combine(projectsFlow, settingsFlow) { projects, settings ->
            projects.firstOrNull { it.project.projectId == settings.activeProjectId }
                ?: projects.firstOrNull { it.project.statusEnum == ProjectStatus.AKTIF }
                ?: projects.firstOrNull()
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val activeRecordsFlow = activeProjectFlow
        .map { it?.project?.projectId }
        .distinctUntilChanged()
        .flatMapLatest { pid ->
            if (pid == null) flowOf(emptyList()) else repository.observeRecordsByProject(pid)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val activeProjectLogsFlow = activeProjectFlow
        .map { it?.project?.projectId }
        .distinctUntilChanged()
        .flatMapLatest { pid ->
            if (pid == null) flowOf(emptyList()) else repository.observeLogsByProject(pid)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val recentLogsFlow = repository.observeRecentLogs(200)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val totalRecordsFlow = repository.observeTotalRecordsCount()
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private val distinctNiksFlow = repository.observeDistinctNikCount()
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private data class CoreBundle(
        val initialized: Boolean,
        val locked: Boolean,
        val pinError: String?,
        val projects: List<ProjectWithStats>,
        val activeProject: ProjectWithStats?,
        val activeRecords: List<NikRecordEntity>,
        val activeLogs: List<ActivityLogEntity>,
        val recentLogs: List<ActivityLogEntity>,
        val totalRecords: Int,
        val distinctNiks: Int,
        val settings: SettingsEntity
    )

    private val coreBundleFlow = combine(
        isInitializedFlow,
        isLockedFlow,
        pinErrorFlow,
        projectsFlow,
        activeProjectFlow,
        activeRecordsFlow,
        activeProjectLogsFlow,
        recentLogsFlow,
        totalRecordsFlow,
        distinctNiksFlow,
        settingsFlow
    ) { arr ->
        @Suppress("UNCHECKED_CAST")
        CoreBundle(
            initialized = arr[0] as Boolean,
            locked = arr[1] as Boolean,
            pinError = arr[2] as String?,
            projects = arr[3] as List<ProjectWithStats>,
            activeProject = arr[4] as ProjectWithStats?,
            activeRecords = arr[5] as List<NikRecordEntity>,
            activeLogs = arr[6] as List<ActivityLogEntity>,
            recentLogs = arr[7] as List<ActivityLogEntity>,
            totalRecords = arr[8] as Int,
            distinctNiks = arr[9] as Int,
            settings = arr[10] as SettingsEntity
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        coreBundleFlow,
        quickCheckFlow,
        manualResultFlow,
        manualLiveCheckFlow,
        excelPreviewFlow,
        isBusyFlow,
        snackbarFlow
    ) { arr ->
        val core = arr[0] as CoreBundle
        val quickCheck = arr[1] as NikCheckResult?
        val manualRes = arr[2] as NikCheckResult?
        val liveCheck = arr[3] as NikCheckResult?
        val preview = arr[4] as ExcelImportPreview?
        val busy = arr[5] as Boolean
        val snack = arr[6] as String?

        MainUiState(
            isInitialized = core.initialized,
            isLocked = core.locked,
            pinError = core.pinError,
            isDatabaseEncrypted = NikDatabase.isEncryptionActive,
            projects = core.projects,
            activeProject = core.activeProject,
            activeRecords = core.activeRecords,
            activeProjectLogs = core.activeLogs,
            recentLogs = core.recentLogs,
            totalRecordsAllProjects = core.totalRecords,
            distinctNiksAllProjects = core.distinctNiks,
            totalDuplicateAttemptsAllProjects = core.projects.sumOf { it.project.duplicateAttempts },
            settings = core.settings,
            quickCheckResult = quickCheck,
            manualInputResult = manualRes,
            manualLiveCheck = liveCheck,
            excelPreview = preview,
            isBusy = busy,
            snackbarMessage = snack
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MainUiState())

    init {
        viewModelScope.launch {
            val settings = repository.ensureInitialized()
            isLockedFlow.value = settings.pinEnabled && settings.pinHash.isNotBlank()
            isInitializedFlow.value = true
        }
    }

    fun consumeSnackbar() {
        snackbarFlow.value = null
    }

    fun onAppBackgrounded() {
        val currentSettings = settingsFlow.value
        if (currentSettings.pinEnabled && currentSettings.lockOnBackground) {
            isLockedFlow.value = true
            pinErrorFlow.value = null
        }
    }

    fun unlockWithPin(pin: String) {
        viewModelScope.launch {
            val valid = repository.verifyPin(pin)
            if (valid) {
                isLockedFlow.value = false
                pinErrorFlow.value = null
            } else {
                pinErrorFlow.value = "PIN salah. Silakan coba lagi."
            }
        }
    }

    fun lockNow() {
        if (settingsFlow.value.pinEnabled) {
            isLockedFlow.value = true
            pinErrorFlow.value = null
        }
    }

    fun createProject(name: String, description: String, responsiblePerson: String) {
        viewModelScope.launch {
            try {
                val created = repository.createProject(
                    name = name,
                    description = description,
                    responsiblePerson = responsiblePerson,
                    actor = settingsFlow.value.defaultOfficerName
                )
                manualLiveCheckFlow.value = null
                manualResultFlow.value = null
                quickCheckFlow.value = null
                excelPreviewFlow.value = null
                snackbarFlow.value = "Proyek ${created.projectCode} (${created.projectName}) dibuat & diaktifkan."
            } catch (e: Exception) {
                snackbarFlow.value = e.message ?: "Gagal membuat proyek."
            }
        }
    }

    fun activateProject(projectId: Long) {
        viewModelScope.launch {
            repository.activateProject(projectId, settingsFlow.value.defaultOfficerName)
            manualLiveCheckFlow.value = null
            manualResultFlow.value = null
            quickCheckFlow.value = null
            excelPreviewFlow.value = null
            snackbarFlow.value = "Proyek aktif berhasil diganti."
        }
    }

    fun updateProject(projectId: Long, name: String, description: String, responsiblePerson: String) {
        viewModelScope.launch {
            try {
                repository.updateProject(
                    projectId = projectId,
                    name = name,
                    description = description,
                    responsiblePerson = responsiblePerson,
                    actor = settingsFlow.value.defaultOfficerName
                )
                snackbarFlow.value = "Detail proyek diperbarui."
            } catch (e: Exception) {
                snackbarFlow.value = e.message ?: "Gagal memperbarui proyek."
            }
        }
    }

    fun updateProjectStatus(projectId: Long, status: ProjectStatus) {
        viewModelScope.launch {
            repository.updateProjectStatus(projectId, status, settingsFlow.value.defaultOfficerName)
            snackbarFlow.value = "Status proyek diubah ke ${status.label}."
        }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            repository.deleteProject(projectId, settingsFlow.value.defaultOfficerName)
            excelPreviewFlow.value = null
            quickCheckFlow.value = null
            manualResultFlow.value = null
            snackbarFlow.value = "Proyek dan seluruh datanya telah dihapus."
        }
    }

    fun runQuickCheck(rawNik: String) {
        viewModelScope.launch {
            val activeId = activeProjectFlow.value?.project?.projectId
            quickCheckFlow.value = repository.checkNik(activeId, rawNik)
        }
    }

    fun clearQuickCheck() {
        quickCheckFlow.value = null
    }

    fun updateManualLiveCheck(rawNik: String) {
        if (rawNik.isBlank()) {
            manualLiveCheckFlow.value = null
            return
        }
        viewModelScope.launch {
            val activeId = activeProjectFlow.value?.project?.projectId
            manualLiveCheckFlow.value = repository.checkNik(activeId, rawNik)
        }
    }

    fun submitManualNik(rawNik: String, nama: String, keterangan: String, officer: String, onSavedClear: () -> Unit) {
        val activeId = activeProjectFlow.value?.project?.projectId
        if (activeId == null) {
            snackbarFlow.value = "Buat atau pilih proyek aktif terlebih dahulu."
            return
        }
        viewModelScope.launch {
            val result = repository.insertManualNik(
                projectId = activeId,
                rawNik = rawNik,
                nama = nama,
                keterangan = keterangan,
                actor = officer.ifBlank { settingsFlow.value.defaultOfficerName }
            )
            manualResultFlow.value = result
            if (result.color == NikStatusColor.GREEN) {
                manualLiveCheckFlow.value = null
                onSavedClear()
                snackbarFlow.value = "Data NIK berhasil disimpan."
            } else {
                snackbarFlow.value = result.title
            }
        }
    }

    fun inspectSpreadsheetUri(context: Context, uri: Uri) {
        val activeId = activeProjectFlow.value?.project?.projectId
        if (activeId == null) {
            snackbarFlow.value = "Pilih atau buat proyek aktif sebelum mengimpor file."
            return
        }
        viewModelScope.launch {
            isBusyFlow.value = true
            try {
                val fileName = resolveFileName(context, uri)
                val existingNiks = repository.getExistingNiksSet(activeId)
                val preview = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        SpreadsheetEngine.parseAndInspect(stream, fileName, existingNiks)
                    } ?: throw IllegalStateException("Tidak dapat membuka file yang dipilih.")
                }
                excelPreviewFlow.value = preview
                if (preview.totalRows == 0) {
                    snackbarFlow.value = "File tidak berisi baris data."
                }
            } catch (e: Exception) {
                snackbarFlow.value = "Gagal membaca file: ${e.message ?: "Format tidak didukung"}"
            } finally {
                isBusyFlow.value = false
            }
        }
    }

    fun commitExcelPreview() {
        val activeId = activeProjectFlow.value?.project?.projectId ?: return
        val preview = excelPreviewFlow.value ?: return
        if (preview.validNewCount == 0) {
            snackbarFlow.value = "Tidak ada data baru valid untuk disimpan."
            return
        }
        viewModelScope.launch {
            isBusyFlow.value = true
            try {
                val res = repository.commitExcelImport(
                    projectId = activeId,
                    preview = preview,
                    actor = settingsFlow.value.defaultOfficerName
                )
                excelPreviewFlow.value = null
                snackbarFlow.value =
                    "Import selesai: ${res.savedCount} disimpan, ${res.rejectedDuplicateCount} duplikat ditolak."
            } catch (e: Exception) {
                snackbarFlow.value = "Gagal menyimpan import: ${e.message}"
            } finally {
                isBusyFlow.value = false
            }
        }
    }

    fun clearExcelPreview() {
        excelPreviewFlow.value = null
    }

    fun updateNikRecord(recordId: Long, nama: String, keterangan: String) {
        viewModelScope.launch {
            repository.updateNikRecord(recordId, nama, keterangan, settingsFlow.value.defaultOfficerName)
            snackbarFlow.value = "Catatan NIK diperbarui."
        }
    }

    fun deleteNikRecord(recordId: Long) {
        viewModelScope.launch {
            repository.deleteNikRecord(recordId, settingsFlow.value.defaultOfficerName)
            snackbarFlow.value = "Catatan NIK dihapus."
        }
    }

    fun exportActiveProjectToUri(context: Context, uri: Uri, asXlsx: Boolean) {
        val activeId = activeProjectFlow.value?.project?.projectId
        if (activeId == null) {
            snackbarFlow.value = "Belum ada proyek aktif untuk diekspor."
            return
        }
        viewModelScope.launch {
            isBusyFlow.value = true
            try {
                val pair = repository.getRecordsForExport(activeId)
                    ?: throw IllegalStateException("Proyek tidak ditemukan.")
                val (project, records) = pair
                val mask = settingsFlow.value.exportMaskedNik
                val bytes = withContext(Dispatchers.IO) {
                    if (asXlsx) SpreadsheetEngine.exportXlsx(project, records, mask)
                    else SpreadsheetEngine.exportCsv(project, records, mask)
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } ?: throw IllegalStateException("Gagal menulis file ekspor.")
                }
                val label = if (asXlsx) "Excel (.xlsx)" else "CSV (.csv)"
                repository.logExportEvent(activeId, label, records.size, settingsFlow.value.defaultOfficerName)
                snackbarFlow.value = "Berhasil mengekspor ${records.size} data ke $label."
            } catch (e: Exception) {
                snackbarFlow.value = "Ekspor gagal: ${e.message}"
            } finally {
                isBusyFlow.value = false
            }
        }
    }

    fun writeSampleTemplateToUri(context: Context, uri: Uri, asXlsx: Boolean) {
        viewModelScope.launch {
            isBusyFlow.value = true
            try {
                val bytes = withContext(Dispatchers.IO) {
                    if (asXlsx) SpreadsheetEngine.buildSampleTemplateXlsx()
                    else SpreadsheetEngine.buildSampleTemplateCsv()
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } ?: throw IllegalStateException("Gagal menyimpan template.")
                }
                snackbarFlow.value = "Template contoh berhasil disimpan."
            } catch (e: Exception) {
                snackbarFlow.value = "Gagal menyimpan template: ${e.message}"
            } finally {
                isBusyFlow.value = false
            }
        }
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            repository.setPin(pin, settingsFlow.value.defaultOfficerName)
            snackbarFlow.value = "PIN keamanan berhasil disimpan."
        }
    }

    fun disablePin() {
        viewModelScope.launch {
            repository.disablePin(settingsFlow.value.defaultOfficerName)
            snackbarFlow.value = "PIN keamanan dinonaktifkan."
        }
    }

    fun updateSecuritySettings(
        maskNikInList: Boolean? = null,
        lockOnBackground: Boolean? = null,
        exportMaskedNik: Boolean? = null,
        retentionDays: Int? = null,
        defaultOfficerName: String? = null
    ) {
        viewModelScope.launch {
            repository.updateSecuritySettings(
                maskNikInList = maskNikInList,
                lockOnBackground = lockOnBackground,
                exportMaskedNik = exportMaskedNik,
                retentionDays = retentionDays,
                defaultOfficerName = defaultOfficerName,
                actor = settingsFlow.value.defaultOfficerName
            )
            snackbarFlow.value = "Pengaturan disimpan."
        }
    }

    fun runRetentionCleanup(days: Int) {
        viewModelScope.launch {
            val deleted = repository.runRetentionCleanup(days, settingsFlow.value.defaultOfficerName)
            snackbarFlow.value = "Pembersihan retensi selesai: $deleted data lama dihapus."
        }
    }

    fun exportEncryptedBackupToUri(context: Context, uri: Uri, password: String) {
        viewModelScope.launch {
            isBusyFlow.value = true
            try {
                val json = repository.createBackupPayloadJson(settingsFlow.value.defaultOfficerName)
                val encrypted = withContext(Dispatchers.IO) {
                    EncryptedBackupCrypto.encryptBackup(json, password)
                }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(encrypted)
                        out.flush()
                    } ?: throw IllegalStateException("Gagal menulis file backup.")
                }
                snackbarFlow.value = "Backup terenkripsi berhasil disimpan."
            } catch (e: Exception) {
                snackbarFlow.value = "Backup gagal: ${e.message}"
            } finally {
                isBusyFlow.value = false
            }
        }
    }

    fun restoreEncryptedBackupFromUri(context: Context, uri: Uri, password: String) {
        viewModelScope.launch {
            isBusyFlow.value = true
            try {
                val rawBytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Gagal membaca file backup.")
                }
                when (val decrypted = withContext(Dispatchers.IO) {
                    EncryptedBackupCrypto.decryptBackup(rawBytes, password)
                }) {
                    is EncryptedBackupCrypto.DecryptResult.Error -> {
                        snackbarFlow.value = decrypted.message
                    }
                    is EncryptedBackupCrypto.DecryptResult.Success -> {
                        val summary = repository.restoreFromBackupJson(
                            jsonPayload = decrypted.jsonPayload,
                            actor = settingsFlow.value.defaultOfficerName
                        )
                        excelPreviewFlow.value = null
                        quickCheckFlow.value = null
                        manualResultFlow.value = null
                        snackbarFlow.value =
                            "Restore berhasil: ${summary.projectsRestored} proyek & ${summary.recordsRestored} data NIK dipulihkan."
                    }
                }
            } catch (e: Exception) {
                snackbarFlow.value = "Restore gagal: ${e.message}"
            } finally {
                isBusyFlow.value = false
            }
        }
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                val name = cursor.getString(idx)
                if (!name.isNullOrBlank()) return name
            }
        }
        return uri.lastPathSegment ?: "import.xlsx"
    }
}
