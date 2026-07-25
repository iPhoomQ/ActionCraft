package com.example.ai

import com.example.BuildConfig
import com.example.data.ActionType
import com.example.data.PhoneAction
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class GeneratedButtonResult(
    val title: String,
    val description: String,
    val iconName: String,
    val colorHex: String,
    val category: String,
    val actions: List<PhoneAction>,
    val reasoning: String
)

object GeminiActionBuilder {

    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent"

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()

    suspend fun generateButtonFromPrompt(userPrompt: String): GeneratedButtonResult = withContext(Dispatchers.IO) {
        val apiKey = try {
            BuildConfig.GEMINI_API_KEY
        } catch (e: Throwable) {
            ""
        }

        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            // Provide intelligent fallback button generation if API key is not configured
            return@withContext fallbackGeneration(userPrompt, "Gemini API Key is not configured in Secrets. Generated custom action locally.")
        }

        val systemInstructionText = """
            You are an AI Mobile Phone Ability Engineer for Android devices.
            Your job is to analyze the user's specific intent or need (e.g., 'I need a button when walking home at night', 'Make a button to speak my battery and copy emergency contact', 'A button to read my clipboard out loud') and construct a customized smart button with a sequence of phone actions.

            Available Action Types:
            1. FLASHLIGHT: durationMs (e.g. 3000), blinkCount (e.g. 1 to 10)
            2. VIBRATE: pattern ("short", "long", "sos", "double")
            3. TTS_SPEAK: textToSpeak (e.g. "clipboard" or custom spoken phrase)
            4. NOTIFICATION: title, message
            5. COPY_CLIPBOARD: textToCopy
            6. PLAY_TONE: toneType ("beep", "alarm", "chime")
            7. SPEAK_BATTERY: includeHealth (true/false)
            8. SCREEN_TORCH: colorHex (e.g. "#FFFFFF"), durationSeconds (e.g. 5)
            9. OPEN_INTENT: intentTarget ("camera", "dialer", "settings", "share"), extraData (e.g. phone number or URL)

            Available iconNames: ["flash", "vibrate", "speaker", "notification", "clipboard", "battery", "brightness", "torch_screen", "camera", "phone", "alarm"]
            Available categories: ["Emergency", "Productivity", "Utility", "System"]

            Return strictly a JSON object with this format:
            {
              "title": "Short catchy title (max 25 chars)",
              "description": "Clear functional description",
              "iconName": "one of the iconNames",
              "colorHex": "#FF5252",
              "category": "one of categories",
              "actions": [
                 {
                   "type": "FLASHLIGHT",
                   "durationMs": 3000,
                   "blinkCount": 3
                 },
                 {
                   "type": "TTS_SPEAK",
                   "textToSpeak": "Flashlight activated"
                 }
              ],
              "reasoning": "Explanation of why these capabilities were chosen for the user's need."
            }
        """.trimIndent()

        val jsonRequestBody = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().put("text", "User request: $userPrompt"))
                    })
                })
            })
            put("systemInstruction", JSONObject().apply {
                put("parts", JSONArray().apply {
                    put(JSONObject().put("text", systemInstructionText))
                })
            })
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
                put("temperature", 0.3)
            })
        }

        val request = Request.Builder()
            .url("$BASE_URL?key=$apiKey")
            .post(jsonRequestBody.toString().toRequestBody("application/json".toMediaType()))
            .build()

        try {
            val response = okHttpClient.newCall(request).execute()
            val responseBody = response.body?.string()

            if (!response.isSuccessful || responseBody.isNullOrEmpty()) {
                return@withContext fallbackGeneration(userPrompt, "Gemini call unsuccessful (${response.code}). Generated action locally.")
            }

            val jsonResponse = JSONObject(responseBody)
            val candidates = jsonResponse.optJSONArray("candidates")
            if (candidates == null || candidates.length() == 0) {
                return@withContext fallbackGeneration(userPrompt, "No AI response candidates received.")
            }

            val content = candidates.getJSONObject(0).optJSONObject("content")
            val parts = content?.optJSONArray("parts")
            val rawText = parts?.getJSONObject(0)?.optString("text") ?: ""

            return@withContext parseGeminiJson(rawText, userPrompt)
        } catch (e: Exception) {
            return@withContext fallbackGeneration(userPrompt, "Error calling Gemini API: ${e.localizedMessage}")
        }
    }

    private fun parseGeminiJson(rawText: String, originalPrompt: String): GeneratedButtonResult {
        return try {
            val cleanedJson = rawText.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val obj = JSONObject(cleanedJson)

            val title = obj.optString("title", "Smart Custom Button")
            val description = obj.optString("description", "Custom phone ability button")
            val iconName = obj.optString("iconName", "flash")
            val colorHex = obj.optString("colorHex", "#7C4DFF")
            val category = obj.optString("category", "Utility")
            val reasoning = obj.optString("reasoning", "Created to match your request.")

            val actionsArray = obj.optJSONArray("actions") ?: JSONArray()
            val actionsList = mutableListOf<PhoneAction>()

            for (i in 0 until actionsArray.length()) {
                val actionObj = actionsArray.getJSONObject(i)
                val typeStr = actionObj.optString("type", "VIBRATE")
                val actionType = try {
                    ActionType.valueOf(typeStr)
                } catch (e: Exception) {
                    ActionType.VIBRATE
                }

                actionsList.add(
                    PhoneAction(
                        type = actionType,
                        durationMs = actionObj.optLong("durationMs", 2000L),
                        durationSeconds = actionObj.optInt("durationSeconds", 5),
                        blinkCount = actionObj.optInt("blinkCount", 1),
                        pattern = actionObj.optString("pattern", "short"),
                        textToSpeak = actionObj.optString("textToSpeak", ""),
                        title = actionObj.optString("title", "Notification"),
                        message = actionObj.optString("message", "Action triggered."),
                        textToCopy = actionObj.optString("textToCopy", ""),
                        toneType = actionObj.optString("toneType", "beep"),
                        includeHealth = actionObj.optBoolean("includeHealth", true),
                        colorHex = actionObj.optString("colorHex", "#FFFFFF"),
                        intentTarget = actionObj.optString("intentTarget", ""),
                        extraData = actionObj.optString("extraData", "")
                    )
                )
            }

            if (actionsList.isEmpty()) {
                actionsList.add(PhoneAction(type = ActionType.VIBRATE, pattern = "short"))
            }

            GeneratedButtonResult(
                title = title,
                description = description,
                iconName = iconName,
                colorHex = colorHex,
                category = category,
                actions = actionsList,
                reasoning = reasoning
            )
        } catch (e: Exception) {
            fallbackGeneration(originalPrompt, "Parsed response error: ${e.message}")
        }
    }

    private fun fallbackGeneration(prompt: String, note: String): GeneratedButtonResult {
        val lower = prompt.lowercase()
        return when {
            lower.contains("flash") || lower.contains("light") || lower.contains("dark") || lower.contains("sos") -> {
                GeneratedButtonResult(
                    title = "Flashlight Strobe & Alert",
                    description = "Flashes LED torch 3 times and plays alert tone",
                    iconName = "flash",
                    colorHex = "#FF3D00",
                    category = "Emergency",
                    actions = listOf(
                        PhoneAction(type = ActionType.FLASHLIGHT, durationMs = 500L, blinkCount = 3),
                        PhoneAction(type = ActionType.PLAY_TONE, toneType = "alarm"),
                        PhoneAction(type = ActionType.NOTIFICATION, title = "Torch Alert", message = "Flashlight strobe activated.")
                    ),
                    reasoning = "$note Created flashlight and alert tone sequence."
                )
            }
            lower.contains("speak") || lower.contains("read") || lower.contains("voice") || lower.contains("clipboard") -> {
                GeneratedButtonResult(
                    title = "Read Clipboard Out Loud",
                    description = "Reads clipboard text out loud via Text-to-Speech",
                    iconName = "speaker",
                    colorHex = "#7C4DFF",
                    category = "Productivity",
                    actions = listOf(
                        PhoneAction(type = ActionType.VIBRATE, pattern = "short"),
                        PhoneAction(type = ActionType.TTS_SPEAK, textToSpeak = "clipboard")
                    ),
                    reasoning = "$note Configured Text-To-Speech to read copied text."
                )
            }
            lower.contains("battery") || lower.contains("power") || lower.contains("charge") -> {
                GeneratedButtonResult(
                    title = "Speak Battery Status",
                    description = "Checks current battery percentage and announces status",
                    iconName = "battery",
                    colorHex = "#00E676",
                    category = "Utility",
                    actions = listOf(
                        PhoneAction(type = ActionType.SPEAK_BATTERY, includeHealth = true)
                    ),
                    reasoning = "$note Built battery monitoring and voice announcement."
                )
            }
            lower.contains("torch") || lower.contains("screen") || lower.contains("bright") -> {
                GeneratedButtonResult(
                    title = "Max Brightness Torch Screen",
                    description = "Opens full screen max brightness light canvas",
                    iconName = "torch_screen",
                    colorHex = "#FFD600",
                    category = "Utility",
                    actions = listOf(
                        PhoneAction(type = ActionType.SCREEN_TORCH, colorHex = "#FFFFFF", durationSeconds = 6)
                    ),
                    reasoning = "$note Configured screen torch canvas for night illumination."
                )
            }
            else -> {
                GeneratedButtonResult(
                    title = "Smart Action: " + prompt.take(15).capitalize(),
                    description = "Custom phone ability trigger for '$prompt'",
                    iconName = "vibrate",
                    colorHex = "#00B0FF",
                    category = "Productivity",
                    actions = listOf(
                        PhoneAction(type = ActionType.VIBRATE, pattern = "double"),
                        PhoneAction(type = ActionType.NOTIFICATION, title = "Action Executed", message = "Triggered: $prompt"),
                        PhoneAction(type = ActionType.TTS_SPEAK, textToSpeak = "Action $prompt activated.")
                    ),
                    reasoning = "$note Built multi-capability action button matching your input."
                )
            }
        }
    }
}
