package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ActivityActionType
import com.example.data.local.ActivityLogEntity
import com.example.ui.MainUiState
import com.example.ui.components.ActiveProjectSwitcherBar
import com.example.ui.components.EmptyProjectPromptCard
import com.example.ui.components.formatDateTimeId
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.NavyPrimaryLight
import com.example.ui.theme.StatusGreenBg
import com.example.ui.theme.StatusGreenText
import com.example.ui.theme.StatusRedBg
import com.example.ui.theme.StatusRedText
import com.example.ui.theme.StatusYellowBg
import com.example.ui.theme.StatusYellowText

@Composable
fun DashboardScreen(
    state: MainUiState,
    onSelectProject: (Long) -> Unit,
    onCreateProject: (name: String, desc: String, pic: String) -> Unit,
    onNavigateToInputMode: (Int) -> Unit, // 0=Manual, 1=QuickCheck, 2=Excel
    onNavigateToProjects: () -> Unit,
    onNavigateToSecurity: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    val active = state.activeProject

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Deep Navy Overview Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(NavyPrimary, NavyPrimaryLight)
                        )
                    )
                    .padding(20.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = Color(0xFF86EFAC),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (state.isDatabaseEncrypted) {
                                        "Offline • Enkripsi AES-256 Aktif"
                                    } else {
                                        "Penyimpanan Lokal Offline"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }

                        Surface(
                            onClick = onNavigateToSecurity,
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("dashboard_security_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Keamanan & Backup",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Keamanan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = active?.project?.projectName ?: "Siap Memulai Pendataan",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (active != null) {
                            "${active.project.projectCode} • Penanggung jawab: ${active.project.responsiblePerson.ifBlank { "-" }}"
                        } else {
                            "Buat proyek baru untuk memisahkan database dan riwayat setiap kegiatan."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HeroStatPill(
                            label = "NIK Proyek Aktif",
                            value = (active?.recordCount ?: 0).toString(),
                            modifier = Modifier.weight(1f)
                        )
                        HeroStatPill(
                            label = "Duplikat Ditolak",
                            value = (active?.project?.duplicateAttempts ?: 0).toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (active == null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { showCreateDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = NavyPrimary
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("hero_create_project_button")
                        ) {
                            Icon(Icons.Filled.CreateNewFolder, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Buat Proyek Pertama", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Active Project Switcher
        item {
            ActiveProjectSwitcherBar(
                activeProject = active,
                projects = state.projects,
                onSelectProject = onSelectProject,
                onCreateNewProject = { showCreateDialog = true }
            )
        }

        // Global Summary Metrics (2x2 Grid)
        item {
            Text(
                text = "Ringkasan Seluruh Proyek",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricSummaryCard(
                    title = "Total Proyek",
                    value = state.projects.size.toString(),
                    icon = Icons.Filled.FolderCopy,
                    iconTint = MaterialTheme.colorScheme.primary,
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f).clickable { onNavigateToProjects() }
                )
                MetricSummaryCard(
                    title = "Total Pencatatan",
                    value = state.totalRecordsAllProjects.toString(),
                    icon = Icons.Filled.People,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    iconBg = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricSummaryCard(
                    title = "NIK Unik Global",
                    value = state.distinctNiksAllProjects.toString(),
                    icon = Icons.Filled.VerifiedUser,
                    iconTint = StatusGreenText,
                    iconBg = StatusGreenBg,
                    modifier = Modifier.weight(1f)
                )
                MetricSummaryCard(
                    title = "Duplikat Dicegah",
                    value = state.totalDuplicateAttemptsAllProjects.toString(),
                    icon = Icons.Filled.WarningAmber,
                    iconTint = StatusRedText,
                    iconBg = StatusRedBg,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Quick Actions
        item {
            Text(
                text = "Aksi Cepat",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    label = "Input NIK",
                    icon = Icons.Filled.AddCircle,
                    onClick = { onNavigateToInputMode(0) },
                    modifier = Modifier.weight(1f).testTag("quick_action_manual")
                )
                QuickActionTile(
                    label = "Cek NIK",
                    icon = Icons.Filled.FactCheck,
                    onClick = { onNavigateToInputMode(1) },
                    modifier = Modifier.weight(1f).testTag("quick_action_check")
                )
                QuickActionTile(
                    label = "Import Excel",
                    icon = Icons.Filled.UploadFile,
                    onClick = { onNavigateToInputMode(2) },
                    modifier = Modifier.weight(1f).testTag("quick_action_excel")
                )
                QuickActionTile(
                    label = "Proyek Baru",
                    icon = Icons.Filled.CreateNewFolder,
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.weight(1f).testTag("quick_action_new_project")
                )
            }
        }

        // Recent Activity Feed
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Aktivitas Terbaru",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${state.recentLogs.size} catatan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (state.recentLogs.isEmpty()) {
            item {
                EmptyProjectPromptCard(
                    title = "Belum ada aktivitas tercatat",
                    subtitle = "Buat proyek baru dan mulai mencatat atau mengimpor data NIK untuk melihat audit log.",
                    buttonText = "Buat Proyek Baru",
                    onAction = { showCreateDialog = true }
                )
            }
        } else {
            items(state.recentLogs.take(10), key = { it.id }) { log ->
                ActivityLogRowCard(log = log)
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
private fun HeroStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color.White.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun MetricSummaryCard(
    title: String,
    value: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(color = iconBg, shape = RoundedCornerShape(10.dp)) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.padding(8.dp).size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 6.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ActivityLogRowCard(
    log: ActivityLogEntity,
    modifier: Modifier = Modifier
) {
    val actionEnum = ActivityActionType.fromString(log.actionType)
    val (badgeBg, badgeFg) = when (actionEnum) {
        ActivityActionType.INPUT_BERHASIL,
        ActivityActionType.BUAT_PROYEK,
        ActivityActionType.IMPORT_EXCEL,
        ActivityActionType.BACKUP,
        ActivityActionType.RESTORE -> StatusGreenBg to StatusGreenText
        ActivityActionType.DUPLIKAT_DITOLAK,
        ActivityActionType.HAPUS_DATA,
        ActivityActionType.HAPUS_PROYEK -> StatusRedBg to StatusRedText
        ActivityActionType.FORMAT_INVALID -> StatusYellowBg to StatusYellowText
        else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(color = badgeBg, shape = RoundedCornerShape(10.dp)) {
                Icon(
                    imageVector = Icons.Filled.History,
                    contentDescription = actionEnum.label,
                    tint = badgeFg,
                    modifier = Modifier.padding(8.dp).size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = badgeBg, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = actionEnum.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = formatDateTimeId(log.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = log.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                val metaParts = buildList {
                    if (log.projectName.isNotBlank()) add(log.projectName)
                    if (!log.maskedNik.isNullOrBlank()) add("NIK: ${log.maskedNik}")
                    add("Petugas: ${log.actor}")
                }.joinToString(" • ")
                Text(
                    text = metaParts,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
