package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.SmartButton
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

object IconHelper {
    fun getIconByName(name: String): ImageVector {
        return when (name.lowercase()) {
            "flash", "flashlight", "torch" -> Icons.Default.FlashOn
            "vibrate", "haptic" -> Icons.Default.Vibration
            "speaker", "tts", "voice", "audio" -> Icons.Default.VolumeUp
            "notification", "alert" -> Icons.Default.NotificationsActive
            "clipboard", "copy" -> Icons.Default.ContentCopy
            "battery", "power" -> Icons.Default.BatteryChargingFull
            "brightness" -> Icons.Default.Brightness7
            "torch_screen", "screen" -> Icons.Default.LightMode
            "camera" -> Icons.Default.PhotoCamera
            "phone", "dialer" -> Icons.Default.Phone
            "alarm", "sos" -> Icons.Default.Warning
            else -> Icons.Default.SmartButton
        }
    }
}
