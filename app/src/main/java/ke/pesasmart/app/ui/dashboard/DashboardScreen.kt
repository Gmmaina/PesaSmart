package ke.pesasmart.app.ui.dashboard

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
import androidx.compose.ui.graphics.Brush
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
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.TextStyle as JTextStyle
import java.util.Locale
import javax.inject.Inject

// ─── State ────────────────────────────────────────────────────────────────────

data class DashboardState(
    val isLoading: Boolean = true,
    val summary: MonthSummary? = null,
    val recentTransactions: List<Transaction> = emptyList(),
    val insights: List<Insight> = emptyList(),
    val selectedMonth: YearMonth = YearMonth.now()
)

// ─── ViewModel ────────────────────────────────────────────────────────────────

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val getDashboard: GetDashboardUseCase,
    private val getTransactions: GetTransactionsUseCase,
    private val computeInsights: ComputeInsightsUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(DashboardState())
    val state: StateFlow<DashboardState> = _state.asStateFlow()

    init {
        loadData(YearMonth.now())
    }

    fun selectMonth(month: YearMonth) {
        _state.update { it.copy(selectedMonth = month) }
        loadData(month)
    }

    private fun loadData(month: YearMonth) {
        viewModelScope.launch {
            combine(
                getDashboard(month),
                getTransactions.recent(10),
                computeInsights()
            ) { summary, recent, insights ->
                DashboardState(
                    isLoading = false,
                    summary = summary,
                    recentTransactions = recent,
                    insights = insights,
                    selectedMonth = month
                )
            }.collect { state ->
                _state.value = state
            }
        }
    }
}

// ─── Screen ───────────────────────────────────────────────────────────────────

@Composable
fun DashboardScreen(
    navController: NavController,
    onNavigateToTransactions: () -> Unit,
    onNavigateToAnalytics: () -> Unit,
    onNavigateToBudgets: () -> Unit,
    onNavigateToSearch: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToDetail: (Long) -> Unit,
    onAddTransaction: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        bottomBar = { PesaBottomBar(navController) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddTransaction,
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Filled.Add, "Add transaction", tint = Color.White)
            }
        }
    ) { padding ->
        if (state.isLoading) {
            PesaLoadingScreen()
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding()),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            item {
                DashboardHeader(state = state, onSearchClick = onNavigateToSearch)
            }

            state.summary?.let { summary ->
                item { QuickStatsRow(summary = summary) }
            }

            if (state.insights.isNotEmpty()) {
                item { SectionHeader("Insights") }
                items(state.insights.take(2)) { insight ->
                    InsightCard(
                        insight = insight,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }

            item {
                SectionHeader(
                    title = "Recent",
                    action = "See all",
                    onAction = onNavigateToTransactions
                )
            }

            if (state.recentTransactions.isEmpty()) {
                item {
                    EmptyState(
                        emoji = "📩",
                        title = "No transactions yet",
                        subtitle = "Transactions from your SMS messages will appear here automatically.",
                        action = "Add manually",
                        onAction = onAddTransaction
                    )
                }
            } else {
                items(state.recentTransactions, key = { it.id }) { txn ->
                    TransactionRow(
                        transaction = txn,
                        onClick = { onNavigateToDetail(txn.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardHeader(
    state: DashboardState,
    onSearchClick: () -> Unit
) {
    val summary = state.summary
    val month = state.selectedMonth
    val monthName = month.month.getDisplayName(JTextStyle.FULL, Locale.ENGLISH)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = Brush.verticalGradient(
                    listOf(PesaColors.Green800, PesaColors.Green700)
                )
            )
    ) {
        Column(modifier = Modifier.padding(20.dp, 52.dp, 20.dp, 28.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "$monthName ${month.year}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                    Text(
                        text = "PesaSmart",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(onClick = onSearchClick) {
                    Icon(Icons.Filled.Search, "Search", tint = Color.White)
                }
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = "NET BALANCE",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.6f),
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "KSh ${"%.2f".format(summary?.netBalance ?: 0.0)}",
                style = MaterialTheme.typography.displayMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryPill(
                    label = "Received",
                    amount = summary?.totalReceived ?: 0.0,
                    isPositive = true,
                    modifier = Modifier.weight(1f)
                )
                SummaryPill(
                    label = "Spent",
                    amount = summary?.totalSpent ?: 0.0,
                    isPositive = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun QuickStatsRow(summary: MonthSummary) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        QuickStatCard(
            emoji = "🔢",
            label = "Transactions",
            value = "${summary.transactionCount}",
            modifier = Modifier.weight(1f)
        )
        summary.topCategory?.let { cat ->
            QuickStatCard(
                emoji = cat.emoji,
                label = "Top Category",
                value = cat.label,
                modifier = Modifier.weight(1f)
            )
        }
        summary.largestTransaction?.let { txn ->
            QuickStatCard(
                emoji = "💰",
                label = "Largest",
                value = "KSh ${"%.0f".format(txn.amount)}",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun QuickStatCard(
    emoji: String,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(emoji, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
