package com.seoului.launcher

import android.content.Intent
import android.os.Bundle
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.awaitPointerEvent
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LaunchableApp(
    val label: String,
    val packageName: String,
    val icon: android.graphics.drawable.Drawable
)

private data class SeoulPalette(
    val name: String,
    val background: Color,
    val panel: Color,
    val accent: Color,
    val text: Color,
    val muted: Color
)

private val palettes = listOf(
    SeoulPalette("Seoul Midnight", Color(0xFF080B12), Color(0xFF142033), Color(0xFFAFC5DF), Color(0xFFE8EEF6), Color(0xFF91A1B6)),
    SeoulPalette("Blue Hour", Color(0xFF0A1422), Color(0xFF172B43), Color(0xFF8EC5E8), Color(0xFFEAF4FC), Color(0xFF9DB4C9)),
    SeoulPalette("After Dark", Color(0xFF100C14), Color(0xFF251A2B), Color(0xFFD1A9C8), Color(0xFFF4EAF2), Color(0xFFB6A4B4)),
    SeoulPalette("Silver Night", Color(0xFF10151B), Color(0xFF202A34), Color(0xFFC2D0DC), Color(0xFFF0F3F6), Color(0xFFA4B0BC))
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val apps = loadLaunchableApps()
        val preferences = getSharedPreferences("seoul_ui", MODE_PRIVATE)
        val initialTheme = preferences.getString("theme", "Seoul Midnight") ?: "Seoul Midnight"

        setContent {
            var selectedTheme by remember { mutableStateOf(initialTheme) }
            val palette = palettes.firstOrNull { it.name == selectedTheme } ?: palettes.first()
            SideEffect {
                window.statusBarColor = palette.background.toArgb()
                window.navigationBarColor = android.graphics.Color.BLACK
            }
            MaterialTheme {
                SeoulLauncher(
                    apps = apps,
                    palette = palette,
                    selectedTheme = selectedTheme,
                    onThemeSelected = {
                        selectedTheme = it
                        preferences.edit().putString("theme", it).apply()
                    },
                    onLaunch = { packageName ->
                        packageManager.getLaunchIntentForPackage(packageName)?.let(::startActivity)
                    }
                )
            }
        }
    }

    private fun loadLaunchableApps(): List<LaunchableApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0)
            .map { info ->
                LaunchableApp(
                    label = info.loadLabel(packageManager).toString(),
                    packageName = info.activityInfo.packageName,
                    icon = info.loadIcon(packageManager)
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }
    }
}

@Composable
private fun SeoulLauncher(
    apps: List<LaunchableApp>,
    palette: SeoulPalette,
    selectedTheme: String,
    onThemeSelected: (String) -> Unit,
    onLaunch: (String) -> Unit
) {
    var selectedTab by remember { mutableStateOf("Home") }
    var search by remember { mutableStateOf("") }
    var clock by remember { mutableStateOf(currentTime()) }
    var date by remember { mutableStateOf(currentDate()) }

    // Refresh only while Home is visible, once per minute.
    LaunchedEffect(selectedTab) {
        if (selectedTab == "Home") {
            while (true) {
                clock = currentTime()
                date = currentDate()
                delay(60_000L)
            }
        }
    }

    var visibleApps by remember(apps) { mutableStateOf(apps) }
    LaunchedEffect(apps) {
        snapshotFlow { search.trim() }
            .debounce(140)
            .distinctUntilChanged()
            .collect { query ->
                visibleApps = if (query.isBlank()) apps
                else apps.filter { it.label.contains(query, ignoreCase = true) }
            }
    }

    Surface(
        modifier = Modifier.fillMaxSize().pointerInput(selectedTab) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var previousY = down.position.y
                var distance = 0f
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    val currentY = change.position.y
                    distance += currentY - previousY
                    previousY = currentY
                    if (selectedTab == "Home" && distance < -76f) {
                        selectedTab = "Apps"
                        break
                    }
                } while (change.pressed)
            }
        },
        color = palette.background
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("SEOUL UI", color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp)
                Text("0.4.0", color = palette.muted, fontSize = 10.sp, letterSpacing = 1.sp)
            }

            when (selectedTab) {
                "Home" -> HomeScreen(
                    clock = clock,
                    date = date,
                    apps = apps,
                    palette = palette,
                    onOpenApps = { selectedTab = "Apps" },
                    onLaunch = onLaunch
                )
                "Apps" -> AppsScreen(
                    apps = visibleApps,
                    total = apps.size,
                    search = search,
                    onSearchChange = { search = it },
                    palette = palette,
                    onLaunch = onLaunch
                )
                else -> StudioScreen(
                    selectedTheme = selectedTheme,
                    onThemeSelected = onThemeSelected,
                    palette = palette
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(palette.panel).padding(horizontal = 10.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavigationItem("Home", selectedTab, palette, Icons.Rounded.Home) { selectedTab = "Home" }
                NavigationItem("Apps", selectedTab, palette, Icons.Rounded.Apps) { selectedTab = "Apps" }
                NavigationItem("Studio", selectedTab, palette, Icons.Rounded.Palette) { selectedTab = "Studio" }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun HomeScreen(
    clock: String,
    date: String,
    apps: List<LaunchableApp>,
    palette: SeoulPalette,
    onOpenApps: () -> Unit,
    onLaunch: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(Modifier.height(46.dp))
        Text(clock, color = palette.text, fontSize = 76.sp, fontWeight = FontWeight.ExtraLight, letterSpacing = (-4).sp)
        Text(date, color = palette.muted, fontSize = 11.sp, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(30.dp))

        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(palette.panel).clickable(onClick = onOpenApps).padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("YOUR SPACE", color = palette.accent, fontSize = 10.sp, letterSpacing = 1.7.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(7.dp))
                Text("A calmer way to begin.", color = palette.text, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Text("Your phone. Your Seoul.", color = palette.muted, fontSize = 12.sp)
            }
            Icon(Icons.Rounded.Apps, contentDescription = "Open applications", tint = palette.accent, modifier = Modifier.size(28.dp))
        }

        Spacer(Modifier.height(28.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("FREQUENTLY USED", color = palette.text, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onOpenApps, contentPadding = PaddingValues(0.dp)) {
                Text("VIEW ALL", color = palette.accent, fontSize = 9.sp, letterSpacing = 1.2.sp)
            }
        }

        val quickApps = apps.take(8)
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 12.dp)
        ) {
            items(quickApps, key = { it.packageName }) { app ->
                AppTile(app, palette, onClick = { onLaunch(app.packageName) })
            }
        }
    }
}

@Composable
private fun AppsScreen(
    apps: List<LaunchableApp>,
    total: Int,
    search: String,
    onSearchChange: (String) -> Unit,
    palette: SeoulPalette,
    onLaunch: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(Modifier.height(26.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("SEOUL / LIBRARY", color = palette.accent, fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
                Spacer(Modifier.height(7.dp))
                Text("Applications", color = palette.text, fontSize = 32.sp,
                    fontWeight = FontWeight.Light, letterSpacing = (-0.8).sp)
                Spacer(Modifier.height(4.dp))
                Text("$total applications", color = palette.muted, fontSize = 12.sp)
            }
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(15.dp)).background(palette.panel),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Apps, contentDescription = "App library",
                    tint = palette.accent, modifier = Modifier.size(21.dp))
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(palette.panel).padding(horizontal = 15.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accent)
            Spacer(Modifier.width(11.dp))
            BasicTextField(
                value = search,
                onValueChange = onSearchChange,
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = palette.text, fontSize = 14.sp),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(palette.accent),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (search.isEmpty()) Text("Search your apps", color = palette.muted, fontSize = 13.sp)
                    inner()
                }
            )
            if (search.isNotEmpty()) {
                Text("×", color = palette.accent, fontSize = 22.sp,
                    modifier = Modifier.clickable { onSearchChange("") }.padding(start = 8.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            if (search.isBlank()) "ALL APPLICATIONS" else "${apps.size} RESULTS",
            color = palette.muted, fontSize = 9.sp, letterSpacing = 1.6.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 3.dp, bottom = 2.dp)
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
            contentPadding = PaddingValues(top = 9.dp, bottom = 20.dp)
        ) {
            items(apps, key = { it.packageName }) { app ->
                AppTile(app, palette, onClick = { onLaunch(app.packageName) })
            }
        }
    }
}

@Composable
private fun StudioScreen(
    selectedTheme: String,
    onThemeSelected: (String) -> Unit,
    palette: SeoulPalette
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(Modifier.height(30.dp))
        Text("SEOUL Studio", color = palette.text, fontSize = 29.sp, fontWeight = FontWeight.Light)
        Spacer(Modifier.height(6.dp))
        Text("Make this space feel like yours.", color = palette.muted, fontSize = 12.sp)
        Spacer(Modifier.height(28.dp))
        Text("COLOR THEMES", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.7.sp)
        Spacer(Modifier.height(14.dp))

        palettes.forEach { option ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (selectedTheme == option.name) palette.panel else palette.background)
                    .clickable { onThemeSelected(option.name) }
                    .padding(15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf(option.background, option.panel, option.accent).forEach { color ->
                        Box(Modifier.size(22.dp).clip(RoundedCornerShape(8.dp)).background(color))
                    }
                }
                Spacer(Modifier.width(14.dp))
                Text(option.name, color = palette.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                if (selectedTheme == option.name) {
                    Text("ACTIVE", color = palette.accent, fontSize = 9.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("More customization is coming in future updates.", color = palette.muted, fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun NavigationItem(
    label: String,
    selected: String,
    palette: SeoulPalette,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val active = label == selected
    Column(
        modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)
            .padding(horizontal = 19.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = if (active) palette.accent else palette.muted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, color = if (active) palette.accent else palette.muted, fontSize = 10.sp)
    }
}

@Composable
private fun AppTile(app: LaunchableApp, palette: SeoulPalette, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AndroidView(
            factory = { context -> ImageView(context).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                setPadding(5, 5, 5, 5)
            } },
            update = { it.setImageDrawable(app.icon) },
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(15.dp))
        )
        Spacer(Modifier.height(7.dp))
        Text(app.label, color = palette.text, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun currentTime(): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

private fun currentDate(): String =
    SimpleDateFormat("EEEE  ·  MMMM d", Locale.getDefault())
        .format(Date()).uppercase(Locale.getDefault())
