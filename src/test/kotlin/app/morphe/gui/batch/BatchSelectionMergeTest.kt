/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.gui.batch

import app.morphe.engine.model.PatchMetadata
import app.morphe.patcher.patch.AvailabilityResolver
import app.morphe.patcher.patch.InstallerType
import app.morphe.patcher.patch.PatchAvailability
import kotlin.test.Test
import kotlin.test.assertEquals

class BatchSelectionMergeTest {

    private fun patch(
        name: String,
        default: Boolean = true,
        availability: AvailabilityResolver? = null,
    ) = PatchMetadata(
        name = name,
        description = "desc-$name",
        isEnabled = default,
        availabilityResolver = availability,
    )

    @Test
    fun `newly added default patch is included when absent from known snapshot`() {
        val existing = patch("SponsorBlock", default = true)
        val freshDefault = patch("Hide Shorts", default = true)
        val freshOptIn = patch("Debug Logs", default = false)

        val added = newlyAddedDefaultIds(
            patches = listOf(existing, freshDefault, freshOptIn),
            knownNames = setOf(existing.name),
            installerType = InstallerType.STANDARD,
        )

        assertEquals(setOf(freshDefault.uniqueId), added)
    }

    @Test
    fun `previously seen patch stays out even if default enabled`() {
        val deselected = patch("Theme", default = true)

        val added = newlyAddedDefaultIds(
            patches = listOf(deselected),
            knownNames = setOf(deselected.name),
            installerType = InstallerType.STANDARD,
        )

        assertEquals(emptySet(), added)
    }

    @Test
    fun `null known snapshot leaves saved selection untouched`() {
        val freshDefault = patch("Hide Ads", default = true)

        val added = newlyAddedDefaultIds(
            patches = listOf(freshDefault),
            knownNames = null,
            installerType = InstallerType.STANDARD,
        )

        assertEquals(emptySet(), added)
    }

    @Test
    fun `newly added default patch unavailable for mount target is excluded`() {
        val gmsSupport = patch(
            name = "GmsCore support",
            default = true,
            availability = { installerType, _ ->
                if (installerType == InstallerType.MOUNT) PatchAvailability.UNAVAILABLE else PatchAvailability.REQUIRED
            },
        )
        val normalDefault = patch("Hide Ads", default = true)

        val addedForMount = newlyAddedDefaultIds(
            patches = listOf(gmsSupport, normalDefault),
            knownNames = emptySet(),
            installerType = InstallerType.MOUNT,
        )

        assertEquals(setOf(normalDefault.uniqueId), addedForMount)
    }

    @Test
    fun `applyLockStates drops locked-off patches and enforces locked-on when requested`() {
        val gmsSupport = patch(
            name = "GmsCore support",
            default = true,
            availability = { installerType, _ ->
                if (installerType == InstallerType.MOUNT) PatchAvailability.UNAVAILABLE else PatchAvailability.REQUIRED
            },
        )
        val hideAds = patch("Hide Ads", default = true)
        val optIn = patch("Custom Branding", default = false)

        val allPatches = listOf(gmsSupport, hideAds, optIn)

        // Switching to MOUNT drops GmsCore support even if previously selected.
        val mountSelection = applyLockStates(
            patches = allPatches,
            selectedIds = setOf(gmsSupport.uniqueId, hideAds.uniqueId),
            installerType = InstallerType.MOUNT,
        )
        assertEquals(setOf(hideAds.uniqueId), mountSelection)

        // With enforceRequired=true, STANDARD re-adds REQUIRED GmsCore support.
        val standardRequiredSelection = applyLockStates(
            patches = allPatches,
            selectedIds = setOf(hideAds.uniqueId),
            installerType = InstallerType.STANDARD,
            enforceRequired = true,
        )
        assertEquals(setOf(gmsSupport.uniqueId, hideAds.uniqueId), standardRequiredSelection)

        // With enforceRequired=false, an explicitly unchecked REQUIRED patch stays off.
        val standardOptionalSelection = applyLockStates(
            patches = allPatches,
            selectedIds = setOf(hideAds.uniqueId),
            installerType = InstallerType.STANDARD,
            enforceRequired = false,
        )
        assertEquals(setOf(hideAds.uniqueId), standardOptionalSelection)
    }

    private val microGAvailability = AvailabilityResolver { installerType, _ ->
        if (installerType == InstallerType.MOUNT) PatchAvailability.UNAVAILABLE else PatchAvailability.REQUIRED
    }

    @Test
    fun `recorded selection picks up a renamed patch`() {
        val recorded = patch("GmsCore support", availability = microGAvailability)
        val renamed = patch("MicroG support", availability = microGAvailability)
        val hideAds = patch("Hide Ads")

        val restored = selectionFromRecord(
            patches = listOf(renamed, hideAds),
            recordedIds = setOf(recorded.uniqueId, hideAds.uniqueId),
            knownNames = setOf(recorded.name, hideAds.name),
            installerType = InstallerType.STANDARD,
        )

        assertEquals(setOf(renamed.uniqueId, hideAds.uniqueId), restored)
    }

    @Test
    fun `patch new since the record is left out if it does not fit the APK`() {
        val hideAds = patch("Hide Ads")
        val added = patch("Added")

        val restored = selectionFromRecord(
            patches = listOf(hideAds, added),
            recordedIds = setOf(hideAds.uniqueId),
            knownNames = setOf(hideAds.name),
            installerType = InstallerType.STANDARD,
            isCompatible = { it.name != added.name },
        )

        assertEquals(setOf(hideAds.uniqueId), restored)
    }

    @Test
    fun `recorded selection keeps a patch whose description changed`() {
        val recorded = patch("Ambient mode", default = false)
        val edited = recorded.copy(description = "edited")

        val restored = selectionFromRecord(
            patches = listOf(edited),
            recordedIds = setOf(recorded.uniqueId),
            knownNames = setOf(recorded.name),
            installerType = InstallerType.STANDARD,
        )

        assertEquals(setOf(edited.uniqueId), restored)
    }

    @Test
    fun `recorded selection tells patches of the same name apart`() {
        val recorded = patch("Spoof signature")
        val universal = recorded.copy(description = "universal", isEnabled = false)

        val restored = selectionFromRecord(
            patches = listOf(recorded, universal),
            recordedIds = setOf(recorded.uniqueId),
            knownNames = setOf(recorded.name),
            installerType = InstallerType.STANDARD,
        )

        assertEquals(setOf(recorded.uniqueId), restored)
    }

    @Test
    fun `recorded selection leaves out a default patch that was turned off`() {
        val hideAds = patch("Hide Ads")
        val turnedOff = patch("Theme")

        val restored = selectionFromRecord(
            patches = listOf(hideAds, turnedOff),
            recordedIds = setOf(hideAds.uniqueId),
            knownNames = setOf(hideAds.name, turnedOff.name),
            installerType = InstallerType.STANDARD,
        )

        assertEquals(setOf(hideAds.uniqueId), restored)
    }

    @Test
    fun `source nothing was recorded for stays empty`() {
        val restored = selectionFromRecord(
            patches = listOf(patch("Hide Ads")),
            recordedIds = emptySet(),
            knownNames = emptySet(),
            installerType = InstallerType.STANDARD,
        )

        assertEquals(emptySet(), restored)
    }

    @Test
    fun `required patch is enforced only while one source is selected from`() {
        val microG = patch("MicroG support", availability = microGAvailability)
        val hideAds = patch("Hide Ads")
        val other = patch("Other")
        val patches = mapOf("a" to listOf(microG, hideAds), "b" to listOf(microG, other))

        fun locked(a: Set<String>, b: Set<String>) =
            applyLockStatesPerSource(patches, mapOf("a" to a, "b" to b), InstallerType.STANDARD)

        assertEquals(
            mapOf("a" to setOf(microG.uniqueId, hideAds.uniqueId), "b" to emptySet()),
            locked(setOf(hideAds.uniqueId), emptySet()),
        )
        assertEquals(
            mapOf("a" to setOf(hideAds.uniqueId), "b" to setOf(other.uniqueId)),
            locked(setOf(hideAds.uniqueId), setOf(other.uniqueId)),
        )
    }
}
