/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.patches

import app.morphe.engine.model.Release
import app.morphe.engine.model.ReleaseAsset
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

class PatchRepositoryManifestTest {

    private class CountingSource(var manifestWorks: Boolean) : RemotePatchSource {
        var manifestCalls = 0
        var releaseCalls = 0
        override val repoPath = "owner/repo"
        override val provider = PatchProvider.CODEBERG
        override val supportsPrerelease = true

        override suspend fun listReleases(): Result<List<Release>> {
            releaseCalls++
            return Result.success(listOf(Release(tagName = "v1.0.0-api")))
        }

        override suspend fun fetchLatestFromManifest(prerelease: Boolean): Result<Release> {
            manifestCalls++
            return if (manifestWorks) Result.success(Release(tagName = "v1.0.0-manifest"))
            else Result.failure(Exception("504 Gateway Time-out"))
        }

        override suspend fun downloadAsset(
            asset: ReleaseAsset,
            targetFile: File,
            onProgress: ((bytesRead: Long, contentLength: Long?) -> Unit)?,
        ): Result<File> = Result.failure(UnsupportedOperationException())
    }

    @Test
    fun `a failed manifest is not asked for again until refreshed`() = runBlocking {
        val source = CountingSource(manifestWorks = false)
        val repo = PatchRepository(source)

        assertEquals("v1.0.0-api", repo.getLatestStableRelease().getOrThrow()?.tagName)
        assertEquals("v1.0.0-api", repo.getLatestStableRelease().getOrThrow()?.tagName)
        assertEquals(1, source.manifestCalls)
        assertEquals(1, source.releaseCalls)

        source.manifestWorks = true
        assertEquals("v1.0.0-manifest", repo.getLatestStableRelease(forceRefresh = true).getOrThrow()?.tagName)
        assertEquals(2, source.manifestCalls)
    }

    @Test
    fun `manifest failures are remembered per channel`() = runBlocking {
        val source = CountingSource(manifestWorks = false)
        val repo = PatchRepository(source)

        repo.getLatestStableRelease()
        repo.getLatestDevRelease()
        assertEquals(2, source.manifestCalls)
    }
}
