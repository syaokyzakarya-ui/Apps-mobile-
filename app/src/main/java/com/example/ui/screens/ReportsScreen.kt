package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.MainUiState
import com.example.ui.components.ActiveProjectSwitcherBar
import com.example.ui.components.EmptyProjectPromptCard
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.StatusGreenText
import com.example.ui.theme.StatusRedText

@Composable
fun ReportsScreen(
    state: MainUiState,
    onSelectProject: (Long) -> Unit,
    onCreateProject: (name: String, desc: String, pic: String) -> Unit,
    onExportProject: (android.content.Context, android.net.Uri, Boolean) -> Unit,
    onOpenSecurity: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }

    val active = state.activeProject

    val exportXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) onExportProject(context, uri, true)
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportProject(context, uri, false)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ActiveProjectSwitcherBar(
                activeProject = active,
                projects = state.projects,
                onSelectProject = onSelectProject,
                onCreateNewProject = { showCreateDialog = true }
            )
        }

        if (active == null) {
            item {
                EmptyProjectPromptCard(
                    title = "Belum Ada Laporan Proyek",
                    subtitle = "Buat proyek terlebih dahulu untuk melihat statistik dan mengekspor laporan Excel/CSV.",
                    buttonText = "Buat Proyek Baru",
                    onAction = { showCreateDialog = true }
                )
            }
        } else {
            val validCount = active.recordCount
            val dupCount = active.project.duplicateAttempts
            val totalAttempts = (validCount + dupCount).coerceAtLeast(1)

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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Assessment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Statistik ${active.project.projectCode}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StatBlock(
                                label = "NIK Tercatat (Unik)",
                                value = validCount.toString(),
                                color = StatusGreenText,
                                modifier = Modifier.weight(1f)
                            )
                            StatBlock(
                                label = "Percobaan Duplikat",
                                value = dupCount.toString(),
                                color = StatusRedText,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Custom Compose Proportion Bar
                        val validRatio = validCount.toFloat() / totalAttempts.toFloat()
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(14.dp)
                        ) {
                            drawRoundRect(
                                color = trackColor,
                                size = size,
                                cornerRadius = CornerRadius(20f, 20f)
                            )
                            if (validCount + dupCount > 0) {
                                drawRoundRect(
                                    color = StatusRedText,
                                    size = size,
                                    cornerRadius = CornerRadius(20f, 20f)
                                )
                                drawRoundRect(
                                    color = StatusGreenText,
                                    size = Size(width = size.width * validRatio, height = size.height),
                                    cornerRadius = CornerRadius(20f, 20f)
                                )
                            }
                        }

                        val dupPercent = if (validCount + dupCount == 0) 0
                        else ((dupCount * 100f) / (validCount + dupCount)).toInt()
                        Text(
                            text = "Rasio penolakan duplikat pada proyek ini: $dupPercent%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Per-project comparison chart
            if (state.projects.isNotEmpty()) {
                item {
                    val maxCount = (state.projects.maxOfOrNull { it.recordCount } ?: 1).coerceAtLeast(1)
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
                                text = "Perbandingan Data Antar Proyek",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            state.projects.forEach { proj ->
                                val ratio = proj.recordCount.toFloat() / maxCount.toFloat()
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${proj.project.projectCode} — ${proj.project.projectName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = "${proj.recordCount} NIK",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    val barTrack = MaterialTheme.colorScheme.surfaceVariant
                                    Canvas(
                                        modifier = Modifier.fillMaxWidth().height(8.dp)
                                    ) {
                                        drawRoundRect(
                                            color = barTrack,
                                            size = size,
                                            cornerRadius = CornerRadius(12f, 12f)
                                        )
                                        if (proj.recordCount > 0) {
                                            drawRoundRect(
                                                color = NavyPrimary,
                                                size = Size(
                                                    width = (size.width * ratio).coerceAtLeast(12f),
                                                    height = size.height
                                                ),
                                                cornerRadius = CornerRadius(12f, 12f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Export Actions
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
                            text = "Ekspor Data Proyek Aktif",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (state.settings.exportMaskedNik) {
                                "Mode privasi ekspor aktif: NIK akan disamarkan dalam file laporan."
                            } else {
                                "NIK diekspor sebagai teks penuh agar tidak berubah menjadi format ilmiah di Excel."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                val safeCode = active.project.projectCode.lowercase()
                                exportXlsxLauncher.launch("laporan_${safeCode}.xlsx")
                            },
                            enabled = !state.isBusy,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_xlsx_button")
                        ) {
                            Icon(Icons.Filled.TableChart, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Ekspor Excel (.xlsx)", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                val safeCode = active.project.projectCode.lowercase()
                                exportCsvLauncher.launch("laporan_${safeCode}.csv")
                            },
                            enabled = !state.isBusy,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_csv_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Ekspor CSV (.csv)")
                        }
                    }
                }
            }
        }

        item {
            Card(
                onClick = onOpenSecurity,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().testTag("reports_open_security_card")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Security,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Keamanan, PIN & Backup Terenkripsi",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Kelola kunci database, backup .nikbak, restore, retensi, dan audit log lengkap.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
}

@Composable
private fun StatBlock(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMono),
                color = color,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
