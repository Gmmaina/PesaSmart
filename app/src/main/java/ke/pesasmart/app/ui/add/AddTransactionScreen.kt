package ke.pesasmart.app.ui.add

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ke.pesasmart.app.domain.model.*
import ke.pesasmart.app.domain.usecase.SaveTransactionUseCase
import ke.pesasmart.app.ui.theme.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import javax.inject.Inject

// ─── ViewModel ────────────────────────────────────────────────────────────────

data class AddTransactionState(
    val amount: String = "",
    val type: TransactionType = TransactionType.OUTGOING,
    val partyName: String = "",
    val category: Category = Category.OTHER,
    val note: String = "",
    val isLoading: Boolean = false,
    val isSaved: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class AddTransactionViewModel @Inject constructor(
    private val saveTransaction: SaveTransactionUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(AddTransactionState())
    val state: StateFlow<AddTransactionState> = _state

    fun setAmount(v: String) { _state.update { it.copy(amount = v, error = null) } }
    fun setType(v: TransactionType) { _state.update { it.copy(type = v) } }
    fun setPartyName(v: String) { _state.update { it.copy(partyName = v) } }
    fun setCategory(v: Category) { _state.update { it.copy(category = v) } }
    fun setNote(v: String) { _state.update { it.copy(note = v) } }

    fun save() {
        val s = _state.value
        val amount = s.amount.replace(",", "").toDoubleOrNull()
        if (amount == null || amount <= 0) {
            _state.update { it.copy(error = "Please enter a valid amount") }
            return
        }
        if (s.partyName.isBlank()) {
            _state.update { it.copy(error = "Please enter a person or merchant name") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true) }
            saveTransaction.insert(
                Transaction(
                    amount = amount,
                    type = s.type,
                    timestamp = LocalDateTime.now(),
                    category = s.category,
                    partyName = s.partyName.trim(),
                    partyRaw = s.partyName.trim(),
                    service = "Manual",
                    note = s.note.ifBlank { null },
                    isManual = true
                )
            )
            _state.update { it.copy(isLoading = false, isSaved = true) }
        }
    }
}

// ─── Screen ───────────────────────────────────────────────────────────────────

@Composable
fun AddTransactionScreen(
    transactionId: Long? = null,
    onSaved: () -> Unit,
    onBack: () -> Unit,
    viewModel: AddTransactionViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(state.isSaved) {
        if (state.isSaved) onSaved()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (transactionId == null) "Add Transaction" else "Edit Transaction",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── Amount + Type ──────────────────────────────────────────────────
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Type", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TransactionType.entries.forEach { type ->
                            val selected = state.type == type
                            val color = if (type == TransactionType.OUTGOING)
                                PesaColors.Red500 else PesaColors.Green700

                            Surface(
                                onClick = { viewModel.setType(type) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) color.copy(alpha = 0.15f)
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                border = if (selected) BorderStroke(1.5.dp, color) else null
                            ) {
                                Row(
                                    Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (type == TransactionType.OUTGOING)
                                            Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                                        contentDescription = null,
                                        tint = if (selected) color
                                               else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        type.label,
                                        color = if (selected) color
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    OutlinedTextField(
                        value = state.amount,
                        onValueChange = viewModel::setAmount,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Amount (KSh)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        leadingIcon = { Text("KSh", modifier = Modifier.padding(start = 8.dp),
                            style = MaterialTheme.typography.bodyMedium) },
                        isError = state.error?.contains("amount", true) == true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // ── Party name ────────────────────────────────────────────────────
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = state.partyName,
                        onValueChange = viewModel::setPartyName,
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text(if (state.type == TransactionType.OUTGOING)
                                "Person / Merchant" else "Received From")
                        },
                        leadingIcon = { Icon(Icons.Filled.Person, null) },
                        isError = state.error?.contains("name", true) == true,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // ── Category ──────────────────────────────────────────────────────
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Category", style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))

                    val displayCats = if (state.type == TransactionType.INCOMING)
                        listOf(Category.RECEIVED, Category.TRANSFERS, Category.OTHER)
                    else Category.entries.filter { it != Category.RECEIVED }

                    // 4-column grid
                    val rows = displayCats.chunked(4)
                    rows.forEach { row ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { cat ->
                                val selected = state.category == cat
                                Surface(
                                    onClick = { viewModel.setCategory(cat) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) cat.color().copy(alpha = 0.15f)
                                            else MaterialTheme.colorScheme.surfaceVariant,
                                    border = if (selected)
                                        BorderStroke(1.5.dp, cat.color()) else null
                                ) {
                                    Column(
                                        Modifier.padding(vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(cat.emoji,
                                            style = MaterialTheme.typography.titleMedium)
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            cat.label.split(" ").first(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) cat.color()
                                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            // Fill empty cells if row < 4
                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            // ── Note ──────────────────────────────────────────────────────────
            Card(shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = state.note,
                        onValueChange = viewModel::setNote,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Note (optional)") },
                        leadingIcon = { Icon(Icons.Filled.Notes, null) },
                        shape = RoundedCornerShape(12.dp),
                        maxLines = 3
                    )
                }
            }

            // ── Error ─────────────────────────────────────────────────────────
            state.error?.let { error ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = PesaColors.Red100)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, null, tint = PesaColors.Red500)
                        Spacer(Modifier.width(8.dp))
                        Text(error, color = PesaColors.Red500,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // ── Save button ───────────────────────────────────────────────────
            Button(
                onClick = viewModel::save,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp),
                enabled = !state.isLoading
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Filled.Save, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Save Transaction", fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
