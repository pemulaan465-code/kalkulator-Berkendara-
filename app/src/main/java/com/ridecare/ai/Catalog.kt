package com.ridecare.ai

import android.content.Context
import org.json.JSONArray
import kotlin.math.abs

const val ST_FOUND = "DITEMUKAN"
const val ST_EST = "ESTIMASI"
const val ST_MAN = "MANUAL"

data class Spec(
    val cat: String, val brand: String, val model: String, val yearFrom: Int, val yearTo: Int,
    val cc: Int, val engine: String, val cyl: Int, val fuel: String, val kmpl: Double, val tank: Double,
    val hp: String, val torque: String, val vmax: String, val svc: String, val src: String, val note: String
)

data class Resolved(
    val status: String, val cc: Int, val engine: String, val cyl: Int, val fuel: String,
    val kmpl: Double, val tank: Double, val hp: String, val torque: String, val vmax: String,
    val svc: String, val src: String, val note: String
)

object Catalog {
    var specs: List<Spec> = emptyList()

    fun load(ctx: Context) {
        try {
            val t = ctx.assets.open("vehicles.json").bufferedReader().use { it.readText() }
            val a = JSONArray(t)
            val out = ArrayList<Spec>()
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                out.add(
                    Spec(
                        o.optString("cat"), o.optString("brand"), o.optString("model"),
                        o.optInt("from", 0), o.optInt("to", 9999), o.optInt("cc", 0),
                        o.optString("engine"), o.optInt("cyl", 0), o.optString("fuel"),
                        o.optDouble("kmpl", 0.0), o.optDouble("tank", 0.0),
                        o.optString("hp"), o.optString("torque"), o.optString("vmax"),
                        o.optString("svc"), o.optString("src"), o.optString("note")
                    )
                )
            }
            specs = out
        } catch (e: Exception) {
            specs = emptyList()
        }
    }

    fun norm(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }

    fun search(q: String, mine: List<Spec>): List<Spec> {
        val tokens = q.lowercase().split(" ").map { norm(it) }.filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()
        return (mine + specs).filter { s ->
            val hay = norm(s.brand + s.model + s.cc)
            tokens.all { hay.contains(it) }
        }.take(5)
    }

    private fun lookup(list: List<Spec>, cat: String, brand: String, model: String, year: Int, cc: Int): Spec? {
        val b = norm(brand)
        val m = norm(model)
        if (b.isEmpty() || m.isEmpty()) return null
        var best: Spec? = null
        var bs = 0
        for (s in list) {
            if (s.cat != cat || norm(s.brand) != b) continue
            val sm = norm(s.model)
            if (sm.isEmpty() || !(sm.contains(m) || m.contains(sm))) continue
            var sc = 10
            if (year > 0) {
                if (year in s.yearFrom..s.yearTo) sc += 4 else continue
            }
            if (cc > 0 && s.cc > 0) {
                if (abs(cc - s.cc) <= maxOf(3, (s.cc * 0.03).toInt())) sc += 4 else continue
            }
            if (sm == m) sc += 3
            sc += sm.length
            if (sc > bs) { bs = sc; best = s }
        }
        return best
    }

    // Estimasi kasar berdasarkan kategori dan CC. BUKAN data pabrikan.
    fun estimate(cat: String, cc: Int): Resolved? {
        if (cc <= 0) return null
        val kmpl: Double
        val tank: Double
        var fuel = "Bensin"
        when (cat) {
            "Sepeda motor" -> {
                kmpl = when { cc <= 125 -> 45.0; cc <= 160 -> 38.0; cc <= 250 -> 30.0; cc <= 500 -> 22.0; else -> 15.0 }
                tank = when { cc <= 125 -> 4.5; cc <= 160 -> 6.0; cc <= 250 -> 10.0; cc <= 500 -> 14.0; else -> 17.0 }
            }
            "Mobil" -> {
                kmpl = when { cc <= 1000 -> 16.0; cc <= 1300 -> 14.0; cc <= 1500 -> 12.5; cc <= 2000 -> 11.0; else -> 9.0 }
                tank = when { cc <= 1000 -> 35.0; cc <= 1300 -> 40.0; cc <= 1500 -> 45.0; cc <= 2000 -> 55.0; else -> 60.0 }
            }
            "Mobil diesel" -> {
                kmpl = if (cc <= 2500) 12.0 else 10.0
                tank = if (cc <= 2500) 55.0 else 70.0
                fuel = "Solar"
            }
            else -> return null
        }
        return Resolved(
            ST_EST, cc, "", 0, fuel, kmpl, tank, "", "", "", "",
            "Estimasi umum berdasarkan kategori dan CC",
            "Perkiraan kasar, bukan spesifikasi pabrikan. Ubah manual jika Anda tahu angka sebenarnya."
        )
    }

    fun resolve(cat: String, brand: String, model: String, year: Int, cc: Int, mine: List<Spec>): Resolved {
        val own = lookup(mine, cat, brand, model, year, cc)
        val hit = own ?: lookup(specs, cat, brand, model, year, cc)
        if (hit != null) {
            val est = estimate(cat, if (cc > 0) cc else hit.cc)
            var kmpl = hit.kmpl
            var tank = hit.tank
            var note = hit.note
            if (kmpl <= 0 && est != null) {
                kmpl = est.kmpl
                note = (note + " Konsumsi BBM: ESTIMASI (belum ada data terverifikasi).").trim()
            }
            if (tank <= 0 && est != null) {
                tank = est.tank
                note = (note + " Kapasitas tangki: ESTIMASI.").trim()
            }
            return Resolved(
                ST_FOUND, hit.cc, hit.engine, hit.cyl, hit.fuel, kmpl, tank,
                hit.hp, hit.torque, hit.vmax, hit.svc,
                if (own != null) "Database saya" else hit.src, note
            )
        }
        val e = estimate(cat, cc)
        if (e != null) return e
        val why = if (cat == "Kendaraan listrik") {
            "Data kendaraan listrik belum ada di database. Isi spesifikasi manual."
        } else {
            "Kendaraan belum ada di database. Isi CC untuk mendapat estimasi, atau isi manual."
        }
        return Resolved("", cc, "", 0, "", 0.0, 0.0, "", "", "", "", "", why)
    }
}
