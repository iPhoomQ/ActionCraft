package com.example.data

import androidx.annotation.Keep

@Keep
enum class ActionType {
    FLASHLIGHT,
    VIBRATE,
    TTS_SPEAK,
    NOTIFICATION,
    COPY_CLIPBOARD,
    PLAY_TONE,
    SPEAK_BATTERY,
    SCREEN_TORCH,
    OPEN_INTENT
}

@Keep
data class PhoneAction(
    val type: ActionType,
    val durationMs: Long = 2000L,
    val durationSeconds: Int = 5,
    val blinkCount: Int = 1,
    val pattern: String = "short", // "short", "long", "sos", "double"
    val textToSpeak: String = "",
    val title: String = "",
    val message: String = "",
    val textToCopy: String = "",
    val toneType: String = "beep", // "beep", "alarm", "chime"
    val includeHealth: Boolean = true,
    val colorHex: String = "#FFFFFF",
    val intentTarget: String = "", // "camera", "dialer", "settings", "share"
    val extraData: String = ""
)
