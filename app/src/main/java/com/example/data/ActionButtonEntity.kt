package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "action_buttons")
data class ActionButtonEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val title: String,
    val description: String,
    val iconName: String, // "flash", "vibrate", "speaker", "notification", "clipboard", "battery", "brightness", "torch_screen", "camera", "phone", "alarm"
    val colorHex: String,
    val actionsJson: String, // JSON string representing List<PhoneAction>
    val category: String = "General", // "Emergency", "Productivity", "Utility", "System"
    val createdTimestamp: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
    val usageCount: Int = 0
)
