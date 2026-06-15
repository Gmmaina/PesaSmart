package ke.pesasmart.app.ui.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ke.pesasmart.app.domain.model.*
import ke.pesasmart.app.domain.repository.TransactionRepository
import ke.pesasmart.app.domain.usecase.SaveTransactionUseCase
import ke.pesasmart.app.ui.theme.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import javax.inject.Inject

// ─── ViewModel ────────────────────────────────────────────────────────────────

data class DetailState(
    val transaction: Transaction? = null,
    val isLoading: Boolean = true,
    val deleted: Boolean = false
)

@HiltViewModel
class TransactionDetailViewModel @Inject constructor(
    private val repository: TransactionRepository,
    private val saveTransaction: SaveTransactionUseCase,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val id: Long = savedStateHandle["id"] ?: 0L

    private val _state = MutableStateFlow(DetailState())
    val state: StateFlow<DetailState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.getTransactionById(id).collect { txn ->
                _state.update { it.copy(transaction = txn, isLoading = false) }
            }
        }
    }

    fun markFalsePositive() {
        viewModelScope.launch {
            _state.value.transaction?.let {
                saveTransaction.markFalsePositive(it.id)
            }
        }
    }

    fun delete() {
        viewModelScope.launch {
            _state.value.transaction?.let {
                saveTransaction.delete(it)
                _state.update { s -> s.copy(deleted = true) }
            }
        }
    }
}

// ─── Screen ───────────────────────────────────────────────────────────────────

@Composable
fun TransactionDetailScreen(
    onBack: () -> Unit,
    onEdit: () -> Unit,
    viewModel: TransactionDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showFpDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.deleted) {
        if (state.deleted) onBack()
    }

    if (state.isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val txn = state.transaction ?: run {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Transaction not found")
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Transaction Details", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, "Edit")
                    }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Filled.Delete, "Delete",
                            tint = MaterialTheme.colorScheme.error)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
        ) {
            // Hero amount card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            if (txn.isIncoming)
                                listOf(PesaColors.Green800, PesaColors.Green700)
                            else
                                listOf(Color(0xFF7F1D1D), Color(0xFF991B1B))
                        )
                    )
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(txn.category.emoji,
                            style = MaterialTheme.typography.headlineLarge)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "${if (txn.isIncoming) "+" else "-"} KSh ${"%,.2f".format(txn.amount)}",
                        style = MaterialTheme.typography.displayMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (txn.isIncoming) "Received from ${txn.partyName}"
                               else "Sent to ${txn.partyName}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = txn.timestamp.format(
                            DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy 'at' h:mm a")
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Detail rows
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailCard {
                    DetailRow("Category", "${txn.category.emoji} ${txn.category.label}")
                    HorizontalDivider()
                    DetailRow("Service", txn.service)
                    if (txn.reference != null) {
                        HorizontalDivider()
                        DetailRow("Reference", txn.reference)
                    }
                    if (txn.balance != null) {
                        HorizontalDivider()
                        DetailRow("Balance After", "KSh ${"%,.2f".format(txn.balance)}")
                    }
                    HorizontalDivider()
                    DetailRow("Source", if (txn.isManual) "Manual entry" else "SMS auto-detected")
                }

                if (txn.note != null) {
                    DetailCard {
                        DetailRow("Note", txn.note)
                    }
                }

                if (txn.smsBody != null) {
                    var showSms by remember { mutableStateOf(false) }
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Original SMS",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                TextButton(onClick = { showSms = !showSms }) {
                                    Text(if (showSms) "Hide" else "Show")
                                }
                            }
                            if (showSms) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = txn.smsBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                )
                            }
                        }
                    }
                }

                // False positive button
                if (!txn.isManual) {
                    OutlinedButton(
                        onClick = { showFpDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.Flag, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Mark as False Positive")
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Delete confirmation
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = { Icon(Icons.Filled.Delete, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete Transaction?") },
            text = { Text("This transaction will be permanently removed.") },
            confirmButton = {
                Button(
                    onClick = { viewModel.delete(); showDeleteDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }

    // False positive confirmation
    if (showFpDialog) {
        AlertDialog(
            onDismissRequest = { showFpDialog = false },
            icon = { Icon(Icons.Filled.Flag, null) },
            title = { Text("Mark as False Positive?") },
            text = {
                Text("This transaction will be hidden from all views and summaries. You can undo this in the database.")
            },
            confirmButton = {
                Button(onClick = { viewModel.markFalsePositive(); showFpDialog = false }) {
                    Text("Mark as False Positive")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFpDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DetailCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.4f)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.6f),
            textAlign = androidx.compose.ui.text.style.TextAlign.End
        )
    }
}
