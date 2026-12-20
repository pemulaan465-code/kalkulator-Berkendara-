@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ridecare.ai

import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.roundToInt

val Bg = Color(0xFF05070B)
val Surf = Color(0xFF111A2B)
val Blue = Color(0xFF3B82F6)
val Green = Color(0xFF34C759)
val Amber = Color(0xFFFFB020)
val Red = Color(0xFFFF5252)
val Muted = Color(0xFF9FB0C8)

val TYPES = listOf("Sepeda motor", "Mobil", "Mobil diesel", "Kendaraan lainnya")
val FUELS = listOf("Pertalite", "Pertamax", "Pertamax Turbo", "Solar", "Dexlite", "Lainnya")
val CATS = listOf("Bensin", "Oli", "Servis", "Suku cadang", "Perjalanan", "Lainnya")
const val NODATA = "belum ada data"

fun String.d(): Double = replace(',', '.').toDoubleOrNull() ?: 0.0
fun n(x: Double, dec: Int = 1): String = String.format(Locale("id", "ID"), "%,." + dec + "f", x)
fun rp(x: Double): String = "Rp" + String.format(Locale("id", "ID"), "%,.0f", x)
fun trim(x: Double): String = if (x == x.toLong().toDouble()) x.toLong().toString() else x.toString()
fun today(): String = LocalDate.now().toString()

class Store(val db: Db, val prefs: SharedPreferences) {
    var rev by mutableIntStateOf(0)
    var activeId by mutableLongStateOf(prefs.getLong("active", 0L))
    fun bump() { rev++ }
    fun setActive(id: Long) { activeId = id; prefs.edit().putLong("active", id).apply() }
    fun active(): Vehicle? {
        val vs = db.vehicles()
        return vs.firstOrNull { it.id == activeId } ?: vs.firstOrNull()
    }
    fun price(f: String): Double = prefs.getFloat("price_$f", 10000f).toDouble()
    fun setPrice(f: String, p: Double) { prefs.edit().putFloat("price_$f", p.toFloat()).apply() }
    fun speed(): Double = prefs.getFloat("speed", 40f).toDouble()
    fun setSpeed(s: Double) { prefs.edit().putFloat("speed", s.toFloat()).apply() }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(Db(this), getSharedPreferences("ridecare", MODE_PRIVATE))
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Blue, onPrimary = Color.White,
                    background = Bg, surface = Bg,
                    onBackground = Color.White, onSurface = Color.White,
                    surfaceVariant = Surf, onSurfaceVariant = Muted,
                    secondaryContainer = Color(0xFF1E3A8A), onSecondaryContainer = Color.White
                )
            ) {
                Surface(color = Bg, modifier = Modifier.fillMaxSize()) { App(store) }
            }
        }
    }
}

@Composable
fun App(st: Store) {
    var tab by remember { mutableIntStateOf(0) }
    var settings by remember { mutableStateOf(false) }
    val tabs = listOf("🏠" to "Beranda", "🧮" to "Hitung", "🚗" to "Kendaraan", "🔧" to "Perawatan", "🧾" to "Riwayat")
    Scaffold(
        containerColor = Bg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (settings) "Pengaturan" else "RideCare AI", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = { settings = !settings }) { Text(if (settings) "Tutup" else "⚙️ Pengaturan") }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Surf) {
                tabs.forEachIndexed { i, (ic, l) ->
                    NavigationBarItem(
                        selected = tab == i && !settings,
                        onClick = { tab = i; settings = false },
                        icon = { Text(ic, fontSize = 20.sp) },
                        label = { Text(l, fontSize = 10.sp, maxLines = 1) }
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            if (settings) SettingsScreen(st) else when (tab) {
                0 -> Dashboard(st) { tab = it }
                1 -> Hitung(st) { tab = it }
                2 -> Kendaraan(st)
                3 -> Perawatan(st) { tab = it }
                else -> Riwayat(st) { tab = it }
            }
        }
    }
}

@Composable
fun Panel(mod: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Surf),
        shape = RoundedCornerShape(16.dp),
        modifier = mod.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
    }
}

@Composable
fun F(label: String, v: String, num: Boolean = false, on: (String) -> Unit) {
    OutlinedTextField(
        value = v, onValueChange = on, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (num) KeyboardType.Decimal else KeyboardType.Text),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    )
}

@Composable
fun Chips(opts: List<String>, sel: String, on: (String) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        opts.forEach { o -> FilterChip(selected = o == sel, onClick = { on(o) }, label = { Text(o) }) }
    }
}

@Composable
fun KV(a: String, b: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(a, color = Muted)
        Text(b, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun Big(text: String) { Text(text, fontSize = 28.sp, fontWeight = FontWeight.Bold) }

@Composable
fun Small(text: String) { Text(text, fontSize = 12.sp, color = Muted) }

fun stColor(s: Status): Color = when (s) { Status.OK -> Green; Status.SOON -> Amber; Status.OVER -> Red }

@Composable
fun NoVehicle(go: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Belum ada kendaraan", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Tambahkan kendaraan dulu agar semua fitur bisa dipakai.", color = Muted, modifier = Modifier.padding(vertical = 12.dp))
        Button(onClick = { go(2) }) { Text("Tambah kendaraan") }
    }
}

@Composable
fun BarChart(values: List<Pair<String, Double>>) {
    val mx = (values.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1.0)
    Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
        values.forEach { (l, x) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.width(26.dp).height((100 * x / mx).coerceAtLeast(2.0).dp).background(Blue, RoundedCornerShape(4.dp)))
                Text(l, fontSize = 11.sp, color = Muted)
            }
        }
    }
}

// ---------- Beranda ----------
@Composable
fun Dashboard(st: Store, go: (Int) -> Unit) {
    val v = remember(st.rev, st.activeId) { st.active() }
    if (v == null) { NoVehicle(go); return }
    val items = remember(st.rev, v.id) { st.db.items(v.id) }
    val logs = remember(st.rev, v.id) { st.db.logs(v.id) }
    val fuel = logs.filter { it.cat == "Bensin" && it.odo > 0 && it.liters > 0 }.sortedBy { it.odo }
    val real = if (fuel.size >= 2) (fuel.last().odo - fuel.first().odo) / fuel.drop(1).sumOf { it.liters } else 0.0
    val oli = items.firstOrNull { it.name == "Oli mesin" }
    val next = items.filter { it.intKm > 0 || it.intDays > 0 }.maxByOrNull { ratio(it, v.odo) }
    val ym = YearMonth.now()
    val month = logs.filter { it.date.startsWith(ym.toString()) }.sumOf { it.amount }
    val chart = (5 downTo 0).map { i ->
        val m = ym.minusMonths(i.toLong())
        m.monthValue.toString() to logs.filter { it.date.startsWith(m.toString()) }.sumOf { it.amount }
    }
    val per100 = if (v.kmpl > 0) 100 / v.kmpl * st.price(v.fuel.ifBlank { "Pertalite" }) else 0.0
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel {
            Small("Kendaraan aktif: " + v.type)
            Text(v.name.ifBlank { "Tanpa nama" }, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Big(n(v.odo, 0) + " km")
            Small("Kilometer kendaraan")
        }
        Panel {
            Text("Konsumsi BBM", fontWeight = FontWeight.Bold)
            KV("Data kendaraan", if (v.kmpl > 0) n(v.kmpl) + " km/L" else NODATA)
            KV("Rata-rata riil (dari catatan bensin)", if (real > 0) n(real) + " km/L" else "butuh 2 catatan bensin")
            KV("Biaya per 100 km", if (per100 > 0) rp(per100) else "-")
        }
        Panel {
            Text("Pengingat ganti oli", fontWeight = FontWeight.Bold)
            if (oli == null) Text("Belum ada data oli", color = Muted) else {
                val s = statusOf(ratio(oli, v.odo))
                Text(s.label, color = stColor(s), fontWeight = FontWeight.Bold)
                if (oli.intKm > 0) Small("Sisa " + n(oli.lastKm + oli.intKm - v.odo, 0) + " km sampai jadwal")
            }
        }
        Panel {
            Text("Servis berikutnya", fontWeight = FontWeight.Bold)
            if (next == null) Text("Belum ada jadwal", color = Muted) else {
                val s = statusOf(ratio(next, v.odo))
                Text(next.name + ": " + s.label.replace("Oli masih aman", "Aman"), color = stColor(s))
            }
        }
        Panel {
            Text("Total pengeluaran", fontWeight = FontWeight.Bold)
            Big(rp(logs.sumOf { it.amount }))
            Small("Bulan ini: " + rp(month))
            Spacer(Modifier.height(8.dp))
            BarChart(chart)
            Small("Pengeluaran 6 bulan terakhir (angka = bulan)")
        }
        Button(onClick = { go(1) }, modifier = Modifier.fillMaxWidth()) { Text("Kalkulator perjalanan") }
        OutlinedButton(onClick = { go(2) }, modifier = Modifier.fillMaxWidth()) { Text("Data kendaraan") }
        OutlinedButton(onClick = { go(3) }, modifier = Modifier.fillMaxWidth()) { Text("Perawatan") }
    }
}

// ---------- Hitung ----------
@Composable
fun Hitung(st: Store, go: (Int) -> Unit) {
    val v = remember(st.rev, st.activeId) { st.active() }
    if (v == null) { NoVehicle(go); return }
    var dist by remember(v.id) { mutableStateOf("") }
    var round by remember(v.id) { mutableStateOf(false) }
    var cons by remember(v.id) { mutableStateOf(if (v.kmpl > 0) trim(v.kmpl) else "") }
    var fuelT by remember(v.id) { mutableStateOf(if (v.fuel in FUELS) v.fuel else FUELS[0]) }
    var price by remember(v.id) { mutableStateOf(trim(st.price(if (v.fuel in FUELS) v.fuel else FUELS[0]))) }
    var speed by remember { mutableStateOf(trim(st.speed())) }
    var addOdo by remember { mutableStateOf(true) }
    var note by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf("") }
    val km = dist.d() * (if (round) 2 else 1)
    val c = cons.d()
    val liters = if (c > 0) km / c else 0.0
    val cost = liters * price.d()
    val sp = speed.d()
    val mins = if (sp > 0) (km / sp * 60).roundToInt() else 0
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Kalkulator perjalanan", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Small("Kendaraan: " + v.name + ". Jarak diisi manual; peta dan rute otomatis menyusul di tahap berikutnya.")
        F("Jarak sekali jalan (km)", dist, true) { dist = it; saved = "" }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = round, onCheckedChange = { round = it })
            Text("  Pulang-pergi")
        }
        F("Konsumsi BBM (km per liter)", cons, true) { cons = it }
        Text("Jenis BBM", color = Muted)
        Chips(FUELS, fuelT) { fuelT = it; price = trim(st.price(it)) }
        F("Harga BBM per liter (Rp)", price, true) { price = it; st.setPrice(fuelT, it.d()) }
        F("Kecepatan rata-rata (km/jam)", speed, true) { speed = it; if (it.d() > 0) st.setSpeed(it.d()) }
        if (km > 0) {
            Panel {
                KV("Jarak total", n(km) + " km")
                KV("Estimasi waktu", if (mins > 0) (mins / 60).toString() + " jam " + (mins % 60) + " menit" else "-")
                KV("Kebutuhan bensin", if (c > 0) n(liters, 2) + " liter" else "isi konsumsi BBM")
                KV("Estimasi biaya", rp(cost))
            }
            F("Catatan (opsional)", note) { note = it }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = addOdo, onCheckedChange = { addOdo = it })
                Text("  Tambahkan ke odometer")
            }
            Button(modifier = Modifier.fillMaxWidth(), onClick = {
                st.db.addLog(LogEntry(0, v.id, today(), "Perjalanan",
                    note.ifBlank { "Perjalanan" } + (if (round) " (PP)" else ""), cost, liters, km, if (addOdo) v.odo + km else 0.0))
                if (addOdo) st.db.setOdo(v.id, v.odo + km)
                st.bump(); dist = ""; note = ""; saved = "Perjalanan disimpan ke riwayat."
            }) { Text("Simpan ke riwayat") }
        }
        if (saved.isNotEmpty()) Text(saved, color = Green)
    }
}

// ---------- Kendaraan ----------
@Composable
fun Kendaraan(st: Store) {
    val vs = remember(st.rev) { st.db.vehicles() }
    val act = remember(st.rev, st.activeId) { st.active() }
    var edit by remember { mutableStateOf<Vehicle?>(null) }
    var adding by remember { mutableStateOf(false) }
    var del by remember { mutableStateOf<Vehicle?>(null) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) { Text("+ Tambah kendaraan") }
        vs.forEach { v ->
            Panel {
                Text(v.name.ifBlank { "Tanpa nama" } + if (v.id == act?.id) "  (aktif)" else "", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Small(v.type + ", " + n(v.odo, 0) + " km")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (v.id != act?.id) TextButton(onClick = { st.setActive(v.id); st.bump() }) { Text("Pakai") }
                    TextButton(onClick = { edit = v }) { Text("Ubah") }
                    TextButton(onClick = { del = v }) { Text("Hapus", color = Red) }
                }
            }
        }
        if (act != null) {
            Panel {
                Text("Spesifikasi dan performa", fontWeight = FontWeight.Bold)
                KV("Kapasitas mesin", if (act.cc > 0) act.cc.toString() + " cc" else NODATA)
                KV("Jenis mesin", act.engine.ifBlank { NODATA })
                KV("Bahan bakar", act.fuel.ifBlank { NODATA })
                KV("Tenaga", act.hp.ifBlank { NODATA })
                KV("Torsi", act.torque.ifBlank { NODATA })
                KV("Kecepatan maksimum", act.vmax.ifBlank { NODATA })
                KV("Konsumsi BBM", if (act.kmpl > 0) n(act.kmpl) + " km/L" else NODATA)
                KV("Kapasitas tangki", if (act.tank > 0) n(act.tank) + " liter" else NODATA)
                Spacer(Modifier.height(6.dp))
                Small("Data diisi sendiri dari buku manual atau brosur resmi. Aplikasi tidak menebak spesifikasi. Kecepatan maksimum bukan rekomendasi kecepatan berkendara di jalan umum.")
            }
        }
    }
    if (adding) VehicleDialog(st, null) { adding = false }
    edit?.let { e -> VehicleDialog(st, e) { edit = null } }
    del?.let { d ->
        AlertDialog(
            onDismissRequest = { del = null },
            title = { Text("Hapus kendaraan?") },
            text = { Text(d.name + " beserta riwayat dan jadwal perawatannya akan dihapus.") },
            confirmButton = { TextButton(onClick = { st.db.deleteVehicle(d.id); st.bump(); del = null }) { Text("Hapus", color = Red) } },
            dismissButton = { TextButton(onClick = { del = null }) { Text("Batal") } }
        )
    }
}

@Composable
fun VehicleDialog(st: Store, e: Vehicle?, close: () -> Unit) {
    var type by remember { mutableStateOf(e?.type ?: TYPES[0]) }
    var brand by remember { mutableStateOf(e?.brand ?: "") }
    var model by remember { mutableStateOf(e?.model ?: "") }
    var year by remember { mutableStateOf(if ((e?.year ?: 0) > 0) e!!.year.toString() else "") }
    var cc by remember { mutableStateOf(if ((e?.cc ?: 0) > 0) e!!.cc.toString() else "") }
    var engine by remember { mutableStateOf(e?.engine ?: "") }
    var fuel by remember { mutableStateOf(e?.fuel?.ifBlank { FUELS[0] } ?: FUELS[0]) }
    var kmpl by remember { mutableStateOf(if ((e?.kmpl ?: 0.0) > 0) trim(e!!.kmpl) else "") }
    var tank by remember { mutableStateOf(if ((e?.tank ?: 0.0) > 0) trim(e!!.tank) else "") }
    var odo by remember { mutableStateOf(trim(e?.odo ?: 0.0)) }
    var hp by remember { mutableStateOf(e?.hp ?: "") }
    var torque by remember { mutableStateOf(e?.torque ?: "") }
    var vmax by remember { mutableStateOf(e?.vmax ?: "") }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (e == null) "Tambah kendaraan" else "Ubah kendaraan") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Chips(TYPES, type) { type = it }
                F("Merek", brand) { brand = it }
                F("Model / tipe", model) { model = it }
                F("Tahun produksi", year, true) { year = it }
                F("Kapasitas mesin (cc)", cc, true) { cc = it }
                F("Jenis mesin (mis. 1 silinder, 4 langkah)", engine) { engine = it }
                Text("Jenis bahan bakar", color = Muted)
                Chips(FUELS, fuel) { fuel = it }
                F("Konsumsi BBM (km/L)", kmpl, true) { kmpl = it }
                F("Kapasitas tangki (liter)", tank, true) { tank = it }
                F("Kilometer saat ini", odo, true) { odo = it }
                F("Tenaga (opsional, mis. 8,7 HP)", hp) { hp = it }
                F("Torsi (opsional)", torque) { torque = it }
                F("Kecepatan maksimum (opsional, dari pabrikan)", vmax) { vmax = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (brand.isNotBlank() || model.isNotBlank()) {
                    val v = Vehicle(e?.id ?: 0L, type, brand.trim(), model.trim(), year.toIntOrNull() ?: 0,
                        cc.toIntOrNull() ?: 0, engine.trim(), fuel, kmpl.d(), tank.d(), odo.d(),
                        hp.trim(), torque.trim(), vmax.trim())
                    val id = st.db.saveVehicle(v)
                    if (e == null) st.setActive(id)
                    st.bump(); close()
                }
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Batal") } }
    )
}

// ---------- Perawatan ----------
@Composable
fun Perawatan(st: Store, go: (Int) -> Unit) {
    val v = remember(st.rev, st.activeId) { st.active() }
    if (v == null) { NoVehicle(go); return }
    val items = remember(st.rev, v.id) { st.db.items(v.id) }
    var edit by remember { mutableStateOf<Item?>(null) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Odometer " + n(v.odo, 0) + " km", fontWeight = FontWeight.Bold)
        Small("Interval bawaan bersifat umum. Ketuk item untuk menyesuaikan dengan buku manual kendaraan Anda.")
        items.forEach { i ->
            val s = statusOf(ratio(i, v.odo))
            Panel(Modifier.clickable { edit = i }) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(i.name, fontWeight = FontWeight.Bold)
                    Text(if (i.intKm == 0 && i.intDays == 0) "Tanpa interval" else s.label.replace("Oli masih aman", "Aman"), color = stColor(s))
                }
                Small("Terakhir: " + n(i.lastKm, 0) + " km, " + i.lastDate)
                Small("Interval: " + (if (i.intKm > 0) n(i.intKm.toDouble(), 0) + " km" else "-") + " / " + (if (i.intDays > 0) i.intDays.toString() + " hari" else "-"))
                if (i.intKm > 0) Small("Sisa: " + n(i.lastKm + i.intKm - v.odo, 0) + " km")
            }
        }
    }
    edit?.let { ItemDialog(st, v, it) { edit = null } }
}

@Composable
fun ItemDialog(st: Store, v: Vehicle, i: Item, close: () -> Unit) {
    var intKm by remember { mutableStateOf(i.intKm.toString()) }
    var intDays by remember { mutableStateOf(i.intDays.toString()) }
    var lastKm by remember { mutableStateOf(trim(i.lastKm)) }
    var lastDate by remember { mutableStateOf(i.lastDate) }
    var cost by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(i.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                F("Interval kilometer (0 = tidak dipakai)", intKm, true) { intKm = it }
                F("Interval hari (0 = tidak dipakai)", intDays, true) { intDays = it }
                F("Kilometer terakhir diganti", lastKm, true) { lastKm = it }
                F("Tanggal terakhir (YYYY-MM-DD)", lastDate) { lastDate = it }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                F("Biaya penggantian (Rp, opsional)", cost, true) { cost = it }
                OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
                    st.db.updateItem(i.copy(lastKm = v.odo, lastDate = today(), intKm = intKm.d().toInt(), intDays = intDays.d().toInt()))
                    st.db.addLog(LogEntry(0, v.id, today(), if (i.name.startsWith("Oli")) "Oli" else "Servis", i.name, cost.d(), 0.0, 0.0, v.odo))
                    st.bump(); close()
                }) { Text("Sudah diganti hari ini") }
                if (err.isNotEmpty()) Text(err, color = Red)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val ok = try { LocalDate.parse(lastDate.trim()); true } catch (e: Exception) { false }
                if (!ok) err = "Format tanggal harus YYYY-MM-DD" else {
                    st.db.updateItem(i.copy(lastKm = lastKm.d(), lastDate = lastDate.trim(), intKm = intKm.d().toInt(), intDays = intDays.d().toInt()))
                    st.bump(); close()
                }
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Batal") } }
    )
}

// ---------- Riwayat ----------
@Composable
fun Riwayat(st: Store, go: (Int) -> Unit) {
    val v = remember(st.rev, st.activeId) { st.active() }
    if (v == null) { NoVehicle(go); return }
    val logs = remember(st.rev, v.id) { st.db.logs(v.id) }
    var adding by remember { mutableStateOf(false) }
    val t = LocalDate.now()
    fun since(from: LocalDate): Double = logs.filter {
        try { !LocalDate.parse(it.date).isBefore(from) } catch (e: Exception) { false }
    }.sumOf { it.amount }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Panel {
            Text("Total pengeluaran", fontWeight = FontWeight.Bold)
            KV("Hari ini", rp(since(t)))
            KV("7 hari terakhir", rp(since(t.minusDays(6))))
            KV("Bulan ini", rp(since(t.withDayOfMonth(1))))
            KV("Tahun ini", rp(since(t.withDayOfYear(1))))
        }
        Button(onClick = { adding = true }, modifier = Modifier.fillMaxWidth()) { Text("+ Tambah catatan") }
        if (logs.isEmpty()) Text("Belum ada riwayat.", color = Muted)
        logs.forEach { l ->
            Panel {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(l.cat, fontWeight = FontWeight.Bold)
                    Text(rp(l.amount), fontWeight = FontWeight.Bold)
                }
                Small(l.date + (if (l.note.isNotBlank()) ", " + l.note else ""))
                val ex = listOfNotNull(
                    if (l.liters > 0) n(l.liters, 2) + " liter" else null,
                    if (l.km > 0) n(l.km) + " km" else null,
                    if (l.odo > 0) "odometer " + n(l.odo, 0) else null
                ).joinToString(", ")
                if (ex.isNotEmpty()) Small(ex)
                TextButton(onClick = { st.db.deleteLog(l.id); st.bump() }) { Text("Hapus", color = Red) }
            }
        }
    }
    if (adding) LogDialog(st, v) { adding = false }
}

@Composable
fun LogDialog(st: Store, v: Vehicle, close: () -> Unit) {
    var cat by remember { mutableStateOf("Bensin") }
    var date by remember { mutableStateOf(today()) }
    var note by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var liters by remember { mutableStateOf("") }
    var odo by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Tambah catatan") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Chips(CATS, cat) { cat = it }
                F("Tanggal (YYYY-MM-DD)", date) { date = it }
                F("Biaya total (Rp)", amount, true) { amount = it }
                if (cat == "Bensin") F("Jumlah liter", liters, true) { liters = it }
                F("Odometer (opsional)", odo, true) { odo = it }
                F("Catatan (mis. nama suku cadang)", note) { note = it }
                if (err.isNotEmpty()) Text(err, color = Red)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val ok = try { LocalDate.parse(date.trim()); true } catch (e: Exception) { false }
                if (!ok) err = "Format tanggal harus YYYY-MM-DD"
                else if (amount.d() <= 0) err = "Isi biaya lebih dari 0"
                else {
                    val o = odo.d()
                    st.db.addLog(LogEntry(0, v.id, date.trim(), cat, note.trim(), amount.d(), if (cat == "Bensin") liters.d() else 0.0, 0.0, o))
                    if (o > v.odo) st.db.setOdo(v.id, o)
                    st.bump(); close()
                }
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Batal") } }
    )
}

// ---------- Pengaturan ----------
@Composable
fun SettingsScreen(st: Store) {
    val ctx = LocalContext.current
    var msg by remember { mutableStateOf("") }
    val prices = remember { mutableStateMapOf<String, String>().apply { FUELS.forEach { put(it, trim(st.price(it))) } } }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { u ->
        if (u != null) {
            try {
                ctx.contentResolver.openOutputStream(u)?.use { it.write(st.db.export().toByteArray()) }
                msg = "Backup tersimpan."
            } catch (e: Exception) { msg = "Backup gagal." }
        }
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) {
            try {
                val text = ctx.contentResolver.openInputStream(u)!!.use { it.readBytes().decodeToString() }
                st.db.restore(text)
                st.bump()
                msg = "Data berhasil dipulihkan."
            } catch (e: Exception) { msg = "Gagal memulihkan: file bukan backup RideCare yang valid." }
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Harga BBM (Rp per liter)", fontWeight = FontWeight.Bold)
        Small("Isi sesuai harga di SPBU Anda. Angka awal hanyalah contoh.")
        FUELS.forEach { f ->
            F(f, prices[f] ?: "", true) { prices[f] = it; st.setPrice(f, it.d()) }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text("Backup dan restore", fontWeight = FontWeight.Bold)
        Small("Backup berisi kendaraan, jadwal perawatan, dan riwayat. Restore akan mengganti semua data saat ini.")
        Button(onClick = { save.launch("ridecare-backup.json") }, modifier = Modifier.fillMaxWidth()) { Text("Backup data") }
        OutlinedButton(onClick = { load.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) { Text("Restore data") }
        if (msg.isNotEmpty()) Text(msg, color = Green)
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text("Privasi", fontWeight = FontWeight.Bold)
        Small("Semua data tersimpan di HP Anda. Tanpa akun, tanpa login, tidak ada data yang dikirim ke server.")
    }
}
