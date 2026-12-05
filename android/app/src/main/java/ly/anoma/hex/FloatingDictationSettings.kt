package ly.anoma.hex

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import ly.anoma.hex.floating.FloatingDictationService

@Composable
internal fun FloatingDictationSettings() {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences(FloatingDictationService.PREFERENCES, Context.MODE_PRIVATE) }
    var enabled by remember { mutableStateOf(preferences.getBoolean(FloatingDictationService.ENABLED, false)) }
    var revision by remember { mutableIntStateOf(0) }
    val settings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { revision++ }
    val microphone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { revision++ }
    val (accessibility, overlay, mic) = remember(context, revision) {
        val component = ComponentName(context, FloatingDictationService::class.java)
        val manager = context.getSystemService(AccessibilityManager::class.java)
        Triple(
            manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any {
                val service = it.resolveInfo.serviceInfo
                ComponentName(service.packageName, service.name) == component
            },
            Settings.canDrawOverlays(context),
            context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
    }
    Card {
        Toggle(stringResource(R.string.floating_title), stringResource(R.string.floating_detail), enabled,
            noteLines = Int.MAX_VALUE) {
            preferences.edit().putBoolean(FloatingDictationService.ENABLED, it).apply()
            enabled = it
            revision++
        }
        if (enabled) {
            Rule()
            Entry(stringResource(R.string.floating_accessibility), stringResource(R.string.floating_access_description),
                value = stringResource(if (accessibility) R.string.floating_ready else R.string.floating_allow),
                noteLines = Int.MAX_VALUE, action = { settings.launch(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
            Rule()
            Entry(stringResource(R.string.floating_overlay), stringResource(R.string.floating_overlay_description),
                value = stringResource(if (overlay) R.string.floating_ready else R.string.floating_allow),
                noteLines = Int.MAX_VALUE, action = {
                    settings.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", context.packageName, null)))
                })
            Rule()
            Entry(stringResource(R.string.floating_microphone),
                value = stringResource(if (mic) R.string.floating_ready else R.string.floating_allow),
                action = { microphone.launch(Manifest.permission.RECORD_AUDIO) })
        }
    }
}
