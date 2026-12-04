package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ProjectStatus
import com.example.data.local.ProjectWithStats
import com.example.domain.NikCheckResult
import com.example.domain.NikStatusColor
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StatusGreenBg
import com.example.ui.theme.StatusGreenBorder
import com.example.ui.theme.StatusGreenText
import com.example.ui.theme.StatusRedBg
import com.example.ui.theme.StatusRedBorder
import com.example.ui.theme.StatusRedText
import com.example.ui.theme.StatusYellowBg
import com.example.ui.theme.StatusYellowBorder
import com.example.ui.theme.StatusYellowText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatDateTimeId(epochMillis: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))
    return sdf.format(Date(epochMillis))
}

fun formatDateOnlyId(epochMillis: Long): String {
    val sdf = SimpleDateFormat("d MMMM yyyy", Locale("id", "ID"))
    return sdf.format(Date(epochMillis))
}

@Composable
fun StatusIndicatorCard(
    result: NikCheckResult,
    modifier: Modifier = Modifier
) {
    val (bg, border, fg, icon) = when (result.color) {
        NikStatusColor.GREEN -> QuadColor(StatusGreenBg, StatusGreenBorder, StatusGreenText, Icons.Filled.CheckCircle)
        NikStatusColor.RED -> QuadColor(StatusRedBg, StatusRedBorder, StatusRedText, Icons.Filled.Error)
        NikStatusColor.YELLOW -> QuadColor(StatusYellowBg, StatusYellowBorder, StatusYellowText, Icons.Filled.Warning)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("nik_status_card_${result.color.name.lowercase()}"),
        colors = CardDefaults.cardColors(containerColor = bg),
        border = BorderStroke(1.5.dp, border),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = result.title,
                tint = fg,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = fg,
                    fontWeight = FontWeight.Bold
                )
                if (result.normalizedNik.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = result.normalizedNik,
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                        color = fg
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = result.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = fg.copy(alpha = 0.92f)
                )
                result.existingRecord?.let { rec ->
                    if (result.color == NikStatusColor.RED) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            color = Color.White.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp).fillMaxWidth()) {
                                Text(
                                    text = "Pemilik: ${rec.nama}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = fg
                                )
                                if (rec.keterangan.isNotBlank()) {
                                    Text(
                                        text = "Ket: ${rec.keterangan}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = fg
                                    )
                                }
                                Text(
                                    text = "Dicatat: ${formatDateTimeId(rec.createdAt)} • ${rec.createdBy}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = fg.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class QuadColor(
    val bg: Color,
    val border: Color,
    val fg: Color,
    val icon: ImageVector
)

@Composable
fun ActiveProjectSwitcherBar(
    activeProject: ProjectWithStats?,
    projects: List<ProjectWithStats>,
    onSelectProject: (Long) -> Unit,
    onCreateNewProject: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = projects.isNotEmpty()) { expanded = true }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = "Proyek aktif",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(8.dp).size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (activeProject != null) {
                            "${activeProject.project.projectCode} • ${activeProject.project.statusEnum.label}"
                        } else {
                            "Proyek Aktif"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = activeProject?.project?.projectName ?: "Belum ada proyek dipilih",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (projects.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Ganti proyek",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                TextButton(
                    onClick = onCreateNewProject,
                    modifier = Modifier.testTag("quick_create_project_button")
                ) {
                    Text("Buat")
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                projects.forEach { item ->
                    val isCurrent = item.project.projectId == activeProject?.project?.projectId
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    text = "${item.project.projectCode} — ${item.project.projectName}",
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                )
                                Text(
                                    text = "${item.recordCount} NIK • ${item.project.statusEnum.label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        onClick = {
                            expanded = false
                            if (!isCurrent) onSelectProject(item.project.projectId)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun ProjectStatusPill(status: ProjectStatus) {
    val (bg, fg) = when (status) {
        ProjectStatus.AKTIF -> StatusGreenBg to StatusGreenText
        ProjectStatus.SELESAI -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        ProjectStatus.ARSIP -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun EmptyProjectPromptCard(
    title: String,
    subtitle: String,
    buttonText: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(16.dp).size(36.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onAction,
                modifier = Modifier.testTag("empty_state_action_button")
            ) {
                Text(buttonText)
            }
        }
    }
}

@Composable
fun ConfirmDangerDialog(
    title: String,
    message: String,
    confirmLabel: String = "Hapus",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = StatusRedText,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("confirm_danger_button")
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
