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
                elements = listOf(WidgetElement(type = "CLOCK", text = "09:41")),
            )
            database.projects().upsert(project.toEntity())

            val restored = database.projects().find(project.id)?.toProject()

            assertEquals(project.id, restored?.id)
            assertEquals(project.title, restored?.title)
            assertEquals(project.elements.single().text, restored?.elements?.single()?.text)
        } finally {
            database.close()
        }
    }
}
