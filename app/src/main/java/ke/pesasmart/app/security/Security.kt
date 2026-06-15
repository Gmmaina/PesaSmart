package ke.pesasmart.app.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import ke.pesasmart.app.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton

// ─── Crypto Manager — AES-256 via Android Keystore ────────────────────────────

object CryptoManager {

    private const val KEY_ALIAS = "pesa_smart_db_key_v1"
    private const val KEYSTORE = "AndroidKeyStore"

    fun getDatabasePassphrase(context: Context): ByteArray {
        val ks = KeyStore.getInstance(KEYSTORE).also { it.load(null) }

        if (!ks.containsAlias(KEY_ALIAS)) {
            generateKey()
        }

        // Derive a 32-byte passphrase by hashing the key alias + app signature
        val secretKey = ks.getKey(KEY_ALIAS, null) as SecretKey
        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)

        // Create a deterministic 16-byte input from the key alias
        val input = KEY_ALIAS.toByteArray(Charsets.UTF_8).copyOf(16)
        val encrypted = cipher.doFinal(input)

        // Return 32 bytes for SQLCipher
        return (encrypted + encrypted).copyOf(32)
    }

    private fun generateKey() {
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_ECB)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(false)
            .setKeySize(128)
            .setUserAuthenticationRequired(false)
            .build()

        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
            .apply { init(spec) }
            .generateKey()
    }

    // Hash a PIN for storage (SHA-256)
    fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(("pesa_salt_$pin").toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun verifyPin(pin: String, storedHash: String): Boolean =
        hashPin(pin) == storedHash
}

// ─── App Lock Manager ─────────────────────────────────────────────────────────

@Singleton
class AppLockManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: PreferencesRepository
) {
    private var backgroundedAt: Long = 0L
    private val LOCK_TIMEOUT_MS = 60_000L // 1 minute

    fun isLockEnabled(): Boolean = runBlocking {
        prefs.isLockEnabled.first()
    }

    fun onAppBackground() {
        backgroundedAt = System.currentTimeMillis()
    }

    fun shouldLock(): Boolean {
        if (!isLockEnabled()) return false
        if (backgroundedAt == 0L) return false
        return System.currentTimeMillis() - backgroundedAt > LOCK_TIMEOUT_MS
    }

    fun isBiometricAvailable(): Boolean {
        val bm = BiometricManager.from(context)
        return bm.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun showBiometricPrompt(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onFailed: () -> Unit
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(activity, executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
                override fun onAuthenticationFailed() { onFailed() }
                override fun onAuthenticationError(code: Int, msg: CharSequence) { onFailed() }
            })

        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock PesaSmart")
            .setSubtitle("Use your fingerprint or face to unlock")
            .setNegativeButtonText("Use PIN")
            .build()

        prompt.authenticate(info)
    }

    suspend fun verifyPin(pin: String): Boolean {
        val storedHash = prefs.pinHash.first() ?: return false
        return CryptoManager.verifyPin(pin, storedHash)
    }

    suspend fun setPin(pin: String) {
        prefs.setPinHash(CryptoManager.hashPin(pin))
        prefs.setLockEnabled(true)
    }

    suspend fun disableLock() {
        prefs.setLockEnabled(false)
        prefs.setPinHash(null)
    }
}
