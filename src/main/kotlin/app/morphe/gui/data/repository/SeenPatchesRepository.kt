/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.data.repository

import app.morphe.engine.MorpheData
import app.morphe.engine.util.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

class SeenPatchesRepository {

    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    private fun file(): File = File(MorpheData.root, "seen-patches.json")

    private fun load(): MutableMap<String, MutableMap<String, List<String>>> {
        val f = file()
        if (!f.exists()) return mutableMapOf()
        return runCatching {
            json.decodeFromString<Map<String, Map<String, List<String>>>>(f.readText())
                .mapValues { (_, v) -> v.toMutableMap() }
                .toMutableMap()
        }.getOrElse {
            Logger.warn("Could not read seen-patches.json, starting empty")
            mutableMapOf()
        }
    }

    suspend fun get(packageName: String, sourceName: String): Set<String>? =
        withContext(Dispatchers.IO) {
            mutex.withLock { load()[packageName]?.get(sourceName)?.toSet() }
        }

    /** Records [patchNames] as seen, along with those of [keeping] that already were. */
    suspend fun save(packageName: String, sourceName: String, patchNames: Set<String>, keeping: Set<String> = emptySet()) =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val all = load()
                val byPackage = all.getOrPut(packageName) { mutableMapOf() }
                val seenBefore = byPackage[sourceName].orEmpty().filter { it in keeping }
                byPackage[sourceName] = (patchNames + seenBefore).sorted()
                runCatching { file().writeText(json.encodeToString(all)) }
                    .onFailure { Logger.error("Could not write seen-patches.json", it) }
                Unit
            }
        }
}
