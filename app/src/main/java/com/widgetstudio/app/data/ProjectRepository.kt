package com.widgetstudio.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ProjectRepository(private val dao: ProjectDao) {
    val projects: Flow<List<WidgetProject>> = dao.observeAll().map { list -> list.map(ProjectEntity::toProject) }

    suspend fun latest(): WidgetProject? = dao.latest()?.toProject()

    suspend fun get(id: String): WidgetProject? = dao.find(id)?.toProject()

    suspend fun save(project: WidgetProject) {
        dao.upsert(project.copy(updatedAt = System.currentTimeMillis()).toEntity())
    }

    suspend fun delete(id: String) = dao.delete(id)
}
