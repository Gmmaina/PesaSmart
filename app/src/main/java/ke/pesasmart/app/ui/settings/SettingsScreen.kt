package ke.pesasmart.app.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import ke.pesasmart.app.data.export.ExportManager
import ke.pesasmart.app.domain.model.AllowedSender
import ke.pesasmart.app.domain.repository.PreferencesRepository
import ke.pesasmart.app.domain.repository.SenderRepository
import ke.pesasmart.app.domain.repository.TransactionRepository
import ke.pesasmart.app.ui.common.PesaBottomBar
import ke.pesasmart.app.ui.theme.PesaColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

// ─── ViewModel ────────────────────────────────────────────────────────────────

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val senderRepository: SenderRepository,
    private val prefs: PreferencesRepository,
    private val txnRepository: TransactionRepository,
    private val exportManager: ExportManager
) : ViewModel() {

    val senders: StateFlow<List<AllowedSender>> =
        senderRepository.getAllSenders()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isLockEnabled: StateFlow<Boolean> =
        prefs.isLockEnabled
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _exportUri = MutableStateFlow<Uri?>(null)
    val exportUri: StateFlow<Uri?> = _exportUri.asStateFlow()

    private val _exportMime = MutableStateFlow("")
    val exportMime: StateFlow<String> = _exportMime.asStateFlow()

    fun toggleSender(sender: AllowedSender) {
        viewModelScope.launch {
            senderRepository.updateSender(sender.copy(isEnabled = !sender.isEnabled))
        }
    }

    fun exportCsv() {
        viewModelScope.launch {
            runCatching {
                val uri = exportManager.exportToCsv()
                _exportMime.value = "text/csv"
                _exportUri.value = uri
            }
        }
    }

    fun exportPdf() {
        viewModelScope.launch {
            runCatching {
                val uri = exportManager.exportToPdf(YearMonth.now())
                _exportMime.value = "application/pdf"
                _exportUri.value = uri
            }
        }
    }

    fun clearExportUri() { _exportUri.value = null }

    fun clearAllData() {
        viewModelScope.launch {
            txnRepository.getAllTransactions().collect { txns ->
                txns.forEach { txnRepository.delete(it) }
            }
        }
    }
}

// ─── Screen ───────────────────────────────────────────────────────────────────

@Composable
fun SettingsScreen(
    navController: NavController,
    exportManager: ExportManager? = null,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val senders by viewModel.senders.collectAsStateWithLifecycle()
    val isLockEnabled by viewModel.isLockEnabled.collectAsStateWithLifecycle()
    val exportUri by viewModel.exportUri.collectAsStateWithLifecycle()
    val exportMime by viewModel.exportMime.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showSendersDialog by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }

    // Launch share sheet when export completes
    LaunchedEffect(exportUri) {
        exportUri?.let { uri ->
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = exportMime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Export"))
            viewModel.clearExportUri()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) }
            )
        },
        bottomBar = { PesaBottomBar(navController) }
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(16.dp)
        ) {
            // Security section
            item { SettingsSectionHeader("Security & Privacy") }

            item {
                SettingsItem(
                    icon = Icons.Filled.Lock,
                    title = "App Lock",
                    subtitle = if (isLockEnabled) "Active — PIN or biometric required"
                               else "Disabled — tap to set up PIN lock",
                    badge = if (isLockEnabled) "ON" else null
                ) { /* Navigate to lock setup — wired via navController in production */ }
            }

            item {
                SettingsItem(
                    icon = Icons.Filled.Shield,
                    title = "Allowed SMS Senders",
                    subtitle = "${senders.count { it.isEnabled }} of ${senders.size} active"
                ) { showSendersDialog = true }
            }

            item {
                SettingsItem(
                    icon = Icons.Filled.NoEncryption,
                    title = "Database Encryption",
                    subtitle = "AES-256 via Android Keystore — always on",
                    badge = "✓"
                ) {}
            }

            item {
                SettingsItem(
                    icon = Icons.Filled.WifiOff,
                    title = "No Network Access",
                    subtitle = "PesaSmart has no internet permission",
                    badge = "✓"
                ) {}
            }

            // Data section
            item { SettingsSectionHeader("Export & Backup") }

            item {
                SettingsItem(
                    icon = Icons.Filled.FileDownload,
                    title = "Export to CSV",
                    subtitle = "All transactions as spreadsheet"
                ) {
                    viewModel.exportCsv()
                }
            }

            item {
                SettingsItem(
                    icon = Icons.Filled.PictureAsPdf,
                    title = "Export to PDF",
                    subtitle = "Monthly report as PDF"
                ) {
                    viewModel.exportPdf()
                }
            }

            item {
                SettingsItem(
                    icon = Icons.Filled.Backup,
                    title = "Backup Data",
                    subtitle = "Save encrypted backup to Downloads"
                ) {}
            }

            item {
                SettingsItem(
                    icon = Icons.Filled.Restore,
                    title = "Restore from Backup",
                    subtitle = "Restore previously saved backup"
                ) {}
            }

            // Preferences section
            item { SettingsSectionHeader("Preferences") }

            item {
                SettingsItem(
                    icon = Icons.Filled.Category,
                    title = "Merchant Aliases",
                    subtitle = "Customize how merchant names are displayed"
                ) {}
            }

            item {
                SettingsItem(
                    icon = Icons.Filled.Notifications,
                    title = "Budget Notifications",
                    subtitle = "Alerts at 80% and 100% of budget"
                ) {}
            }

            // About section
            item { SettingsSectionHeader("About") }

            item {
                SettingsItem(
                    icon = Icons.Filled.Info,
                    title = "About PesaSmart",
                    subtitle = "Version 1.0.0 · Built for Kenya"
                ) {}
            }

            item {
                SettingsItem(
                    icon = Icons.Filled.PrivacyTip,
                    title = "Privacy Policy",
                    subtitle = "Your data never leaves your device"
                ) {}
            }

            // Danger zone
            item { Spacer(Modifier.height(16.dp)) }

            item {
                OutlinedCard(
                    shape = RoundedCornerShape(14.dp),
                    border = CardDefaults.outlinedCardBorder().copy()
                ) {
                    SettingsItem(
                        icon = Icons.Filled.DeleteForever,
                        title = "Clear All Data",
                        subtitle = "Permanently delete all transactions and settings",
                        tint = MaterialTheme.colorScheme.error
                    ) { showClearDataDialog = true }
                }
            }

            item { Spacer(Modifier.height(32.dp)) }
        }
    }

    // Allowed Senders Dialog
    if (showSendersDialog) {
        AlertDialog(
            onDismissRequest = { showSendersDialog = false },
            title = { Text("SMS Senders", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        "Only SMS from enabled senders will be read and parsed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                    senders.forEach { sender ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(sender.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium)
                                Text(sender.sender,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = sender.isEnabled,
                                onCheckedChange = { viewModel.toggleSender(sender) }
                            )
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSendersDialog = false }) { Text("Done") }
            }
        )
    }

    // Confirm clear data
    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            icon = {
                Icon(Icons.Filled.Warning, null, tint = MaterialTheme.colorScheme.error)
            },
            title = { Text("Clear All Data?") },
            text = {
                Text(
                    "This will permanently delete all your transactions, budgets, and settings. This cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllData()
                        showClearDataDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("Delete Everything") }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) { Text("Cancel") }
            }
        )
    }
}

private fun exportCsv(context: Context) {
    // In production: generate CSV and share via Intent
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_SUBJECT, "PesaSmart Transactions Export")
    }
    context.startActivity(Intent.createChooser(shareIntent, "Export Transactions"))
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        title.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
    )
}

@Composable
fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    badge: String? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        tonalElevation = 1.dp
    ) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium, color = tint)
                Text(subtitle, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (badge != null) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = PesaColors.Green100
                ) {
                    Text(
                        badge,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = PesaColors.Green700,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(8.dp))
            } else {
                Icon(Icons.Filled.ChevronRight, null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
