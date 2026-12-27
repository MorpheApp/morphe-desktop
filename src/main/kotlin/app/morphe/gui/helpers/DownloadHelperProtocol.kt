/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.helpers

import java.io.File
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val DOWNLOAD_HELPER_PROTOCOL_VERSION = 1

@Serializable
enum class HelperLaunchType {
    @SerialName("jar") JAR,
    @SerialName("executable") EXECUTABLE,
}

@Serializable
data class HelperLaunch(
    val type: HelperLaunchType,
    val path: String,
)

@Serializable
data class HelperRegistration(
    val protocolVersion: Int,
    val id: String,
    val name: String,
    val version: String,
    val author: String? = null,
    val website: String? = null,
    val launch: HelperLaunch? = null,
)

@Serializable
data class HelperCaller(
    val name: String,
    val version: String,
)

@Serializable
data class HelperRequest(
    val protocolVersion: Int = DOWNLOAD_HELPER_PROTOCOL_VERSION,
    val requestId: String,
    val caller: HelperCaller,
    val packageName: String,
    val appName: String,
    val appColor: String? = null,
    val versionName: String? = null,
    val versionCodes: List<Int> = emptyList(),
    val deviceVersionCode: Int? = null,
    val minSdk: Int? = null,
    val compatibleVersionNames: List<String> = emptyList(),
    val supportedAbis: List<String>,
    val formFactor: String,
    val fileType: String? = null,
    val allowSplitArchive: Boolean,
    val stockInstallRequired: Boolean,
    val webSearchUrl: String,
    val fallbackWebUrl: String,
    val outputDir: String,
)

@Serializable
data class HelperResult(
    val message: String? = null,
    val source: String? = null,
)

@Serializable
data class HelperProgress(
    val downloadedBytes: Long? = null,
    val totalBytes: Long? = null,
    val message: String? = null,
) {
    /** Downloaded share from 0 to 1, or null until the helper reports both sizes. */
    val fraction: Float?
        get() {
            val done = downloadedBytes ?: return null
            val total = totalBytes?.takeIf { it > 0 } ?: return null
            return (done.toFloat() / total).coerceIn(0f, 1f)
        }
}

internal val HelperJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
    prettyPrint = true
}

/** Per-user folder helpers register in, shared by every Morphe install on the computer. */
object DownloadHelperFolder {
    val dir: File
        get() {
            val home = System.getProperty("user.home")
            val os = System.getProperty("os.name").orEmpty().lowercase()
            return when {
                os.contains("win") -> {
                    val appData = System.getenv("APPDATA")?.takeIf { it.isNotBlank() } ?: "$home/AppData/Roaming"
                    File(appData, "Morphe/download-helpers")
                }
                os.contains("mac") -> File(home, "Library/Application Support/Morphe/download-helpers")
                else -> {
                    val config = System.getenv("XDG_CONFIG_HOME")?.takeIf { it.isNotBlank() } ?: "$home/.config"
                    File(config, "morphe/download-helpers")
                }
            }
        }
}
