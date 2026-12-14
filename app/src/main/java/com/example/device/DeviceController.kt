package com.example.device

import android.Manifest
import android.app.ActivityManager
import android.app.KeyguardManager
import android.app.NotificationManager
import android.app.admin.DevicePolicyManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import androidx.core.content.ContextCompat

data class InstalledAppSummary(
    val label: String,
    val packageName: String,
    val requestedPermissionsCount: Int,
    val isDebuggable: Boolean,
    val isSystemApp: Boolean
)

data class DeviceTelemetry(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val availableRamMb: Long,
    val totalRamMb: Long,
    val freeStorageGb: Double,
    val totalStorageGb: Double,
    val cpuCores: Int,
    val androidVersion: String,
    val deviceModel: String,
    val isScreenLocked: Boolean,
    val appFootprintKb: Long
)

data class PermissionMatrixStatus(
    val microphoneGranted: Boolean,
    val notificationsGranted: Boolean,
    val deviceAdminActive: Boolean,
    val accessibilityActive: Boolean,
    val assistantRoleHeld: Boolean,
    val alwaysActiveRunning: Boolean,
    val torchOn: Boolean
) {
    val allRuntimeGranted: Boolean
        get() = microphoneGranted && notificationsGranted

    val assistantUiGranted: Boolean
        get() = deviceAdminActive && accessibilityActive

    val isActivationGateSatisfied: Boolean
        get() = allRuntimeGranted && assistantUiGranted
}

class DeviceController(private val context: Context) {

    private var torchEnabled = false
    private val adminComponent by lazy {
        ComponentName(context, SaraDeviceAdminReceiver::class.java)
    }

    fun getPermissionMatrix(): PermissionMatrixStatus {
        val mic = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val adminActive = dpm.isAdminActive(adminComponent)
        val a11yActive = SaraAccessibilityService.instance != null ||
            SaraAccessibilityService.isConnected.value
        val assistantRole = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val rm = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager
                rm?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
            }.getOrDefault(false)
        } else {
            false
        }
        val activeService = SaraAlwaysActiveService.isRunning.value

        return PermissionMatrixStatus(
            microphoneGranted = mic,
            notificationsGranted = notif,
            deviceAdminActive = adminActive,
            accessibilityActive = a11yActive,
            assistantRoleHeld = assistantRole,
            alwaysActiveRunning = activeService,
            torchOn = torchEnabled
        )
    }

    fun requestDeviceAdminIntent(): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Grants offline screen-lock capability on voice or tap command."
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun openAccessibilitySettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun requestAssistantRoleIntent(): Intent? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_ASSISTANT) && !rm.isRoleHeld(RoleManager.ROLE_ASSISTANT)) {
                return runCatching { rm.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT) }.getOrNull()
            }
        }
        return Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
    }

    fun openAppDetailsSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun lockDeviceScreen(): Pair<Boolean, String> {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        if (dpm.isAdminActive(adminComponent)) {
            dpm.lockNow()
            return true to "Device screen locked via DevicePolicyManager."
        }
        val a11y = SaraAccessibilityService.instance
        if (a11y != null && a11y.executeLockScreen()) {
            return true to "Device screen locked via Accessibility Global Action."
        }
        return false to "Device Admin or Accessibility Service permission is required to lock the screen."
    }

    fun toggleFlashlight(): Pair<Boolean, String> {
        return runCatching {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false to "No hardware flash unit detected on this device."
            torchEnabled = !torchEnabled
            cm.setTorchMode(cameraId, torchEnabled)
            true to if (torchEnabled) "Optical torch enabled." else "Optical torch disabled."
        }.getOrElse {
            false to "Unable to toggle flashlight: ${it.message ?: "hardware unavailable"}"
        }
    }

    fun adjustAudio(mute: Boolean): String {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return if (mute) {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
            "Media audio muted offline."
        } else {
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (max * 0.65f).toInt().coerceAtLeast(1), 0)
            "Media audio restored to 65%."
        }
    }

    fun openSystemSettings(section: String): String {
        val action = when (section.lowercase()) {
            "wifi", "wi-fi", "network" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display", "brightness" -> Settings.ACTION_DISPLAY_SETTINGS
            "security", "lock" -> Settings.ACTION_SECURITY_SETTINGS
            "battery", "power" -> Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
            "sound", "audio", "dnd" -> Settings.ACTION_SOUND_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return runCatching {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "Opened system $section settings."
        }.getOrElse {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                "Opened system settings."
            }.getOrDefault("Unable to launch settings screen.")
        }
    }

    fun triggerGlobalAction(action: String): Pair<Boolean, String> {
        val a11y = SaraAccessibilityService.instance
            ?: return false to "Enable Sara AI Accessibility Service for global navigation."
        val ok = when (action) {
            "home" -> a11y.executeHome()
            "back" -> a11y.executeBack()
            "recents" -> a11y.executeRecents()
            "notifications" -> a11y.executeNotifications()
            "quick_settings" -> a11y.executeQuickSettings()
            else -> false
        }
        return ok to if (ok) "Executed global action: $action." else "System declined action: $action."
    }

    fun getLaunchableApps(): List<InstalledAppSummary> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = pm.queryIntentActivities(mainIntent, 0)
        return resolved.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName) return@mapNotNull null
            val label = info.loadLabel(pm)?.toString() ?: pkg
            val pkgInfo = runCatching {
                pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
            }.getOrNull()
            val appInfo = pkgInfo?.applicationInfo
            val isSys = ((appInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM) != 0
            val isDbg = ((appInfo?.flags ?: 0) and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            val permCount = pkgInfo?.requestedPermissions?.size ?: 0
            InstalledAppSummary(
                label = label,
                packageName = pkg,
                requestedPermissionsCount = permCount,
                isDebuggable = isDbg,
                isSystemApp = isSys
            )
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }

    fun launchAppByQuery(query: String): Pair<Boolean, String> {
        val apps = getLaunchableApps()
        val q = query.trim().lowercase()
        val match = apps.firstOrNull {
            it.label.lowercase() == q ||
                it.label.lowercase().contains(q) ||
                it.packageName.lowercase().contains(q)
        } ?: return false to "No launchable app matched \"$query\"."

        return runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(match.packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ?: return false to "${match.label} has no launch intent."
            context.startActivity(intent)
            true to "Launched ${match.label}."
        }.getOrElse {
            false to "Failed to launch ${match.label}."
        }
    }

    fun readTelemetry(): DeviceTelemetry {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val stat = StatFs(Environment.getDataDirectory().path)
        val totalBytes = stat.blockCountLong * stat.blockSizeLong
        val freeBytes = stat.availableBlocksLong * stat.blockSizeLong

        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager

        val dbFile = context.getDatabasePath("sara_encrypted_vault.db")
        val localDataBytes = (dbFile?.length() ?: 0L) +
            (context.filesDir?.walkTopDown()?.sumOf { if (it.isFile) it.length() else 0L } ?: 0L)

        return DeviceTelemetry(
            batteryPercent = pct,
            isCharging = charging,
            availableRamMb = memInfo.availMem / (1024L * 1024L),
            totalRamMb = memInfo.totalMem / (1024L * 1024L),
            freeStorageGb = freeBytes / (1024.0 * 1024.0 * 1024.0),
            totalStorageGb = totalBytes / (1024.0 * 1024.0 * 1024.0),
            cpuCores = Runtime.getRuntime().availableProcessors(),
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            isScreenLocked = km.isKeyguardLocked,
            appFootprintKb = (localDataBytes / 1024L).coerceAtLeast(1L)
        )
    }

    fun isDndAccessGranted(): Boolean {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        return nm.isNotificationPolicyAccessGranted
    }
}
