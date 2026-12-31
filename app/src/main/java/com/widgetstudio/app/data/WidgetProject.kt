package com.widgetstudio.app.data

import org.json.JSONArray
import org.json.JSONObject
import android.util.Base64
import java.util.UUID

data class WidgetElement(
    val id: String = UUID.randomUUID().toString(),
    val type: String,
    val text: String,
    val x: Float = 0.18f,
    val y: Float = 0.2f,
    val color: Int = 0xFFF5F7FF.toInt(),
    val size: Float = 20f,
    val width: Float = 0.64f,
    val height: Float = 0.22f,
    val rotation: Float = 0f,
    val opacity: Float = 1f,
    val shape: String = "rounded",
    val cornerRadius: Float = 12f,
    val cornerTopStart: Float = 12f,
    val cornerTopEnd: Float = 12f,
    val cornerBottomEnd: Float = 12f,
    val cornerBottomStart: Float = 12f,
    val borderColor: Int = 0x00FFFFFF,
    val borderWidth: Float = 0f,
    val gradientEndColor: Int? = null,
    val gradientType: String = "linear",
    val fontFamily: String = "sans",
    val layerName: String = "",
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val textAlign: String = "start",
    val letterSpacing: Float = 0f,
    val lineSpacing: Float = 1f,
    val textBackgroundColor: Int? = null,
    val shadowColor: Int = 0xAA000000.toInt(),
    val shadowBlur: Float = 0f,
    val shadowOffsetX: Float = 0f,
    val shadowOffsetY: Float = 0f,
    val hidden: Boolean = false,
    val locked: Boolean = false,
    val imagePath: String? = null,
    val imageData: String? = null,
    val imageScale: String = "crop",
    val progress: Float = 0.72f,
)

data class WidgetProject(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "My widget",
    val canvasWidth: Int = 4,
    val canvasHeight: Int = 2,
    val backgroundColor: Int = 0xFF172033.toInt(),
    val backgroundEndColor: Int? = null,
    val backgroundGradientType: String = "linear",
    val elements: List<WidgetElement> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
)

object ProjectCodec {
    private const val MAX_PROJECT_BYTES = 16_000_000
    const val MAX_ELEMENTS = 64
    private val supportedTypes = setOf("TEXT", "CLOCK", "BATTERY", "IMAGE", "PROGRESS", "DATE", "SHAPE")
    private val supportedShapes = setOf(
        "square", "rectangle", "rounded", "circle", "oval", "triangle", "diamond",
        "pentagon", "hexagon", "star", "line", "arrow",
    )

    fun encode(project: WidgetProject): String {
        require(project.elements.size <= MAX_ELEMENTS) { "A project can contain at most $MAX_ELEMENTS elements." }
        val elements = JSONArray()
        project.elements.forEach { element ->
            require(element.type in supportedTypes) { "Unsupported element type: ${element.type}" }
            require(element.shape in supportedShapes) { "Unsupported shape: ${element.shape}" }
            require(element.imageData == null || element.imageData.length <= 11_000_000) { "Image asset is too large." }
            val json = JSONObject()
                    .put("id", element.id)
                    .put("type", element.type)
                    .put("text", element.text)
                    .put("x", element.x)
                    .put("y", element.y)
                    .put("color", element.color)
                    .put("size", element.size)
                    .put("width", element.width)
                    .put("height", element.height)
                    .put("rotation", element.rotation)
                    .put("opacity", element.opacity)
                    .put("shape", element.shape)
                    .put("cornerRadius", element.cornerRadius)
                    .put("cornerTopStart", element.cornerTopStart)
                    .put("cornerTopEnd", element.cornerTopEnd)
                    .put("cornerBottomEnd", element.cornerBottomEnd)
                    .put("cornerBottomStart", element.cornerBottomStart)
                    .put("borderColor", element.borderColor)
                    .put("borderWidth", element.borderWidth)
                    .put("fontFamily", element.fontFamily)
                    .put("layerName", element.layerName)
                    .put("bold", element.bold)
                    .put("italic", element.italic)
                    .put("underline", element.underline)
                    .put("textAlign", element.textAlign)
                    .put("letterSpacing", element.letterSpacing)
                    .put("lineSpacing", element.lineSpacing)
                    .put("shadowColor", element.shadowColor)
                    .put("shadowBlur", element.shadowBlur)
                    .put("shadowOffsetX", element.shadowOffsetX)
                    .put("shadowOffsetY", element.shadowOffsetY)
                    .put("hidden", element.hidden)
                    .put("locked", element.locked)
                    .put("imageScale", element.imageScale)
                    .put("gradientType", element.gradientType)
                    .put("progress", element.progress)
            element.gradientEndColor?.let { json.put("gradientEndColor", it) }
            element.textBackgroundColor?.let { json.put("textBackgroundColor", it) }
            element.imagePath?.let { json.put("imagePath", it) }
            element.imageData?.let { json.put("imageData", it) }
            elements.put(json)
        }
        return JSONObject()
            .put("format", "widget-studio")
            .put("version", 2)
            .put("id", project.id)
            .put("title", project.title.take(60))
            .put("canvasWidth", project.canvasWidth.coerceIn(1, 8))
            .put("canvasHeight", project.canvasHeight.coerceIn(1, 8))
            .put("backgroundColor", project.backgroundColor)
            .put("backgroundGradientType", project.backgroundGradientType)
            .put("updatedAt", project.updatedAt)
            .put("elements", elements)
            .also { root -> project.backgroundEndColor?.let { root.put("backgroundEndColor", it) } }
            .toString(2)
    }

    fun decode(json: String): WidgetProject {
        require(json.toByteArray(Charsets.UTF_8).size <= MAX_PROJECT_BYTES) { "Project file is too large." }
        val root = JSONObject(json)
        require(root.optString("format") == "widget-studio") { "This is not a Widget Studio project." }
        val version = root.optInt("version", -1)
        require(version in 1..2) { "This project uses an unsupported format version." }
        val rawElements = root.optJSONArray("elements") ?: JSONArray()
        require(rawElements.length() <= MAX_ELEMENTS) { "The project has too many elements." }
        val elements = (0 until rawElements.length()).map { index ->
            val item = rawElements.getJSONObject(index)
            val type = item.getString("type")
            require(type in supportedTypes) { "Unsupported element type: $type" }
            val shape = item.optString("shape", "rounded")
            require(shape in supportedShapes) { "Unsupported shape: $shape" }
            val imageData = item.optString("imageData").takeIf(String::isNotBlank)
            if (imageData != null) {
                val decodedSize = try {
                    Base64.decode(imageData, Base64.DEFAULT).size
                } catch (_: IllegalArgumentException) {
                    throw IllegalArgumentException("The imported image is corrupted.")
                }
                require(decodedSize <= 8_000_000) { "Imported images are limited to 8 MB each." }
            }
            WidgetElement(
                id = item.optString("id").ifBlank { UUID.randomUUID().toString() },
                type = type,
                text = item.optString("text").take(200),
                x = item.optDouble("x", 0.1).toFloat().takeIf(Float::isFinite)?.coerceIn(0f, 0.95f) ?: 0.1f,
                y = item.optDouble("y", 0.1).toFloat().takeIf(Float::isFinite)?.coerceIn(0f, 0.95f) ?: 0.1f,
                color = item.optInt("color", 0xFFF5F7FF.toInt()),
                size = item.optDouble("size", 20.0).toFloat().takeIf(Float::isFinite)?.coerceIn(10f, 64f) ?: 20f,
                width = item.optDouble("width", 0.64).toFloat().safeRange(0.05f, 1f, 0.64f),
                height = item.optDouble("height", 0.22).toFloat().safeRange(0.04f, 1f, 0.22f),
                rotation = item.optDouble("rotation", 0.0).toFloat().safeRange(-360f, 360f, 0f),
                opacity = item.optDouble("opacity", 1.0).toFloat().safeRange(0f, 1f, 1f),
                shape = shape,
                cornerRadius = item.optDouble("cornerRadius", 12.0).toFloat().safeRange(0f, 128f, 12f),
                cornerTopStart = item.optDouble("cornerTopStart", item.optDouble("cornerRadius", 12.0)).toFloat().safeRange(0f, 128f, 12f),
                cornerTopEnd = item.optDouble("cornerTopEnd", item.optDouble("cornerRadius", 12.0)).toFloat().safeRange(0f, 128f, 12f),
                cornerBottomEnd = item.optDouble("cornerBottomEnd", item.optDouble("cornerRadius", 12.0)).toFloat().safeRange(0f, 128f, 12f),
                cornerBottomStart = item.optDouble("cornerBottomStart", item.optDouble("cornerRadius", 12.0)).toFloat().safeRange(0f, 128f, 12f),
                borderColor = item.optInt("borderColor", 0x00FFFFFF),
                borderWidth = item.optDouble("borderWidth", 0.0).toFloat().safeRange(0f, 24f, 0f),
                gradientEndColor = if (item.has("gradientEndColor")) item.optInt("gradientEndColor") else null,
                gradientType = item.optString("gradientType", "linear").takeIf { it in setOf("linear", "radial") } ?: "linear",
                fontFamily = item.optString("fontFamily", "sans").take(40),
                layerName = item.optString("layerName").take(60),
                bold = item.optBoolean("bold"),
                italic = item.optBoolean("italic"),
                underline = item.optBoolean("underline"),
                textAlign = item.optString("textAlign", "start").takeIf { it in setOf("start", "center", "end") } ?: "start",
                letterSpacing = item.optDouble("letterSpacing", 0.0).toFloat().safeRange(-0.2f, 1f, 0f),
                lineSpacing = item.optDouble("lineSpacing", 1.0).toFloat().safeRange(0.5f, 2.5f, 1f),
                textBackgroundColor = if (item.has("textBackgroundColor")) item.optInt("textBackgroundColor") else null,
                shadowColor = item.optInt("shadowColor", 0xAA000000.toInt()),
                shadowBlur = item.optDouble("shadowBlur", 0.0).toFloat().safeRange(0f, 32f, 0f),
                shadowOffsetX = item.optDouble("shadowOffsetX", 0.0).toFloat().safeRange(-32f, 32f, 0f),
                shadowOffsetY = item.optDouble("shadowOffsetY", 0.0).toFloat().safeRange(-32f, 32f, 0f),
                hidden = item.optBoolean("hidden"),
                locked = item.optBoolean("locked"),
                imagePath = item.optString("imagePath").takeIf(String::isNotBlank),
                imageData = imageData,
                imageScale = item.optString("imageScale", "crop").takeIf { it in setOf("crop", "fit", "fill") } ?: "crop",
                progress = item.optDouble("progress", 0.72).toFloat().safeRange(0f, 1f, 0.72f),
            )
        }
        return WidgetProject(
            id = UUID.randomUUID().toString(),
            title = root.optString("title", "Imported widget").ifBlank { "Imported widget" }.take(60),
            canvasWidth = root.optInt("canvasWidth", 4).coerceIn(1, 8),
            canvasHeight = root.optInt("canvasHeight", 2).coerceIn(1, 8),
            backgroundColor = root.optInt("backgroundColor", 0xFF172033.toInt()),
            backgroundEndColor = if (root.has("backgroundEndColor")) root.optInt("backgroundEndColor") else null,
            backgroundGradientType = root.optString("backgroundGradientType", "linear").takeIf { it in setOf("linear", "radial") } ?: "linear",
            elements = elements,
            updatedAt = System.currentTimeMillis(),
        )
    }

    private fun Float.safeRange(min: Float, max: Float, fallback: Float): Float =
        if (isFinite()) coerceIn(min, max) else fallback
}
