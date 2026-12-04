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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectStatus
import com.example.data.local.ProjectWithStats
import com.example.ui.MainUiState
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.EmptyProjectPromptCard
import com.example.ui.components.ProjectStatusPill
import com.example.ui.components.formatDateOnlyId
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StatusRedText

@Composable
fun ProjectsScreen(
    state: MainUiState,
    onCreateProject: (name: String, desc: String, pic: String) -> Unit,
    onActivateProject: (Long) -> Unit,
    onUpdateProject: (id: Long, name: String, desc: String, pic: String) -> Unit,
    onUpdateStatus: (Long, ProjectStatus) -> Unit,
    onDeleteProject: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var statusFilter by remember { mutableStateOf<ProjectStatus?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<ProjectEntity?>(null) }
    var deletingProject by remember { mutableStateOf<ProjectWithStats?>(null) }

    val filteredProjects = remember(state.projects, statusFilter) {
        if (statusFilter == null) state.projects
        else state.projects.filter { it.project.statusEnum == statusFilter }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("fab_create_project")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Buat Proyek Baru")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Manajemen Proyek",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Setiap proyek memiliki database dan riwayat terpisah. Membuat proyek baru tidak menghapus proyek lama.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = statusFilter == null,
                            onClick = { statusFilter = null },
                            label = { Text("Semua (${state.projects.size})") }
                        )
                    }
                    ProjectStatus.entries.forEach { st ->
                        val count = state.projects.count { it.project.statusEnum == st }
                        item {
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = st },
                                label = { Text("${st.label} ($count)") }
                            )
                        }
                    }
                }
            }

            if (filteredProjects.isEmpty()) {
                item {
                    EmptyProjectPromptCard(
                        title = if (state.projects.isEmpty()) "Belum Ada Proyek" else "Tidak Ada Proyek di Filter Ini",
                        subtitle = "Mulai pendataan dari awal dengan database kosong khusus untuk proyek baru Anda.",
                        buttonText = "Buat Proyek Baru",
                        onAction = { showCreateDialog = true }
                    )
                }
            } else {
                items(filteredProjects, key = { it.project.projectId }) { item ->
                    val isActive = item.project.projectId == state.activeProject?.project?.projectId
                    ProjectCardItem(
                        item = item,
                        isCurrentlySelected = isActive,
                        onActivate = { onActivateProject(item.project.projectId) },
                        onEdit = { editingProject = item.project },
                        onChangeStatus = { st -> onUpdateStatus(item.project.projectId, st) },
                        onDelete = { deletingProject = item }
                    )
                }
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

    editingProject?.let { proj ->
        ProjectEditorDialog(
            title = "Ubah Proyek ${proj.projectCode}",
            initialName = proj.projectName,
            initialDescription = proj.description,
            initialResponsible = proj.responsiblePerson,
            confirmLabel = "Simpan Perubahan",
            onConfirm = { name, desc, pic ->
                onUpdateProject(proj.projectId, name, desc, pic)
                editingProject = null
            },
            onDismiss = { editingProject = null }
        )
    }

    deletingProject?.let { target ->
        ConfirmDangerDialog(
            title = "Hapus Proyek ${target.project.projectCode}?",
            message = "Proyek \"${target.project.projectName}\" beserta ${target.recordCount} data NIK di dalamnya akan dihapus permanen. Tindakan ini tidak dapat dibatalkan.",
            confirmLabel = "Ya, Hapus Permanen",
            onConfirm = {
                onDeleteProject(target.project.projectId)
                deletingProject = null
            },
            onDismiss = { deletingProject = null }
        )
    }
}

@Composable
private fun ProjectCardItem(
    item: ProjectWithStats,
    isCurrentlySelected: Boolean,
    onActivate: () -> Unit,
    onEdit: () -> Unit,
    onChangeStatus: (ProjectStatus) -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val p = item.project

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("project_card_${p.projectCode}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isCurrentlySelected) 2.dp else 1.dp,
            color = if (isCurrentlySelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = p.projectName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${p.projectCode} • ${formatDateOnlyId(p.createdAt)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProjectStatusPill(status = p.statusEnum)
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("project_menu_${p.projectCode}")
                    ) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Menu proyek")
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Ubah Detail") },
                            leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        if (p.statusEnum != ProjectStatus.AKTIF) {
                            DropdownMenuItem(
                                text = { Text("Tandai Aktif") },
                                leadingIcon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onChangeStatus(ProjectStatus.AKTIF)
                                }
                            )
                        }
                        if (p.statusEnum != ProjectStatus.SELESAI) {
                            DropdownMenuItem(
                                text = { Text("Tandai Selesai") },
                                leadingIcon = { Icon(Icons.Filled.CheckCircle, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onChangeStatus(ProjectStatus.SELESAI)
                                }
                            )
                        }
                        if (p.statusEnum != ProjectStatus.ARSIP) {
                            DropdownMenuItem(
                                text = { Text("Arsipkan Proyek") },
                                leadingIcon = { Icon(Icons.Filled.Archive, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onChangeStatus(ProjectStatus.ARSIP)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Hapus Proyek", color = StatusRedText) },
                            leadingIcon = {
                                Icon(Icons.Filled.Delete, contentDescription = null, tint = StatusRedText)
                            },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            if (p.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = p.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Total NIK",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = item.recordCount.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Duplikat Ditolak",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = p.duplicateAttempts.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            if (isCurrentlySelected) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (item.recordCount == 0) {
                                "Proyek aktif — database masih kosong"
                            } else {
                                "Sedang aktif digunakan"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onActivate,
                    modifier = Modifier.fillMaxWidth().testTag("activate_project_${p.projectCode}")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Buka & Gunakan Proyek Ini")
                }
            }
        }
    }
}

@Composable
fun ProjectEditorDialog(
    title: String,
    initialName: String,
    initialDescription: String,
    initialResponsible: String,
    confirmLabel: String,
    onConfirm: (name: String, desc: String, pic: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var desc by remember { mutableStateOf(initialDescription) }
    var pic by remember { mutableStateOf(initialResponsible) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Proyek *") },
                    placeholder = { Text("Contoh: Pendataan Desa A") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("project_name_input")
                )
                OutlinedTextField(
                    value = pic,
                    onValueChange = { pic = it },
                    label = { Text("Penanggung Jawab") },
                    placeholder = { Text("Nama petugas/koordinator") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("project_pic_input")
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Deskripsi (Opsional)") },
                    placeholder = { Text("Wilayah atau tahap pendataan") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("project_desc_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, desc, pic) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("project_save_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
