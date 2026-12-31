package com.widgetstudio.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProjectCodecTest {
    @Test
    fun projectExportImportPreservesEditableElements() {
        val original = WidgetProject(
            title = "Morning",
            canvasWidth = 4,
            canvasHeight = 2,
            backgroundColor = 0xFF102030.toInt(),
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
}
