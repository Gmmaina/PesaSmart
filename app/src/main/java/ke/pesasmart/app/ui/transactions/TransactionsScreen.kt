package ke.pesasmart.app.ui.transactions

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import dagger.hilt.android.lifecycle.HiltViewModel
import ke.pesasmart.app.domain.model.*
import ke.pesasmart.app.domain.usecase.*
import ke.pesasmart.app.ui.common.*
import ke.pesasmart.app.ui.theme.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import javax.inject.Inject

// ─── ViewModel ────────────────────────────────────────────────────────────────

data class TransactionsState(
    val isLoading: Boolean = true,
    val transactions: List<Transaction> = emptyList(),
    val searchQuery: String = "",
    val selectedType: TransactionType? = null,
    val selectedCategory: Category? = null,
    val selectedMonth: YearMonth = YearMonth.now()
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val getTransactions: GetTransactionsUseCase,
    private val saveTransaction: SaveTransactionUseCase
) : ViewModel() {

    private val _query = MutableStateFlow("")
    private val _type = MutableStateFlow<TransactionType?>(null)
    private val _category = MutableStateFlow<Category?>(null)
    private val _month = MutableStateFlow(YearMonth.now())

    private val _state = MutableStateFlow(TransactionsState())
    val state: StateFlow<TransactionsState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(_query.debounce(300), _type, _category, _month) { q, type, cat, month ->
                Triple(q, type to cat, month)
            }.flatMapLatest { (q, filters, month) ->
                val (type, cat) = filters
                if (q.isBlank() && type == null && cat == null) {
                    getTransactions.forMonth(month)
                } else {
                    getTransactions.search(q, type, cat)
                }
            }.collect { txns ->
                _state.update {
                    it.copy(isLoading = false, transactions = txns)
                }
            }
        }
    }

    fun setQuery(q: String) {
        _query.value = q
        _state.update { it.copy(searchQuery = q) }
    }

    fun setType(type: TransactionType?) {
        _type.value = type
        _state.update { it.copy(selectedType = type) }
    }

    fun setCategory(cat: Category?) {
        _category.value = cat
        _state.update { it.copy(selectedCategory = cat) }
    }

    fun setMonth(month: YearMonth) {
        _month.value = month
        _state.update { it.copy(selectedMonth = month) }
    }

    fun delete(transaction: Transaction) {
        viewModelScope.launch { saveTransaction.delete(transaction) }
    }

    fun markFalsePositive(id: Long) {
        viewModelScope.launch { saveTransaction.markFalsePositive(id) }
    }
}

// ─── Transactions List Screen ─────────────────────────────────────────────────

@Composable
fun TransactionsScreen(
    navController: NavController,
    onNavigateToDetail: (Long) -> Unit,
    onAddTransaction: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Transactions", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = { PesaBottomBar(navController) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddTransaction,
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Filled.Add, "Add", tint = Color.White)
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
        ) {
            // Search bar
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::setQuery,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp, 8.dp),
                placeholder = { Text("Search by name, amount…") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setQuery("") }) {
                            Icon(Icons.Filled.Clear, "Clear")
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                singleLine = true
            )

            // Type filter
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(null to "All", TransactionType.OUTGOING to "Sent",
                    TransactionType.INCOMING to "Received").forEach { (type, label) ->
                    FilterChip(
                        selected = state.selectedType == type,
                        onClick = { viewModel.setType(if (state.selectedType == type && type != null) null else type) },
                        label = { Text(label) }
                    )
                }
            }

            // Category filter
            CategoryFilterRow(
                selected = state.selectedCategory,
                onSelect = viewModel::setCategory
            )

            HorizontalDivider()

            // Transaction list
            if (state.isLoading) {
                PesaLoadingScreen()
            } else if (state.transactions.isEmpty()) {
                EmptyState(
                    emoji = "🔍",
                    title = "No transactions found",
                    subtitle = "Try adjusting your search or filters",
                    action = "Add manually",
                    onAction = onAddTransaction
                )
            } else {
                val grouped = state.transactions.groupBy { txn ->
                    txn.timestamp.toLocalDate()
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    grouped.forEach { (date, txns) ->
                        stickyHeader(key = date.toString()) {
                            DateGroupHeader(date)
                        }
                        items(txns, key = { it.id }) { txn ->
                            TransactionRow(
                                transaction = txn,
                                onClick = { onNavigateToDetail(txn.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DateGroupHeader(date: java.time.LocalDate) {
    val today = java.time.LocalDate.now()
    val label = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(DateTimeFormatter.ofPattern("EEEE, d MMM"))
    }
    Surface(color = MaterialTheme.colorScheme.background) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )
    }
}

// TransactionDetailScreen is in TransactionDetailScreen.kt
