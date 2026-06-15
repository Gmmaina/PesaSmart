package ke.pesasmart.app.ui.onboarding

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ke.pesasmart.app.domain.repository.PreferencesRepository
import ke.pesasmart.app.domain.repository.SenderRepository
import ke.pesasmart.app.ui.theme.PesaColors
import kotlinx.coroutines.launch
import javax.inject.Inject

// ─── ViewModel ────────────────────────────────────────────────────────────────

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val prefs: PreferencesRepository,
    private val senderRepo: SenderRepository
) : ViewModel() {

    fun completeOnboarding() {
        viewModelScope.launch {
            senderRepo.seedDefaultSenders()
            prefs.setOnboardingComplete(true)
        }
    }
}

// ─── Onboarding Pages ─────────────────────────────────────────────────────────

data class OnboardingPage(
    val emoji: String,
    val title: String,
    val body: String,
    val needsSmsPermission: Boolean = false
)

private val pages = listOf(
    OnboardingPage(
        emoji = "🇰🇪",
        title = "Welcome to PesaSmart",
        body = "Your private, offline-first finance tracker built for Kenya.\n\nTrack every KSh automatically — from M-Pesa, Equity, KCB and more."
    ),
    OnboardingPage(
        emoji = "📩",
        title = "Automatic SMS Tracking",
        body = "PesaSmart reads your M-Pesa and bank SMS messages to track transactions automatically.\n\nWe only read messages from senders you approve — no other SMS are touched."
    ),
    OnboardingPage(
        emoji = "🔐",
        title = "Your Data Stays on Device",
        body = "All your financial data is stored on your phone, encrypted with AES-256.\n\nPesaSmart has no internet permission. Nothing ever leaves your device."
    ),
    OnboardingPage(
        emoji = "🎯",
        title = "Ready to start",
        body = "Tap below to grant SMS permission and begin tracking your spending automatically.\n\nYou can always add transactions manually too.",
        needsSmsPermission = true
    )
)

// ─── Screen ───────────────────────────────────────────────────────────────────

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    var currentPage by remember { mutableStateOf(0) }
    var smsPermissionGranted by remember { mutableStateOf(false) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        smsPermissionGranted = permissions[Manifest.permission.READ_SMS] == true
        if (smsPermissionGranted) {
            viewModel.completeOnboarding()
            onComplete()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(PesaColors.Green800, PesaColors.Green700)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Skip button
            if (currentPage < pages.lastIndex) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = {
                        viewModel.completeOnboarding()
                        onComplete()
                    }) {
                        Text("Skip", color = Color.White.copy(alpha = 0.6f))
                    }
                }
            } else {
                Spacer(Modifier.height(40.dp))
            }

            Spacer(Modifier.weight(1f))

            val page = pages[currentPage]

            // Emoji
            Text(
                text = page.emoji,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 72.sp)
            )

            Spacer(Modifier.height(32.dp))

            // Title
            Text(
                text = page.title,
                style = MaterialTheme.typography.displayMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(20.dp))

            // Body
            Text(
                text = page.body,
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
                lineHeight = 26.sp
            )

            // Feature chips on last page
            if (currentPage == pages.lastIndex) {
                Spacer(Modifier.height(24.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    listOf("M-Pesa", "Equity", "KCB", "NCBA").forEach { service ->
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = Color.White.copy(alpha = 0.15f)
                        ) {
                            Text(
                                service,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // Page dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 24.dp)
            ) {
                pages.indices.forEach { i ->
                    Box(
                        Modifier
                            .size(if (i == currentPage) 28.dp else 8.dp, 8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (i == currentPage) Color.White
                                else Color.White.copy(alpha = 0.35f)
                            )
                    )
                }
            }

            // Primary button
            Button(
                onClick = {
                    if (currentPage < pages.lastIndex) {
                        currentPage++
                    } else {
                        smsPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.READ_SMS,
                                Manifest.permission.RECEIVE_SMS
                            )
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = PesaColors.Green700
                )
            ) {
                Text(
                    text = when {
                        currentPage < pages.lastIndex -> "Continue"
                        else -> "Grant SMS Permission & Start"
                    },
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }

            // Skip permission option on last page
            if (currentPage == pages.lastIndex) {
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = {
                    viewModel.completeOnboarding()
                    onComplete()
                }) {
                    Text(
                        "Skip — I'll add transactions manually",
                        color = Color.White.copy(alpha = 0.6f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
