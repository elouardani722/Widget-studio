package com.widgetstudio.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import android.util.Base64

@RunWith(RobolectricTestRunner::class)
class ProjectCodecTest {
    @Test
    fun projectExportImportPreservesEditableElements() {
        val original = WidgetProject(
            title = "Morning",
            canvasWidth = 4,
            canvasHeight = 2,
            backgroundColor = 0xFF102030.toInt(),
            backgroundEndColor = 0xFF405060.toInt(),
            backgroundGradientType = "radial",
            elements = listOf(
                WidgetElement(type = "CLOCK", text = "09:41", x = 0.2f, y = 0.3f, size = 28f),
                WidgetElement(type = "TEXT", text = "Hello", x = 0.1f, y = 0.7f),
            ),
        )

        val imported = ProjectCodec.decode(ProjectCodec.encode(original))

        assertEquals(original.title, imported.title)
        assertEquals(original.canvasWidth, imported.canvasWidth)
        assertEquals(original.canvasHeight, imported.canvasHeight)
        assertEquals(original.backgroundColor, imported.backgroundColor)
        assertEquals(original.backgroundEndColor, imported.backgroundEndColor)
        assertEquals(original.backgroundGradientType, imported.backgroundGradientType)
        assertEquals(original.elements.map { it.copy(id = "") }, imported.elements.map { it.copy(id = "") })
    }

    @Test
    fun importRejectsUnknownFormatAndElementKinds() {
        assertThrows(IllegalArgumentException::class.java) {
            ProjectCodec.decode("""{"format":"other","version":1}""")
        }
        val unsupported = """{"format":"widget-studio","version":1,"elements":[{"type":"SCRIPT"}]}"""
        assertThrows(IllegalArgumentException::class.java) { ProjectCodec.decode(unsupported) }
    }

    @Test
    fun importClampsCanvasAndElementPositions() {
        val imported = ProjectCodec.decode(
            """{"format":"widget-studio","version":1,"canvasWidth":99,"canvasHeight":0,"elements":[{"type":"TEXT","x":8,"y":-1}]}""",
        )

        assertEquals(8, imported.canvasWidth)
        assertEquals(1, imported.canvasHeight)
        assertEquals(0.95f, imported.elements.single().x, 0f)
        assertEquals(0f, imported.elements.single().y, 0f)
    }

    @Test
    fun versionOneProjectsStillImport() {
        val imported = ProjectCodec.decode(
            """{"format":"widget-studio","version":1,"title":"Old project","elements":[{"type":"TEXT","text":"hello","x":0.2,"y":0.3}]}""",
        )

        assertEquals("Old project", imported.title)
        assertEquals("hello", imported.elements.single().text)
        assertEquals(0.64f, imported.elements.single().width, 0f)
    }

    @Test
    fun editorStyleAndEmbeddedImageDataSurviveExportImport() {
        val imageBytes = byteArrayOf(1, 2, 3, 4, 5)
        val element = WidgetElement(
            type = "IMAGE",
            text = "",
            imagePath = "widget-assets/photo.png",
            imageData = Base64.encodeToString(imageBytes, Base64.NO_WRAP),
            width = 0.42f,
            height = 0.31f,
            rotation = 22f,
            opacity = 0.72f,
            shape = "hexagon",
            cornerTopStart = 4f,
            cornerBottomEnd = 28f,
            borderColor = 0xFF00FF00.toInt(),
            borderWidth = 3f,
            gradientEndColor = 0xFFFF00FF.toInt(),
            gradientType = "radial",
            hidden = true,
            locked = true,
            imageScale = "fit",
        )
        val restored = ProjectCodec.decode(ProjectCodec.encode(WidgetProject(elements = listOf(element)))).elements.single()

        assertEquals(element.width, restored.width, 0f)
        assertEquals(element.height, restored.height, 0f)
        assertEquals(element.rotation, restored.rotation, 0f)
        assertEquals(element.opacity, restored.opacity, 0f)
        assertEquals(element.shape, restored.shape)
        assertEquals(element.cornerTopStart, restored.cornerTopStart, 0f)
        assertEquals(element.cornerBottomEnd, restored.cornerBottomEnd, 0f)
        assertEquals(element.borderColor, restored.borderColor)
        assertEquals(element.borderWidth, restored.borderWidth, 0f)
        assertEquals(element.gradientEndColor, restored.gradientEndColor)
        assertEquals(element.gradientType, restored.gradientType)
        assertEquals(element.hidden, restored.hidden)
        assertEquals(element.locked, restored.locked)
        assertEquals(element.imageScale, restored.imageScale)
        assertEquals(element.imageData, restored.imageData)
    }
}
