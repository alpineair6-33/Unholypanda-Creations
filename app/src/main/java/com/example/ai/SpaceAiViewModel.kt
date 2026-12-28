package com.example.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.RoomSessionWithSnapshots
import com.example.domain.FurnitureCatalog
import com.example.domain.RoomCalculations
import com.example.domain.RoomFurnitureItem
import com.example.domain.UnitFormatter
import com.example.domain.UnitSystem
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File

private const val TAG = "SpaceAiViewModel"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface AiInsightState {
    data object Idle : AiInsightState
    data object Loading : AiInsightState
    data class Streaming(val text: String) : AiInsightState
    data class Success(val text: String) : AiInsightState
    data class Error(val message: String) : AiInsightState
}

sealed interface AutoLayoutState {
    data object Idle : AutoLayoutState
    data object Loading : AutoLayoutState
    data class Success(val summary: String, val items: List<RoomFurnitureItem>) : AutoLayoutState
    data class Error(val message: String) : AutoLayoutState
}

class SpaceAiViewModel : ViewModel() {

    private val systemPrompt = content {
        text(
            "You are the SpaceMeasure LCARS Computer Assistant—an expert architectural, interior " +
                "layout, HVAC, painting, and flooring estimator. Give concise, practical, " +
                "structured answers using clear bullet points and exact math based on the user's " +
                "measured room dimensions. Keep responses punchy and easy to scan on mobile.",
        )
    }

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryTextModel by lazy {
        createTextModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        createTextModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val layoutSchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "One-sentence explanation of the furniture layout."),
            "items" to Schema.array(
                description = "Recommended non-overlapping furniture items positioned inside the room.",
                items = Schema.obj(
                    properties = mapOf(
                        "type" to Schema.enumeration(
                            values = FurnitureCatalog.templates.map { it.type },
                            description = "Catalog furniture type ID.",
                        ),
                        "label" to Schema.string(description = "Short readable display name."),
                        "xMeters" to Schema.double(description = "Center X position in meters within [0.3, length-0.3]."),
                        "zMeters" to Schema.double(description = "Center Z position in meters within [0.3, width-0.3]."),
                        "rotationDeg" to Schema.double(description = "Rotation in degrees (0, 90, 180, or 270)."),
                    ),
                ),
            ),
        ),
    )

    private fun createLayoutModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = layoutSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
        )

    private val primaryLayoutModel by lazy {
        createLayoutModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackLayoutModel by lazy {
        createLayoutModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val _insightState = MutableStateFlow<AiInsightState>(AiInsightState.Idle)
    val insightState: StateFlow<AiInsightState> = _insightState.asStateFlow()

    private val _autoLayoutState = MutableStateFlow<AutoLayoutState>(AutoLayoutState.Idle)
    val autoLayoutState: StateFlow<AutoLayoutState> = _autoLayoutState.asStateFlow()

    fun resetInsight() {
        _insightState.value = AiInsightState.Idle
    }

    fun resetAutoLayout() {
        _autoLayoutState.value = AutoLayoutState.Idle
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun analyzeRoom(
        record: RoomSessionWithSnapshots,
        unitSystem: UnitSystem,
        userQuestion: String,
        includeSnapshot: Boolean = true,
    ) {
        val session = record.session
        val calc = RoomCalculations(session.lengthMeters, session.widthMeters, session.heightMeters)
        val firstSnapPath = if (includeSnapshot) record.snapshots.firstOrNull()?.filePath else null

        viewModelScope.launch {
            _insightState.value = AiInsightState.Loading
            try {
                val snapBitmap = withContext(Dispatchers.IO) {
                    firstSnapPath?.let { decodeUnderLimit(it) }
                }
                val promptText = buildString {
                    appendLine("Room: ${session.name} (${session.category})")
                    appendLine(
                        "Dimensions: ${UnitFormatter.formatDimensionsSummary(calc.lengthMeters, calc.widthMeters, calc.heightMeters, unitSystem)}",
                    )
                    appendLine("Floor Area: ${UnitFormatter.formatArea(calc.floorAreaSqM, unitSystem)} (${String.format("%.2f m²", calc.floorAreaSqM)})")
                    appendLine("Gross Wall Area: ${UnitFormatter.formatArea(calc.wallAreaSqM, unitSystem)}")
                    appendLine("Perimeter: ${UnitFormatter.formatLinearDecimal(calc.perimeterM, unitSystem)}")
                    appendLine("Volume: ${UnitFormatter.formatVolume(calc.volumeCuM, unitSystem)} (${String.format("%.2f m³", calc.volumeCuM)})")
                    if (record.furniture.isNotEmpty()) {
                        appendLine(
                            "3D Objects placed (${record.furniture.size}): " +
                                record.furniture.joinToString(", ") { it.label },
                        )
                    }
                    if (session.notes.isNotBlank()) {
                        appendLine("Notes: ${session.notes}")
                    }
                    appendLine()
                    appendLine("Request: $userQuestion")
                }

                val prompt = content {
                    text(promptText)
                    if (snapBitmap != null) {
                        image(snapBitmap)
                        text("Also consider what is visible in this room snapshot.")
                    }
                }

                val fullText = try {
                    runWithFallback(primaryTextModel, fallbackTextModel) { model ->
                        val acc = StringBuilder()
                        model.generateContentStream(prompt).collect { chunk ->
                            val delta = chunk.text
                            if (!delta.isNullOrEmpty()) {
                                acc.append(delta)
                                _insightState.value = AiInsightState.Streaming(acc.toString())
                            }
                        }
                        acc.toString()
                    }
                } finally {
                    snapBitmap?.recycle()
                }

                if (fullText.isNotBlank()) {
                    _insightState.value = AiInsightState.Success(fullText)
                } else {
                    _insightState.value = AiInsightState.Error("Computer returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Room analysis timed out after fallback attempt", e)
                _insightState.value = AiInsightState.Error("Analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Room analysis failed", e)
                _insightState.value = AiInsightState.Error(e.localizedMessage ?: "AI analysis failed.")
            }
        }
    }

    fun generate3DFurnitureLayout(
        sessionId: Long?,
        roomName: String,
        lengthMeters: Double,
        widthMeters: Double,
        heightMeters: Double,
        stylePrompt: String,
    ) {
        viewModelScope.launch {
            _autoLayoutState.value = AutoLayoutState.Loading
            try {
                val prompt = buildString {
                    appendLine("Design a practical, non-overlapping 3D furniture layout inside this room.")
                    appendLine("Room name: $roomName")
                    appendLine("Room size: length X = ${String.format("%.2f", lengthMeters)}m, width Z = ${String.format("%.2f", widthMeters)}m, height Y = ${String.format("%.2f", heightMeters)}m.")
                    appendLine("Valid floor bounds: X in [0, ${String.format("%.2f", lengthMeters)}], Z in [0, ${String.format("%.2f", widthMeters)}].")
                    appendLine("User goal: $stylePrompt")
                    appendLine("Use ONLY furniture type IDs from the provided enum. Keep clear walking pathways and ensure every object fits inside the room walls.")
                    appendLine("Catalog dimensions (W x D x H meters):")
                    FurnitureCatalog.templates.forEach { t ->
                        appendLine("- ${t.type}: ${t.label} (${t.widthMeters}x${t.depthMeters}x${t.heightMeters}m)")
                    }
                }

                val jsonString = runWithFallback(primaryLayoutModel, fallbackLayoutModel) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(prompt).collect { chunk ->
                        buffer.append(chunk.text.orEmpty())
                    }
                    buffer.toString()
                }

                if (jsonString.isBlank()) {
                    _autoLayoutState.value = AutoLayoutState.Error("Computer returned empty layout data.")
                    return@launch
                }

                val obj = JSONObject(jsonString)
                val summary = obj.optString("summary", "Generated custom 3D room arrangement.")
                val arr = obj.getJSONArray("items")
                val templateMap = FurnitureCatalog.templates.associateBy { it.type }

                val builtItems = (0 until arr.length()).mapNotNull { idx ->
                    val entry = arr.getJSONObject(idx)
                    val type = entry.optString("type")
                    val tmpl = templateMap[type] ?: return@mapNotNull null
                    val x = entry.optDouble("xMeters", lengthMeters / 2.0)
                    val z = entry.optDouble("zMeters", widthMeters / 2.0)
                    val rot = entry.optDouble("rotationDeg", 0.0).toFloat()
                    val label = entry.optString("label", tmpl.label).ifBlank { tmpl.label }
                    RoomFurnitureItem(
                        id = 0L,
                        sessionId = sessionId ?: 0L,
                        type = tmpl.type,
                        label = label,
                        xMeters = x.coerceIn(0.2, (lengthMeters - 0.2).coerceAtLeast(0.2)),
                        zMeters = z.coerceIn(0.2, (widthMeters - 0.2).coerceAtLeast(0.2)),
                        widthMeters = tmpl.widthMeters,
                        depthMeters = tmpl.depthMeters,
                        heightMeters = tmpl.heightMeters,
                        rotationDeg = rot,
                        colorHex = tmpl.defaultColorHex,
                    )
                }

                if (builtItems.isEmpty()) {
                    _autoLayoutState.value = AutoLayoutState.Error("No valid furniture items returned.")
                } else {
                    _autoLayoutState.value = AutoLayoutState.Success(summary, builtItems)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "3D auto-layout timed out", e)
                _autoLayoutState.value = AutoLayoutState.Error("Layout generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "3D auto-layout failed", e)
                _autoLayoutState.value = AutoLayoutState.Error(e.localizedMessage ?: "Failed to generate layout.")
            }
        }
    }

    private fun decodeUnderLimit(path: String): Bitmap? {
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 1024 || bounds.outHeight / sample > 1024) {
                sample *= 2
            }
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }
}
