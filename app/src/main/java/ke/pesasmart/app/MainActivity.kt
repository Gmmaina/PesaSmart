package ke.pesasmart.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import ke.pesasmart.app.domain.repository.PreferencesRepository
import ke.pesasmart.app.navigation.PesaNavGraph
import ke.pesasmart.app.navigation.Screen
import ke.pesasmart.app.security.AppLockManager
import ke.pesasmart.app.ui.security.LockScreen
import ke.pesasmart.app.ui.theme.PesaSmartTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import kotlin.getValue

// ─── MainViewModel ────────────────────────────────────────────────────────────

@HiltViewModel
class MainViewModel @Inject constructor(
    prefs: PreferencesRepository
) : ViewModel() {
    val isOnboardingComplete: StateFlow<Boolean> =
        prefs.isOnboardingComplete.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), false
        )
}

// ─── MainActivity ─────────────────────────────────────────────────────────────

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var lockManager: AppLockManager

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Prevent screenshots in release builds
        if (BuildConfig.SECURE_SCREEN) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        }

        setContent {
            PesaSmartTheme {
                val isOnboardingComplete by viewModel.isOnboardingComplete.collectAsStateWithLifecycle()
                var isLocked by remember { mutableStateOf(lockManager.isLockEnabled()) }

                LifecycleResumeEffect(Unit) {
                    if (lockManager.shouldLock()) {
                        isLocked = true
                    }
                    onPauseOrDispose { }
                }

                Surface(modifier = Modifier.fillMaxSize()) {
                    when {
                        isLocked -> {
                            LockScreen(
                                onUnlocked = { isLocked = false },
                                lockManager = lockManager
                            )
                        }
                        else -> {
                            val startDest = if (isOnboardingComplete)
                                Screen.Dashboard.route
                            else
                                Screen.Onboarding.route
                            PesaNavGraph(startDestination = startDest)
                        }
                    }
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        lockManager.onAppBackground()
    }
}
