package com.ggspace.free

import android.Manifest
import android.app.ActivityManager
import android.content.*
import android.net.Uri
import android.os.*
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay

private val Green = Color(0xFF39FF88)
private val Purple = Color(0xFFB44CFF)

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        setContent {
            MaterialTheme(darkColorScheme(background = Color(0xFF070914), surface = Color(0xFF141A33),
                primary = Green, secondary = Purple)) { App(vm) }
        }
    }
}

@Composable
fun App(vm: MainViewModel) {
    var page by remember { mutableIntStateOf(0) }
    val s by vm.state.collectAsState()
    Scaffold(bottomBar = {
        NavigationBar {
            listOf("Ana sayfa" to "⌂", "Oyunlar" to "🎮", "Nişangâh" to "🎯", "Cihaz" to "📊").forEachIndexed { i, (name, icon) ->
                NavigationBarItem(page == i, { page = i }, { Text(icon, fontSize = 20.sp) }, label = { Text(name) })
            }
        }
    }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("GG SPACE", color = Green, fontSize = 28.sp, fontWeight = FontWeight.Black)
            when (page) {
                0 -> Home { page = it }
                1 -> Games(vm, s)
                2 -> Crosshair(vm, s)
                else -> Device()
            }
        }
    }
}

@Composable
fun ToolCard(title: String, subtitle: String, action: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = action)) {
        Column(Modifier.padding(18.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Purple, fontSize = 13.sp)
        }
    }
}

@Composable
fun Home(go: (Int) -> Unit) {
    val c = LocalContext.current
    Text("Ücretsiz, reklamsız, üyeliksiz.")
    Button(onClick = {
        if (Settings.canDrawOverlays(c)) c.startForegroundService(Intent(c, OverlayService::class.java))
        else c.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}")))
    }, modifier = Modifier.fillMaxWidth()) { Text("Oyun panelini başlat") }
    OutlinedButton(onClick = { c.stopService(Intent(c, OverlayService::class.java)) },
        modifier = Modifier.fillMaxWidth()) { Text("Paneli durdur") }
    ToolCard("Oyunlar", "Oyunlarını ekle ve başlat") { go(1) }
    ToolCard("Nişangâh", "Şekil, renk, boyut ve konum") { go(2) }
    ToolCard("Cihaz", "RAM, pil, sıcaklık, depolama") { go(3) }
}

@Composable
fun Games(vm: MainViewModel, s: State) {
    val c = LocalContext.current
    val apps by vm.apps.collectAsState()
    var adding by remember { mutableStateOf(false) }
    val (games, others) = apps.partition { it.pkg in s.added || (it.game && it.pkg !in s.removed) }
    Button(onClick = { adding = !adding }) { Text(if (adding) "Listeye dön" else "Oyun ekle") }
    if (!adding && games.isEmpty()) Text("Oyun bulunamadı. \"Oyun ekle\" ile seç.")
    (if (adding) others else games).forEach { a ->
        Row(Modifier.fillMaxWidth()) {
            Text(a.name, Modifier.weight(1f).padding(top = 12.dp))
            if (adding) TextButton({ vm.update { it.copy(added = it.added + a.pkg, removed = it.removed - a.pkg) } }) { Text("Ekle") }
            else {
                TextButton({ c.packageManager.getLaunchIntentForPackage(a.pkg)?.let(c::startActivity) }) { Text("Başlat") }
                TextButton({ vm.update { it.copy(added = it.added - a.pkg, removed = it.removed + a.pkg) } }) { Text("Kaldır") }
            }
        }
    }
}

@Composable
fun Crosshair(vm: MainViewModel, s: State) {
    AndroidView(factory = { CrossView(it) }, modifier = Modifier.fillMaxWidth().height(110.dp),
        update = { it.s = s; it.invalidate() })
    Row { Text("Göster", Modifier.weight(1f)); Switch(s.on, { v -> vm.update { it.copy(on = v) } }) }
    Row { listOf("Artı", "Nokta", "Daire").forEachIndexed { i, n ->
        FilterChip(s.shape == i, { vm.update { it.copy(shape = i) } }, { Text(n) }, Modifier.padding(end = 8.dp)) } }
    Row { listOf("Yeşil", "Kırmızı", "Mavi", "Mor", "Beyaz").forEachIndexed { i, n ->
        Text(n, Modifier.weight(1f).clickable { vm.update { it.copy(color = i) } }.padding(vertical = 8.dp),
            color = Color(COLORS[i]), fontWeight = if (s.color == i) FontWeight.Black else FontWeight.Light) } }
    Setting("Boyut", s.size, 8f..64f) { v -> vm.update { it.copy(size = v) } }
    Setting("Kalınlık", s.thick, 1f..8f) { v -> vm.update { it.copy(thick = v) } }
    Setting("Opaklık", s.alpha, 0.2f..1f) { v -> vm.update { it.copy(alpha = v) } }
    Setting("Yatay konum", s.x, -200f..200f) { v -> vm.update { it.copy(x = v) } }
    Setting("Dikey konum", s.y, -200f..200f) { v -> vm.update { it.copy(y = v) } }
    TextButton({ vm.update { State(added = it.added, removed = it.removed) } }) { Text("Varsayılana dön") }
}

@Composable
fun Setting(name: String, value: Float, range: ClosedFloatingPointRange<Float>, change: (Float) -> Unit) {
    Column { Text(name); Slider(value, change, valueRange = range) }
}

@Composable
fun Device() {
    val c = LocalContext.current
    val info by produceState("Okunuyor…") {
        while (true) {
            val m = ActivityManager.MemoryInfo().also { c.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
            val b = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val disk = StatFs(c.filesDir.path)
            val gb = 1_073_741_824.0
            value = "Model: ${Build.MANUFACTURER} ${Build.MODEL}\nAndroid: ${Build.VERSION.RELEASE}\n" +
                "CPU: ${Build.SUPPORTED_ABIS.first()}, ${Runtime.getRuntime().availableProcessors()} çekirdek\n" +
                "Boş RAM: %.1f / %.1f GB\n".format(m.availMem / gb, m.totalMem / gb) +
                "Boş depolama: %.1f / %.1f GB\n".format(disk.availableBytes / gb, disk.totalBytes / gb) +
                "Pil: %${b?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)}\n" +
                "Pil sıcaklığı: ${(b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0} °C"
            delay(2000)
        }
    }
    Text(info, lineHeight = 28.sp)
    Text("Başka oyunların FPS değeri normal bir uygulama tarafından okunamaz, bu yüzden gösterilmiyor.", color = Purple)
}
