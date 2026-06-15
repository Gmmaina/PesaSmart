package ke.pesasmart.app.ui.budgets

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
import javax.inject.Inject

@HiltViewModel
class BudgetsViewModel @Inject constructor(
    private val getBudgetStatuses: GetBudgetStatusesUseCase,
    private val setBudget: SetBudgetUseCase,
    private val budgetRepo: ke.pesasmart.app.domain.repository.BudgetRepository
) : ViewModel() {

    val statuses: StateFlow<List<BudgetStatus>> =
        getBudgetStatuses(YearMonth.now())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun saveBudget(category: Category, limitStr: String) {
        val limit = limitStr.toDoubleOrNull() ?: return
        viewModelScope.launch {
            setBudget(Budget(category = category, monthlyLimit = limit))
        }
    }

    fun deleteBudget(category: Category) {
        viewModelScope.launch { budgetRepo.deleteBudget(category) }
    }
}

@Composable
fun BudgetsScreen(
    navController: NavController,
    viewModel: BudgetsViewModel = hiltViewModel()
) {
    val statuses by viewModel.statuses.collectAsStateWithLifecycle()
    var showSetBudgetFor by remember { mutableStateOf<Category?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Budgets", fontWeight = FontWeight.Bold) }
            )
        },
        bottomBar = { PesaBottomBar(navController) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding()),
            contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Set monthly spending limits for each category. You'll get notified at 80% and when you exceed your budget.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
            }

            val spendingCats = Category.entries.filter {
                it != Category.RECEIVED
            }

            // Existing budgets first
            val withBudget = statuses.filter { s ->
                spendingCats.contains(s.budget.category)
            }
            val noBudget = spendingCats.filter { cat ->
                statuses.none { it.budget.category == cat }
            }

            if (withBudget.isNotEmpty()) {
                item {
                    Text("ACTIVE BUDGETS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            items(withBudget) { status ->
                BudgetCard(
                    status = status,
                    onEdit = { showSetBudgetFor = status.budget.category },
                    onDelete = { viewModel.deleteBudget(status.budget.category) }
                )
            }

            if (noBudget.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(8.dp))
                    Text("ADD BUDGET",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(noBudget) { cat ->
                    NoBudgetRow(
                        category = cat,
                        onClick = { showSetBudgetFor = cat }
                    )
                }
            }
        }
    }

    // Set budget bottom sheet
    showSetBudgetFor?.let { category ->
        SetBudgetDialog(
            category = category,
            currentLimit = statuses.firstOrNull { it.budget.category == category }
                ?.budget?.monthlyLimit,
            onSave = { limit ->
                viewModel.saveBudget(category, limit)
                showSetBudgetFor = null
            },
            onDismiss = { showSetBudgetFor = null }
        )
    }
}

@Composable
private fun BudgetCard(
    status: BudgetStatus,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "${status.budget.category.emoji} ${status.budget.category.label}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Edit, "Edit", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.Delete, "Delete", tint = PesaColors.Red500,
                            modifier = Modifier.size(16.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            BudgetProgressBar(status = status)
        }
    }
}

@Composable
private fun NoBudgetRow(category: Category, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 0.dp
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(category.emoji, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.width(12.dp))
            Text(category.label, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f))
            Icon(Icons.Filled.Add, "Add budget",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SetBudgetDialog(
    category: Category,
    currentLimit: Double?,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var amount by remember { mutableStateOf(currentLimit?.let { "%.0f".format(it) } ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Text(category.emoji, style = MaterialTheme.typography.headlineMedium) },
        title = {
            Text("${category.label} Budget",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
                Text("Set a monthly spending limit for ${category.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Monthly limit (KSh)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (amount.isNotBlank()) onSave(amount) }
            ) { Text("Save Budget") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
