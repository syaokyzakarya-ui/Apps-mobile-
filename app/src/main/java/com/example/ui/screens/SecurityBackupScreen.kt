package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.security.KeystoreManager
import com.example.ui.MainUiState
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.formatDateTimeId
import com.example.ui.theme.StatusGreenBg
import com.example.ui.theme.StatusGreenText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityBackupScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onSetPin: (String) -> Unit,
    onDisablePin: () -> Unit,
    onLockNow: () -> Unit,
    onUpdateSettings: (
        maskNikInList: Boolean?,
        lockOnBackground: Boolean?,
        exportMaskedNik: Boolean?,
        retentionDays: Int?,
        defaultOfficer: String?
    ) -> Unit,
    onRunRetentionCleanup: (Int) -> Unit,
    onExportBackup: (android.content.Context, android.net.Uri, String) -> Unit,
    onRestoreBackup: (android.content.Context, android.net.Uri, String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var showPinDialog by remember { mutableStateOf(false) }
    var showDisablePinConfirm by remember { mutableStateOf(false) }
    var showRetentionConfirm by remember { mutableStateOf(false) }
    var pendingBackupPassword by remember { mutableStateOf<String?>(null) }
    var showBackupPasswordDialog by remember { mutableStateOf(false) }
    var showRestorePasswordDialog by remember { mutableStateOf<android.net.Uri?>(null) }
    var officerInput by remember(state.settings.defaultOfficerName) {
        mutableStateOf(state.settings.defaultOfficerName)
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val pw = pendingBackupPassword
        pendingBackupPassword = null
        if (uri != null && !pw.isNullOrBlank()) {
            onExportBackup(context, uri, pw)
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            showRestorePasswordDialog = uri
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Keamanan & Backup", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("security_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Encryption Status Banner
            item {
                val keystoreReady = remember { KeystoreManager.isKeystoreKeyProvisioned(context) }
                Surface(
                    color = StatusGreenBg,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, StatusGreenText.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.EnhancedEncryption,
                            contentDescription = null,
                            tint = StatusGreenText,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Enkripsi Penyimpanan Lokal Aktif",
                                style = MaterialTheme.typography.titleSmall,
                                color = StatusGreenText,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (state.isDatabaseEncrypted && keystoreReady) {
                                    "Database SQLCipher AES-256 terenkripsi dengan kunci Android Keystore. Tidak ada data dikirim ke server eksternal."
                                } else {
                                    "Database lokal terisolasi di perangkat. Tidak ada koneksi ke layanan eksternal."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusGreenText.copy(alpha = 0.9f)
                            )
                        }
                    }
                }
            }

            // PIN & App Lock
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
                            text = "Proteksi PIN Aplikasi",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (state.settings.pinEnabled) "PIN Keamanan Aktif" else "PIN Belum Diaktifkan",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Minta PIN 4–6 digit saat membuka aplikasi.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { showPinDialog = true },
                                    modifier = Modifier.testTag("setup_pin_button")
                                ) {
                                    Text(if (state.settings.pinEnabled) "Ubah PIN" else "Atur PIN")
                                }
                                if (state.settings.pinEnabled) {
                                    OutlinedButton(onClick = { showDisablePinConfirm = true }) {
                                        Text("Matikan")
                                    }
                                }
                            }
                        }

                        if (state.settings.pinEnabled) {
                            SettingSwitchRow(
                                title = "Kunci saat aplikasi di latar belakang",
                                subtitle = "Otomatis kunci kembali ketika berpindah aplikasi.",
                                checked = state.settings.lockOnBackground,
                                onCheckedChange = { onUpdateSettings(null, it, null, null, null) }
                            )
                            OutlinedButton(
                                onClick = onLockNow,
                                modifier = Modifier.fillMaxWidth().testTag("lock_now_button")
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Kunci Aplikasi Sekarang")
                            }
                        }
                    }
                }
            }

            // Privacy & Officer Name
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
                            text = "Privasi & Identitas Petugas",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        SettingSwitchRow(
                            title = "Samarkan NIK di daftar database",
                            subtitle = "Menampilkan format 5201••••••••0001 secara bawaan.",
                            checked = state.settings.maskNikInList,
                            onCheckedChange = { onUpdateSettings(it, null, null, null, null) }
                        )
                        SettingSwitchRow(
                            title = "Samarkan NIK saat ekspor laporan",
                            subtitle = "Aktifkan bila file ekspor hanya untuk rekap anonim.",
                            checked = state.settings.exportMaskedNik,
                            onCheckedChange = { onUpdateSettings(null, null, it, null, null) }
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = officerInput,
                                onValueChange = { officerInput = it },
                                label = { Text("Nama Petugas Bawaan") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    onUpdateSettings(null, null, null, null, officerInput)
                                }
                            ) {
                                Text("Simpan")
                            }
                        }
                    }
                }
            }

            // Encrypted Backup & Restore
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
                            text = "Backup & Restore Terenkripsi (.nikbak)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Backup dilindungi AES-256-GCM + kata sandi pribadi agar data proyek dapat dipulihkan dengan aman secara offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        state.settings.lastBackupAt?.let { ts ->
                            Text(
                                text = "Backup terakhir: ${formatDateTimeId(ts)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { showBackupPasswordDialog = true },
                                enabled = !state.isBusy,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("backup_create_button")
                            ) {
                                Icon(Icons.Filled.Backup, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Buat Backup")
                            }
                            OutlinedButton(
                                onClick = { openBackupLauncher.launch(arrayOf("*/*")) },
                                enabled = !state.isBusy,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("backup_restore_button")
                            ) {
                                Icon(Icons.Filled.Restore, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Restore")
                            }
                        }
                    }
                }
            }

            // Retention Policy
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
                            text = "Masa Retensi Data",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val options = listOf(0 to "Permanen", 30 to "30 Hari", 90 to "90 Hari", 180 to "180 Hari", 365 to "1 Tahun")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(options) { (days, label) ->
                                FilterChip(
                                    selected = state.settings.retentionDays == days,
                                    onClick = { onUpdateSettings(null, null, null, days, null) },
                                    label = { Text(label) }
                                )
                            }
                        }
                        if (state.settings.retentionDays > 0) {
                            OutlinedButton(
                                onClick = { showRetentionConfirm = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Bersihkan Data > ${state.settings.retentionDays} Hari")
                            }
                        }
                    }
                }
            }

            // Full Audit Log
            item {
                Text(
                    text = "Audit Log Lengkap (${state.recentLogs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(state.recentLogs.take(50), key = { it.id }) { log ->
                ActivityLogRowCard(log = log)
            }
        }
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Atur PIN Keamanan", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newPin = it },
                        label = { Text("PIN Baru (4–6 digit)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("pin_setup_input")
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) confirmPin = it },
                        label = { Text("Konfirmasi PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("pin_confirm_input")
                    )
                    err?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            newPin.length < 4 -> err = "PIN minimal 4 digit."
                            newPin != confirmPin -> err = "Konfirmasi PIN tidak sama."
                            else -> {
                                onSetPin(newPin)
                                showPinDialog = false
                            }
                        }
                    },
                    modifier = Modifier.testTag("pin_save_button")
                ) {
                    Text("Simpan PIN")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showPinDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showDisablePinConfirm) {
        ConfirmDangerDialog(
            title = "Matikan PIN Aplikasi?",
            message = "Siapa pun yang memegang perangkat dapat langsung membuka NIK CHECKER tanpa memasukkan PIN.",
            confirmLabel = "Matikan PIN",
            onConfirm = {
                onDisablePin()
                showDisablePinConfirm = false
            },
            onDismiss = { showDisablePinConfirm = false }
        )
    }

    if (showRetentionConfirm) {
        ConfirmDangerDialog(
            title = "Jalankan Pembersihan Retensi?",
            message = "Semua data NIK dan log yang berusia lebih dari ${state.settings.retentionDays} hari akan dihapus permanen.",
            confirmLabel = "Bersihkan Sekarang",
            onConfirm = {
                onRunRetentionCleanup(state.settings.retentionDays)
                showRetentionConfirm = false
            },
            onDismiss = { showRetentionConfirm = false }
        )
    }

    if (showBackupPasswordDialog) {
        PasswordPromptDialog(
            title = "Kata Sandi Backup Terenkripsi",
            subtitle = "Minimal 4 karakter. Anda wajib mengingat kata sandi ini untuk melakukan Restore.",
            confirmLabel = "Lanjut Simpan File",
            onConfirm = { pw ->
                pendingBackupPassword = pw
                showBackupPasswordDialog = false
                createBackupLauncher.launch("nik_checker_backup.nikbak")
            },
            onDismiss = { showBackupPasswordDialog = false }
        )
    }

    showRestorePasswordDialog?.let { uri ->
        PasswordPromptDialog(
            title = "Restore dari Backup",
            subtitle = "Masukkan kata sandi backup. Data proyek saat ini akan digantikan oleh isi file backup yang terverifikasi.",
            confirmLabel = "Dekripsi & Pulihkan",
            onConfirm = { pw ->
                showRestorePasswordDialog = null
                onRestoreBackup(context, uri, pw)
            },
            onDismiss = { showRestorePasswordDialog = null }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PasswordPromptDialog(
    title: String,
    subtitle: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Kata Sandi Backup") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("backup_password_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(password) },
                enabled = password.length >= 4,
                modifier = Modifier.testTag("backup_password_confirm")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
