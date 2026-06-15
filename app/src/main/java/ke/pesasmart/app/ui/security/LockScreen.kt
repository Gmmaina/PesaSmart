package ke.pesasmart.app.ui.security

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import ke.pesasmart.app.security.AppLockManager
import ke.pesasmart.app.ui.theme.PesaColors
import kotlinx.coroutines.launch

@Composable
fun LockScreen(
    onUnlocked: () -> Unit,
    lockManager: AppLockManager
) {
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var failedAttempts by remember { mutableStateOf(0) }
    val maxPin = 4
    val maxAttempts = 5

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(PesaColors.Green800, PesaColors.Green700)))
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Logo / icon
        Text("🔐", style = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp))
        Spacer(Modifier.height(16.dp))

        Text(
            "PesaSmart",
            style = MaterialTheme.typography.headlineLarge,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))

        Text(
            "Enter your PIN to continue",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.7f)
        )

        Spacer(Modifier.height(48.dp))

        // PIN dots indicator
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            repeat(maxPin) { i ->
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(
                            if (i < pin.length) Color.White
                            else Color.White.copy(alpha = 0.3f),
                            RoundedCornerShape(8.dp)
                        )
                )
            }
        }

        // Error message
        error?.let { msg ->
            Spacer(Modifier.height(12.dp))
            Text(
                msg,
                color = Color(0xFFFF8A80),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(48.dp))

        // Numpad
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫")
        val grid = keys.chunked(3)

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            grid.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    row.forEach { key ->
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            if (key.isEmpty()) {
                                Spacer(Modifier.size(72.dp))
                            } else {
                                Surface(
                                    onClick = {
                                        when (key) {
                                            "⌫" -> {
                                                if (pin.isNotEmpty()) {
                                                    pin = pin.dropLast(1)
                                                    error = null
                                                }
                                            }
                                            else -> {
                                                if (pin.length < maxPin) {
                                                    pin += key
                                                    error = null
                                                    if (pin.length == maxPin) {
                                                        scope.launch {
                                                            if (lockManager.verifyPin(pin)) {
                                                                onUnlocked()
                                                            } else {
                                                                failedAttempts++
                                                                error = if (failedAttempts >= maxAttempts) {
                                                                    "Too many failed attempts"
                                                                } else {
                                                                    "Incorrect PIN (${maxAttempts - failedAttempts} attempts left)"
                                                                }
                                                                pin = ""
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.size(72.dp),
                                    shape = RoundedCornerShape(36.dp),
                                    color = Color.White.copy(alpha = if (key == "⌫") 0.05f else 0.12f)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = key,
                                            color = Color.White,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Biometric option
        if (lockManager.isBiometricAvailable()) {
            Spacer(Modifier.height(32.dp))
            TextButton(onClick = { /* trigger biometric from activity context */ }) {
                Text(
                    "Use fingerprint / face instead",
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
