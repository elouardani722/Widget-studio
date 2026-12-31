package com.widgetstudio.app

import android.os.Bundle
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Slider
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.widgetstudio.app.data.WidgetElement
import com.widgetstudio.app.data.WidgetProject
import java.io.File
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.launch
import org.json.JSONException
import java.io.IOException
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private val studioViewModel by viewModels<WidgetStudioViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WidgetStudioApp(studioViewModel) }
    }
}

private fun snap(value: Float, step: Float, enabled: Boolean): Float =
    if (!enabled || step <= 0f) value else (value / step).roundToInt() * step

private fun decodeImagePreview(path: String): android.graphics.Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > 1280 || bounds.outHeight / sampleSize > 1280) sampleSize *= 2
    return BitmapFactory.decodeFile(
        path,
        BitmapFactory.Options().apply { inSampleSize = sampleSize },
    )
}

private val ink = Color(0xFF0A1020)
private val panel = Color(0xFF141D31)
private val accent = Color(0xFF9C8CFF)
private val mint = Color(0xFF74E0B2)
private val templateNames = listOf("Digital clock", "Battery status", "Focus card")
private val tabs = listOf("Home", "My Widgets", "Explore", "Editor", "Settings")

@Composable
private fun WidgetStudioApp(viewModel: WidgetStudioViewModel) {
    val dark by viewModel.darkTheme.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val current by viewModel.current.collectAsStateWithLifecycle()
    val viewModelError by viewModel.error.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var pendingReplaceImageId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(viewModelError) {
        viewModelError?.let {
            snackbar.showSnackbar(it)
            viewModel.clearError()
        }
    }
    val context = LocalContext.current
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                val json = viewModel.exportCurrent() ?: error("Choose a project to export.")
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                    ?: error("Unable to write the selected file.")
                scope.launch { snackbar.showSnackbar("Project exported") }
            } catch (error: IOException) {
                scope.launch { snackbar.showSnackbar("Export failed: ${error.localizedMessage ?: "file unavailable"}") }
            } catch (error: IllegalStateException) {
                scope.launch { snackbar.showSnackbar(error.message ?: "Export failed") }
            } catch (error: IllegalArgumentException) {
                scope.launch { snackbar.showSnackbar(error.message ?: "Export failed") }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val json = context.contentResolver.openInputStream(uri)?.use { input ->
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8_192)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= 16_000_000) { "Project file is too large." }
                        output.write(buffer, 0, count)
                    }
                    val bytes = output.toByteArray()
                    require(bytes.size <= 16_000_000) { "Project file is too large." }
                    bytes.toString(Charsets.UTF_8)
                } ?: error("Unable to read the selected file.")
                viewModel.importProject(json) { result ->
                    result.onSuccess {
                        selectedTab = 3
                        scope.launch { snackbar.showSnackbar("Project imported") }
                    }.onFailure { error ->
                        scope.launch { snackbar.showSnackbar("Import failed: ${error.localizedMessage ?: "invalid project"}") }
                    }
                }
            } catch (error: IOException) {
                scope.launch { snackbar.showSnackbar("Import failed: ${error.localizedMessage ?: "file unavailable"}") }
            } catch (error: IllegalArgumentException) {
                scope.launch { snackbar.showSnackbar("Import failed: ${error.localizedMessage ?: "invalid project"}") }
            } catch (error: JSONException) {
                scope.launch { snackbar.showSnackbar("Import failed: the project file is corrupted") }
            }
        }
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { selected ->
            viewModel.importImage(selected, pendingReplaceImageId) { result ->
                result.onSuccess {
                    selectedTab = 3
                    scope.launch { snackbar.showSnackbar("Image added to canvas") }
                }.onFailure { error ->
                    scope.launch { snackbar.showSnackbar(error.message ?: "Image import failed") }
                    }
            }
        }
    }

    MaterialTheme(colorScheme = if (dark) darkColorScheme(
        primary = accent,
        secondary = mint,
        background = ink,
        surface = panel,
        onBackground = Color(0xFFF5F7FF),
        onSurface = Color(0xFFF5F7FF),
    ) else lightColorScheme(primary = Color(0xFF6750A4), secondary = Color(0xFF32745A))) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        tabs.forEachIndexed { index, tab ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = { Text(listOf("⌂", "▦", "✦", "✎", "⚙")[index], fontSize = 19.sp) },
                                label = { Text(tab, maxLines = 1) },
                            )
                        }
                    }
                },
            ) { padding ->
                Box(Modifier.padding(padding)) {
                    when (selectedTab) {
                        0 -> HomeScreen(
                            projects = projects,
                            onCreate = { viewModel.createProject(); selectedTab = 3 },
                            onOpen = { viewModel.selectProject(it); selectedTab = 3 },
                            onTemplate = { viewModel.createProject(it); selectedTab = 3 },
                        )
                        1 -> ProjectsScreen(
                            projects = projects,
                            onOpen = { viewModel.selectProject(it); selectedTab = 3 },
                            onDuplicate = viewModel::duplicateProject,
                            onDelete = viewModel::deleteProject,
                            onCreate = { viewModel.createProject(); selectedTab = 3 },
                            onExport = { exportLauncher.launch("${current?.title ?: "widget"}.json") },
                            onImport = { importLauncher.launch(arrayOf("application/json", "text/*")) },
                        )
                        2 -> ExploreScreen(onTemplate = { viewModel.createProject(it); selectedTab = 3 })
                        3 -> EditorScreen(
                            project = current,
                            onUpdate = viewModel::updateProject,
                            onAdd = viewModel::addElement,
                            onAddShape = viewModel::addShape,
                            onCreate = { viewModel.createProject(); selectedTab = 3 },
                            onExport = { exportLauncher.launch("${current?.title ?: "widget"}.json") },
                            onUndo = viewModel::undo,
                            onRedo = viewModel::redo,
                            onDuplicate = viewModel::duplicateElement,
                            onReorder = viewModel::reorderElement,
                            onImportImage = { replaceId ->
                                pendingReplaceImageId = replaceId
                                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                        )
                        else -> SettingsScreen(dark = dark, onToggleTheme = viewModel::toggleTheme)
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(eyebrow: String, title: String, trailing: @Composable (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(eyebrow.uppercase(), color = accent, style = MaterialTheme.typography.labelMedium, letterSpacing = 1.6.sp)
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        trailing?.invoke()
    }
}

@Composable
private fun HomeScreen(
    projects: List<WidgetProject>,
    onCreate: () -> Unit,
    onOpen: (String) -> Unit,
    onTemplate: (String) -> Unit,
) {
    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 20.dp)) {
        item {
            Header("Widget Studio", "Make it yours")
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = panel),
            ) {
                Column(
                    Modifier.background(Brush.linearGradient(listOf(Color(0xFF242443), Color(0xFF182D3A))))
                        .fillMaxWidth().padding(22.dp),
                ) {
                    Text("YOUR HOME SCREEN, REIMAGINED", color = mint, style = MaterialTheme.typography.labelMedium, letterSpacing = 1.2.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("Little details.\nBig personality.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(18.dp))
                    Button(onClick = onCreate) { Text("＋   Create a widget") }
                }
            }
        }
        item {
            SectionHeading("Start with a template", "Edit every detail")
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                templateNames.forEach { name ->
                    TemplateCard(name, onClick = { onTemplate(name) })
                }
            }
        }
        item {
            SectionHeading("Recently edited", if (projects.isEmpty()) "Your projects live here" else "${projects.size} saved")
        }
        if (projects.isEmpty()) {
            item {
                EmptyState("A blank canvas, full of possibility.", "Create a widget or choose a starter template.")
            }
        } else {
            items(projects.take(3), key = { it.id }) { project ->
                ProjectRow(project, onClick = { onOpen(project.id) })
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String, detail: String) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f))
    }
}

@Composable
private fun TemplateCard(name: String, onClick: () -> Unit) {
    Card(
        Modifier.width(150.dp).height(132.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = panel),
    ) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(when (name) { "Digital clock" -> "◷"; "Battery status" -> "▰"; else -> "✦" }, color = mint, fontSize = 24.sp)
            Column {
                Text(name, fontWeight = FontWeight.SemiBold)
                Text("Ready to customize", color = Color(0xFF9BA8C3), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun ProjectRow(project: WidgetProject, onClick: () -> Unit, trailing: @Composable (() -> Unit)? = null) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 5.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(19.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(56.dp).clip(RoundedCornerShape(15.dp)).background(Color(project.backgroundColor)),
                contentAlignment = Alignment.Center,
            ) { Text(project.elements.firstOrNull()?.text?.take(3) ?: "◷", fontSize = 13.sp, color = Color.White) }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(project.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${project.canvasWidth} × ${project.canvasHeight}   ·   ${project.elements.size} elements", color = Color(0xFF9BA8C3), style = MaterialTheme.typography.labelSmall)
            }
            trailing?.invoke()
        }
    }
}

@Composable
private fun ProjectsScreen(
    projects: List<WidgetProject>,
    onOpen: (String) -> Unit,
    onDuplicate: (WidgetProject) -> Unit,
    onDelete: (String) -> Unit,
    onCreate: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Header("Your library", "My Widgets")
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onCreate, modifier = Modifier.weight(1f)) { Text("＋ New") }
            TextButton(onClick = onImport, modifier = Modifier.weight(1f)) { Text("Import JSON") }
            TextButton(onClick = onExport, modifier = Modifier.weight(1f)) { Text("Export") }
        }
        if (projects.isEmpty()) {
            EmptyState("No widgets saved yet.", "Create your first widget to see it here.")
        } else {
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 20.dp)) {
                items(projects, key = { it.id }) { project ->
                    ProjectRow(project, onClick = { onOpen(project.id) }) {
                        Column(horizontalAlignment = Alignment.End) {
                            TextButton(onClick = { onDuplicate(project) }) { Text("Duplicate") }
                            TextButton(onClick = { onDelete(project.id) }) { Text("Delete", color = Color(0xFFFF8C9C)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExploreScreen(onTemplate: (String) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Header("The inspiration shelf", "Explore")
        Text(
            "Pick a starting point. Every template opens in the editor and stays fully editable.",
            Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            color = Color(0xFF9BA8C3),
        )
        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 20.dp)) {
            items(templateNames) { name ->
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 7.dp).clickable { onTemplate(name) },
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = panel),
                ) {
                    Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(when (name) { "Digital clock" -> "◷"; "Battery status" -> "▰"; else -> "✦" }, fontSize = 25.sp, color = mint)
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(name, fontWeight = FontWeight.SemiBold)
                            Text("Starter design · Tap to customize", color = Color(0xFF9BA8C3), style = MaterialTheme.typography.labelSmall)
                        }
                        Text("→", color = accent, fontSize = 21.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorScreen(
    project: WidgetProject?,
    onUpdate: ((WidgetProject) -> WidgetProject) -> Unit,
    onAdd: (String) -> Unit,
    onAddShape: (String) -> Unit,
    onCreate: () -> Unit,
    onExport: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onDuplicate: (String) -> Unit,
    onReorder: (String, Int) -> Unit,
    onImportImage: (String?) -> Unit,
) {
    if (project == null) {
        Column(Modifier.fillMaxSize()) {
            Header("Studio", "Visual editor")
            EmptyState("Your canvas is ready.", "Create a project to start arranging your widget.")
            Button(onClick = onCreate, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Create widget") }
        }
        return
    }
    var selectedId by remember(project.id) { mutableStateOf(project.elements.lastOrNull()?.id) }
    var colorTarget by rememberSaveable(project.id) { mutableStateOf("fill") }
    var grid by rememberSaveable(project.id) { mutableStateOf(true) }
    LaunchedEffect(project.elements.lastOrNull()?.id) {
        project.elements.lastOrNull()?.let { latest ->
            if (latest.id != selectedId) selectedId = latest.id
        }
    }
    Column(Modifier.fillMaxSize().navigationBarsPadding().verticalScroll(rememberScrollState())) {
        Header("Live canvas", "Editor", trailing = {
            TextButton(onClick = onExport) { Text("Export") }
        })
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("TEXT" to "＋ Text", "CLOCK" to "◷ Clock", "DATE" to "Date", "BATTERY" to "▰ Battery", "PROGRESS" to "Progress").forEach { (type, label) ->
                FilterChip(selected = false, onClick = { onAdd(type); selectedId = null }, label = { Text(label) })
            }
            FilterChip(selected = false, onClick = { onImportImage(null) }, label = { Text("▧ Image") })
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            listOf(
                "square", "rectangle", "rounded", "circle", "oval", "triangle",
                "diamond", "pentagon", "hexagon", "star", "line", "arrow",
            ).forEach { shape ->
                FilterChip(
                    selected = false,
                    onClick = { onAddShape(shape); selectedId = null },
                    label = { Text(shape.replaceFirstChar(Char::uppercase)) },
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                TextButton(onClick = onUndo) { Text("↶ Undo") }
                TextButton(onClick = onRedo) { Text("↷ Redo") }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Grid", color = Color(0xFF9BA8C3), style = MaterialTheme.typography.labelSmall)
                Switch(checked = grid, onCheckedChange = { grid = it })
            }
        }
        Spacer(Modifier.height(6.dp))
        BoxWithConstraints(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp)
                .aspectRatio(project.canvasWidth.toFloat() / project.canvasHeight.toFloat())
                .clip(RoundedCornerShape(26.dp))
                .background(
                    project.backgroundEndColor?.let { end ->
                        if (project.backgroundGradientType == "radial") Brush.radialGradient(listOf(Color(project.backgroundColor), Color(end)))
                        else Brush.linearGradient(listOf(Color(project.backgroundColor), Color(end)))
                    } ?: Brush.linearGradient(listOf(Color(project.backgroundColor), Color(project.backgroundColor))),
                )
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(26.dp)),
        ) {
            val maxWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val maxHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val density = androidx.compose.ui.platform.LocalDensity.current
            val snapX = with(density) { 18.dp.toPx() / maxWidthPx }
            val snapY = with(density) { 18.dp.toPx() / maxHeightPx }
            if (grid) {
                CanvasGrid()
            }
            project.elements.forEach { element ->
                if (element.hidden) return@forEach
                val selected = selectedId == element.id
                val shape = elementShape(element)
                val brush = element.gradientEndColor?.let {
                    if (element.gradientType == "radial") Brush.radialGradient(listOf(Color(element.color), Color(it)))
                    else Brush.linearGradient(listOf(Color(element.color), Color(it)))
                } ?: Brush.linearGradient(listOf(Color(element.color), Color(element.color)))
                Box(
                    Modifier
                        .offset { IntOffset((maxWidthPx * element.x).roundToInt(), (maxHeightPx * element.y).roundToInt()) }
                        .size(
                            width = (maxWidthPx * element.width).toInt().coerceAtLeast(32).let { with(androidx.compose.ui.platform.LocalDensity.current) { it.toDp() } },
                            height = (maxHeightPx * element.height).toInt().coerceAtLeast(24).let { with(androidx.compose.ui.platform.LocalDensity.current) { it.toDp() } },
                        )
                        .graphicsLayer { rotationZ = element.rotation; alpha = element.opacity }
                        .then(if (element.shadowBlur > 0f) Modifier.shadow(
                            elevation = element.shadowBlur.dp,
                            shape = shape,
                            ambientColor = Color(element.shadowColor),
                            spotColor = Color(element.shadowColor),
                        ) else Modifier)
                        .clip(shape)
                        .then(if (selected) Modifier.border(1.5.dp, accent, shape) else Modifier)
                        .then(if (element.type == "SHAPE") Modifier.background(brush, shape) else Modifier)
                        .then(if ((element.type == "SHAPE" || element.type == "IMAGE") && element.borderWidth > 0f) Modifier.border(element.borderWidth.dp, Color(element.borderColor), shape) else Modifier)
                        .clickable { selectedId = element.id }
                        .pointerInput(element.id, maxWidthPx, maxHeightPx, element.locked) {
                            if (!element.locked) detectDragGestures { change, drag ->
                                change.consume()
                                selectedId = element.id
                                onUpdate { current ->
                                    current.copy(elements = current.elements.map { item ->
                                        if (item.id == element.id) item.copy(
                                            x = snap((item.x + drag.x / maxWidthPx).coerceIn(0f, (1f - item.width).coerceAtLeast(0f)), snapX, grid),
                                            y = snap((item.y + drag.y / maxHeightPx).coerceIn(0f, (1f - item.height).coerceAtLeast(0f)), snapY, grid),
                                        ) else item
                                    })
                                }
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    when (element.type) {
                        "IMAGE" -> {
                            val context = LocalContext.current
                            val image = remember(element.imagePath) {
                                element.imagePath?.let { path ->
                                    if (path.startsWith("widget-assets/") && !path.contains("..")) {
                                        decodeImagePreview(File(context.filesDir, path).absolutePath)?.asImageBitmap()
                                    } else null
                                }
                            }
                            if (image != null) {
                                androidx.compose.foundation.Image(
                                    bitmap = image,
                                    contentDescription = "Imported image",
                                    contentScale = when (element.imageScale) {
                                        "fit" -> androidx.compose.ui.layout.ContentScale.Fit
                                        "fill" -> androidx.compose.ui.layout.ContentScale.FillBounds
                                        else -> androidx.compose.ui.layout.ContentScale.Crop
                                    },
                                    modifier = Modifier.fillMaxSize().clip(elementShape(element)),
                                )
                            } else {
                                Text("Image unavailable", color = Color.White, fontSize = 11.sp)
                            }
                        }
                        "PROGRESS" -> {
                            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f))) {
                                Box(Modifier.fillMaxWidth(element.progress).fillMaxSize().background(brush, CircleShape))
                            }
                        }
                        "SHAPE" -> if (element.text.isNotBlank()) {
                            Text(element.text, color = Color(element.color), fontSize = element.size.sp, maxLines = 2)
                        }
                        else -> Text(
                            text = when (element.type) {
                                "CLOCK" -> java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
                                "DATE" -> java.text.SimpleDateFormat("EEE, MMM d", java.util.Locale.getDefault()).format(java.util.Date())
                                "BATTERY" -> element.text
                                else -> element.text
                            },
                            fontSize = element.size.sp,
                            fontWeight = if (element.bold || element.type == "CLOCK") FontWeight.Bold else FontWeight.Medium,
                            fontStyle = if (element.italic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = if (element.underline) TextDecoration.Underline else TextDecoration.None,
                            letterSpacing = element.letterSpacing.sp,
                            textAlign = when (element.textAlign) {
                                "center" -> TextAlign.Center
                                "end" -> TextAlign.End
                                else -> TextAlign.Start
                            },
                            maxLines = 3,
                            color = Color(element.color),
                            modifier = Modifier.fillMaxWidth()
                                .then(element.textBackgroundColor?.let { Modifier.background(Color(it), RoundedCornerShape(6.dp)).padding(4.dp) } ?: Modifier),
                            style = TextStyle(
                                brush = element.gradientEndColor?.let { Brush.linearGradient(listOf(Color(element.color), Color(it))) },
                                fontFamily = when (element.fontFamily) {
                                    "serif" -> androidx.compose.ui.text.font.FontFamily.Serif
                                    "mono" -> androidx.compose.ui.text.font.FontFamily.Monospace
                                    "cursive" -> androidx.compose.ui.text.font.FontFamily.Cursive
                                    else -> androidx.compose.ui.text.font.FontFamily.SansSerif
                                },
                                lineHeight = (element.size * element.lineSpacing).sp,
                            ),
                        )
                    }
                    if (selected && !element.locked) {
                        Box(
                            Modifier.align(Alignment.BottomEnd).size(22.dp).clip(CircleShape)
                                .background(accent)
                                .pointerInput(element.id, maxWidthPx, maxHeightPx) {
                                    detectDragGestures { change, drag ->
                                        change.consume()
                                        onUpdate { current ->
                                            current.copy(elements = current.elements.map { item ->
                                                if (item.id == element.id) item.copy(
                                                    width = (item.width + drag.x / maxWidthPx).coerceIn(0.08f, 1f),
                                                    height = (item.height + drag.y / maxHeightPx).coerceIn(0.06f, 1f),
                                                ) else item
                                            })
                                        }
                                    }
                                },
                        )
                    }
                }
            }
            if (project.elements.isEmpty()) {
                Text(
                    "Add an element above\nthen drag it into place",
                    Modifier.align(Alignment.Center),
                    textAlign = TextAlign.Center,
                    color = Color.White.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text("PREVIEW  ·  ${project.canvasWidth} × ${project.canvasHeight}", Modifier.align(Alignment.BottomStart).padding(12.dp), color = Color.White.copy(alpha = 0.45f), fontSize = 9.sp, letterSpacing = 1.sp)
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(2 to 2, 4 to 2, 4 to 4).forEach { size ->
                FilterChip(
                    selected = project.canvasWidth == size.first && project.canvasHeight == size.second,
                    onClick = { onUpdate { it.copy(canvasWidth = size.first, canvasHeight = size.second) } },
                    label = { Text("${size.first}×${size.second}") },
                )
            }
        }
        OutlinedTextField(
            value = project.title,
            onValueChange = { value -> onUpdate { it.copy(title = value.take(60)) } },
            label = { Text("Widget name") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val selected = project.elements.firstOrNull { it.id == selectedId }
            if (selected != null) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { onDuplicate(selected.id) }) { Text("Duplicate") }
                    TextButton(onClick = { onReorder(selected.id, 1) }) { Text("Forward") }
                    TextButton(onClick = { onReorder(selected.id, -1) }) { Text("Back") }
                    TextButton(onClick = { onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(hidden = !it.hidden) else it }) } }) { Text(if (selected.hidden) "Show" else "Hide") }
                    TextButton(onClick = { onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(locked = !it.locked) else it }) } }) { Text(if (selected.locked) "Unlock" else "Lock") }
                    TextButton(onClick = {
                        onUpdate { current -> current.copy(elements = current.elements.filterNot { it.id == selected.id }) }
                        selectedId = null
                    }) { Text("Delete", color = Color(0xFFFF8C9C)) }
                }
            } else {
                Text("Drag items to arrange", color = Color(0xFF9BA8C3), style = MaterialTheme.typography.labelSmall)
                TextButton(onClick = onExport) { Text("Save & share") }
            }
        }
        val selected = project.elements.firstOrNull { it.id == selectedId }
        if (selected != null) {
            Text("Selected · ${selected.type.lowercase().replaceFirstChar(Char::uppercase)}", Modifier.padding(horizontal = 20.dp), color = accent, style = MaterialTheme.typography.labelMedium)
            if (selected.type == "IMAGE") {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onImportImage(selected.id) }) { Text("Replace image") }
                    listOf("fit", "crop", "fill").forEach { mode ->
                        FilterChip(selected.imageScale == mode, onClick = {
                            onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(imageScale = mode) else it }) }
                        }, label = { Text(mode) })
                    }
                }
            }
            if (selected.type == "TEXT" || selected.type == "CLOCK" || selected.type == "DATE" || selected.type == "BATTERY") {
                OutlinedTextField(
                    value = selected.text,
                    onValueChange = { text -> onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(text = text.take(200)) else it }) } },
                    label = { Text("Text content") },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                )
                SliderProperty("Font size", selected.size, 10f..64f, onValue = { value ->
                    onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(size = value) else it }) }
                })
                NumericProperty("Font size", selected.size, 10f..64f) { value ->
                    onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(size = value) else it }) }
                }
                SliderProperty("Letter spacing", selected.letterSpacing, -0.2f..1f, onValue = { value ->
                    onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(letterSpacing = value) else it }) }
                })
                SliderProperty("Line spacing", selected.lineSpacing, 0.5f..2.5f, onValue = { value ->
                    onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(lineSpacing = value) else it }) }
                })
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected.bold, onClick = { onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(bold = !it.bold) else it }) } }, label = { Text("Bold") })
                    FilterChip(selected.italic, onClick = { onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(italic = !it.italic) else it }) } }, label = { Text("Italic") })
                    FilterChip(selected.underline, onClick = { onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(underline = !it.underline) else it }) } }, label = { Text("Underline") })
                    listOf("start", "center", "end").forEach { align ->
                        FilterChip(selected.textAlign == align, onClick = { onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(textAlign = align) else it }) } }, label = { Text(align) })
                    }
                    listOf("sans", "serif", "mono", "cursive").forEach { font ->
                        FilterChip(selected.fontFamily == font, onClick = { onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(fontFamily = font) else it }) } }, label = { Text(font) })
                    }
                }
            }
            OutlinedTextField(
                value = selected.layerName,
                onValueChange = { name -> onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(layerName = name.take(60)) else it }) } },
                label = { Text("Layer name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
            )
            if (selected.type == "SHAPE" || selected.type == "IMAGE" || selected.type == "PROGRESS") {
                SliderProperty("Width", selected.width, 0.08f..1f, onValue = { value -> onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(width = value) else it }) } })
                SliderProperty("Height", selected.height, 0.06f..1f, onValue = { value -> onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(height = value) else it }) } })
                SliderProperty("Rotation", selected.rotation, -180f..180f, onValue = { value -> onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(rotation = value) else it }) } })
                if (selected.type == "SHAPE" || selected.type == "IMAGE") {
                    SliderProperty("Corner radius", selected.cornerRadius, 0f..64f, onValue = { value ->
                        onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(cornerRadius = value, cornerTopStart = value, cornerTopEnd = value, cornerBottomStart = value, cornerBottomEnd = value) else it }) }
                    })
                    NumericProperty("Corner radius", selected.cornerRadius, 0f..128f) { value ->
                        onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(cornerRadius = value, cornerTopStart = value, cornerTopEnd = value, cornerBottomStart = value, cornerBottomEnd = value) else it }) }
                    }
                    if (selected.type == "PROGRESS") {
                        SliderProperty("Progress value", selected.progress, 0f..1f, onValue = { value ->
                            onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(progress = value) else it }) }
                        })
                    }
                    listOf("Top left" to "cornerTopStart", "Top right" to "cornerTopEnd", "Bottom right" to "cornerBottomEnd", "Bottom left" to "cornerBottomStart").forEach { (label, corner) ->
                        val value = when (corner) {
                            "cornerTopStart" -> selected.cornerTopStart
                            "cornerTopEnd" -> selected.cornerTopEnd
                            "cornerBottomEnd" -> selected.cornerBottomEnd
                            else -> selected.cornerBottomStart
                        }
                        SliderProperty(label, value, 0f..64f, onValue = { radius ->
                            onUpdate { p -> p.copy(elements = p.elements.map { item ->
                                if (item.id == selected.id) when (corner) {
                                    "cornerTopStart" -> item.copy(cornerTopStart = radius)
                                    "cornerTopEnd" -> item.copy(cornerTopEnd = radius)
                                    "cornerBottomEnd" -> item.copy(cornerBottomEnd = radius)
                                    else -> item.copy(cornerBottomStart = radius)
                                } else item
                            }) }
                        })
                    }
                }
                SliderProperty("Border width", selected.borderWidth, 0f..16f, onValue = { value -> onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(borderWidth = value) else it }) } })
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf("fill", "border", "shadow") + if (selected.type == "TEXT") listOf("background") else emptyList()).forEach { target ->
                    FilterChip(colorTarget == target, onClick = { colorTarget = target }, label = { Text(target.replaceFirstChar(Char::uppercase)) })
                }
            }
            ColorEditor(
                color = when (colorTarget) {
                    "border" -> selected.borderColor
                    "shadow" -> selected.shadowColor
                    "background" -> selected.textBackgroundColor ?: 0xFF172033.toInt()
                    else -> selected.color
                },
                gradientEnd = selected.gradientEndColor,
                gradientType = selected.gradientType,
                onColor = { value ->
                    onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) when (colorTarget) {
                        "border" -> it.copy(borderColor = value)
                        "shadow" -> it.copy(shadowColor = value)
                        "background" -> it.copy(textBackgroundColor = value)
                        else -> it.copy(color = value)
                    } else it }) }
                },
                onGradient = { value ->
                    onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(gradientEndColor = value) else it }) }
                },
                onGradientType = { type ->
                    onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(gradientType = type) else it }) }
                },
            )
            SliderProperty("Opacity", selected.opacity, 0f..1f, onValue = { value -> onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(opacity = value) else it }) } })
            SliderProperty("Shadow blur", selected.shadowBlur, 0f..32f, onValue = { value -> onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(shadowBlur = value) else it }) } })
            SliderProperty("Shadow X", selected.shadowOffsetX, -32f..32f, onValue = { value -> onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(shadowOffsetX = value) else it }) } })
            SliderProperty("Shadow Y", selected.shadowOffsetY, -32f..32f, onValue = { value -> onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(shadowOffsetY = value) else it }) } })
            if (selected.type == "TEXT") {
                FilterChip(selected.textBackgroundColor != null, onClick = {
                    onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == selected.id) it.copy(textBackgroundColor = if (it.textBackgroundColor == null) 0xFF172033.toInt() else null) else it }) }
                }, label = { Text(if (selected.textBackgroundColor == null) "Add text background" else "Remove text background") })
            }
        } else {
            Text("CANVAS BACKGROUND", Modifier.padding(start = 20.dp, top = 8.dp), color = accent, style = MaterialTheme.typography.labelMedium)
            ColorEditor(
                color = project.backgroundColor,
                gradientEnd = project.backgroundEndColor,
                gradientType = project.backgroundGradientType,
                onColor = { color -> onUpdate { it.copy(backgroundColor = color) } },
                onGradient = { color -> onUpdate { it.copy(backgroundEndColor = color) } },
                onGradientType = { type -> onUpdate { it.copy(backgroundGradientType = type) } },
            )
        }
        Text("LAYERS", Modifier.padding(start = 20.dp, top = 12.dp, bottom = 4.dp), color = accent, style = MaterialTheme.typography.labelMedium, letterSpacing = 1.2.sp)
        project.elements.asReversed().forEach { layer ->
            Row(
                Modifier.fillMaxWidth().clickable { selectedId = layer.id }.padding(horizontal = 18.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(if (selectedId == layer.id) "●  ${layer.layerName.ifBlank { layer.type }}" else "○  ${layer.layerName.ifBlank { layer.type }}", color = if (selectedId == layer.id) accent else MaterialTheme.colorScheme.onBackground, modifier = Modifier.clickable { selectedId = layer.id })
                Row {
                    TextButton(onClick = { onUpdate { p -> p.copy(elements = p.elements.map { if (it.id == layer.id) it.copy(hidden = !it.hidden) else it }) } }) { Text(if (layer.hidden) "Hidden" else "Visible") }
                    TextButton(onClick = { onReorder(layer.id, -1) }) { Text("↓") }
                }
            }
        }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun SliderProperty(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onValue: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(104.dp), style = MaterialTheme.typography.labelSmall, color = Color(0xFFB8C2D8))
        Slider(value = value.coerceIn(range), onValueChange = onValue, valueRange = range)
        Text("%.1f".format(java.util.Locale.US, value), Modifier.width(40.dp), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End)
    }
}

@Composable
private fun elementShape(element: WidgetElement): androidx.compose.ui.graphics.Shape =
    when (element.shape) {
        "circle" -> CircleShape
        "square", "rectangle" -> RectangleShape
        "oval" -> androidx.compose.foundation.shape.RoundedCornerShape(percent = 50)
        "triangle" -> GenericShape { size, _ ->
            moveTo(size.width / 2, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close()
        }
        "diamond" -> GenericShape { size, _ ->
            moveTo(size.width / 2, 0f); lineTo(size.width, size.height / 2); lineTo(size.width / 2, size.height); lineTo(0f, size.height / 2); close()
        }
        "arrow" -> GenericShape { size, _ ->
            moveTo(0f, size.height * 0.3f)
            lineTo(size.width * 0.62f, size.height * 0.3f)
            lineTo(size.width * 0.62f, 0f)
            lineTo(size.width, size.height * 0.5f)
            lineTo(size.width * 0.62f, size.height)
            lineTo(size.width * 0.62f, size.height * 0.7f)
            lineTo(0f, size.height * 0.7f)
            close()
        }
        "pentagon", "hexagon", "star" -> GenericShape { size, _ ->
            val points = when (element.shape) { "pentagon" -> 5; "hexagon" -> 6; else -> 10 }
            for (i in 0 until points) {
                val ratio = if (element.shape == "star" && i % 2 == 1) 0.42f else 0.5f
                val angle = Math.PI * 2 * i / points - Math.PI / 2
                val x = size.width / 2 + kotlin.math.cos(angle).toFloat() * size.width * ratio
                val y = size.height / 2 + kotlin.math.sin(angle).toFloat() * size.height * ratio
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        else -> androidx.compose.foundation.shape.RoundedCornerShape(
            topStart = element.cornerTopStart.dp,
            topEnd = element.cornerTopEnd.dp,
            bottomEnd = element.cornerBottomEnd.dp,
            bottomStart = element.cornerBottomStart.dp,
        )
    }

@Composable
private fun CanvasGrid() {
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val step = 18.dp.toPx()
        val gridColor = Color.White.copy(alpha = 0.055f)
        var x = 0f
        while (x < size.width) {
            drawLine(gridColor, androidx.compose.ui.geometry.Offset(x, 0f), androidx.compose.ui.geometry.Offset(x, size.height), 0.5.dp.toPx())
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(gridColor, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), 0.5.dp.toPx())
            y += step
        }
    }
}

@Composable
private fun ColorEditor(
    color: Int,
    gradientEnd: Int?,
    gradientType: String,
    onColor: (Int) -> Unit,
    onGradient: (Int?) -> Unit,
    onGradientType: (String) -> Unit,
) {
    var hex by remember(color) { mutableStateOf("#%08X".format(color)) }
    var recentColors by remember { mutableStateOf(listOf<Int>()) }
    var favoriteColors by remember { mutableStateOf(listOf<Int>()) }
    fun applyColor(value: Int) {
        onColor(value)
        recentColors = (listOf(value) + recentColors).distinct().take(8)
        hex = "#%08X".format(value)
    }
    val colors = listOf(0xFFF5F7FF.toInt(), 0xFF74E0B2.toInt(), 0xFFB9A2FF.toInt(), 0xFFFFC979.toInt(), 0xFFFF8198.toInt(), 0xFF53C7E8.toInt(), 0xFF121827.toInt())
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)) {
        Text("COLOR · HEX / RGB / HSV / OPACITY", color = Color(0xFF9BA8C3), style = MaterialTheme.typography.labelSmall, letterSpacing = 0.6.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = hex,
                onValueChange = { value ->
                    hex = value.uppercase().take(9)
                    val digits = hex.removePrefix("#")
                    if (digits.length == 6 || digits.length == 8) {
                        digits.toLongOrNull(16)?.let { parsed -> applyColor(if (digits.length == 6) (0xFF000000L or parsed).toInt() else parsed.toInt()) }
                    }
                },
                label = { Text("ARGB hex") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.padding(start = 10.dp).size(42.dp).clip(CircleShape).background(Color(color)))
        }
        colors.chunked(7).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 5.dp)) {
                row.forEach { swatch ->
                    Box(
                        Modifier.size(30.dp).clip(CircleShape).background(Color(swatch))
                            .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                            .clickable { applyColor(swatch) },
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Recent & saved colors", color = Color(0xFF9BA8C3), style = MaterialTheme.typography.labelSmall)
            TextButton(onClick = { favoriteColors = (favoriteColors + color).distinct().take(12) }) { Text("☆ Save current") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (favoriteColors + recentColors).distinct().forEach { saved ->
                Box(Modifier.size(28.dp).clip(CircleShape).background(Color(saved)).clickable { applyColor(saved) })
            }
        }
        val r = AndroidColor.red(color)
        val g = AndroidColor.green(color)
        val b = AndroidColor.blue(color)
        listOf("R" to r, "G" to g, "B" to b).forEach { (label, value) ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(label, Modifier.width(22.dp), color = Color(0xFF9BA8C3))
                Slider(value = value.toFloat(), onValueChange = { channel ->
                    val next = when (label) {
                        "R" -> AndroidColor.argb(AndroidColor.alpha(color), channel.toInt(), g, b)
                        "G" -> AndroidColor.argb(AndroidColor.alpha(color), r, channel.toInt(), b)
                        else -> AndroidColor.argb(AndroidColor.alpha(color), r, g, channel.toInt())
                    }
                    applyColor(next)
                }, valueRange = 0f..255f)
            }
        }
        val hsv = FloatArray(3).also { AndroidColor.colorToHSV(color, it) }
        listOf(0 to 360f, 1 to 1f, 2 to 1f).forEach { (channel, max) ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(listOf("H", "S", "V")[channel], Modifier.width(22.dp), color = Color(0xFF9BA8C3))
                Slider(value = hsv[channel], onValueChange = { updated ->
                    hsv[channel] = updated
                    val next = AndroidColor.HSVToColor(AndroidColor.alpha(color), hsv)
                    applyColor(next)
                }, valueRange = 0f..max)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Alpha", Modifier.width(50.dp), color = Color(0xFF9BA8C3))
            Slider(value = AndroidColor.alpha(color).toFloat(), onValueChange = { alpha ->
                val next = AndroidColor.argb(alpha.toInt(), r, g, b)
                applyColor(next)
            }, valueRange = 0f..255f)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Gradient", color = Color(0xFFB8C2D8))
            Switch(checked = gradientEnd != null, onCheckedChange = { enabled -> onGradient(if (enabled) colors[2] else null) })
        }
        if (gradientEnd != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("End color", Modifier.width(70.dp), color = Color(0xFF9BA8C3))
                colors.forEach { swatch ->
                    Box(Modifier.padding(3.dp).size(25.dp).clip(CircleShape).background(Color(swatch)).clickable { onGradient(swatch) })
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("linear", "radial").forEach { type ->
                    FilterChip(gradientType == type, onClick = { onGradientType(type) }, label = { Text(type.replaceFirstChar(Char::uppercase)) })
                }
            }
        }
    }
}

@Composable
private fun NumericProperty(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onValue: (Float) -> Unit) {
    var input by remember(value) { mutableStateOf("%.1f".format(java.util.Locale.US, value)) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Color(0xFFB8C2D8), style = MaterialTheme.typography.labelSmall)
        OutlinedTextField(
            value = input,
            onValueChange = { text ->
                input = text.filter { it.isDigit() || it == '.' }.take(6)
                input.toFloatOrNull()?.let { onValue(it.coerceIn(range)) }
            },
            singleLine = true,
            modifier = Modifier.width(92.dp),
        )
    }
}

@Composable
private fun SettingsScreen(dark: Boolean, onToggleTheme: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Header("Make it comfortable", "Settings")
        Card(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = panel),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Dark appearance", fontWeight = FontWeight.SemiBold)
                    Text("Saved on this device", color = Color(0xFF9BA8C3), style = MaterialTheme.typography.labelSmall)
                }
                Switch(checked = dark, onCheckedChange = { onToggleTheme() })
            }
        }
        Card(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = panel),
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("About Widget Studio", fontWeight = FontWeight.SemiBold)
                Text("Offline-first widget design. Projects stay on your device. Add a Widget Studio widget from your launcher's widget picker to place a saved design on your home screen.", color = Color(0xFF9BA8C3))
                Text("Version 1.0 · No account required", color = accent, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun EmptyState(title: String, detail: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("✦", color = accent, fontSize = 28.sp)
        Spacer(Modifier.height(8.dp))
        Text(title, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(5.dp))
        Text(detail, color = Color(0xFF9BA8C3), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
    }
}
