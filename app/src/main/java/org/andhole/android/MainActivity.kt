package org.andhole.android

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.andhole.android.core.designsystem.theme.AhThemeMode
import org.andhole.android.data.prefs.AppPreferences
import org.andhole.android.navigation.AppNavHost
import org.andhole.android.ui.theme.PiholeTheme

class MainActivity : FragmentActivity() {

    /**
     * Whether the app contents are currently allowed to show. Starts true unless the user opted
     * into biometric lock; in that case it flips to true after a successful BiometricPrompt.
     */
    private val unlocked = mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Read once on launch — the lock prompt only gates initial show; an unlocked session stays
        // unlocked until the activity is destroyed (matching every other Android app pattern).
        val lockRequired = runBlocking {
            AppPreferences(applicationContext).appLockEnabled.first()
        }
        if (lockRequired && canAuthenticate()) {
            unlocked.value = false
            promptForUnlock()
        }
        setContent {
            val ctx = LocalContext.current
            val prefs = remember { AppPreferences(ctx.applicationContext) }
            val themeMode by prefs.themeMode.collectAsState(initial = AppPreferences.DEFAULT_THEME_MODE)
            val mode = runCatching { AhThemeMode.valueOf(themeMode) }
                .getOrDefault(AhThemeMode.AUTO)
            PiholeTheme(mode = mode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    if (unlocked.value) {
                        AppNavHost()
                    } else {
                        Text(text = stringResource(R.string.unlock_required), modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
    }

    private fun canAuthenticate(): Boolean {
        val mgr = BiometricManager.from(this)
        val auth = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        return mgr.canAuthenticate(auth) == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun promptForUnlock() {
        val executor = mainExecutor
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    unlocked.value = true
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    // Lock stays engaged; finishing the activity is the safest option so the
                    // user can retry on next launch.
                    finish()
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.app_name))
            .setSubtitle("Unlock to manage on-device DNS")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            )
            .build()
        prompt.authenticate(info)
    }
}
