package com.nexora.booster

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import rikka.shizuku.Shizuku

private val Bg = Color(0xFF080D17)
private val Panel = Color(0xFF111C2D)
private val Blue = Color(0xFF55B8FF)
private val Muted = Color(0xFF91A4BF)

class MainActivity : ComponentActivity() {
    private var binderReady by mutableStateOf(false)
    private var permissionGranted by mutableStateOf(false)
    private var shizukuMessage by mutableStateOf("Checking Shizuku…")
    private var refreshRate by mutableStateOf("--")
    private var games by mutableStateOf(emptyList<GameApp>())

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        runOnUiThread { refreshShizukuState() }
    }
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        runOnUiThread {
            binderReady = false
            permissionGranted = false
            shizukuMessage = "Shizuku disconnected"
        }
    }
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == REQUEST_CODE) {
            runOnUiThread {
                permissionGranted = grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED
                shizukuMessage = if (permissionGranted) "Authorization granted" else "Authorization denied"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        loadDeviceInfo()
        loadGames()
        refreshShizukuState()

        setContent {
            NexoraTheme {
                NexoraScreen(
                    binderReady = binderReady,
                    permissionGranted = permissionGranted,
                    shizukuMessage = shizukuMessage,
                    refreshRate = refreshRate,
                    games = games,
                    onRequestPermission = { requestShizukuPermission() },
                    onOpenShizuku = { openShizuku() },
                    onOpenGameSettings = { openGameSettings() },
                    onRefresh = { loadDeviceInfo(); loadGames(); refreshShizukuState() },
                    onLaunchGame = { packageName -> launchGame(packageName) }
                )
            }
        }
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        super.onDestroy()
    }

    private fun refreshShizukuState() {
        binderReady = try { Shizuku.pingBinder() } catch (_: Throwable) { false }
        permissionGranted = binderReady && try {
            Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) { false }

        shizukuMessage = when {
            !binderReady -> "Start Shizuku service first"
            permissionGranted -> "Authorization granted"
            else -> "Shizuku connected · permission required"
        }
    }

    private fun requestShizukuPermission() {
        if (!binderReady) {
            shizukuMessage = "Shizuku service is not running"
            return
        }
        try {
            if (Shizuku.isPreV11()) {
                shizukuMessage = "Please update Shizuku to v11 or newer"
                return
            }
            if (!permissionGranted) Shizuku.requestPermission(REQUEST_CODE)
        } catch (e: Exception) {
            shizukuMessage = "Permission request failed: ${e.message ?: "unknown error"}"
        }
    }

    private fun openShizuku() {
        val intent = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
        if (intent != null) startActivity(intent)
        else shizukuMessage = "Shizuku Manager is not installed"
    }

    private fun loadDeviceInfo() {
        val mode = if (android.os.Build.VERSION.SDK_INT >= 30) display?.mode else null
        refreshRate = mode?.refreshRate?.let { "${it.toInt()} Hz" } ?: "Unavailable"
    }

    private fun loadGames() {
        games = GameManager.findLaunchableApps(this)
    }

    private fun launchGame(packageName: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) startActivity(launch)
    }

    private fun openGameSettings() {
        try {
            startActivity(Intent("android.settings.GAME_SETTINGS"))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    companion object { private const val REQUEST_CODE = 7301 }
}

@Composable
private fun NexoraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Blue,
            background = Bg,
            surface = Panel,
            onBackground = Color.White,
            onSurface = Color.White
        ),
        content = content
    )
}

@Composable
private fun NexoraScreen(
    binderReady: Boolean,
    permissionGranted: Boolean,
    shizukuMessage: String,
    refreshRate: String,
    games: List<GameApp>,
    onRequestPermission: () -> Unit,
    onOpenShizuku: () -> Unit,
    onOpenGameSettings: () -> Unit,
    onRefresh: () -> Unit,
    onLaunchGame: (String) -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) }

    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = Color(0xFF0D1625), contentColor = Blue) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Home, null) },
                    label = { Text("Home") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.SportsEsports, null) },
                    label = { Text("Games") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Security, null) },
                    label = { Text("Access") }
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier.size(46.dp).background(
                            Brush.linearGradient(listOf(Color(0xFF164A78), Color(0xFF14233B))),
                            RoundedCornerShape(15.dp)
                        ),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.Bolt, null, tint = Blue, modifier = Modifier.size(28.dp)) }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text("NEXORA", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                        Text("ALL PERMISSION · GAME BOOSTER", color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
                    }
                    IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, "Refresh", tint = Muted) }
                }
            }

            if (selectedTab == 0) {
                item {
                    Box(
                        Modifier.fillMaxWidth().background(
                            Brush.linearGradient(listOf(Color(0xFF142D4B), Color(0xFF101A2B), Color(0xFF17243A))),
                            RoundedCornerShape(24.dp)
                        ).padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("PERFORMANCE CENTER", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                            Text("Ready to play?", fontSize = 27.sp, fontWeight = FontWeight.Bold)
                            Text("Manage your game access and device information in one place.", color = Muted, fontSize = 12.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                StatPill("DISPLAY", refreshRate)
                                StatPill("MODE", "NON-ROOT")
                            }
                            Button(
                                onClick = onOpenGameSettings,
                                colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Bg),
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Bolt, null)
                                Spacer(Modifier.width(8.dp))
                                Text("OPEN GAME SETTINGS", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                item {
                    SectionTitle("SHIZUKU CONNECTION", "Privileged access status")
                    ShizukuCard(binderReady, permissionGranted, shizukuMessage, onRequestPermission, onOpenShizuku)
                }
                item {
                    SectionTitle("QUICK TOOLS", "Android-supported actions")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickCard("Game settings", Icons.Default.Tune, Modifier.weight(1f), onOpenGameSettings)
                        QuickCard("Refresh status", Icons.Default.Refresh, Modifier.weight(1f), onRefresh)
                    }
                }
                item {
                    Text(
                        "NEXORA does not promise a fixed FPS increase. Actual performance depends on the device, game and Android thermal/power limits.",
                        color = Muted, fontSize = 10.sp, lineHeight = 15.sp
                    )
                }
            } else if (selectedTab == 1) {
                item {
                    SectionTitle("GAME CENTER", "${games.size} launchable apps found")
                }
                if (games.isEmpty()) {
                    item { Text("No launchable games or apps found.", color = Muted) }
                } else {
                    items(games, key = { it.packageName }) { game ->
                        Row(
                            Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp))
                                .clickable { onLaunchGame(game.packageName) }.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.SportsEsports, null, tint = Blue, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(game.label, fontWeight = FontWeight.SemiBold)
                                Text(game.packageName, color = Muted, fontSize = 10.sp)
                            }
                            Icon(Icons.Default.PlayArrow, null, tint = Blue)
                        }
                    }
                }
            } else {
                item { SectionTitle("PERMISSION CENTER", "Explicit user authorization") }
                item { ShizukuCard(binderReady, permissionGranted, shizukuMessage, onRequestPermission, onOpenShizuku) }
                item {
                    Text(
                        "Shizuku must be started by the device owner using its supported startup method. NEXORA only requests its own Shizuku authorization. ADB permissions are limited and are not equivalent to root.",
                        color = Muted, fontSize = 12.sp, lineHeight = 19.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 0.7.sp)
        Text(subtitle, color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Column(
        Modifier.background(Color(0x332A9FEF), RoundedCornerShape(12.dp)).padding(horizontal = 13.dp, vertical = 9.dp)
    ) {
        Text(label, color = Muted, fontSize = 9.sp, letterSpacing = 1.sp)
        Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
private fun ShizukuCard(
    binderReady: Boolean,
    permissionGranted: Boolean,
    message: String,
    onRequest: () -> Unit,
    onOpen: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(19.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Security, null, tint = Blue, modifier = Modifier.size(27.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Shizuku API", fontWeight = FontWeight.Bold)
                Text(message, color = Muted, fontSize = 11.sp)
            }
            Surface(
                color = if (permissionGranted) Color(0xFF164A39) else Color(0xFF49351C),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(
                    if (permissionGranted) "GRANTED" else if (binderReady) "CONNECTED" else "OFFLINE",
                    color = if (permissionGranted) Color(0xFF7CE0B2) else Color(0xFFFFC477),
                    fontSize = 9.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        Button(
            onClick = if (binderReady) onRequest else onOpen,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Blue, contentColor = Bg)
        ) {
            Text(
                when {
                    permissionGranted -> "PERMISSION ACTIVE"
                    binderReady -> "AUTHORIZE NEXORA"
                    else -> "OPEN SHIZUKU"
                },
                fontWeight = FontWeight.Bold
            )
        }
        if (!permissionGranted) {
            Text("Authorization is requested through Shizuku's own confirmation dialog.", color = Muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun QuickCard(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.background(Panel, RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(15.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Icon(icon, null, tint = Blue, modifier = Modifier.size(24.dp))
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
    }
}
