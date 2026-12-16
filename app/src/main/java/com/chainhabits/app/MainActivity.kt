package com.chainhabits.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.lifecycleScope
import com.chainhabits.app.notify.Reminders
import com.chainhabits.app.ui.HabitNavHost
import com.chainhabits.app.ui.theme.HabitTrackerTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val requestNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        askForNotificationsIfNeeded()

        // Last line of defence for alarms the system dropped without telling us - a
        // force-stop leaves no broadcast to listen for. Idempotent: re-arming an alarm that
        // is already set replaces it with itself.
        lifecycleScope.launch { Reminders.rescheduleAll(applicationContext) }

        setContent {
            HabitTrackerTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HabitNavHost()
                }
            }
        }
    }

    /**
     * Folds the clusters once the app is out of sight, so it always opens on the short list.
     *
     * Here rather than in the home screen because the app can be left from any screen, and
     * on stop rather than on start so that nothing is seen closing. A rotation also stops
     * the activity, but the user has not gone anywhere.
     */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) (application as HabitApplication).openClusters.foldAll()
    }

    /**
     * Asks for notification permission once, on the first launch that needs it.
     *
     * Asking on every launch achieved nothing: Android stops showing the dialog after two
     * refusals and auto-denies silently, so the repeat attempts only ever fired a
     * pointless activity result. Remembering that we asked makes that explicit instead of
     * relying on the platform to absorb it.
     *
     * The permission is only a gate on reminders, which not every habit has, so nothing
     * here blocks or nags. A refusal leaves reminders inert until it is granted in system
     * settings - worth surfacing where a reminder time is actually set, rather than here.
     */
    private fun askForNotificationsIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return

        val granted =
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        if (granted) return

        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        if (prefs.getBoolean(KEY_ASKED_NOTIFICATIONS, false)) return
        prefs.edit { putBoolean(KEY_ASKED_NOTIFICATIONS, true) }

        requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private companion object {
        const val PREFS = "chainhabits"
        const val KEY_ASKED_NOTIFICATIONS = "askedNotifications"
    }
}
