package com.widgetstudio.app

import android.app.Application
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.widgetstudio.app.data.ProjectCodec
import com.widgetstudio.app.data.WidgetElement
import com.widgetstudio.app.data.WidgetProject
import com.widgetstudio.app.widget.WidgetStudioProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.util.UUID
import java.io.File
import java.io.FileOutputStream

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
    private val mutableError = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = mutableError.asStateFlow()
    private var saveJob: Job? = null
    private val undoStack = ArrayDeque<WidgetProject>()
    private val redoStack = ArrayDeque<WidgetProject>()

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
        val previous = mutableCurrent.value ?: return
        if (undoStack.lastOrNull() != previous) {
            undoStack.addLast(previous)
            while (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
        }
        mutableCurrent.value = changed
        persist(changed)
    }

    fun addElement(type: String) {
        if (!ensureElementCapacity()) return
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

    fun addShape(shape: String) {
        require(shape in setOf("square", "rectangle", "rounded", "circle", "oval", "triangle", "diamond", "pentagon", "hexagon", "star", "line", "arrow"))
        if (!ensureElementCapacity()) return
        updateProject { project ->
            project.copy(elements = project.elements + WidgetElement(
                type = "SHAPE",
                text = "",
                shape = shape,
                x = 0.14f,
                y = 0.2f,
                width = if (shape == "line") 0.68f else 0.4f,
                height = if (shape == "line") 0.03f else 0.36f,
                color = 0xFF9C8CFF.toInt(),
                cornerRadius = 12f,
            ))
        }
    }

    fun importProject(json: String, onComplete: (Result<Unit>) -> Unit) {
        val imported = runCatching { ProjectCodec.decode(json) }
        if (imported.isFailure) {
            onComplete(Result.failure(imported.exceptionOrNull() ?: IllegalArgumentException("Invalid project.")))
            return
        }
        val project = imported.getOrThrow()
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val restored = project.copy(elements = project.elements.map { element ->
                    val data = element.imageData ?: return@map element.copy(imagePath = safeAssetPath(element.imagePath))
                    require(data.length <= 11_000_000) { "Image asset is too large." }
                    val bytes = Base64.decode(data, Base64.DEFAULT)
                    element.copy(imagePath = saveImageBytes(bytes), imageData = null)
                })
                repository.save(restored)
                withContext(Dispatchers.Main) { mutableCurrent.value = restored }
                WidgetStudioProvider.requestUpdate(getApplication())
            }
            withContext(Dispatchers.Main) { onComplete(result) }
        }
    }

    fun exportCurrent(): String? {
        val project = mutableCurrent.value ?: return null
        val withAssets = project.copy(elements = project.elements.map { element ->
            val path = safeAssetPath(element.imagePath) ?: return@map element
            val file = File(getApplication<Application>().filesDir, path)
            if (!file.isFile || file.length() > 8_000_000) return@map element
            element.copy(imageData = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP))
        })
        return ProjectCodec.encode(withAssets)
    }

    fun importImage(uri: Uri, replaceId: String?, onComplete: (Result<String>) -> Unit) {
        val project = mutableCurrent.value
        if (project == null) {
            onComplete(Result.failure(IllegalStateException("Create a project before importing an image.")))
            return
        }
        if (replaceId == null && !ensureElementCapacity()) {
            onComplete(Result.failure(IllegalStateException(mutableError.value ?: "Project element limit reached.")))
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val resolver = getApplication<Application>().contentResolver
                val mime = resolver.getType(uri) ?: error("The selected file is not a supported image.")
                val extension = when (mime.lowercase()) {
                    "image/png" -> "png"
                    "image/jpeg", "image/jpg" -> "jpg"
                    "image/webp" -> "webp"
                    else -> error("Choose a PNG, JPEG, or WebP image.")
                }
                val input = resolver.openInputStream(uri) ?: error("The selected image could not be opened.")
                val destination = File(getApplication<Application>().filesDir, "widget-assets/${UUID.randomUUID()}.$extension")
                val path = input.use { stream ->
                    destination.parentFile?.mkdirs()
                    FileOutputStream(destination).use { output ->
                        val buffer = ByteArray(8_192)
                        var total = 0
                        while (true) {
                            val count = stream.read(buffer)
                            if (count < 0) break
                            total += count
                            require(total <= 8_000_000) { "Images are limited to 8 MB." }
                            output.write(buffer, 0, count)
                        }
                    }
                    validateImageFile(destination)
                    "widget-assets/${destination.name}"
                }
                val image = WidgetElement(
                    type = "IMAGE",
                    text = "",
                    imagePath = path,
                    width = 0.6f,
                    height = 0.5f,
                    x = 0.15f,
                    y = 0.2f,
                )
                val existingImage = project.elements.firstOrNull { it.id == replaceId && it.type == "IMAGE" }
                val updated = project.copy(elements = if (replaceId == null || existingImage == null) {
                    project.elements + image
                } else {
                    project.elements.map { if (it.id == existingImage.id) image.copy(id = existingImage.id) else it }
                })
                withContext(Dispatchers.Main) {
                    mutableCurrent.value = updated
                    persist(updated)
                }
                image.id
            }
            withContext(Dispatchers.Main) { onComplete(result) }
        }
    }

    fun undo() {
        val currentProject = mutableCurrent.value ?: return
        val previous = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(currentProject)
        mutableCurrent.value = previous
        persist(previous)
    }

    fun redo() {
        val currentProject = mutableCurrent.value ?: return
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(currentProject)
        mutableCurrent.value = next
        persist(next)
    }

    fun duplicateElement(id: String) {
        if (!ensureElementCapacity()) return
        updateProject { project ->
            val element = project.elements.firstOrNull { it.id == id } ?: return@updateProject project
            val duplicate = element.copy(id = UUID.randomUUID().toString(), x = (element.x + 0.04f).coerceAtMost(0.9f), y = (element.y + 0.04f).coerceAtMost(0.85f))
            project.copy(elements = project.elements + duplicate)
        }

        fun clearError() {
            mutableError.value = null
        }

        private fun ensureElementCapacity(): Boolean {
            if ((mutableCurrent.value?.elements?.size ?: 0) < ProjectCodec.MAX_ELEMENTS) return true
            mutableError.value = "A project can contain at most ${ProjectCodec.MAX_ELEMENTS} elements."
            return false
        }
    }

    fun reorderElement(id: String, direction: Int) {
        updateProject { project ->
            val index = project.elements.indexOfFirst { it.id == id }
            val target = (index + direction).coerceIn(0, project.elements.lastIndex)
            if (index < 0 || target == index) project else {
                val reordered = project.elements.toMutableList()
                val element = reordered.removeAt(index)
                reordered.add(target, element)
                project.copy(elements = reordered)
            }
        }
    }

    private fun saveImageBytes(bytes: ByteArray): String {
        require(bytes.size <= 8_000_000) { "Images are limited to 8 MB." }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        requireValidImageDimensions(options.outWidth, options.outHeight)
        val pngSignature = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val extension = when {
            bytes.size >= pngSignature.size && bytes.copyOfRange(0, pngSignature.size).contentEquals(pngSignature) -> "png"
            bytes.size > 12 && bytes.copyOfRange(0, 4).contentEquals("RIFF".toByteArray()) &&
                bytes.copyOfRange(8, 12).contentEquals("WEBP".toByteArray()) -> "webp"
            else -> "jpg"
        }
        val file = File(getApplication<Application>().filesDir, "widget-assets/${UUID.randomUUID()}.$extension")
        file.parentFile?.mkdirs()
        file.writeBytes(bytes)
        return "widget-assets/${file.name}"
    }

    private fun validateImageFile(file: File) {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        requireValidImageDimensions(options.outWidth, options.outHeight)
    }

    private fun requireValidImageDimensions(width: Int, height: Int) {
        require(width > 0 && height > 0 && width.toLong() * height.toLong() <= 100_000_000L) {
            "The selected file is not a supported image or has excessive dimensions."
        }
    }

    private fun safeAssetPath(path: String?): String? {
        if (path == null || !path.startsWith("widget-assets/") || path.contains("..") || path.contains('\\')) return null
        return path.takeIf { it.matches(Regex("widget-assets/[A-Za-z0-9-]+\\.(png|jpg|webp)")) }
    }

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
