package com.grabsterstudios.materialx.ui.common

import com.grabsterstudios.materialx.designsystem.Space
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import androidx.core.net.toUri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.grabsterstudios.materialx.data.XNotifications
import android.Manifest
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.graphics.shapes.RoundedPolygon

/**
 * What the app needs to work while it's closed (D63): permission to post notifications (new X
 * notifications, how a held post went) and leave from battery optimization (so the notification
 * check and posts this phone holds aren't put off for hours by Doze).
 */
object BackgroundAccess {
    private const val FLAGS = "flags"
    private const val ASKED_NOTIFICATIONS = "asked_notifications"
    private const val ASKED_AT_START = "asked_background_access"

    fun notificationsAllowed(context: Context) = XNotifications.canPost(context)

    fun batteryUnrestricted(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true

    fun allGranted(context: Context) = notificationsAllowed(context) && batteryUnrestricted(context)

    /** True the first time it's called while something is missing (the startup ask happens once). */
    fun shouldAskAtStart(context: Context): Boolean {
        if (allGranted(context)) return false
        val flags = context.getSharedPreferences(FLAGS, Context.MODE_PRIVATE)
        if (flags.getBoolean(ASKED_AT_START, false)) return false
        flags.edit { putBoolean(ASKED_AT_START, true) }
        return true
    }

    internal fun askedNotificationsBefore(context: Context) =
        context.getSharedPreferences(FLAGS, Context.MODE_PRIVATE).getBoolean(ASKED_NOTIFICATIONS, false)

    internal fun markAskedNotifications(context: Context) =
        context.getSharedPreferences(FLAGS, Context.MODE_PRIVATE).edit { putBoolean(ASKED_NOTIFICATIONS, true) }

    /** Android's one-tap "Allow MaterialX to run in the background?" prompt, or the list as a fallback. */
    // Fine outside the Play Store (MaterialX ships on GitHub): it's what keeps checks and held posts on time.
    @android.annotation.SuppressLint("BatteryLife")
    fun openBatteryPrompt(context: Context) {
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:${context.packageName}".toUri())
        runCatching { context.startActivity(direct) }
            .recoverCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    }

    fun notificationSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
}

/** Why the app is asking right now: shown under the title. */
enum class BackgroundAccessReason(val text: String) {
    Startup("So you get your X notifications and posts scheduled on this phone go out on time, even while MaterialX is closed."),
    PhoneSchedule("This phone sends that post at its time. Allow both so it isn't held back while the phone sleeps, and so you hear how it went."),
}

/**
 * Asks for both in one go (D63): notifications through Android's permission prompt (or its
 * settings page once that prompt has been refused), then battery through Android's "run in the
 * background" prompt. Each row shows a check once it's allowed; the dialog closes by itself
 * when both are.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BackgroundAccessDialog(reason: BackgroundAccessReason, onDone: () -> Unit) {
    val context = LocalContext.current
    // Re-read after returning from Android's prompts and settings pages.
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
    val notifications = remember(tick) { BackgroundAccess.notificationsAllowed(context) }
    val battery = remember(tick) { BackgroundAccess.batteryUnrestricted(context) }
    LaunchedEffect(notifications, battery) { if (notifications && battery) onDone() }

    fun askBattery() {
        if (!BackgroundAccess.batteryUnrestricted(context)) BackgroundAccess.openBatteryPrompt(context)
    }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        tick++
        askBattery()
    }
    fun allow() {
        when {
            // Android 13 and up ask once with their own prompt; before that it's a switch in settings.
            !BackgroundAccess.notificationsAllowed(context) && !BackgroundAccess.askedNotificationsBefore(context) &&
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU -> {
                BackgroundAccess.markAskedNotifications(context)
                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            // Refused before: Android won't show its prompt again, so its settings page it is.
            !BackgroundAccess.notificationsAllowed(context) -> {
                runCatching { context.startActivity(BackgroundAccess.notificationSettingsIntent(context)) }
            }
            else -> askBattery()
        }
    }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Keep MaterialX working in the background?") },
        text = {
            Column {
                Text(reason.text, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.size(16.dp))
                AccessRow(Icons.Outlined.NotificationsActive, MaterialShapes.Cookie9Sided, "Notifications", "New X notifications, and how scheduled posts went", notifications)
                Spacer(Modifier.size(Space.m))
                AccessRow(Icons.Outlined.BatteryChargingFull, MaterialShapes.Cookie9Sided, "Battery Optimizations", "Turned off for MaterialX, checks and scheduled posts run on time while the phone sleeps", battery, grantedLabel = "off")
            }
        },
        confirmButton = { TextButton(onClick = ::allow) { Text(if (notifications || battery) "Allow the rest" else "Allow both") } },
        dismissButton = { TextButton(onClick = onDone) { Text("Not now") } },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AccessRow(
    icon: ImageVector, shape: RoundedPolygon, title: String, detail: String, granted: Boolean, grantedLabel: String = "on",
) {
    val scheme = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = shape.toShape(),
            color = if (granted) scheme.primary else scheme.secondaryContainer,
            contentColor = if (granted) scheme.onPrimary else scheme.onSecondaryContainer,
            modifier = Modifier.size(40.dp),
        ) { Box(contentAlignment = Alignment.Center) { Icon(if (granted) Icons.Filled.Check else icon, null, Modifier.size(20.dp)) } }
        Spacer(Modifier.width(Space.m))
        Column(Modifier.padding(end = 4.dp)) {
            Text(title + if (granted) " · $grantedLabel" else "", style = MaterialTheme.typography.titleSmallEmphasized)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}
