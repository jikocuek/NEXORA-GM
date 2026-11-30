package com.nexora.booster

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HomeScreen(
    vm: NexoraViewModel,
    onNav: (Int) -> Unit,
    onPermission: () -> Unit,
    onPro: () -> Unit,
    onSettings: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Header(onPro, onSettings)
        HeroCard(vm, onPermission)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(Icons.Default.Memory, "CPU", if (vm.shizukuGranted) "${vm.cpu}%" else "--", vm.cpuHist, 0f, 100f, Modifier.weight(1f))
            StatCard(Icons.Default.DeveloperBoard, "RAM", "${vm.ramPct}%", vm.ramHist, 0f, 100f, Modifier.weight(1f))
            StatCard(Icons.Default.Thermostat, "Suhu", "${vm.temp.toInt()}°C", vm.tempHist, 25f, 50f, Modifier.weight(1f))
        }
        NavRow(Icons.Default.SportsEsports, "Game Space", "Buka game favoritmu dengan cepat") { onNav(1) }
        NavRow(Icons.Default.BarChart, "Monitor", "Pantau CPU, RAM & suhu secara real-time") { onNav(2) }
        SectionHeader("Fitur Premium", "Lihat Semua") { onNav(3) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PremiumTile(Icons.Default.RocketLaunch, "Performance Mode", vm.perfMode, Modifier.weight(1f)) { vm.togglePerf() }
            PremiumTile(Icons.Default.CleaningServices, "Memory Cleaner", false, Modifier.weight(1f)) { vm.boostNow() }
            PremiumTile(Icons.Default.AcUnit, "Cooler Mode", vm.coolerMode, Modifier.weight(1f)) { vm.toggleCooler() }
            PremiumTile(Icons.Default.TouchApp, "Touch Optimizer", vm.touchMode, Modifier.weight(1f)) { vm.toggleTouch() }
        }
        PermissionBanner(vm, onPermission)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Header(onPro: () -> Unit, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        val shape = RoundedCornerShape(20.dp)
        Box(
            Modifier.size(60.dp).clip(shape).border(1.5.dp, NX.Purple, shape),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.foundation.Image(
                androidx.compose.ui.res.painterResource(R.drawable.nexora_avatar), null,
                Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("NEXORA", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp, maxLines = 1)
            Text("Game Booster & Performance", color = NX.Muted, fontSize = 12.sp, maxLines = 1)
        }
        Row(
            Modifier.clip(CircleShape).border(1.dp, NX.Border, CircleShape).background(Color(0xB3140D28))
                .clickable(onClick = onPro).padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.WorkspacePremium, null, tint = NX.PurpleLight, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Pro", color = NX.PurpleLight, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Pengaturan", tint = Color.White) }
    }
}

@Composable
private fun HeroCard(vm: NexoraViewModel, onPermission: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        PerfGauge(vm.score, vm.gaugeLabel, Modifier.align(Alignment.TopEnd).padding(top = 26.dp, end = 12.dp).size(128.dp))
        Column(Modifier.padding(20.dp)) {
            Row(Modifier.clickable(onClick = onPermission), verticalAlignment = Alignment.CenterVertically) {
                val c = when {
                    vm.shizukuGranted && !vm.shizukuReconnecting -> NX.Green
                    vm.shizukuGranted || vm.shizukuRunning || vm.shizukuSaved -> NX.Orange
                    else -> NX.Red
                }
                Box(Modifier.size(12.dp).clip(CircleShape).background(c))
                Spacer(Modifier.width(10.dp))
                Text(
                    when {
                        vm.shizukuGranted && vm.shizukuReconnecting -> "Shizuku: menyambung ulang…"
                        vm.shizukuGranted -> "Shizuku Connected"
                        vm.shizukuRunning -> "Shizuku: Izin Diperlukan"
                        vm.shizukuSaved -> "Shizuku tersimpan • menunggu aktif"
                        else -> "Shizuku Tidak Aktif"
                    },
                    fontWeight = FontWeight.Medium, fontSize = 14.sp
                )
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Default.ChevronRight, null, tint = NX.Muted, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(18.dp))
            Column(Modifier.fillMaxWidth(0.56f)) {
                Text("Device Performance", color = NX.Muted, fontSize = 15.sp)
                Text(vm.scoreLabel, fontSize = 42.sp, fontWeight = FontWeight.Bold, lineHeight = 46.sp)
                Text(vm.scoreDesc, color = NX.Muted, fontSize = 13.sp, lineHeight = 18.sp)
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.clip(CircleShape).background(Color(0xB3140D28)).border(1.dp, NX.Border, CircleShape)
                    .clickable { vm.boostNow() }.padding(horizontal = 18.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Bolt, null, tint = NX.Purple, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Boost Sekarang", fontWeight = FontWeight.Medium, fontSize = 15.sp)
                Spacer(Modifier.width(14.dp))
                Icon(Icons.Default.ChevronRight, null, tint = NX.Muted, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun StatCard(
    icon: ImageVector, title: String, value: String,
    values: List<Float>, minV: Float, maxV: Float, modifier: Modifier
) {
    GlassCard(modifier.height(130.dp), radius = 20.dp) {
        Sparkline(values, NX.Purple, minV, maxV, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(52.dp))
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = NX.PurpleLight, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, color = NX.Muted, fontSize = 14.sp)
            }
            Spacer(Modifier.height(6.dp))
            Text(value, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun NavRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), radius = 22.dp, onClick = onClick) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(54.dp).clip(CircleShape).background(Color(0x66A78BFF)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Color(0xFFE9E2FF), modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(sub, color = NX.Muted, fontSize = 13.sp)
            }
            Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0x66A78BFF)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.ChevronRight, null, tint = Color.White)
            }
        }
    }
}

@Composable
private fun PremiumTile(icon: ImageVector, title: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    GlassCard(modifier.height(104.dp), radius = 18.dp, onClick = onClick, border = if (active) NX.Purple else NX.Border) {
        Column(
            Modifier.fillMaxSize().padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, null, tint = if (active) NX.Purple else Color(0xFFE0E0EE), modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                title, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 15.sp,
                color = if (active) NX.PurpleLight else Color.White
            )
        }
    }
}

@Composable
private fun PermissionBanner(vm: NexoraViewModel, onClick: () -> Unit) {
    val ok = vm.allPermissionsOk
    GlassCard(Modifier.fillMaxWidth(), radius = 22.dp, onClick = onClick) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(Color(0x66A78BFF)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.VerifiedUser, null, tint = Color.White, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (ok) "Semua Permission Aktif" else "Permission Belum Lengkap",
                    fontSize = 16.sp, fontWeight = FontWeight.SemiBold
                )
                Text(
                    if (ok) "Shizuku • Akses Sistem • Optimasi Lengkap"
                    else "Ketuk untuk aktifkan: ${vm.missingPermissions.joinToString(", ")}",
                    color = NX.Muted, fontSize = 12.sp
                )
            }
            if (ok) {
                Icon(Icons.Outlined.CheckCircle, null, tint = NX.Green, modifier = Modifier.size(34.dp))
            } else {
                Icon(Icons.Default.ErrorOutline, null, tint = NX.Orange, modifier = Modifier.size(34.dp))
            }
        }
    }
}
