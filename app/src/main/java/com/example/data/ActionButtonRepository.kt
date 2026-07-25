package com.example.data

import com.example.data.db.ActionButtonDao
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class ActionButtonRepository(private val dao: ActionButtonDao) {

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val type = Types.newParameterizedType(List::class.java, PhoneAction::class.java)
    private val jsonAdapter = moshi.adapter<List<PhoneAction>>(type)

    val allButtons: Flow<List<ActionButtonEntity>> = dao.getAllButtons()

    fun serializeActions(actions: List<PhoneAction>): String {
        return jsonAdapter.toJson(actions)
    }

    fun deserializeActions(actionsJson: String): List<PhoneAction> {
        return try {
            jsonAdapter.fromJson(actionsJson) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun saveButton(button: ActionButtonEntity): Long {
        return dao.insertButton(button)
    }

    suspend fun updateButton(button: ActionButtonEntity) {
        dao.updateButton(button)
    }

    suspend fun deleteButton(id: Int) {
        dao.deleteButtonById(id)
    }

    suspend fun incrementUsage(id: Int) {
        dao.incrementUsage(id)
    }

    suspend fun toggleFavorite(id: Int) {
        dao.toggleFavorite(id)
    }

    suspend fun prepopulateDefaultButtonsIfEmpty() {
        val current = allButtons.first()
        if (current.isEmpty()) {
            val defaults = listOf(
                ActionButtonEntity(
                    title = "Flashlight SOS Beacon",
                    description = "Flashes camera LED 5 times, pulses SOS haptics, and plays warning alarm tone",
                    iconName = "flash",
                    colorHex = "#FF3D00",
                    category = "Emergency",
                    actionsJson = serializeActions(
                        listOf(
                            PhoneAction(type = ActionType.VIBRATE, pattern = "sos"),
                            PhoneAction(type = ActionType.FLASHLIGHT, durationMs = 400L, blinkCount = 5),
                            PhoneAction(type = ActionType.PLAY_TONE, toneType = "alarm"),
                            PhoneAction(type = ActionType.NOTIFICATION, title = "SOS Signal Sent", message = "Flashlight SOS beacon triggered.")
                        )
                    ),
                    isFavorite = true
                ),
                ActionButtonEntity(
                    title = "Read Clipboard Aloud",
                    description = "Uses Text-to-Speech to read your current copied text out loud",
                    iconName = "speaker",
                    colorHex = "#7C4DFF",
                    category = "Productivity",
                    actionsJson = serializeActions(
                        listOf(
                            PhoneAction(type = ActionType.VIBRATE, pattern = "short"),
                            PhoneAction(type = ActionType.TTS_SPEAK, textToSpeak = "clipboard")
                        )
                    ),
                    isFavorite = true
                ),
                ActionButtonEntity(
                    title = "Speak Battery Status",
                    description = "Checks current battery percentage and speaks health status clearly",
                    iconName = "battery",
                    colorHex = "#00E676",
                    category = "Utility",
                    actionsJson = serializeActions(
                        listOf(
                            PhoneAction(type = ActionType.SPEAK_BATTERY, includeHealth = true)
                        )
                    )
                ),
                ActionButtonEntity(
                    title = "Max Brightness Screen Torch",
                    description = "Displays max brightness white torch screen for night illumination",
                    iconName = "torch_screen",
                    colorHex = "#FFD600",
                    category = "Utility",
                    actionsJson = serializeActions(
                        listOf(
                            PhoneAction(type = ActionType.SCREEN_TORCH, colorHex = "#FFFFFF", durationSeconds = 8)
                        )
                    )
                ),
                ActionButtonEntity(
                    title = "Quick Safety Check-in",
                    description = "Copies safety message to clipboard, plays soft chime, and posts notification",
                    iconName = "notification",
                    colorHex = "#00B0FF",
                    category = "Emergency",
                    actionsJson = serializeActions(
                        listOf(
                            PhoneAction(type = ActionType.COPY_CLIPBOARD, textToCopy = "I have arrived safely at my destination."),
                            PhoneAction(type = ActionType.PLAY_TONE, toneType = "chime"),
                            PhoneAction(type = ActionType.NOTIFICATION, title = "Safety Check-in Copied", message = "Message: 'I have arrived safely' ready to paste.")
                        )
                    )
                )
            )

            for (button in defaults) {
                dao.insertButton(button)
            }
        }
    }
}
