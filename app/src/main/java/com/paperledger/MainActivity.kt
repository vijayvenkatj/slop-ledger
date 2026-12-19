package com.paperledger

import android.app.KeyguardManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LedgerTheme
import com.paperledger.core.reminders.Notifications
import com.paperledger.ui.LedgerApp
import com.paperledger.ui.OpenRequest
import com.paperledger.ui.lock.LockScreen
import kotlinx.coroutines.launch
import androidx.compose.runtime.CompositionLocalProvider
import com.paperledger.core.design.LocalHaptics
import com.paperledger.ui.rememberPlatformHaptics

class MainActivity : ComponentActivity() {

    private var pendingOpen by mutableStateOf<OpenRequest?>(null)

    private var locked by mutableStateOf(false)

    private var coldLockPending = true

    private var stoppedAtMillis = 0L

    private var credentialCallback: ((Boolean) -> Unit)? = null

    private val credentialLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val cb = credentialCallback
        credentialCallback = null
        cb?.invoke(result.resultCode == RESULT_OK)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        val container = (application as PaperLedgerApp).container

        setContent {
            val prefs by container.settings.settings.collectAsState(initial = null)
            val enabled = prefs?.appLockEnabled == true

            LaunchedEffect(prefs) {
                val first = prefs ?: return@LaunchedEffect
                if (coldLockPending) {
                    coldLockPending = false
                    if (first.appLockEnabled) locked = true
                }
            }
            LaunchedEffect(enabled) {
                if (enabled) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }

            val platformHaptics = rememberPlatformHaptics(container.haptics)
            CompositionLocalProvider(LocalHaptics provides platformHaptics) {
                LedgerTheme {
                    when {
                        prefs == null -> Box(Modifier.fillMaxSize().background(Ledger.Linen))
                        enabled && (locked || coldLockPending) -> LockScreen(
                            onUnlock = { authenticate { ok -> if (ok) locked = false } },
                        )
                        else -> LedgerApp(
                            container = container,
                            pendingOpen = pendingOpen,
                            onOpenConsumed = { pendingOpen = null },
                        )
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as PaperLedgerApp).container.clock.refresh()
        val stoppedAt = stoppedAtMillis
        stoppedAtMillis = 0L
        if (stoppedAt != 0L && System.currentTimeMillis() - stoppedAt >= LOCK_GRACE_MS) {
            lifecycleScope.launch {
                if ((application as PaperLedgerApp).container.settings.current().appLockEnabled) locked = true
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) stoppedAtMillis = System.currentTimeMillis()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val open = intent?.getStringExtra(Notifications.EXTRA_OPEN) ?: return
        pendingOpen = OpenRequest(
            open = open,
            autopayId = intent.getStringExtra(Notifications.EXTRA_AUTOPAY_ID),
        )
        intent.removeExtra(Notifications.EXTRA_OPEN)
        intent.removeExtra(Notifications.EXTRA_AUTOPAY_ID)
    }

    private fun authenticate(onResult: (Boolean) -> Unit) {
        val km = getSystemService(KeyguardManager::class.java)
        val intent = if (km != null && km.isDeviceSecure) {
            km.createConfirmDeviceCredentialIntent("Unlock Paper Ledger", "Confirm your screen lock")
        } else null
        if (intent == null) {
            onResult(false)
            return
        }
        credentialCallback = onResult
        try {
            credentialLauncher.launch(intent)
        } catch (_: Exception) {
            credentialCallback = null
            onResult(false)
        }
    }

    private companion object {
        const val LOCK_GRACE_MS = 30_000L
    }
}
