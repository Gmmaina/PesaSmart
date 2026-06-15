package ke.pesasmart.app.ui.received

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import ke.pesasmart.app.domain.repository.TransactionRepository
import ke.pesasmart.app.ui.common.*
import ke.pesasmart.app.ui.theme.PesaColors
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JTextStyle
import java.util.Locale
import javax.inject.Inject

// ─── State & ViewModel ────────────────────────────────────────────────────────

data class ReceivedState(
    val isLoading: Boolean = true,
    val incomingBySender: Map<String, List<Transaction>> = emptyMap(),
    val totalReceived: Double = 0.0,
    val selectedMonth: YearMonth = YearMonth.now()
)

@HiltViewModel
class ReceivedViewModel @Inject constructor(
    private val txnRepository: TransactionRepository
) : ViewModel() {

    private val _month = MutableStateFlow(YearMonth.now())
    private val _state = MutableStateFlow(ReceivedState())
    val state: StateFlow<ReceivedState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _month.flatMapLatest { month ->
                txnRepository.getTransactionsByMonth(month).map { txns ->
                    val incoming = txns.filter { it.isIncoming && !it.isFalsePositive }
                    ReceivedState(
                        isLoading = false,
                        incomingBySender = incoming.groupBy { it.partyName },
                        totalReceived = incoming.sumOf { it.amount },
                        selectedMonth = month
                    )
                }
            }.collect { _state.value = it }
        }
    }

    fun selectMonth(month: YearMonth) { _month.value = month }
}

// ─── Screen ───────────────────────────────────────────────────────────────────

@Composable
fun ReceivedScreen(
    navController: NavController,
    onNavigateToDetail: (Long) -> Unit,
    viewModel: ReceivedViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var expandedSender by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Received Money", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (state.isLoading) {
            PesaLoadingScreen()
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // Total received header
            item {
                ReceivedHeader(
                    totalReceived = state.totalReceived,
                    transactionCount = state.incomingBySender.values.sumOf { it.size },
                    selectedMonth = state.selectedMonth,
                    onMonthSelected = viewModel::selectMonth
                )
            }

            if (state.incomingBySender.isEmpty()) {
                item {
                    EmptyState(
                        emoji = "💚",
                        title = "No incoming money",
                        subtitle = "Received M-Pesa and bank transfers will appear here grouped by sender."
                    )
                }
            } else {
                item {
                    Text(
                        "BY SENDER",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }

                state.incomingBySender.entries
                    .sortedByDescending { (_, txns) -> txns.sumOf { it.amount } }
                    .forEach { (sender, transactions) ->
                        val isExpanded = expandedSender == sender
                        item(key = sender) {
                            SenderGroup(
                                sender = sender,
                                transactions = transactions,
                                isExpanded = isExpanded,
                                onToggle = {
                                    expandedSender = if (isExpanded) null else sender
                                },
                                onTransactionClick = onNavigateToDetail
                            )
                        }
                    }
            }
        }
    }
}

// ─── Components ───────────────────────────────────────────────────────────────

@Composable
private fun ReceivedHeader(
    totalReceived: Double,
    transactionCount: Int,
    selectedMonth: YearMonth,
    onMonthSelected: (YearMonth) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(PesaColors.Green800, PesaColors.Green700)
                )
            )
            .padding(20.dp, 24.dp, 20.dp, 28.dp)
    ) {
        Text(
            "TOTAL RECEIVED",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.6f),
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "KSh ${"%.2f".format(totalReceived)}",
            style = MaterialTheme.typography.displayMedium,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "$transactionCount incoming transaction${if (transactionCount != 1) "s" else ""}",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.7f)
        )
        Spacer(Modifier.height(16.dp))

        // Month chips
        MonthSelectorRow(selectedMonth, onMonthSelected)
    }
}

@Composable
private fun MonthSelectorRow(
    selectedMonth: YearMonth,
    onMonthSelected: (YearMonth) -> Unit
) {
    val months = (5 downTo 0).map { YearMonth.now().minusMonths(it.toLong()) }
    androidx.compose.foundation.lazy.LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(months) { month ->
            val isSelected = month == selectedMonth
            Surface(
                onClick = { onMonthSelected(month) },
                shape = RoundedCornerShape(100.dp),
                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.15f)
            ) {
                Text(
                    text = month.month.getDisplayName(JTextStyle.SHORT, Locale.ENGLISH),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    color = if (isSelected) PesaColors.Green700 else Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

@Composable
private fun SenderGroup(
    sender: String,
    transactions: List<Transaction>,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onTransactionClick: (Long) -> Unit
) {
    val total = transactions.sumOf { it.amount }
    val lastDate = transactions.maxByOrNull { it.timestamp }?.timestamp

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        // Sender header card
        Surface(
            onClick = onToggle,
            shape = if (isExpanded)
                RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
            else
                RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(PesaColors.Green100),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        sender.firstOrNull()?.uppercase() ?: "?",
                        style = MaterialTheme.typography.titleMedium,
                        color = PesaColors.Green700,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        sender,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "${transactions.size} transfer${if (transactions.size != 1) "s" else ""}${
                            lastDate?.let { " · last ${it.format(DateTimeFormatter.ofPattern("d MMM"))}" } ?: ""
                        }",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "+ KSh ${"%.0f".format(total)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = PesaColors.Green700,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.KeyboardArrowUp
                        else Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Expanded transaction list
        if (isExpanded) {
            Surface(
                shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(8.dp, 4.dp, 8.dp, 8.dp)) {
                    transactions.sortedByDescending { it.timestamp }.forEach { txn ->
                        Surface(
                            onClick = { onTransactionClick(txn.id) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            Row(
                                Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        txn.timestamp.format(
                                            DateTimeFormatter.ofPattern("EEEE, d MMM · h:mm a")
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (txn.reference != null) {
                                        Text(
                                            "Ref: ${txn.reference}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                        )
                                    }
                                }
                                Text(
                                    "+ KSh ${"%.0f".format(txn.amount)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PesaColors.Green700,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
