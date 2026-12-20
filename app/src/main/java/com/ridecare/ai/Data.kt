package com.ridecare.ai

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class Vehicle(
    val id: Long, val type: String, val brand: String, val model: String,
    val year: Int, val cc: Int, val engine: String, val fuel: String,
    val kmpl: Double, val tank: Double, val odo: Double,
    val hp: String, val torque: String, val vmax: String,
    val cyl: Int = 0, val status: String = "", val src: String = "",
    val svc: String = "", val note: String = ""
) {
    val name: String get() = "$brand $model".trim()
}

data class Item(
    val id: Long, val vid: Long, val name: String,
    val lastKm: Double, val lastDate: String, val intKm: Int, val intDays: Int
)

data class LogEntry(
    val id: Long, val vid: Long, val date: String, val cat: String, val note: String,
    val amount: Double, val liters: Double, val km: Double, val odo: Double
)

enum class Status(val label: String) {
    OK("Oli masih aman"), SOON("Segera diganti"), OVER("Sudah melewati jadwal")
}

fun ratio(i: Item, odo: Double): Double {
    var r = 0.0
    if (i.intKm > 0) r = maxOf(r, (odo - i.lastKm) / i.intKm)
    if (i.intDays > 0) {
        val d = try {
            ChronoUnit.DAYS.between(LocalDate.parse(i.lastDate), LocalDate.now())
        } catch (e: Exception) { 0L }
        r = maxOf(r, d.toDouble() / i.intDays)
    }
    return r
}

fun statusOf(r: Double): Status = when {
    r >= 1.0 -> Status.OVER
    r >= 0.8 -> Status.SOON
    else -> Status.OK
}

// Interval bawaan bersifat umum. Pengguna wajib menyesuaikan dengan buku manual kendaraan.
fun defaultItems(type: String): List<Triple<String, Int, Int>> {
    if (type == "Kendaraan listrik") return listOf(
        Triple("Kampas rem", 20000, 730), Triple("Ban", 40000, 1460), Triple("Aki 12V", 0, 1095)
    )
    val motor = type == "Sepeda motor"
    return if (motor) listOf(
        Triple("Oli mesin", 2000, 90), Triple("Oli gardan", 8000, 180),
        Triple("Filter oli", 4000, 180), Triple("Filter udara", 12000, 365),
        Triple("Busi", 8000, 365), Triple("CVT", 12000, 365),
        Triple("Servis injeksi", 10000, 365), Triple("Throttle body", 10000, 365),
        Triple("Kampas rem", 10000, 365), Triple("Ban", 20000, 730), Triple("Aki", 0, 730)
    ) else listOf(
        Triple("Oli mesin", 5000, 180), Triple("Oli gardan", 40000, 730),
        Triple("Filter oli", 5000, 180), Triple("Filter udara", 20000, 365),
        Triple("Busi", 20000, 730), Triple("CVT", 40000, 730),
        Triple("Servis injeksi", 20000, 730), Triple("Throttle body", 20000, 730),
        Triple("Kampas rem", 20000, 730), Triple("Ban", 40000, 1460), Triple("Aki", 0, 1095)
    )
}

class Db(ctx: Context) : SQLiteOpenHelper(ctx, "ridecare.db", null, 2) {
    private val tables = listOf("vehicles", "items", "logs", "myspecs")

    override fun onCreate(d: SQLiteDatabase) {
        d.execSQL("CREATE TABLE vehicles(id INTEGER PRIMARY KEY AUTOINCREMENT, type TEXT, brand TEXT, model TEXT, year INTEGER, cc INTEGER, engine TEXT, fuel TEXT, kmpl REAL, tank REAL, odo REAL, hp TEXT, torque TEXT, vmax TEXT, cyl INTEGER DEFAULT 0, status TEXT DEFAULT '', src TEXT DEFAULT '', svc TEXT DEFAULT '', note TEXT DEFAULT '')")
        d.execSQL("CREATE TABLE items(id INTEGER PRIMARY KEY AUTOINCREMENT, vid INTEGER, name TEXT, last_km REAL, last_date TEXT, int_km INTEGER, int_days INTEGER)")
        d.execSQL("CREATE TABLE logs(id INTEGER PRIMARY KEY AUTOINCREMENT, vid INTEGER, date TEXT, cat TEXT, note TEXT, amount REAL, liters REAL, km REAL, odo REAL)")
        createMySpecs(d)
    }

    private fun createMySpecs(d: SQLiteDatabase) {
        d.execSQL("CREATE TABLE IF NOT EXISTS myspecs(id INTEGER PRIMARY KEY AUTOINCREMENT, cat TEXT, brand TEXT, model TEXT, year_from INTEGER, year_to INTEGER, cc INTEGER, engine TEXT, cyl INTEGER, fuel TEXT, kmpl REAL, tank REAL, hp TEXT, torque TEXT, vmax TEXT, svc TEXT)")
    }

    override fun onUpgrade(d: SQLiteDatabase, o: Int, n: Int) {
        if (o < 2) {
            d.execSQL("ALTER TABLE vehicles ADD COLUMN cyl INTEGER DEFAULT 0")
            d.execSQL("ALTER TABLE vehicles ADD COLUMN status TEXT DEFAULT ''")
            d.execSQL("ALTER TABLE vehicles ADD COLUMN src TEXT DEFAULT ''")
            d.execSQL("ALTER TABLE vehicles ADD COLUMN svc TEXT DEFAULT ''")
            d.execSQL("ALTER TABLE vehicles ADD COLUMN note TEXT DEFAULT ''")
            createMySpecs(d)
        }
    }

    private fun <T> query(sql: String, args: Array<String> = emptyArray(), f: (Cursor) -> T): List<T> {
        val out = ArrayList<T>()
        readableDatabase.rawQuery(sql, args).use { c -> while (c.moveToNext()) out.add(f(c)) }
        return out
    }

    fun vehicles(): List<Vehicle> = query("SELECT * FROM vehicles ORDER BY id") { c ->
        Vehicle(
            c.getLong(0), c.getString(1) ?: "", c.getString(2) ?: "", c.getString(3) ?: "",
            c.getInt(4), c.getInt(5), c.getString(6) ?: "", c.getString(7) ?: "",
            c.getDouble(8), c.getDouble(9), c.getDouble(10),
            c.getString(11) ?: "", c.getString(12) ?: "", c.getString(13) ?: "",
            c.getInt(14), c.getString(15) ?: "", c.getString(16) ?: "",
            c.getString(17) ?: "", c.getString(18) ?: ""
        )
    }

    fun saveVehicle(v: Vehicle): Long {
        val cv = ContentValues()
        cv.put("type", v.type); cv.put("brand", v.brand); cv.put("model", v.model)
        cv.put("year", v.year); cv.put("cc", v.cc); cv.put("engine", v.engine)
        cv.put("fuel", v.fuel); cv.put("kmpl", v.kmpl); cv.put("tank", v.tank)
        cv.put("odo", v.odo); cv.put("hp", v.hp); cv.put("torque", v.torque); cv.put("vmax", v.vmax)
        cv.put("cyl", v.cyl); cv.put("status", v.status); cv.put("src", v.src)
        cv.put("svc", v.svc); cv.put("note", v.note)
        if (v.id == 0L) {
            val id = writableDatabase.insert("vehicles", null, cv)
            val today = LocalDate.now().toString()
            for ((name, km, days) in defaultItems(v.type)) {
                val ic = ContentValues()
                ic.put("vid", id); ic.put("name", name); ic.put("last_km", v.odo)
                ic.put("last_date", today); ic.put("int_km", km); ic.put("int_days", days)
                writableDatabase.insert("items", null, ic)
            }
            return id
        }
        writableDatabase.update("vehicles", cv, "id=?", arrayOf(v.id.toString()))
        return v.id
    }

    fun deleteVehicle(id: Long) {
        val a = arrayOf(id.toString())
        writableDatabase.delete("vehicles", "id=?", a)
        writableDatabase.delete("items", "vid=?", a)
        writableDatabase.delete("logs", "vid=?", a)
    }

    fun setOdo(vid: Long, odo: Double) {
        val cv = ContentValues(); cv.put("odo", odo)
        writableDatabase.update("vehicles", cv, "id=?", arrayOf(vid.toString()))
    }

    fun items(vid: Long): List<Item> =
        query("SELECT * FROM items WHERE vid=? ORDER BY id", arrayOf(vid.toString())) { c ->
            Item(c.getLong(0), c.getLong(1), c.getString(2) ?: "", c.getDouble(3),
                c.getString(4) ?: "", c.getInt(5), c.getInt(6))
        }

    fun updateItem(i: Item) {
        val cv = ContentValues()
        cv.put("last_km", i.lastKm); cv.put("last_date", i.lastDate)
        cv.put("int_km", i.intKm); cv.put("int_days", i.intDays)
        writableDatabase.update("items", cv, "id=?", arrayOf(i.id.toString()))
    }

    fun logs(vid: Long): List<LogEntry> =
        query("SELECT * FROM logs WHERE vid=? ORDER BY date DESC, id DESC", arrayOf(vid.toString())) { c ->
            LogEntry(c.getLong(0), c.getLong(1), c.getString(2) ?: "", c.getString(3) ?: "",
                c.getString(4) ?: "", c.getDouble(5), c.getDouble(6), c.getDouble(7), c.getDouble(8))
        }

    fun addLog(l: LogEntry) {
        val cv = ContentValues()
        cv.put("vid", l.vid); cv.put("date", l.date); cv.put("cat", l.cat); cv.put("note", l.note)
        cv.put("amount", l.amount); cv.put("liters", l.liters); cv.put("km", l.km); cv.put("odo", l.odo)
        writableDatabase.insert("logs", null, cv)
    }

    fun deleteLog(id: Long) {
        writableDatabase.delete("logs", "id=?", arrayOf(id.toString()))
    }

    fun mySpecs(): List<Spec> = query("SELECT * FROM myspecs ORDER BY id") { c ->
        Spec(
            c.getString(1) ?: "", c.getString(2) ?: "", c.getString(3) ?: "",
            c.getInt(4), c.getInt(5), c.getInt(6), c.getString(7) ?: "", c.getInt(8),
            c.getString(9) ?: "", c.getDouble(10), c.getDouble(11),
            c.getString(12) ?: "", c.getString(13) ?: "", c.getString(14) ?: "",
            c.getString(15) ?: "", "Database saya", ""
        )
    }

    fun saveMySpec(s: Spec) {
        val cv = ContentValues()
        cv.put("cat", s.cat); cv.put("brand", s.brand); cv.put("model", s.model)
        cv.put("year_from", s.yearFrom); cv.put("year_to", s.yearTo); cv.put("cc", s.cc)
        cv.put("engine", s.engine); cv.put("cyl", s.cyl); cv.put("fuel", s.fuel)
        cv.put("kmpl", s.kmpl); cv.put("tank", s.tank); cv.put("hp", s.hp)
        cv.put("torque", s.torque); cv.put("vmax", s.vmax); cv.put("svc", s.svc)
        writableDatabase.insert("myspecs", null, cv)
    }

    fun export(): String {
        val o = JSONObject()
        for (t in tables) {
            val a = JSONArray()
            readableDatabase.rawQuery("SELECT * FROM $t", null).use { c ->
                while (c.moveToNext()) {
                    val r = JSONObject()
                    for (i in 0 until c.columnCount) {
                        val k = c.getColumnName(i)
                        when (c.getType(i)) {
                            Cursor.FIELD_TYPE_INTEGER -> r.put(k, c.getLong(i))
                            Cursor.FIELD_TYPE_FLOAT -> r.put(k, c.getDouble(i))
                            Cursor.FIELD_TYPE_STRING -> r.put(k, c.getString(i))
                            else -> {}
                        }
                    }
                    a.put(r)
                }
            }
            o.put(t, a)
        }
        return o.toString()
    }

    fun restore(text: String) {
        val o = JSONObject(text)
        if (!o.has("vehicles") || !o.has("items") || !o.has("logs")) throw IllegalArgumentException("bukan file backup")
        val rows = HashMap<String, JSONArray>()
        for (t in tables) rows[t] = o.optJSONArray(t) ?: JSONArray()
        val d = writableDatabase
        d.beginTransaction()
        try {
            for (t in tables) {
                d.delete(t, null, null)
                val a = rows[t] ?: JSONArray()
                for (i in 0 until a.length()) {
                    val r = a.getJSONObject(i)
                    val cv = ContentValues()
                    for (k in r.keys()) {
                        when (val x = r.get(k)) {
                            is Int -> cv.put(k, x.toLong())
                            is Long -> cv.put(k, x)
                            is Double -> cv.put(k, x)
                            is String -> cv.put(k, x)
                            else -> {}
                        }
                    }
                    d.insert(t, null, cv)
                }
            }
            d.setTransactionSuccessful()
        } finally {
            d.endTransaction()
        }
    }
}
