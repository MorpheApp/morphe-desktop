/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.data.model

import app.morphe.gui.data.repository.ConfigRepository
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json

class AppConfigCardFillTest {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "#kind"
    }

    @Test
    fun gradientSurvivesItsOwnTypeProperty() {
        val config = AppConfig(
            cardFills = mapOf(
                "com.google.android.youtube" to MorpheFill.Gradient(
                    stops = listOf(MorpheFill.Stop(0f, 0xFF0E3F6E.toInt()), MorpheFill.Stop(1f, 0xFF00AFAE.toInt())),
                    type = GradientType.RADIAL,
                    angleDeg = 120f,
                ),
                "com.reddit.frontpage" to MorpheFill.Solid(0xFFFF4500.toInt()),
            ),
        )

        val text = json.encodeToString(AppConfig.serializer(), config)
        check("\"#kind\"" in text) { "discriminator missing, sealed fill was not tagged" }
        check("\"type\": \"RADIAL\"" in text) { "gradient type was clobbered by the discriminator:\n$text" }

        val back = json.decodeFromString(AppConfig.serializer(), text)
        check(back.cardFills == config.cardFills) { "card fills did not round trip: ${back.cardFills}" }

        (val type, val angleDeg) = back.cardFills.getValue("com.google.android.youtube") as MorpheFill.Gradient
        check(type == GradientType.RADIAL) { "gradient type lost: $type" }
        check(angleDeg == 120f) { "angle lost: $angleDeg" }
    }

    @Test
    fun configWrittenBeforeCardFillsExistedStillLoads() {
        val legacy = """
            {
                "themePreference": "DARK",
                "useSimpleMode": false
            }
        """
        (val cardFills, val themePreference) = json.decodeFromString(AppConfig.serializer(), legacy)
        check(cardFills.isEmpty()) { "expected no card fills, got $cardFills" }
        check(themePreference == "DARK") { "unrelated settings were disturbed" }
    }

    @Test
    fun uncustomisedAppsStayAbsentFromTheMap() {
        val withFill = AppConfig(cardFills = mapOf("a" to MorpheFill.Solid(1), "b" to MorpheFill.Solid(2)))
        val cleared = withFill.copy(cardFills = withFill.cardFills - "a")
        check("a" !in cleared.cardFills) { "cleared app is still present" }
        check(cleared.cardFills.keys == setOf("b")) { "wrong keys: ${cleared.cardFills.keys}" }
    }

    @Test
    fun preferredPatchSourceByPackageSurvivesSerializationRoundTrip() {
        val config = AppConfig(
            preferredPatchSourceByPackage = mapOf(
                "com.discord" to "Discord Patches",
                "com.google.android.youtube" to "Morphe Patches"
            )
        )
        val text = json.encodeToString(AppConfig.serializer(), config)
        val back = json.decodeFromString(AppConfig.serializer(), text)
        check(back.preferredPatchSourceByPackage == config.preferredPatchSourceByPackage) {
            "preferredPatchSourceByPackage did not round trip: ${back.preferredPatchSourceByPackage}"
        }
    }

    @Test
    fun hiddenPackagesRoundTripAndDefaultEmptyForLegacyConfigs() {
        val legacy = """{ "themePreference": "DARK" }"""
        val decodedLegacy = json.decodeFromString(AppConfig.serializer(), legacy)
        assertTrue(decodedLegacy.hiddenPackages.isEmpty())

        val config = AppConfig(hiddenPackages = setOf("com.example.one", "com.example.two"))
        val text = json.encodeToString(AppConfig.serializer(), config)
        val back = json.decodeFromString(AppConfig.serializer(), text)
        assertEquals(config.hiddenPackages, back.hiddenPackages)
    }

    @Test
    fun configRepositoryPersistsHideUnhideAndUnhideAll() {
        val tempDir = Files.createTempDirectory("morphe-config-test").toFile()
        try {
            val configFile = tempDir.resolve("config.json")
            runBlocking {
                val repo = ConfigRepository(configFileProvider = { configFile })
                repo.hidePackages(listOf("com.example.a", "com.example.b"))
                assertEquals(setOf("com.example.a", "com.example.b"), repo.loadConfig().hiddenPackages)

                repo.unhidePackages(listOf("com.example.a"))
                assertEquals(setOf("com.example.b"), repo.loadConfig().hiddenPackages)

                repo.hidePackages(listOf("com.example.c"))
                assertEquals(setOf("com.example.b", "com.example.c"), repo.loadConfig().hiddenPackages)

                repo.unhideAllPackages()
                assertTrue(repo.loadConfig().hiddenPackages.isEmpty())

                // Reload from disk via a fresh repository instance to verify persistence.
                val reloaded = ConfigRepository(configFileProvider = { configFile }).loadConfig()
                assertTrue(reloaded.hiddenPackages.isEmpty())
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
