package com.widgetstudio.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class WidgetElement(
    val id: String = UUID.randomUUID().toString(),
    val type: String,
    val text: String,
    val x: Float = 0.18f,
    val y: Float = 0.2f,
    val color: Int = 0xFFF5F7FF.toInt(),
    val size: Float = 20f,
)

data class WidgetProject(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "My widget",
    val canvasWidth: Int = 4,
    val canvasHeight: Int = 2,
    val backgroundColor: Int = 0xFF172033.toInt(),
    val elements: List<WidgetElement> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
)

object ProjectCodec {
    private const val MAX_PROJECT_BYTES = 1_000_000
    private const val MAX_ELEMENTS = 64
    private val supportedTypes = setOf("TEXT", "CLOCK", "SHAPE", "BATTERY")

    fun encode(project: WidgetProject): String {
        require(project.elements.size <= MAX_ELEMENTS) { "A project can contain at most $MAX_ELEMENTS elements." }
        val elements = JSONArray()
        project.elements.forEach { element ->
            require(element.type in supportedTypes) { "Unsupported element type: ${element.type}" }
            elements.put(
                JSONObject()
                    .put("id", element.id)
                    .put("type", element.type)
                    .put("text", element.text)
                    .put("x", element.x)
                    .put("y", element.y)
                    .put("color", element.color)
                    .put("size", element.size),
            )
        }
        return JSONObject()
            .put("format", "widget-studio")
            .put("version", 1)
            .put("id", project.id)
            .put("title", project.title.take(60))
            .put("canvasWidth", project.canvasWidth.coerceIn(1, 8))
            .put("canvasHeight", project.canvasHeight.coerceIn(1, 8))
            .put("backgroundColor", project.backgroundColor)
            .put("updatedAt", project.updatedAt)
            .put("elements", elements)
            .toString(2)
    }

    fun decode(json: String): WidgetProject {
        require(json.toByteArray(Charsets.UTF_8).size <= MAX_PROJECT_BYTES) { "Project file is too large." }
        val root = JSONObject(json)
        require(root.optString("format") == "widget-studio") { "This is not a Widget Studio project." }
        require(root.optInt("version", -1) == 1) { "This project uses an unsupported format version." }
        val rawElements = root.optJSONArray("elements") ?: JSONArray()
        require(rawElements.length() <= MAX_ELEMENTS) { "The project has too many elements." }
        val elements = (0 until rawElements.length()).map { index ->
            val item = rawElements.getJSONObject(index)
            val type = item.getString("type")
            require(type in supportedTypes) { "Unsupported element type: $type" }
            WidgetElement(
                id = item.optString("id").ifBlank { UUID.randomUUID().toString() },
                type = type,
                text = item.optString("text").take(200),
                x = item.optDouble("x", 0.1).toFloat().takeIf(Float::isFinite)?.coerceIn(0f, 0.95f) ?: 0.1f,
                y = item.optDouble("y", 0.1).toFloat().takeIf(Float::isFinite)?.coerceIn(0f, 0.95f) ?: 0.1f,
                color = item.optInt("color", 0xFFF5F7FF.toInt()),
                size = item.optDouble("size", 20.0).toFloat().takeIf(Float::isFinite)?.coerceIn(10f, 64f) ?: 20f,
            )
        }
        return WidgetProject(
            id = UUID.randomUUID().toString(),
            title = root.optString("title", "Imported widget").ifBlank { "Imported widget" }.take(60),
            canvasWidth = root.optInt("canvasWidth", 4).coerceIn(1, 8),
            canvasHeight = root.optInt("canvasHeight", 2).coerceIn(1, 8),
            backgroundColor = root.optInt("backgroundColor", 0xFF172033.toInt()),
            elements = elements,
            updatedAt = System.currentTimeMillis(),
        )
    }
}
