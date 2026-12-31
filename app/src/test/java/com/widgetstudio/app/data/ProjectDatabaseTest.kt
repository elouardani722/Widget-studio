package com.widgetstudio.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProjectDatabaseTest {
    @Test
    fun roomRoundTripRetainsProjectContent() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, ProjectDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val project = WidgetProject(
                id = "test-project",
                title = "Desk clock",
                elements = listOf(WidgetElement(
                    type = "CLOCK",
                    text = "09:41",
                    width = 0.72f,
                    height = 0.34f,
                    rotation = 12f,
                    bold = true,
                    color = 0xFF74E0B2.toInt(),
                )),
            )
            database.projects().upsert(project.toEntity())

            val restored = database.projects().find(project.id)?.toProject()

            assertEquals(project.id, restored?.id)
            assertEquals(project.title, restored?.title)
            assertEquals(project.elements.single().text, restored?.elements?.single()?.text)
            assertEquals(project.elements.single().width, restored?.elements?.single()?.width ?: 0f, 0f)
            assertEquals(project.elements.single().rotation, restored?.elements?.single()?.rotation ?: 0f, 0f)
            assertEquals(project.elements.single().bold, restored?.elements?.single()?.bold)
            assertEquals(project.elements.single().color, restored?.elements?.single()?.color)
        } finally {
            database.close()
        }
    }
}
