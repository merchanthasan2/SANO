package com.sano.fasting

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.sano.fasting.ui.SanoRoot
import com.sano.fasting.ui.SanoViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private val vm: SanoViewModel by viewModels { SanoViewModel.Factory }

    private var locked by mutableStateOf(false)
    private var pendingAction by mutableStateOf<String?>(null)
    private var lastStoppedAt = 0L
    private var authInProgress = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        splash.setKeepOnScreenCondition { vm.settings.value == null }

        locked = savedInstanceState?.getBoolean(KEY_LOCKED) ?: false
        if (savedInstanceState == null) {
            pendingAction = intent?.action?.takeIf { it in HANDLED_ACTIONS }
            lifecycleScope.launch {
                if (vm.settings.filterNotNull().first().appLock) locked = true
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.settings.filterNotNull().map { it.blockScreenshots }.distinctUntilChanged().collect { secure ->
                    if (secure) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                    else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }

        setContent {
            SanoRoot(
                vm = vm,
                locked = locked,
                onUnlock = ::authenticate,
                pendingAction = pendingAction,
                consumeAction = { pendingAction = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.action?.takeIf { it in HANDLED_ACTIONS }?.let { pendingAction = it }
    }

    override fun onStart() {
        super.onStart()
        val s = vm.settings.value
        if (s != null && s.appLock && lastStoppedAt > 0 &&
            System.currentTimeMillis() - lastStoppedAt >= s.lockTimeoutSec * 1000L
        ) locked = true
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !authInProgress) lastStoppedAt = System.currentTimeMillis()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_LOCKED, locked)
    }

    private fun authenticate() {
        if (authInProgress) return
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            // No screen lock is set up on the device any more, so there is nothing to verify against.
            locked = false
            vm.toast("Set up a screen lock on your phone to keep VitaSync protected")
            return
        }
        authInProgress = true
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                authInProgress = false
                locked = false
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                authInProgress = false
            }
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock VitaSync")
                .setSubtitle("Your health data is protected")
                .setAllowedAuthenticators(authenticators)
                .build()
        )
    }

    companion object {
        private const val KEY_LOCKED = "locked"
        const val ACTION_TOGGLE_FAST = "com.sano.fasting.action.TOGGLE_FAST"
        const val ACTION_LOG_WEIGHT = "com.sano.fasting.action.LOG_WEIGHT"
        const val ACTION_LOG_MEAL = "com.sano.fasting.action.LOG_MEAL"
        const val ACTION_ADD_WATER = "com.sano.fasting.action.ADD_WATER"
        const val ACTION_OPEN_HEALTH = "com.sano.fasting.action.OPEN_HEALTH"
        const val ACTION_OPEN_MEDS = "com.sano.fasting.action.OPEN_MEDS"
        const val ACTION_OPEN_SUMMARY = "com.sano.fasting.action.OPEN_SUMMARY"
        const val ACTION_HEALTH_RATIONALE = "androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE"
        const val ACTION_VIEW_HEALTH_USAGE = "android.intent.action.VIEW_PERMISSION_USAGE"
        val HANDLED_ACTIONS = setOf(
            ACTION_TOGGLE_FAST, ACTION_LOG_WEIGHT, ACTION_LOG_MEAL, ACTION_ADD_WATER,
            ACTION_OPEN_HEALTH, ACTION_OPEN_MEDS, ACTION_OPEN_SUMMARY, ACTION_HEALTH_RATIONALE, ACTION_VIEW_HEALTH_USAGE,
        )
    }
}
