package ke.pesasmart.app.ui.search

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import ke.pesasmart.app.domain.model.*
import ke.pesasmart.app.ui.common.*
import ke.pesasmart.app.ui.transactions.TransactionsViewModel

@Composable
fun SearchScreen(
    navController: NavController,
    onNavigateToDetail: (Long) -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::setQuery,
                        placeholder = { Text("Search transactions…") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setQuery("") }) {
                                    Icon(Icons.Filled.Clear, "Clear")
                                }
                            }
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.padding(top = padding.calculateTopPadding())) {
            CategoryFilterRow(state.selectedCategory, viewModel::setCategory)
            HorizontalDivider()
            if (state.transactions.isEmpty() && state.searchQuery.isNotEmpty()) {
                EmptyState("🔍", "No results", "Try different keywords or filters")
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 60.dp)) {
                    items(state.transactions, key = { it.id }) { txn ->
                        TransactionRow(txn, onClick = { onNavigateToDetail(txn.id) })
                    }
                }
            }
        }
    }
}
