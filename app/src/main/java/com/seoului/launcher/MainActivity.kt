package com.seoului.launcher

import android.content.Intent
import android.os.Bundle
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Midnight = Color(0xFF080D16)
private val Panel = Color(0xFF142033)
private val SoftBlue = Color(0xFFAFC5DF)
private val MainText = Color(0xFFE8EEF6)
private val MutedText = Color(0xFF91A1B6)

data class LaunchableApp(
    val label: String,
    val packageName: String,
    val icon: android.graphics.drawable.Drawable
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(8, 13, 22)
        window.navigationBarColor = android.graphics.Color.rgb(8, 13, 22)
        val apps = loadLaunchableApps()
        setContent {
            MaterialTheme {
                SeoulHome(apps = apps, onLaunch = { packageName ->
                    packageManager.getLaunchIntentForPackage(packageName)?.let(::startActivity)
                })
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
private fun SeoulHome(apps: List<LaunchableApp>, onLaunch: (String) -> Unit) {
    var search by remember { mutableStateOf("") }
    val date = remember {
        SimpleDateFormat("EEEE  ·  MMMM d", Locale.ENGLISH)
            .format(Date()).uppercase(Locale.ENGLISH)
    }
    val visibleApps = apps.filter { it.label.contains(search, ignoreCase = true) }

    Surface(modifier = Modifier.fillMaxSize(), color = Midnight) {
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
            Spacer(Modifier.height(22.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("SEOUL UI", color = SoftBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 3.sp)
                Text("0.1.0", color = MutedText, fontSize = 11.sp)
            }
            Spacer(Modifier.height(44.dp))
            Text(
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
                color = MainText, fontSize = 58.sp, fontWeight = FontWeight.Light, letterSpacing = (-2).sp
            )
            Spacer(Modifier.height(5.dp))
            Text(date, color = MutedText, fontSize = 11.sp, letterSpacing = 1.5.sp)
            Spacer(Modifier.height(28.dp))
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(Panel).padding(17.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("YOUR SPACE", color = SoftBlue, fontSize = 10.sp, letterSpacing = 1.7.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text("A calmer way to begin.", color = MainText, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text("Make this screen yours.", color = MutedText, fontSize = 12.sp)
                }
                Icon(Icons.Rounded.Apps, contentDescription = "Apps", tint = SoftBlue, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.height(25.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("APPLICATIONS", color = MainText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
                Spacer(Modifier.weight(1f))
                Text("${apps.size} apps", color = MutedText, fontSize = 11.sp)
            }
            Spacer(Modifier.height(12.dp))
            TextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search apps", color = MutedText, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MutedText) },
                shape = RoundedCornerShape(18.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = SoftBlue, focusedTextColor = MainText, unfocusedTextColor = MainText
                )
            )
            Spacer(Modifier.height(12.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(17.dp)
            ) {
                items(visibleApps, key = { it.packageName }) { app ->
                    AppTile(app = app, onClick = { onLaunch(app.packageName) })
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 15.dp)
                    .clip(RoundedCornerShape(24.dp)).background(Panel).padding(vertical = 13.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("SEOUL", color = SoftBlue, fontSize = 10.sp, letterSpacing = 3.sp, fontWeight = FontWeight.SemiBold)
                Text("   ·   ", color = MutedText)
                Text("YOUR PHONE, YOUR STYLE", color = MutedText, fontSize = 9.sp, letterSpacing = 1.sp)
            }
        }
    }
}

@Composable
private fun AppTile(app: LaunchableApp, onClick: () -> Unit) {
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
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
        )
        Spacer(Modifier.height(7.dp))
        Text(app.label, color = MainText, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
