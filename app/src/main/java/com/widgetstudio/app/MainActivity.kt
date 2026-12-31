package com.widgetstudio.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.widgetstudio.app.data.WidgetElement
import com.widgetstudio.app.data.WidgetProject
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
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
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
                        require(total <= 1_000_000) { "Project file is too large." }
                        output.write(buffer, 0, count)
                    }
                    val bytes = output.toByteArray()
                    require(bytes.size <= 1_000_000) { "Project file is too large." }
                    bytes.toString(Charsets.UTF_8)
                } ?: error("Unable to read the selected file.")
                viewModel.importProject(json)
                selectedTab = 3
                scope.launch { snackbar.showSnackbar("Project imported") }
            } catch (error: IOException) {
                scope.launch { snackbar.showSnackbar("Import failed: ${error.localizedMessage ?: "file unavailable"}") }
            } catch (error: IllegalArgumentException) {
                scope.launch { snackbar.showSnackbar("Import failed: ${error.localizedMessage ?: "invalid project"}") }
            } catch (error: JSONException) {
                scope.launch { snackbar.showSnackbar("Import failed: the project file is corrupted") }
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
                            onCreate = { viewModel.createProject(); selectedTab = 3 },
                            onExport = { exportLauncher.launch("${current?.title ?: "widget"}.json") },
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
    onCreate: () -> Unit,
    onExport: () -> Unit,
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
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        Header("Live canvas", "Editor", trailing = {
            TextButton(onClick = onExport) { Text("Export") }
        })
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("TEXT" to "＋ Text", "SHAPE" to "◧ Shape", "CLOCK" to "◷ Clock", "BATTERY" to "▰ Battery").forEach { (type, label) ->
                FilterChip(selected = false, onClick = { onAdd(type); selectedId = null }, label = { Text(label) })
            }
        }
        Spacer(Modifier.height(6.dp))
        BoxWithConstraints(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp)
                .aspectRatio(project.canvasWidth.toFloat() / project.canvasHeight.toFloat())
                .clip(RoundedCornerShape(26.dp))
                .background(Color(project.backgroundColor))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(26.dp)),
        ) {
            val maxWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val maxHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            project.elements.forEach { element ->
                val selected = selectedId == element.id
                Box(
                    Modifier
                        .offset { IntOffset((maxWidthPx * element.x).roundToInt(), (maxHeightPx * element.y).roundToInt()) }
                        .clip(RoundedCornerShape(12.dp))
                        .then(if (selected) Modifier.border(1.dp, accent, RoundedCornerShape(12.dp)) else Modifier)
                        .background(if (element.type == "SHAPE") Color(element.color).copy(alpha = 0.28f) else Color.Transparent)
                        .clickable { selectedId = element.id }
                        .pointerInput(element.id, maxWidthPx, maxHeightPx) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                selectedId = element.id
                                onUpdate { current ->
                                    current.copy(elements = current.elements.map { item ->
                                        if (item.id == element.id) item.copy(
                                            x = (item.x + drag.x / maxWidthPx).coerceIn(0f, 0.9f),
                                            y = (item.y + drag.y / maxHeightPx).coerceIn(0f, 0.86f),
                                        ) else item
                                    })
                                }
                            }
                        }
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = when (element.type) {
                            "CLOCK" -> java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
                            "BATTERY" -> element.text
                            else -> element.text
                        },
                        color = Color(element.color),
                        fontSize = element.size.sp,
                        fontWeight = if (element.type == "CLOCK") FontWeight.Bold else FontWeight.Medium,
                        maxLines = 2,
                    )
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
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(0xFFF5F7FF.toInt(), 0xFF74E0B2.toInt(), 0xFFB9A2FF.toInt(), 0xFFFFC979.toInt()).forEach { color ->
                        Box(
                            Modifier.size(28.dp).clip(CircleShape).background(Color(color))
                                .then(if (selected.color == color) Modifier.border(2.dp, accent, CircleShape) else Modifier)
                                .clickable {
                                    onUpdate { current ->
                                        current.copy(elements = current.elements.map { if (it.id == selected.id) it.copy(color = color) else it })
                                    }
                                },
                        )
                    }
                }
                TextButton(onClick = {
                    onUpdate { current -> current.copy(elements = current.elements.filterNot { it.id == selected.id }) }
                    selectedId = null
                }) { Text("Delete", color = Color(0xFFFF8C9C)) }
            } else {
                Text("Drag items to arrange", color = Color(0xFF9BA8C3), style = MaterialTheme.typography.labelSmall)
                TextButton(onClick = onExport) { Text("Save & share") }
            }
        }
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
