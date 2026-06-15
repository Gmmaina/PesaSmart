package ke.pesasmart.app.ui.common

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import ke.pesasmart.app.domain.model.*
import ke.pesasmart.app.navigation.Screen
import ke.pesasmart.app.ui.theme.*
import java.time.format.DateTimeFormatter
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState

// ─── Bottom Navigation Bar ────────────────────────────────────────────────────

data class BottomNavItem(
    val label: String,
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

val bottomNavItems = listOf(
    BottomNavItem("Home",        Screen.Dashboard.route,    Icons.Filled.Home,        Icons.Outlined.Home),
    BottomNavItem("Transactions",Screen.Transactions.route, Icons.Filled.List,        Icons.Outlined.List),
    BottomNavItem("Analytics",   Screen.Analytics.route,    Icons.Filled.PieChart,    Icons.Outlined.PieChart),
    BottomNavItem("Budgets",     Screen.Budgets.route,      Icons.Filled.AccountBalance, Icons.Outlined.AccountBalance),
    BottomNavItem("Settings",    Screen.Settings.route,     Icons.Filled.Settings,    Icons.Outlined.Settings),
)

@Composable
fun PesaBottomBar(navController: NavController) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp
    ) {
        bottomNavItems.forEach { item ->
            val selected = currentRoute == item.route
            NavigationBarItem(
                selected = selected,
                onClick = {
                    if (!selected) {
                        navController.navigate(item.route) {
                            popUpTo(Screen.Dashboard.route) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = item.label
                    )
                },
                label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    }
}

// ─── Transaction Row ──────────────────────────────────────────────────────────

private val TIME_FMT = DateTimeFormatter.ofPattern("h:mm a")
private val DATE_FMT = DateTimeFormatter.ofPattern("d MMM")

@Composable
fun TransactionRow(
    transaction: Transaction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val amountColor = if (transaction.isIncoming) PesaColors.Green700 else PesaColors.Red500
    val amountPrefix = if (transaction.isIncoming) "+" else "-"

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 3.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Category icon bubble
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(transaction.category.color().copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = transaction.category.emoji,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 20.sp)
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.partyName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${transaction.category.label} · ${transaction.timestamp.format(TIME_FMT)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$amountPrefix KSh ${"%.0f".format(transaction.amount)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = amountColor,
                    fontWeight = FontWeight.Bold
                )
                if (transaction.reference != null) {
                    Text(
                        text = transaction.reference,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

// ─── Summary Card ─────────────────────────────────────────────────────────────

@Composable
fun SummaryPill(
    label: String,
    amount: Double,
    isPositive: Boolean,
    modifier: Modifier = Modifier
) {
    val color = if (isPositive) PesaColors.Green300 else Color(0xFFFF8A80)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.7f)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${if (isPositive) "+" else "-"} KSh ${"%.0f".format(amount)}",
            style = MaterialTheme.typography.titleMedium,
            color = color,
            fontWeight = FontWeight.Bold
        )
    }
}

// ─── Section header ───────────────────────────────────────────────────────────

@Composable
fun SectionHeader(
    title: String,
    action: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        if (action != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(action, style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

// ─── Category filter chips ────────────────────────────────────────────────────

@Composable
fun CategoryFilterRow(
    selected: Category?,
    onSelect: (Category?) -> Unit
) {
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text("All") }
        )
        Category.entries.filter { it != Category.RECEIVED }.forEach { cat ->
            FilterChip(
                selected = selected == cat,
                onClick = { onSelect(if (selected == cat) null else cat) },
                label = { Text("${cat.emoji} ${cat.label}") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = cat.color().copy(alpha = 0.15f),
                    selectedLabelColor = cat.color()
                )
            )
        }
    }
}

// ─── Amount display ───────────────────────────────────────────────────────────

@Composable
fun AmountText(
    amount: Double,
    isPositive: Boolean,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.displayMedium,
    modifier: Modifier = Modifier
) {
    Text(
        text = "${if (isPositive) "+" else "-"} KSh ${"%.2f".format(amount)}",
        style = style,
        color = if (isPositive) PesaColors.Green700 else PesaColors.Red500,
        fontWeight = FontWeight.Bold,
        modifier = modifier
    )
}

// ─── Loading indicator ────────────────────────────────────────────────────────

@Composable
fun PesaLoadingScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

// ─── Empty state ──────────────────────────────────────────────────────────────

@Composable
fun EmptyState(
    emoji: String = "📋",
    title: String,
    subtitle: String,
    action: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(emoji, style = MaterialTheme.typography.displayLarge)
        Spacer(Modifier.height(16.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (action != null && onAction != null) {
            Spacer(Modifier.height(20.dp))
            Button(onClick = onAction) { Text(action) }
        }
    }
}

// ─── Budget progress bar ──────────────────────────────────────────────────────

@Composable
fun BudgetProgressBar(
    status: BudgetStatus,
    modifier: Modifier = Modifier
) {
    val barColor = when {
        status.isExceeded -> PesaColors.Red500
        status.isNearing  -> PesaColors.Amber500
        else              -> MaterialTheme.colorScheme.primary
    }

    Column(modifier) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "${status.budget.category.emoji} ${status.budget.category.label}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                "KSh ${"%.0f".format(status.spent)} / ${"%.0f".format(status.budget.monthlyLimit)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { (status.percentUsed / 100).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = barColor,
            trackColor = barColor.copy(alpha = 0.1f)
        )
        if (status.isExceeded || status.isNearing) {
            Spacer(Modifier.height(4.dp))
            Text(
                if (status.isExceeded) "⚠️ Budget exceeded by KSh ${"%.0f".format(-status.remaining)}"
                else "⚡ ${status.percentUsed.toInt()}% used — KSh ${"%.0f".format(status.remaining)} left",
                style = MaterialTheme.typography.labelSmall,
                color = barColor
            )
        }
    }
}

// ─── Insight card ─────────────────────────────────────────────────────────────

@Composable
fun InsightCard(insight: Insight, modifier: Modifier = Modifier) {
    val (bg, text) = when (insight.type) {
        InsightType.POSITIVE -> PesaColors.Green100 to PesaColors.Green800
        InsightType.WARNING  -> Color(0xFFFFF3CD) to Color(0xFF664D03)
        InsightType.INFO     -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    val emoji = when (insight.type) {
        InsightType.POSITIVE -> "💚"
        InsightType.WARNING  -> "⚡"
        InsightType.INFO     -> "💡"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.width(10.dp))
        Text(
            insight.message,
            style = MaterialTheme.typography.bodySmall,
            color = text,
            modifier = Modifier.weight(1f)
        )
    }
}
