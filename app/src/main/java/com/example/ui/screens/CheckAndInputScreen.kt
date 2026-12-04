package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.ExcelImportPreview
import com.example.domain.ExcelRowAudit
import com.example.domain.ExcelRowStatus
import com.example.security.KeystoreManager
import com.example.ui.MainUiState
import com.example.ui.components.ActiveProjectSwitcherBar
import com.example.ui.components.EmptyProjectPromptCard
import com.example.ui.components.StatusIndicatorCard
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StatusGreenBg
import com.example.ui.theme.StatusGreenText
import com.example.ui.theme.StatusRedBg
import com.example.ui.theme.StatusRedText
import com.example.ui.theme.StatusYellowBg
import com.example.ui.theme.StatusYellowText

@Composable
fun CheckAndInputScreen(
    state: MainUiState,
    selectedMode: Int,
    onModeChange: (Int) -> Unit,
    onSelectProject: (Long) -> Unit,
    onCreateProject: (name: String, desc: String, pic: String) -> Unit,
    onManualNikChanged: (String) -> Unit,
    onSubmitManual: (nik: String, nama: String, ket: String, officer: String, clearForm: () -> Unit) -> Unit,
    onRunQuickCheck: (String) -> Unit,
    onClearQuickCheck: () -> Unit,
    onInspectUri: (android.content.Context, android.net.Uri) -> Unit,
    onCommitExcel: () -> Unit,
    onClearExcel: () -> Unit,
    onSaveTemplate: (android.content.Context, android.net.Uri, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            ActiveProjectSwitcherBar(
                activeProject = state.activeProject,
                projects = state.projects,
                onSelectProject = onSelectProject,
                onCreateNewProject = { showCreateDialog = true }
            )
            Spacer(modifier = Modifier.height(10.dp))

            val modes = listOf("Input Manual", "Cek NIK", "Import Excel")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                modes.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = selectedMode == idx,
                        onClick = { onModeChange(idx) },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
                        modifier = Modifier.testTag("input_mode_tab_$idx")
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        }

        if (state.activeProject == null) {
            Column(modifier = Modifier.padding(16.dp)) {
                EmptyProjectPromptCard(
                    title = "Pilih atau Buat Proyek Terlebih Dahulu",
                    subtitle = "Setiap pencatatan NIK terikat pada proyek aktif agar data antar kegiatan tidak bercampur.",
                    buttonText = "Buat Proyek Baru",
                    onAction = { showCreateDialog = true }
                )
            }
        } else {
            when (selectedMode) {
                0 -> ManualInputPane(
                    state = state,
                    onNikChanged = onManualNikChanged,
                    onSubmit = onSubmitManual
                )
                1 -> QuickCheckPane(
                    state = state,
                    onRunCheck = onRunQuickCheck,
                    onClear = onClearQuickCheck
                )
                else -> ExcelImportPane(
                    state = state,
                    onInspectUri = onInspectUri,
                    onCommitExcel = onCommitExcel,
                    onClearExcel = onClearExcel,
                    onSaveTemplate = onSaveTemplate
                )
            }
        }
    }

    if (showCreateDialog) {
        ProjectEditorDialog(
            title = "Buat Proyek Baru",
            initialName = "",
            initialDescription = "",
            initialResponsible = state.settings.defaultOfficerName,
            confirmLabel = "Buat & Aktifkan",
            onConfirm = { name, desc, pic ->
                onCreateProject(name, desc, pic)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }
}

@Composable
private fun ManualInputPane(
    state: MainUiState,
    onNikChanged: (String) -> Unit,
    onSubmit: (nik: String, nama: String, ket: String, officer: String, clearForm: () -> Unit) -> Unit
) {
    var nik by remember { mutableStateOf("") }
    var nama by remember { mutableStateOf("") }
    var keterangan by remember { mutableStateOf("") }
    var officer by remember(state.settings.defaultOfficerName) {
        mutableStateOf(state.settings.defaultOfficerName)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Input NIK Manual",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = nik,
                        onValueChange = { input ->
                            nik = input
                            onNikChanged(input)
                        },
                        label = { Text("Nomor NIK (16 Digit) *") },
                        placeholder = { Text("Contoh: 5201000000000001") },
                        supportingText = {
                            Text("${nik.trim().length}/16 digit • Pemeriksaan otomatis langsung saat diketik")
                        },
                        textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("manual_nik_input")
                    )

                    OutlinedTextField(
                        value = nama,
                        onValueChange = { nama = it },
                        label = { Text("Nama Pemilik Data *") },
                        placeholder = { Text("Masukkan nama lengkap") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("manual_nama_input")
                    )

                    OutlinedTextField(
                        value = keterangan,
                        onValueChange = { keterangan = it },
                        label = { Text("Keterangan / Catatan") },
                        placeholder = { Text("Contoh: Tahap 1, RT 02") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("manual_ket_input")
                    )

                    OutlinedTextField(
                        value = officer,
                        onValueChange = { officer = it },
                        label = { Text("Petugas Pencatat") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("manual_officer_input")
                    )

                    Button(
                        onClick = {
                            onSubmit(nik, nama, keterangan, officer) {
                                nik = ""
                                nama = ""
                                keterangan = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("manual_submit_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Periksa & Simpan NIK", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        val displayCheck = state.manualLiveCheck ?: state.manualInputResult
        if (displayCheck != null) {
            item {
                StatusIndicatorCard(result = displayCheck)
            }
        }

        item {
            Text(
                text = stringResource(R.string.disclaimer_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QuickCheckPane(
    state: MainUiState,
    onRunCheck: (String) -> Unit,
    onClear: () -> Unit
) {
    var nik by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Cek Cepat NIK",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Periksa apakah NIK sudah pernah dicatat di proyek ${state.activeProject?.project?.projectCode ?: ""} tanpa menyimpannya.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = nik,
                        onValueChange = { nik = it },
                        label = { Text("Masukkan 16 Digit NIK") },
                        placeholder = { Text("5201000000000001") },
                        supportingText = { Text("${nik.trim().length}/16 digit") },
                        textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("quick_check_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { onRunCheck(nik) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("quick_check_button")
                        ) {
                            Icon(Icons.Filled.FactCheck, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Cek Sekarang")
                        }
                        if (nik.isNotEmpty() || state.quickCheckResult != null) {
                            OutlinedButton(
                                onClick = {
                                    nik = ""
                                    onClear()
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Reset")
                            }
                        }
                    }
                }
            }
        }

        state.quickCheckResult?.let { result ->
            item {
                StatusIndicatorCard(result = result)
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Arti Indikator Warna",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text("• Hijau: NIK 16 digit valid & belum ditemukan di proyek aktif.", style = MaterialTheme.typography.bodySmall)
                    Text("• Merah: NIK sudah tercatat di proyek aktif (duplikat).", style = MaterialTheme.typography.bodySmall)
                    Text("• Kuning: Format tidak sesuai atau pemeriksaan database gagal.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun ExcelImportPane(
    state: MainUiState,
    onInspectUri: (android.content.Context, android.net.Uri) -> Unit,
    onCommitExcel: () -> Unit,
    onClearExcel: () -> Unit,
    onSaveTemplate: (android.content.Context, android.net.Uri, Boolean) -> Unit
) {
    val context = LocalContext.current
    var rowFilter by remember { mutableStateOf<ExcelRowStatus?>(null) }

    val openSpreadsheetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onInspectUri(context, uri)
        }
    }

    val saveXlsxTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) onSaveTemplate(context, uri, true)
    }

    val saveCsvTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onSaveTemplate(context, uri, false)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Import Excel (.xlsx) atau CSV (.csv)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Kolom yang dibaca: NIK, Nama, Keterangan. Sistem akan memeriksa format, duplikat di database proyek aktif, dan duplikat antarbaris di dalam file sebelum menyimpan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            openSpreadsheetLauncher.launch(
                                arrayOf(
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "application/csv",
                                    "*/*"
                                )
                            )
                        },
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("pick_excel_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pilih File Excel / CSV", fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { saveXlsxTemplateLauncher.launch("template_nik_checker.xlsx") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Template XLSX", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { saveCsvTemplateLauncher.launch("template_nik_checker.csv") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Template CSV", maxLines = 1)
                        }
                    }

                    if (state.isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        state.excelPreview?.let { preview ->
            item {
                ExcelInspectionSummaryCard(
                    preview = preview,
                    maskNik = state.settings.maskNikInList,
                    isBusy = state.isBusy,
                    onCommit = onCommitExcel,
                    onCancel = onClearExcel
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = rowFilter == null,
                            onClick = { rowFilter = null },
                            label = { Text("Semua (${preview.totalRows})") }
                        )
                    }
                    ExcelRowStatus.entries.forEach { st ->
                        val cnt = preview.rows.count { it.status == st }
                        if (cnt > 0) {
                            item {
                                FilterChip(
                                    selected = rowFilter == st,
                                    onClick = { rowFilter = st },
                                    label = { Text("${st.label} ($cnt)") }
                                )
                            }
                        }
                    }
                }
            }

            val visibleRows = if (rowFilter == null) preview.rows
            else preview.rows.filter { it.status == rowFilter }

            items(visibleRows, key = { "${it.rowNumber}_${it.rawNik}_${it.status}" }) { row ->
                ExcelAuditRowCard(row = row, maskNik = state.settings.maskNikInList)
            }
        }
    }
}

@Composable
private fun ExcelInspectionSummaryCard(
    preview: ExcelImportPreview,
    maskNik: Boolean,
    isBusy: Boolean,
    onCommit: () -> Unit,
    onCancel: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hasil Pemeriksaan File",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = preview.fileName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onCancel) {
                    Text("Tutup")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SummaryBox(
                    label = "Total Baris",
                    count = preview.totalRows,
                    bg = MaterialTheme.colorScheme.surfaceVariant,
                    fg = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                SummaryBox(
                    label = "Data Baru",
                    count = preview.validNewCount,
                    bg = StatusGreenBg,
                    fg = StatusGreenText,
                    modifier = Modifier.weight(1f)
                )
                SummaryBox(
                    label = "Duplikat",
                    count = preview.totalDuplicateCount,
                    bg = StatusRedBg,
                    fg = StatusRedText,
                    modifier = Modifier.weight(1f)
                )
                SummaryBox(
                    label = "Format Salah",
                    count = preview.invalidFormatCount,
                    bg = StatusYellowBg,
                    fg = StatusYellowText,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "${preview.validNewCount} data baru siap disimpan • ${preview.totalNeedsReviewCount} baris ditolak (tidak akan menimpa data lama).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = onCommit,
                enabled = preview.validNewCount > 0 && !isBusy,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("commit_excel_button")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Simpan ${preview.validNewCount} Data Valid", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SummaryBox(
    label: String,
    count: Int,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(10.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                fontWeight = FontWeight.Bold,
                color = fg
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

@Composable
private fun ExcelAuditRowCard(
    row: ExcelRowAudit,
    maskNik: Boolean
) {
    val (bg, fg) = when (row.status) {
        ExcelRowStatus.NEW_VALID -> StatusGreenBg to StatusGreenText
        ExcelRowStatus.DUPLICATE_IN_DB,
        ExcelRowStatus.DUPLICATE_IN_FILE -> StatusRedBg to StatusRedText
        ExcelRowStatus.INVALID_FORMAT -> StatusYellowBg to StatusYellowText
    }
    val displayNik = if (maskNik && row.normalizedNik.length >= 8) {
        KeystoreManager.maskNik(row.normalizedNik)
    } else {
        row.normalizedNik.ifBlank { row.rawNik.ifBlank { "(kosong)" } }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Baris ${row.rowNumber} • $displayNik",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = row.status.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = fg,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = row.nama + if (row.keterangan.isNotBlank()) " — ${row.keterangan}" else "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = row.reason,
                style = MaterialTheme.typography.bodySmall,
                color = fg
            )
        }
    }
}
