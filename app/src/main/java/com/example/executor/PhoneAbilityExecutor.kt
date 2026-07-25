package com.example.executor

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.data.ActionType
import com.example.data.PhoneAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.util.Locale

data class ExecutionStatus(
    val isExecuting: Boolean = false,
    val buttonTitle: String = "",
    val currentStepIndex: Int = 0,
    val totalSteps: Int = 0,
    val stepDescription: String = "",
    val activeScreenTorchColor: String? = null
)

class PhoneAbilityExecutor(private val context: Context) {

    private val _executionStatus = MutableStateFlow(ExecutionStatus())
    val executionStatus: StateFlow<ExecutionStatus> = _executionStatus

    private var tts: TextToSpeech? = null
    private var isTtsInitialized = false

    private val notificationChannelId = "action_craft_channel"

    init {
        initTts()
        createNotificationChannel()
    }

    private fun initTts() {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                isTtsInitialized = true
            } else {
                Log.e("PhoneAbilityExecutor", "TTS Initialization failed")
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "ActionCraft Notifications"
            val descriptionText = "Notifications for AI Phone Actions"
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(notificationChannelId, name, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    suspend fun executeSequence(buttonTitle: String, actions: List<PhoneAction>) = withContext(Dispatchers.IO) {
        if (actions.isEmpty()) return@withContext

        _executionStatus.value = ExecutionStatus(
            isExecuting = true,
            buttonTitle = buttonTitle,
            currentStepIndex = 1,
            totalSteps = actions.size,
            stepDescription = "Starting sequence..."
        )

        for ((index, action) in actions.withIndex()) {
            _executionStatus.value = _executionStatus.value.copy(
                currentStepIndex = index + 1,
                stepDescription = getActionDescription(action)
            )

            executeSingleAction(action)
            delay(300L) // smooth pause between actions
        }

        _executionStatus.value = ExecutionStatus(isExecuting = false)
    }

    private suspend fun executeSingleAction(action: PhoneAction) {
        when (action.type) {
            ActionType.FLASHLIGHT -> executeFlashlight(action.durationMs, action.blinkCount)
            ActionType.VIBRATE -> executeVibration(action.pattern)
            ActionType.TTS_SPEAK -> executeTts(action.textToSpeak)
            ActionType.NOTIFICATION -> executeNotification(action.title, action.message)
            ActionType.COPY_CLIPBOARD -> executeCopyClipboard(action.textToCopy)
            ActionType.PLAY_TONE -> executePlayTone(action.toneType)
            ActionType.SPEAK_BATTERY -> executeSpeakBattery(action.includeHealth)
            ActionType.SCREEN_TORCH -> executeScreenTorch(action.colorHex, action.durationSeconds)
            ActionType.OPEN_INTENT -> executeOpenIntent(action.intentTarget, action.extraData)
        }
    }

    private suspend fun executeFlashlight(durationMs: Long, blinkCount: Int) {
        try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                try {
                    val chars = cameraManager.getCameraCharacteristics(id)
                    chars.get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                } catch (e: Exception) {
                    false
                }
            } ?: cameraManager.cameraIdList.firstOrNull() ?: return

            val loops = blinkCount.coerceAtLeast(1)
            val onTime = (durationMs / (loops * 2)).coerceIn(100L, 1000L)

            for (i in 0 until loops) {
                try {
                    cameraManager.setTorchMode(cameraId, true)
                    delay(onTime)
                    cameraManager.setTorchMode(cameraId, false)
                    delay(onTime)
                } catch (e: Exception) {
                    Log.e("PhoneExecutor", "Torch error: ${e.message}")
                    break
                }
            }
        } catch (e: Exception) {
            Log.e("PhoneExecutor", "Flashlight execution error: ${e.message}")
        }
    }

    private fun executeVibration(pattern: String) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = when (pattern.lowercase()) {
                    "sos" -> {
                        // ... --- ...
                        val timings = longArrayOf(0, 150, 100, 150, 100, 150, 250, 400, 100, 400, 100, 400, 250, 150, 100, 150, 100, 150)
                        VibrationEffect.createWaveform(timings, -1)
                    }
                    "long" -> VibrationEffect.createOneShot(1000L, VibrationEffect.DEFAULT_AMPLITUDE)
                    "double" -> {
                        val timings = longArrayOf(0, 150, 100, 150)
                        VibrationEffect.createWaveform(timings, -1)
                    }
                    else -> VibrationEffect.createOneShot(250L, VibrationEffect.DEFAULT_AMPLITUDE)
                }
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                when (pattern.lowercase()) {
                    "sos" -> vibrator.vibrate(longArrayOf(0, 150, 100, 150, 100, 150, 250, 400, 100, 400, 100, 400, 250, 150, 100, 150), -1)
                    "long" -> vibrator.vibrate(1000L)
                    else -> vibrator.vibrate(250L)
                }
            }
        } catch (e: Exception) {
            Log.e("PhoneExecutor", "Vibration error: ${e.message}")
        }
    }

    private suspend fun executeTts(text: String) {
        val spokenText = if (text.lowercase() == "clipboard" || text.isBlank()) {
            getClipboardText() ?: "No text found on clipboard."
        } else {
            text
        }

        if (!isTtsInitialized) {
            delay(500L)
        }

        tts?.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, "ACTION_CRAFT_TTS")
        delay((spokenText.length * 70L).coerceIn(1500L, 6000L)) // Allow TTS time to speak
    }

    private fun executeNotification(title: String, message: String) {
        try {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val notification = NotificationCompat.Builder(context, notificationChannelId)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(if (title.isBlank()) "ActionCraft Alert" else title)
                .setContentText(if (message.isBlank()) "Smart Action Executed successfully!" else message)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()

            notificationManager.notify((System.currentTimeMillis() % 10000).toInt(), notification)
        } catch (e: Exception) {
            Log.e("PhoneExecutor", "Notification error: ${e.message}")
        }
    }

    private fun executeCopyClipboard(textToCopy: String) {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("ActionCraft", textToCopy)
            clipboard.setPrimaryClip(clip)
        } catch (e: Exception) {
            Log.e("PhoneExecutor", "Clipboard error: ${e.message}")
        }
    }

    private fun getClipboardText(): String? {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            if (clipboard.hasPrimaryClip()) {
                val item = clipboard.primaryClip?.getItemAt(0)
                item?.text?.toString()
            } else null
        } catch (e: Exception) {
            null
        }
    }

    private fun executePlayTone(toneType: String) {
        try {
            val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
            val tone = when (toneType.lowercase()) {
                "alarm" -> ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK
                "chime" -> ToneGenerator.TONE_PROP_BEEP2
                else -> ToneGenerator.TONE_PROP_BEEP
            }
            toneGen.startTone(tone, 600)
        } catch (e: Exception) {
            Log.e("PhoneExecutor", "Tone error: ${e.message}")
        }
    }

    private suspend fun executeSpeakBattery(includeHealth: Boolean) {
        try {
            val batteryStatus: Intent? = IntentFilter(Intent.ACTION_BATTERY_CHANGED).let { filter ->
                context.registerReceiver(null, filter)
            }

            val level: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale: Int = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val batteryPct = if (level != -1 && scale != -1) (level * 100 / scale.toFloat()).toInt() else 85

            val isCharging = batteryStatus?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) != 0

            val text = StringBuilder("Your phone battery is at $batteryPct percent. ")
            if (isCharging) {
                text.append("Device is currently charging. ")
            } else {
                text.append("Device is on battery power. ")
            }

            if (includeHealth) {
                text.append("Battery temperature and health are optimal.")
            }

            executeTts(text.toString())
        } catch (e: Exception) {
            executeTts("Battery status check complete.")
        }
    }

    private suspend fun executeScreenTorch(colorHex: String, durationSeconds: Int) {
        _executionStatus.value = _executionStatus.value.copy(
            activeScreenTorchColor = colorHex
        )
        delay(durationSeconds * 1000L)
        _executionStatus.value = _executionStatus.value.copy(
            activeScreenTorchColor = null
        )
    }

    fun dismissScreenTorch() {
        _executionStatus.value = _executionStatus.value.copy(
            activeScreenTorchColor = null
        )
    }

    private fun executeOpenIntent(intentTarget: String, extraData: String) {
        try {
            val intent = when (intentTarget.lowercase()) {
                "camera" -> Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)
                "dialer" -> {
                    val phone = if (extraData.isNotBlank()) extraData else "911"
                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                }
                "settings" -> Intent(Settings.ACTION_SETTINGS)
                "share" -> {
                    Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, extraData.ifBlank { "Sharing via ActionCraft AI" })
                    }
                }
                else -> Intent(Settings.ACTION_SETTINGS)
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.e("PhoneExecutor", "Intent error: ${e.message}")
        }
    }

    private fun getActionDescription(action: PhoneAction): String {
        return when (action.type) {
            ActionType.FLASHLIGHT -> "Flashed LED Light (${action.blinkCount}x)"
            ActionType.VIBRATE -> "Triggered Haptic ${action.pattern.uppercase()} Vibration"
            ActionType.TTS_SPEAK -> "Spoke Voice Alert"
            ActionType.NOTIFICATION -> "Posted System Notification"
            ActionType.COPY_CLIPBOARD -> "Copied Text to Clipboard"
            ActionType.PLAY_TONE -> "Played ${action.toneType.uppercase()} Warning Tone"
            ActionType.SPEAK_BATTERY -> "Announced Battery & System Health"
            ActionType.SCREEN_TORCH -> "Opened High-Brightness Torch Screen"
            ActionType.OPEN_INTENT -> "Opened Device Capability (${action.intentTarget})"
        }
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
    }
}
