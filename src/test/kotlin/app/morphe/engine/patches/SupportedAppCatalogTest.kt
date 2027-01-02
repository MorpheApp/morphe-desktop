/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.patches

import app.morphe.engine.model.CompatiblePackage
import app.morphe.engine.model.PatchMetadata
import app.morphe.engine.model.VersionResolution
import app.morphe.engine.model.VersionStatus
import app.morphe.patcher.patch.AppTarget
import app.morphe.patcher.patch.Compatibility
import app.morphe.patcher.patch.FormFactor
import app.morphe.patcher.patch.patch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SupportedAppCatalogTest {

    private fun appWith(
        versions: List<String>,
        experimental: List<String> = emptyList(),
        minSdks: Map<String, Int> = emptyMap(),
    ) =
        SupportedAppCatalog.extractSupportedAppsFromMetadata(
            listOf(
                PatchMetadata(
                    name = "Patch",
                    compatiblePackages = listOf(
                        CompatiblePackage(
                            name = "com.example.app",
                            versions = versions,
                            experimentalVersions = experimental,
                            versionMinSdks = minSdks,
                        )
                    ),
                )
            )
        ).single()

    private val appWithMinSdks = appWith(
        versions = listOf("3.0", "2.0", "1.0"),
        experimental = listOf("4.0"),
        minSdks = mapOf("4.0" to 29, "3.0" to 29, "2.0" to 28),
    )

    @Test
    fun `supported versions are listed newest first`() {
        (val supportedVersions, val recommendedVersion) = appWith(listOf("9.40.51", "10.1.0", "10.0.2"))

        assertEquals(listOf("10.1.0", "10.0.2", "9.40.51"), supportedVersions)
        assertEquals("10.1.0", recommendedVersion)
    }

    @Test
    fun `experimental versions are listed newest first`() {
        val app = appWith(listOf("1.0.0"), experimental = listOf("9.9.0", "10.0.0"))

        assertEquals(listOf("10.0.0", "9.9.0"), app.experimentalVersions)
    }

    @Test
    fun `the newest supported version is reported as the latest stable`() {
        val app = appWith(listOf("9.40.51", "10.1.0"))

        assertEquals(VersionStatus.RECOMMENDED, resolveVersionStatus("10.1.0", app).status)
    }

    @Test
    fun `the newest version the device can install is recommended`() {
        fun recommendedOn(sdk: Int?) = appWithMinSdks.forDevice(sdk).recommendedVersion

        assertEquals("3.0", recommendedOn(null))
        assertEquals("3.0", recommendedOn(29))
        assertEquals("2.0", recommendedOn(28))
        assertEquals("1.0", recommendedOn(26))
        assertEquals("3.0", appWithMinSdks.forDevice(28).forDevice(null).recommendedVersion)
    }

    @Test
    fun `the newest version is kept when the device can install none`() {
        val app = appWithMinSdks.forDevice(28)

        assertEquals("4.0", app.latestExperimentalVersion)
        assertEquals(29, app.unmetMinSdk("4.0", 28))
    }

    @Test
    fun `no older version is suggested over one the device is too old for`() {
        val app = appWithMinSdks.forDevice(28)

        assertEquals(VersionResolution(VersionStatus.RECOMMENDED, "2.0"), resolveVersionStatus("2.0", app))
        assertEquals(VersionResolution(VersionStatus.SUPPORTED, "2.0"), resolveVersionStatus("1.0", app))
        assertEquals(VersionResolution(VersionStatus.SUPPORTED, null), resolveVersionStatus("3.0", app))
    }

    @Test
    fun `extractFormFactors extracts package form factors and skips universal entries`() {
        val patches = setOf(
            patch(name = "Universal") {
                compatibleWith(Compatibility(description = "Any app"))
            },
            patch(name = "TV Patch") {
                compatibleWith(Compatibility(packageName = "com.example.tv", name = "TV App", formFactor = FormFactor.TV))
            },
            patch(name = "Wear Patch") {
                compatibleWith(Compatibility(packageName = "com.example.wear", name = "Wear App", formFactor = FormFactor.WEARABLE))
            },
            patch(name = "Auto Patch") {
                compatibleWith(Compatibility(packageName = "com.example.auto", name = "Auto App", formFactor = FormFactor.AUTOMOTIVE))
            },
            patch(name = "Mobile Patch") {
                compatibleWith(Compatibility(packageName = "com.example.mobile", name = "Mobile App", formFactor = FormFactor.MOBILE))
            },
        )

        val formFactors = SupportedAppCatalog.extractFormFactors(patches)

        assertEquals(
            mapOf(
                "com.example.tv" to FormFactor.TV,
                "com.example.wear" to FormFactor.WEARABLE,
                "com.example.auto" to FormFactor.AUTOMOTIVE,
                "com.example.mobile" to FormFactor.MOBILE,
            ),
            formFactors,
        )
    }

    @Test
    fun `displayLabel formats non-mobile form factors and hides mobile or null`() {
        assertEquals("TV", FormFactor.TV.displayLabel())
        assertEquals("Wear OS", FormFactor.WEARABLE.displayLabel())
        assertEquals("Automotive", FormFactor.AUTOMOTIVE.displayLabel())
        assertNull(FormFactor.MOBILE.displayLabel())
        assertNull((null as FormFactor?).displayLabel())
    }

    @Test
    fun `compatibleVersionsForDisplay preserves form factor and experimental filtering`() {
        val tvPatch = patch(name = "TV Patch") {
            compatibleWith(
                Compatibility(
                    packageName = "com.example.tv",
                    name = "TV App",
                    formFactor = FormFactor.TV,
                    targets = listOf(AppTarget("2.0", isExperimental = true), AppTarget("1.0")),
                ),
            )
        }

        val stableOnly = tvPatch.compatibleVersionsForDisplay(includeExperimental = false)
        assertEquals(
            listOf(CompatiblePackageDisplay("com.example.tv", FormFactor.TV, listOf("1.0"))),
            stableOnly,
        )

        val withExperimental = tvPatch.compatibleVersionsForDisplay(includeExperimental = true)
        assertEquals(
            listOf(CompatiblePackageDisplay("com.example.tv", FormFactor.TV, listOf("2.0", "1.0"))),
            withExperimental,
        )
    }
}
