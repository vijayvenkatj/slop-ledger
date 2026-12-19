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
import com.paperledger.ui.LockScreen
import com.paperledger.ui.MainViewModel
import com.paperledger.ui.OpenRequest
import kotlinx.coroutines.launch
import androidx.compose.runtime.CompositionLocalProvider
import com.paperledger.core.design.LocalHaptics
import com.paperledger.ui.rememberPlatformHaptics

class MainActivity : ComponentActivity() {

    /** A notification tap waiting to be handled by the composition (survives recomposition). */
    private var pendingOpen by mutableStateOf<OpenRequest?>(null)

    /** True while the lock gate must be shown (cold start with app lock on, or after a long pause). */
    private var locked by mutableStateOf(false)

    /** True until the first settings read on a fresh activity: if app lock is on, lock before drawing. */
    private var coldLockPending = true

    /** When the activity last went to the background; used for the short grace period. */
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
            val vm: MainViewModel = viewModel(factory = MainViewModel.Factory(application as PaperLedgerApp))
            val prefs by container.settings.settings.collectAsState(initial = null)
            val enabled = prefs?.appLockEnabled == true

            // First real settings read: when app lock is on, keep the gate up from the very first
            // frame (the ledger is never composed beneath it, not even for a flash). Keyed on
            // the settings value itself and guarded by coldLockPending, so it only decides once.
            LaunchedEffect(prefs) {
                val first = prefs ?: return@LaunchedEffect
                if (coldLockPending) {
                    coldLockPending = false
                    if (first.appLockEnabled) locked = true
                }
            }
            // Protects screenshots and the Recents preview whenever app lock is on.
            LaunchedEffect(enabled) {
                if (enabled) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }

            // Haptics are provided above the lock gate too, so its Unlock button stays tactile.
            val platformHaptics = rememberPlatformHaptics(vm.haptics)
            CompositionLocalProvider(LocalHaptics provides platformHaptics) {
                LedgerTheme {
                    when {
                        // A few milliseconds of bare paper while settings load — never a flash of data.
                        prefs == null -> Box(Modifier.fillMaxSize().background(Ledger.Bg))
                        enabled && (locked || coldLockPending) -> LockScreen(
                            onUnlock = { authenticate { ok -> if (ok) locked = false } },
                        )
                        else -> LedgerApp(
                            vm = vm,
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
        val stoppedAt = stoppedAtMillis
        stoppedAtMillis = 0L
        // Back after a real pause (not a quick detour to a file picker): ask for the screen lock.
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

    /** Asks for the device screen lock (PIN, pattern, password or biometric, per the phone's setup). */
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
        /** Returning within this window (e.g. from a file picker) doesn't re-prompt for the lock. */
        const val LOCK_GRACE_MS = 30_000L
    }
}
