package com.astroveda.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.text.Normalizer
import java.util.Locale

/**
 * A birth place. Coordinates + IANA timezone are all the engine needs.
 *
 * Coverage comes from a bundled GeoNames India atlas (~547k populated places,
 * incl. villages) shipped as a gzipped SQLite asset and queried on device
 * (offline, zero-cost). See [Cities].
 */
data class City(
    val name: String,
    val lat: Double,
    val lon: Double,
    val tz: String = "Asia/Kolkata", // India = single zone, no DST post-1945
    val state: String = "",
) {
    /** "Mumbai, Maharashtra" for display; falls back to the bare name. */
    val label: String get() = if (state.isBlank()) name else "$name, $state"
}

/**
 * Bundled India place atlas. The DB is decompressed once into internal storage
 * and opened read-only; searches are ranked so cities surface above like-named
 * villages. Until the atlas finishes loading (first launch), a small set of
 * metros keeps the picker usable.
 */
object Cities {
    // Bundled uncompressed; AAPT deflates it inside the APK (~14 MB entry).
    private const val ASSET = "cities_in.db"
    private const val DB_FILE = "cities_in_v3.db" // bump when the atlas data changes

    private const val MAX_ABROAD = 10

    @Volatile private var db: SQLiteDatabase? = null

    /** Metros usable synchronously before the atlas loads (and as a safety net). */
    private val FALLBACK: List<City> = listOf(
        City("New Delhi", 28.6139, 77.2090, state = "Delhi"),
        City("Mumbai", 19.0760, 72.8777, state = "Maharashtra"),
        City("Kolkata", 22.5726, 88.3639, state = "West Bengal"),
        City("Chennai", 13.0827, 80.2707, state = "Tamil Nadu"),
        City("Bengaluru", 12.9716, 77.5946, state = "Karnataka"),
        City("Hyderabad", 17.3850, 78.4867, state = "Telangana"),
        City("Ahmedabad", 23.0225, 72.5714, state = "Gujarat"),
        City("Pune", 18.5204, 73.8567, state = "Maharashtra"),
    )

    /** True once the atlas is open; observable, so a search made before then can run again. */
    var ready by mutableStateOf(false)
        private set

    /** Decompress + open the bundled atlas off the main thread. Safe to call twice. */
    fun init(context: Context) {
        if (db != null) return
        Thread {
            runCatching {
                val out = File(context.filesDir, DB_FILE)
                // AssetManager transparently inflates the APK-deflated entry.
                val size = context.assets.open(ASSET).use { it.available().toLong() }
                val install = { installAtlas(out, size) { context.assets.open(ASSET) } }
                install()
                db = runCatching { openAtlas(out) }.getOrElse {
                    out.delete()
                    install()
                    openAtlas(out)
                }
                ready = true
                // Reclaim space from superseded atlas versions.
                context.filesDir.listFiles { f ->
                    f.name.startsWith("cities_in_v") && f.name != DB_FILE
                }?.forEach { it.delete() }
            }.onFailure { db = null }
        }.start()
    }

    /** Leaves a [file] of [size] bytes as it is; otherwise replaces it with a complete copy of [source]. */
    internal fun installAtlas(file: File, size: Long, source: () -> InputStream) {
        if (file.length() == size) return
        file.delete()
        val tmp = File(file.path + ".tmp")
        try {
            source().use { input ->
                tmp.outputStream().use {
                    input.copyTo(it)
                    it.fd.sync()
                }
            }
            if (tmp.length() != size || !tmp.renameTo(file)) throw IOException("Incomplete atlas copy")
        } finally {
            tmp.delete()
        }
    }

    /** Opens the atlas and reads from it, so that a damaged file fails here and not on a search. */
    private fun openAtlas(file: File): SQLiteDatabase {
        val atlas = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
        try {
            atlas.rawQuery("SELECT 1 FROM place WHERE place MATCH 'chennai*' LIMIT 1", null)
                .use { check(it.moveToFirst()) }
        } catch (e: Exception) {
            atlas.close()
            throw e
        }
        return atlas
    }

    /**
     * Full-text search over the atlas (FTS4). Forgiving by design: matches on
     * name + alternate/old names (Bombay→Mumbai, Madras→Chennai), any word in
     * any order with per-token prefix ("nagar" finds "Gandhi Nagar"), and folds
     * diacritics. Ranked by population + admin-seat boost, max 30 results.
     * Major cities typed in an Indian script come from [NativeCityNames].
     * Needs ≥2 characters; falls back to metros until the atlas is ready.
     */
    fun search(query: String): List<City> {
        val native = NativeCityNames.search(query)
        if (native.isNotEmpty()) return native
        val folded = fold(query.trim())
        // Split on non-alphanumerics: strips FTS operators/quotes so user input
        // can't break the MATCH syntax, and gives clean per-word prefix tokens.
        val tokens = folded.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
        val d = db
        val abroad = if (folded.length < 2) emptyList() else WorldCities.search(tokens).take(MAX_ABROAD)
        if (folded.length < 2 || tokens.isEmpty() || d == null) {
            return (FALLBACK.filter { fold(it.name).startsWith(folded) } + abroad).take(8)
        }
        val match = tokens.joinToString(" ") { "$it*" } // AND of word-prefixes
        val results = ArrayList<City>(30)
        runCatching {
            d.rawQuery(
                "SELECT place.name,state.name,place.lat,place.lon FROM place JOIN state ON state.id = place.state " +
                    "WHERE place MATCH ? " +
                    "ORDER BY CAST(place.rank AS INTEGER) DESC LIMIT ${30 - abroad.size}",
                arrayOf(match),
            ).use { c ->
                while (c.moveToNext()) {
                    results.add(
                        City(
                            name = c.getString(0),
                            lat = c.getLong(2) / 1e5,
                            lon = c.getLong(3) / 1e5,
                            state = c.getString(1) ?: "",
                        ),
                    )
                }
            }
        }
        results.addAll(abroad)
        return results.take(30)
    }

    /** Lowercase + strip diacritics so "varanasi" matches "Vārānasi". */
    private fun fold(s: String): String =
        Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFKD)
            .replace("\\p{M}+".toRegex(), "")
}
