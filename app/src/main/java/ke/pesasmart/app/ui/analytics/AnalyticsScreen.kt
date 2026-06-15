package ke.pesasmart.app.ui.analytics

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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.data.*
import com.github.mikephil.charting.formatter.PercentFormatter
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

// ─── State & ViewModel ────────────────────────────────────────────────────────

data class AnalyticsState(
    val isLoading: Boolean = true,
    val selectedMonth: YearMonth = YearMonth.now(),
    val categoryTotals: List<CategoryTotal> = emptyList(),
    val merchantSummaries: List<MerchantSummary> = emptyList(),
    val summary: MonthSummary? = null,
    val weeklySpending: List<Pair<String, Double>> = emptyList()
)

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val getCategoryTotals: GetCategoryTotalsUseCase,
    private val getMerchants: GetMerchantSummariesUseCase,
    private val getDashboard: GetDashboardUseCase
) : ViewModel() {

    private val _selectedMonth = MutableStateFlow(YearMonth.now())
    private val _state = MutableStateFlow(AnalyticsState())
    val state: StateFlow<AnalyticsState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _selectedMonth.flatMapLatest { month ->
                combine(
                    getCategoryTotals(month),
                    getMerchants(),
                    getDashboard(month)
                ) { cats, merchants, summary ->
                    AnalyticsState(
                        isLoading = false,
                        selectedMonth = month,
                        categoryTotals = cats,
                        merchantSummaries = merchants.take(10),
                        summary = summary
                    )
                }
            }.collect { _state.value = it }
        }
    }

    fun selectMonth(month: YearMonth) {
        _selectedMonth.value = month
    }
}

// ─── Screen ───────────────────────────────────────────────────────────────────

@Composable
fun AnalyticsScreen(
    navController: NavController,
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Analytics", fontWeight = FontWeight.Bold) }
            )
        },
        bottomBar = { PesaBottomBar(navController) }
    ) { padding ->
        if (state.isLoading) {
            PesaLoadingScreen()
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(bottom = 100.dp)
        ) {
            // Month selector
            item {
                MonthSelector(
                    selectedMonth = state.selectedMonth,
                    onMonthSelected = viewModel::selectMonth
                )
            }

            // Summary cards
            state.summary?.let { summary ->
                item { AnalyticsSummaryRow(summary) }
            }

            // Category pie chart
            if (state.categoryTotals.isNotEmpty()) {
                item {
                    SectionHeader("Spending by Category")
                    CategoryPieChart(
                        totals = state.categoryTotals,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    )
                }

                // Category breakdown list
                item { SectionHeader("Category Breakdown") }
                items(state.categoryTotals) { ct ->
                    CategoryTotalRow(ct, state.summary?.totalSpent ?: 0.0)
                }
            }

            // Top merchants
            if (state.merchantSummaries.isNotEmpty()) {
                item { SectionHeader("Top Merchants") }
                items(state.merchantSummaries) { merchant ->
                    MerchantRow(merchant)
                }
            }
        }
    }
}

// ─── Month Selector ───────────────────────────────────────────────────────────

@Composable
fun MonthSelector(
    selectedMonth: YearMonth,
    onMonthSelected: (YearMonth) -> Unit
) {
    val months = (5 downTo 0).map { YearMonth.now().minusMonths(it.toLong()) }

    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        months.forEach { month ->
            val isSelected = month == selectedMonth
            Surface(
                onClick = { onMonthSelected(month) },
                shape = RoundedCornerShape(100.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = month.month.getDisplayName(JTextStyle.SHORT, Locale.ENGLISH),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = if (isSelected) Color.White
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

// ─── Summary Row ──────────────────────────────────────────────────────────────

@Composable
private fun AnalyticsSummaryRow(summary: MonthSummary) {
    Row(
        modifier = Modifier.padding(16.dp, 0.dp, 16.dp, 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatBox("💸 Spent", "KSh ${"%.0f".format(summary.totalSpent)}",
            PesaColors.Red500, Modifier.weight(1f))
        StatBox("💚 Received", "KSh ${"%.0f".format(summary.totalReceived)}",
            PesaColors.Green700, Modifier.weight(1f))
        StatBox("🔢 Txns", "${summary.transactionCount}",
            PesaColors.Blue500, Modifier.weight(1f))
    }
}

@Composable
private fun StatBox(label: String, value: String, color: Color, modifier: Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium,
                color = color, fontWeight = FontWeight.Bold)
        }
    }
}

// ─── Pie Chart ────────────────────────────────────────────────────────────────

@Composable
fun CategoryPieChart(
    totals: List<CategoryTotal>,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier, shape = RoundedCornerShape(16.dp)) {
        AndroidView(
            factory = { ctx ->
                PieChart(ctx).apply {
                    description.isEnabled = false
                    isDrawHoleEnabled = true
                    holeRadius = 55f
                    transparentCircleRadius = 60f
                    setHoleColor(android.graphics.Color.TRANSPARENT)
                    legend.isEnabled = false
                    isRotationEnabled = true
                    setEntryLabelTextSize(10f)
                    setEntryLabelColor(android.graphics.Color.WHITE)
                }
            },
            update = { chart ->
                val entries = totals.map { ct ->
                    PieEntry(ct.total.toFloat(), ct.category.label)
                }
                val colors = totals.map { it.category.color().toArgb() }
                val dataSet = PieDataSet(entries, "Categories").apply {
                    this.colors = colors
                    sliceSpace = 2f
                    valueTextSize = 11f
                    valueFormatter = PercentFormatter(chart)
                    valueTextColor = android.graphics.Color.WHITE
                }
                chart.data = PieData(dataSet).apply {
                    setValueFormatter(PercentFormatter(chart))
                }
                chart.invalidate()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
        )

        // Legend
        Column(Modifier.padding(16.dp, 0.dp, 16.dp, 16.dp)) {
            totals.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { ct ->
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(ct.category.color())
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(ct.category.label, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(4.dp))
                            Text("${"%.0f".format(ct.percentOfTotal)}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// ─── Category total row ───────────────────────────────────────────────────────

@Composable
private fun CategoryTotalRow(ct: CategoryTotal, totalSpent: Double) {
    val pct = if (totalSpent > 0) (ct.total / totalSpent * 100).toFloat() else 0f

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 1.dp
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(ct.category.emoji, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(ct.category.label, style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold)
                        Text("${ct.count} transaction${if (ct.count != 1) "s" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("KSh ${"%.0f".format(ct.total)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = ct.category.color())
                    Text("${"%.1f".format(pct)}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (pct / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = ct.category.color(),
                trackColor = ct.category.color().copy(alpha = 0.1f)
            )
        }
    }
}

// ─── Merchant row ─────────────────────────────────────────────────────────────

@Composable
private fun MerchantRow(merchant: MerchantSummary) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 1.dp
    ) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(merchant.category.color().copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(merchant.category.emoji,
                    style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(merchant.partyName, style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold)
                Text("${merchant.count} transaction${if (merchant.count != 1) "s" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("KSh ${"%.0f".format(merchant.total)}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
