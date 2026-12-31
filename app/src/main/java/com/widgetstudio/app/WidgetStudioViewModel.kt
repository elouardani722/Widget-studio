package com.widgetstudio.app

import android.app.Application
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.widgetstudio.app.data.ProjectCodec
import com.widgetstudio.app.data.WidgetElement
import com.widgetstudio.app.data.WidgetProject
import com.widgetstudio.app.widget.WidgetStudioProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.util.UUID

class WidgetStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as WidgetStudioApplication
    private val repository = app.projectRepository
    private val darkKey = booleanPreferencesKey("dark_theme")
    private val mutableProjects = MutableStateFlow<List<WidgetProject>>(emptyList())
    val projects: StateFlow<List<WidgetProject>> = mutableProjects.asStateFlow()
    private val mutableCurrent = MutableStateFlow<WidgetProject?>(null)
    val current: StateFlow<WidgetProject?> = mutableCurrent.asStateFlow()
    private val mutableDarkTheme = MutableStateFlow(true)
    val darkTheme: StateFlow<Boolean> = mutableDarkTheme.asStateFlow()
    private var saveJob: Job? = null

    init {
        viewModelScope.launch {
            repository.projects.collect { list ->
                mutableProjects.value = list
                if (mutableCurrent.value == null) mutableCurrent.value = list.firstOrNull()
            }
        }
        viewModelScope.launch {
            app.settingsDataStore.data.map { it[darkKey] ?: true }.collect {
                mutableDarkTheme.value = it
            }
        }
    }

    fun createProject(template: String? = null) {
        val elements = when (template) {
            "Digital clock" -> listOf(
                WidgetElement(type = "CLOCK", text = "09:41", x = 0.1f, y = 0.22f, size = 34f),
                WidgetElement(type = "TEXT", text = "TUESDAY  |  GOOD MORNING", x = 0.1f, y = 0.62f, color = 0xFF8EA0C4.toInt(), size = 12f),
            )
            "Battery status" -> listOf(
                WidgetElement(type = "BATTERY", text = "82%", x = 0.12f, y = 0.28f, color = 0xFF74E0B2.toInt(), size = 30f),
                WidgetElement(type = "TEXT", text = "BATTERY", x = 0.12f, y = 0.68f, color = 0xFF8EA0C4.toInt(), size = 12f),
            )
            "Focus card" -> listOf(
                WidgetElement(type = "TEXT", text = "Make room for what matters.", x = 0.1f, y = 0.25f, size = 23f),
                WidgetElement(type = "SHAPE", text = "TODAY'S FOCUS", x = 0.1f, y = 0.72f, color = 0xFFB9A2FF.toInt(), size = 13f),
            )
            else -> emptyList()
        }
        val project = WidgetProject(
            title = template?.let { "$it widget" } ?: "Untitled widget",
            elements = elements,
        )
        mutableCurrent.value = project
        persist(project)
    }

    fun selectProject(id: String) {
        viewModelScope.launch { mutableCurrent.value = repository.get(id) }
    }

    fun duplicateProject(project: WidgetProject) {
        val copy = project.copy(id = UUID.randomUUID().toString(), title = "${project.title} copy", updatedAt = System.currentTimeMillis())
        mutableCurrent.value = copy
        persist(copy)
    }

    fun deleteProject(id: String) {
        viewModelScope.launch {
            repository.delete(id)
            if (mutableCurrent.value?.id == id) mutableCurrent.value = mutableProjects.value.firstOrNull { it.id != id }
        }
    }

    fun updateProject(transform: (WidgetProject) -> WidgetProject) {
        val changed = mutableCurrent.value?.let(transform) ?: return
        mutableCurrent.value = changed
        persist(changed)
    }

    fun addElement(type: String) {
        val defaults = when (type) {
            "CLOCK" -> "09:41" to 30f
            "SHAPE" -> "LABEL" to 14f
            "BATTERY" -> "82%" to 26f
            else -> "Your text" to 20f
        }
        updateProject { project ->
            project.copy(
                elements = project.elements + WidgetElement(
                    type = type,
                    text = defaults.first,
                    x = 0.12f,
                    y = (0.18f + (project.elements.size % 4) * 0.16f).coerceAtMost(0.78f),
                    size = defaults.second,
                    color = if (type == "SHAPE") 0xFFB9A2FF.toInt() else 0xFFF5F7FF.toInt(),
                ),
            )
        }
    }

    fun importProject(json: String) {
        val imported = ProjectCodec.decode(json)
        mutableCurrent.value = imported
        persist(imported)
    }

    fun exportCurrent(): String? = mutableCurrent.value?.let(ProjectCodec::encode)

    fun toggleTheme() {
        viewModelScope.launch {
            app.settingsDataStore.edit { prefs -> prefs[darkKey] = !mutableDarkTheme.value }
        }
    }

    private fun persist(project: WidgetProject) {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(250)
            repository.save(project)
            WidgetStudioProvider.requestUpdate(getApplication())
        }
    }
}
