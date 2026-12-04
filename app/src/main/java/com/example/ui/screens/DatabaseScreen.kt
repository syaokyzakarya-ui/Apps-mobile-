package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.NikRecordEntity
import com.example.security.KeystoreManager
import com.example.ui.MainUiState
import com.example.ui.components.ActiveProjectSwitcherBar
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.EmptyProjectPromptCard
import com.example.ui.components.formatDateTimeId
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StatusRedText

@Composable
fun DatabaseScreen(
    state: MainUiState,
    onSelectProject: (Long) -> Unit,
    onCreateProject: (name: String, desc: String, pic: String) -> Unit,
    onUpdateRecord: (id: Long, nama: String, ket: String) -> Unit,
    onDeleteRecord: (id: Long) -> Unit,
    onNavigateToInput: () -> Unit,
    modifier: Modifier = Modifier
) {
    var subTab by remember { mutableIntStateOf(0) } // 0 = Data NIK, 1 = Riwayat Proyek
    var searchQuery by remember { mutableStateOf("") }
    var temporaryRevealNik by remember { mutableStateOf(false) }
    var selectedRecord by remember { mutableStateOf<NikRecordEntity?>(null) }
    var editingRecord by remember { mutableStateOf<NikRecordEntity?>(null) }
    var deletingRecord by remember { mutableStateOf<NikRecordEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val maskActive = state.settings.maskNikInList && !temporaryRevealNik

    val filteredRecords = remember(state.activeRecords, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) state.activeRecords
        else state.activeRecords.filter { rec ->
            rec.nik.contains(q) ||
                rec.nama.lowercase().contains(q) ||
                rec.keterangan.lowercase().contains(q) ||
                rec.createdBy.lowercase().contains(q)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            ActiveProjectSwitcherBar(
                activeProject = state.activeProject,
                projects = state.projects,
                onSelectProject = onSelectProject,
                onCreateNewProject = { showCreateDialog = true }
            )
            Spacer(modifier = Modifier.height(10.dp))

            val tabs = listOf(
                "Data NIK (${state.activeRecords.size})",
                "Riwayat (${state.activeProjectLogs.size})"
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = subTab == idx,
                        onClick = { subTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabs.size),
                        modifier = Modifier.testTag("database_subtab_$idx")
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        }

        if (state.activeProject == null) {
            Column(modifier = Modifier.padding(16.dp)) {
                EmptyProjectPromptCard(
                    title = "Belum Ada Proyek Aktif",
                    subtitle = "Buat atau pilih proyek untuk melihat database NIK dan riwayat pencatatannya.",
                    buttonText = "Buat Proyek Baru",
                    onAction = { showCreateDialog = true }
                )
            }
        } else if (subTab == 0) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari NIK, nama, atau keterangan...") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("database_search_input")
                    )
                    if (state.settings.maskNikInList) {
                        Surface(
                            onClick = { temporaryRevealNik = !temporaryRevealNik },
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Icon(
                                imageVector = if (temporaryRevealNik) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (temporaryRevealNik) "Samarkan NIK" else "Tampilkan NIK penuh",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(14.dp).size(22.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (maskActive) {
                        "Menampilkan ${filteredRecords.size} data • NIK disamarkan demi privasi"
                    } else {
                        "Menampilkan ${filteredRecords.size} data • NIK penuh"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (filteredRecords.isEmpty()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    EmptyProjectPromptCard(
                        title = if (state.activeRecords.isEmpty()) "Database Proyek Masih Kosong" else "Tidak Ada Hasil Pencarian",
                        subtitle = if (state.activeRecords.isEmpty()) {
                            "Mulai catat NIK secara manual atau impor file Excel/CSV."
                        } else {
                            "Coba ubah kata kunci pencarian Anda."
                        },
                        buttonText = "Input atau Import NIK",
                        onAction = onNavigateToInput
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredRecords, key = { it.id }) { record ->
                        val shownNik = if (maskActive) KeystoreManager.maskNik(record.nik) else record.nik
                        Card(
                            onClick = { selectedRecord = record },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("nik_record_card_${record.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(10.dp).size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = shownNik,
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = record.nama,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val meta = buildList {
                                        if (record.keterangan.isNotBlank()) add(record.keterangan)
                                        add(formatDateTimeId(record.createdAt))
                                        add(record.createdBy)
                                    }.joinToString(" • ")
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { editingRecord = record }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Ubah data")
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (state.activeProjectLogs.isEmpty()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    EmptyProjectPromptCard(
                        title = "Riwayat Proyek Masih Kosong",
                        subtitle = "Aktivitas pencatatan, percobaan duplikat, dan impor proyek ini akan tercatat di sini.",
                        buttonText = "Mulai Input Data",
                        onAction = onNavigateToInput
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.activeProjectLogs, key = { it.id }) { log ->
                        ActivityLogRowCard(log = log)
                    }
                }
            }
        }
    }

    selectedRecord?.let { rec ->
        AlertDialog(
            onDismissRequest = { selectedRecord = null },
            title = { Text("Detail Data NIK", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailLine("NIK", if (maskActive) KeystoreManager.maskNik(rec.nik) else rec.nik, mono = true)
                    DetailLine("Nama", rec.nama)
                    DetailLine("Keterangan", rec.keterangan.ifBlank { "-" })
                    DetailLine("Petugas", rec.createdBy)
                    DetailLine("Dicatat Pada", formatDateTimeId(rec.createdAt))
                }
            },
            confirmButton = {
                Button(onClick = {
                    editingRecord = rec
                    selectedRecord = null
                }) {
                    Text("Ubah")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        deletingRecord = rec
                        selectedRecord = null
                    }) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = StatusRedText, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hapus", color = StatusRedText)
                    }
                    OutlinedButton(onClick = { selectedRecord = null }) {
                        Text("Tutup")
                    }
                }
            }
        )
    }

    editingRecord?.let { rec ->
        var nama by remember(rec.id) { mutableStateOf(rec.nama) }
        var ket by remember(rec.id) { mutableStateOf(rec.keterangan) }
        AlertDialog(
            onDismissRequest = { editingRecord = null },
            title = { Text("Ubah Data NIK", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (maskActive) KeystoreManager.maskNik(rec.nik) else rec.nik,
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = nama,
                        onValueChange = { nama = it },
                        label = { Text("Nama Pemilik *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = ket,
                        onValueChange = { ket = it },
                        label = { Text("Keterangan") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateRecord(rec.id, nama, ket)
                        editingRecord = null
                    },
                    enabled = nama.trim().isNotEmpty()
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { editingRecord = null }) { Text("Batal") }
            }
        )
    }

    deletingRecord?.let { rec ->
        ConfirmDangerDialog(
            title = "Hapus Catatan NIK?",
            message = "Data a.n. ${rec.nama} (${KeystoreManager.maskNik(rec.nik)}) akan dihapus dari proyek aktif.",
            confirmLabel = "Hapus",
            onConfirm = {
                onDeleteRecord(rec.id)
                deletingRecord = null
            },
            onDismiss = { deletingRecord = null }
        )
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
private fun DetailLine(label: String, value: String, mono: Boolean = false) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (mono) {
                MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.bodyLarge
            },
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
