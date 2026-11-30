package com.nexora.booster

import android.content.Intent
import android.graphics.Color as AColor
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {
    private val vm: NexoraViewModel by viewModels()

    private val binderListener = Shizuku.OnBinderReceivedListener { runOnUiThread { vm.refreshPermissions() } }
    private val deadListener = Shizuku.OnBinderDeadListener { runOnUiThread { vm.refreshPermissions() } }
    private val permListener = Shizuku.OnRequestPermissionResultListener { _, _ ->
        runOnUiThread { vm.refreshPermissions() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT)
        )
        Shizuku.addBinderReceivedListenerSticky(binderListener)
        Shizuku.addBinderDeadListener(deadListener)
        Shizuku.addRequestPermissionResultListener(permListener)
        vm.refreshPermissions()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { vm.runSampling() }
        }

        setContent {
            NexoraTheme {
                var tab by remember { mutableIntStateOf(0) }
                var dialog by remember { mutableIntStateOf(0) } // 0 none, 1 settings, 2 pro, 3 whitelist
                val snack = remember { SnackbarHostState() }

                LaunchedEffect(vm.toast) {
                    vm.toast?.let {
                        snack.showSnackbar(it)
                        vm.toast = null
                    }
                }

                Box(Modifier.fillMaxSize().background(NX.BgBrush)) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        snackbarHost = { SnackbarHost(snack) },
                        bottomBar = { BottomBar(tab) { tab = it } }
                    ) { pad ->
                        Box(Modifier.padding(pad)) {
                            when (tab) {
                                0 -> HomeScreen(
                                    vm, onNav = { tab = it }, onPermission = { onPermissionClick() },
                                    onPro = { dialog = 2 }, onSettings = { dialog = 1 }
                                )
                                1 -> GamesScreen(vm)
                                2 -> MonitorScreen(vm)
                                else -> ToolsScreen(vm, onWhitelist = { dialog = 3 }, onPermission = { onPermissionClick() })
                            }
                        }
                    }
                    vm.busyLabel?.let { BusyOverlay(it) }
                    when (dialog) {
                        1 -> SettingsDialog(vm, onWhitelist = { dialog = 3 }, onDismiss = { dialog = 0 })
                        2 -> ProDialog { dialog = 0 }
                        3 -> WhitelistDialog(vm) { dialog = 0 }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshPermissions()
    }

    override fun onDestroy() {
        Shizuku.removeBinderReceivedListener(binderListener)
        Shizuku.removeBinderDeadListener(deadListener)
        Shizuku.removeRequestPermissionResultListener(permListener)
        super.onDestroy()
    }

    private fun onPermissionClick() {
        vm.refreshPermissions()
        when {
            !vm.shizukuRunning -> openShizuku()
            !vm.shizukuGranted -> try {
                Shizuku.requestPermission(REQ)
            } catch (t: Throwable) {
                vm.toast = "Gagal meminta izin Shizuku: ${t.message}"
            }
            else -> vm.grantViaShizuku()
        }
    }

    private fun openShizuku() {
        val i = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
        if (i != null) {
            startActivity(i)
            vm.toast = "Start Shizuku dulu, lalu kembali ke NEXORA"
        } else {
            vm.toast = "Shizuku belum terpasang — buka halaman unduhan"
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
        }
    }

    companion object {
        private const val REQ = 7301
    }
}

@Composable
private fun BottomBar(sel: Int, onSel: (Int) -> Unit) {
    val items = listOf(
        "Beranda" to Icons.Default.Home,
        "Game" to Icons.Default.SportsEsports,
        "Monitor" to Icons.Default.BarChart,
        "Tools" to Icons.Default.GridView
    )
    NavigationBar(containerColor = Color(0xFF0A0A10), tonalElevation = 0.dp) {
        items.forEachIndexed { i, (label, icon) ->
            NavigationBarItem(
                selected = sel == i,
                onClick = { onSel(i) },
                icon = { Icon(icon, label) },
                label = { Text(label, fontSize = 12.sp) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = NX.Purple,
                    selectedTextColor = NX.Purple,
                    indicatorColor = Color.Transparent,
                    unselectedIconColor = NX.Muted,
                    unselectedTextColor = NX.Muted
                )
            )
        }
    }
}

@Composable
private fun BusyOverlay(label: String) {
    Box(
        Modifier.fillMaxSize().background(Color(0xCC000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = NX.Purple)
            Spacer(Modifier.height(16.dp))
            Text(label, color = Color.White)
        }
    }
}
