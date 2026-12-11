package com.xx.blbl.update

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest

class AppUpdatesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val tvPayload = "fake-tv-apk-binary-payload-v1.5.5".toByteArray()
    private val rayneoPayload = "fake-rayneo-apk-binary-payload-v1.5.5".toByteArray()
    private val picoPayload = "fake-pico-apk-binary-payload-v1.5.5".toByteArray()

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun releaseJson(
        tag: String = "v1.5.5",
        draft: Boolean = false,
        prerelease: Boolean = false,
        body: String? = null,
        tvAssetId: Long = 1001L,
        rayneoAssetId: Long = 1002L,
        picoAssetId: Long = 1003L,
        tvState: String = "uploaded",
        tvDigest: String = "sha256:${sha256(tvPayload)}",
        tvSize: Long = tvPayload.size.toLong(),
        tvApiUrl: String? = null,
        tvDownloadUrl: String? = null,
    ): String {
        val defaultBody = """
            更新内容：修复播放与直播问题。

            <!-- bbll-update {"schema":1,"variants":{"tv":{"packageName":"com.xx.blbl","versionName":"1.5.5","versionCode":127,"minSdk":21},"rayneo":{"packageName":"com.wayneshao.bbll","versionName":"1.5.5","versionCode":127,"minSdk":21},"pico":{"packageName":"com.wayneshao.bbll.pico","versionName":"1.5.5","versionCode":127,"minSdk":35}}} -->
        """.trimIndent()
        val rawBody = (body ?: defaultBody).replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
        val resolvedTvApiUrl = tvApiUrl ?: "https://api.github.com/repos/${AppUpdate.REPOSITORY}/releases/assets/$tvAssetId"
        val resolvedTvDownloadUrl = tvDownloadUrl ?: "https://github.com/${AppUpdate.REPOSITORY}/releases/download/$tag/BBLL-tv-release.apk"
        val resolvedRayneoApiUrl = "https://api.github.com/repos/${AppUpdate.REPOSITORY}/releases/assets/$rayneoAssetId"
        val resolvedRayneoDownloadUrl = "https://github.com/${AppUpdate.REPOSITORY}/releases/download/$tag/BBLL-rayneo-release.apk"
        val resolvedPicoApiUrl = "https://api.github.com/repos/${AppUpdate.REPOSITORY}/releases/assets/$picoAssetId"
        val resolvedPicoDownloadUrl = "https://github.com/${AppUpdate.REPOSITORY}/releases/download/$tag/BBLL-pico-release.apk"
        return """
            {
              "tag_name": "$tag",
              "draft": $draft,
              "prerelease": $prerelease,
              "body": "$rawBody",
              "assets": [
                {
                  "id": $tvAssetId,
                  "name": "BBLL-tv-release.apk",
                  "state": "$tvState",
                  "size": $tvSize,
                  "digest": "$tvDigest",
                  "url": "$resolvedTvApiUrl",
                  "browser_download_url": "$resolvedTvDownloadUrl"
                },
                {
                  "id": $rayneoAssetId,
                  "name": "BBLL-rayneo-release.apk",
                  "state": "uploaded",
                  "size": ${rayneoPayload.size},
                  "digest": "sha256:${sha256(rayneoPayload)}",
                  "url": "$resolvedRayneoApiUrl",
                  "browser_download_url": "$resolvedRayneoDownloadUrl"
                },
                {
                  "id": $picoAssetId,
                  "name": "BBLL-pico-release.apk",
                  "state": "uploaded",
                  "size": ${picoPayload.size},
                  "digest": "sha256:${sha256(picoPayload)}",
                  "url": "$resolvedPicoApiUrl",
                  "browser_download_url": "$resolvedPicoDownloadUrl"
                }
              ]
            }
        """.trimIndent()
    }

    @Test
    fun parsesOnlyRequestedChannelFromSharedRelease() {
        val json = releaseJson()

        val tv = AppUpdate.parseLatestRelease(json, UpdateVariant.TV)
        assertEquals(UpdateVariant.TV, tv.variant)
        assertEquals("com.xx.blbl", tv.packageName)
        assertEquals("BBLL-tv-release.apk", tv.fileName)
        assertEquals(127L, tv.versionCode)
        assertEquals("1.5.5", tv.versionName)
        assertEquals(21, tv.minSdk)
        assertEquals(1001L, tv.assetId)
        assertEquals(sha256(tvPayload), tv.sha256)
        assertEquals("更新内容：修复播放与直播问题。", tv.notes)
        assertTrue(tv.newerThan(126L, 34))
        assertFalse(tv.newerThan(127L, 34))
        assertFalse(tv.newerThan(126L, 19))

        val rayneo = AppUpdate.parseLatestRelease(json, UpdateVariant.RAYNEO)
        assertEquals(UpdateVariant.RAYNEO, rayneo.variant)
        assertEquals("com.wayneshao.bbll", rayneo.packageName)
        assertEquals("BBLL-rayneo-release.apk", rayneo.fileName)
        assertEquals(1002L, rayneo.assetId)
        assertEquals(sha256(rayneoPayload), rayneo.sha256)

        val pico = AppUpdate.parseLatestRelease(json, UpdateVariant.PICO)
        assertEquals(UpdateVariant.PICO, pico.variant)
        assertEquals("com.wayneshao.bbll.pico", pico.packageName)
        assertEquals("BBLL-pico-release.apk", pico.fileName)
        assertEquals(1003L, pico.assetId)
        assertEquals(35, pico.minSdk)
        assertEquals(sha256(picoPayload), pico.sha256)
        assertTrue(pico.newerThan(126L, 35))
        assertFalse(pico.newerThan(126L, 34))
    }

    @Test
    fun resolvesEveryVariantByKeyIncludingPico() {
        assertEquals(UpdateVariant.TV, UpdateVariant.fromKey("tv"))
        assertEquals(UpdateVariant.RAYNEO, UpdateVariant.fromKey("rayneo"))
        assertEquals(UpdateVariant.PICO, UpdateVariant.fromKey("pico"))
        assertEquals(UpdateVariant.PICO, UpdateVariant.fromKey("PICO"))
        assertEquals("BBLL-pico-release.apk", UpdateVariant.PICO.assetName)
        assertEquals("com.wayneshao.bbll.pico", UpdateVariant.PICO.packageName)
        try {
            UpdateVariant.fromKey("spatial")
            fail("Expected unknown update channel rejection")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun rejectsPicoMetadataWhosePackageNameBelongsToAnotherVariant() {
        // A release that labels the pico entry with the RayNeo package must not
        // be accepted by a PICO build: channel metadata is checked by package.
        val body = """
            <!-- bbll-update {"schema":1,"variants":{"pico":{"packageName":"com.wayneshao.bbll","versionName":"1.5.5","versionCode":127,"minSdk":35}}} -->
        """.trimIndent()
        try {
            AppUpdate.parseLatestRelease(releaseJson(body = body), UpdateVariant.PICO)
            fail("Expected pico package mismatch rejection")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("包名"))
        }
    }

    @Test
    fun rejectsDraftPrereleaseMissingMetadataAndTamperedUrls() {
        val badCases = listOf(
            releaseJson(draft = true),
            releaseJson(prerelease = true),
            releaseJson(body = "没有元数据"),
            releaseJson(body = "<!-- bbll-update {\"schema\":2,\"variants\":{}} -->"),
            releaseJson(tvState = "starter"),
            releaseJson(tvDigest = "md5:1234"),
            releaseJson(tvApiUrl = "https://api.github.com/repos/other/repo/releases/assets/1001"),
            releaseJson(tvDownloadUrl = "https://evil.example/BBLL-tv-release.apk"),
        )
        for (bad in badCases) {
            try {
                AppUpdate.parseLatestRelease(bad, UpdateVariant.TV)
                fail("Expected parse failure for: $bad")
            } catch (_: IllegalArgumentException) {
                // expected
            }
        }
    }

    @Test
    fun receiveVerifiesSha256AndCleansPartialOnCorruption() {
        val update = AppUpdate.parseLatestRelease(releaseJson(), UpdateVariant.TV)
        val dest = File(tempFolder.root, "updates/update.apk")
        val percents = mutableListOf<Int>()

        UpdateFiles.receive(ByteArrayInputStream(tvPayload), dest, update) { percents.add(it) }
        assertTrue(dest.isFile)
        assertTrue(UpdateFiles.verify(dest, update))
        assertEquals(100, percents.last())
        assertFalse(File(dest.parentFile, "update.apk.part").exists())

        val badDest = File(tempFolder.root, "updates/corrupt.apk")
        val corrupted = tvPayload.copyOf().apply { this[0] = (this[0].toInt() xor 0xFF).toByte() }
        try {
            UpdateFiles.receive(ByteArrayInputStream(corrupted), badDest, update)
            fail("Expected SHA-256 mismatch")
        } catch (_: IOException) {
            assertFalse(badDest.exists())
            assertFalse(File(badDest.parentFile, "corrupt.apk.part").exists())
        }
    }

    @Test
    fun repositorySendsTokenOnlyToFixedApiAndStripsAuthOnCdnRedirect() {
        val seenRequests = mutableListOf<Request>()
        val transport = Interceptor { chain ->
            val req = chain.request()
            seenRequests.add(req)
            when (req.url.toString()) {
                AppUpdate.RELEASE_API -> Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(releaseJson().toResponseBody("application/json".toMediaType()))
                    .build()
                "https://api.github.com/repos/${AppUpdate.REPOSITORY}/releases/assets/1001" -> Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(302)
                    .message("Found")
                    .header("Location", "https://release-assets.githubusercontent.com/github-production-release-asset/123?sig=abc")
                    .body(ByteArray(0).toResponseBody(null))
                    .build()
                "https://release-assets.githubusercontent.com/github-production-release-asset/123?sig=abc" -> Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .header("Content-Length", tvPayload.size.toString())
                    .body(tvPayload.toResponseBody("application/octet-stream".toMediaType()))
                    .build()
                else -> throw AssertionError("Unexpected URL: ${req.url}")
            }
        }

        val repo = AppUpdateRepository(UpdateVariant.TV, token = "github_pat_fake_readonly_token", testTransport = transport)
        repo.use {
            val update = it.latest()
            val dest = File(tempFolder.root, "updates/update.apk")
            it.download(update, dest) {}
            assertTrue(UpdateFiles.verify(dest, update))

            // Second download short-circuits on verified cached file without network traffic.
            val beforeCacheCount = seenRequests.size
            it.download(update, dest) {}
            assertEquals(beforeCacheCount, seenRequests.size)
        }

        assertEquals(3, seenRequests.size)
        assertEquals("Bearer github_pat_fake_readonly_token", seenRequests[0].header("Authorization"))
        assertEquals("application/vnd.github+json", seenRequests[0].header("Accept"))
        assertEquals("Bearer github_pat_fake_readonly_token", seenRequests[1].header("Authorization"))
        assertEquals("application/octet-stream", seenRequests[1].header("Accept"))
        // Redirected CDN request MUST NOT carry Authorization!
        assertNull(seenRequests[2].header("Authorization"))
        assertEquals("application/octet-stream", seenRequests[2].header("Accept"))
    }

    @Test
    fun pointsEveryReleaseUrlAtTheRenamedPublicRepository() {
        assertEquals("WayneShao/BBLL", AppUpdate.REPOSITORY)
        assertEquals("https://github.com/WayneShao/BBLL/releases", AppUpdate.RELEASES)
        assertEquals(
            "https://api.github.com/repos/WayneShao/BBLL/releases/latest",
            AppUpdate.RELEASE_API,
        )

        val update = AppUpdate.parseLatestRelease(releaseJson(), UpdateVariant.TV)
        assertEquals(
            "https://api.github.com/repos/WayneShao/BBLL/releases/assets/1001",
            update.assetApiUrl,
        )
        assertEquals(
            "https://github.com/WayneShao/BBLL/releases/download/v1.5.5/BBLL-tv-release.apk",
            update.downloadUrl,
        )
        // The old repository name must not leak into any URL the updater uses.
        assertFalse(update.assetApiUrl.contains("BBLL-RayNeo"))
        assertFalse(update.downloadUrl.contains("BBLL-RayNeo"))
    }

    @Test
    fun repositoryAllowsAnonymousPublicAccessAndRejectsUntrustedRedirectBounceAndCrossVariantDownload() {
        val anonymousRequests = mutableListOf<Request>()
        val publicTransport = Interceptor { chain ->
            val req = chain.request()
            anonymousRequests.add(req)
            when (req.url.toString()) {
                AppUpdate.RELEASE_API -> Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(releaseJson().toResponseBody("application/json".toMediaType()))
                    .build()
                "https://api.github.com/repos/${AppUpdate.REPOSITORY}/releases/assets/1001" -> Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(302)
                    .message("Found")
                    .header("Location", "https://release-assets.githubusercontent.com/github-production-release-asset/999?sig=abc")
                    .body(ByteArray(0).toResponseBody(null))
                    .build()
                "https://release-assets.githubusercontent.com/github-production-release-asset/999?sig=abc" -> Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .header("Content-Length", tvPayload.size.toString())
                    .body(tvPayload.toResponseBody("application/octet-stream".toMediaType()))
                    .build()
                else -> throw AssertionError("Unexpected URL: ${req.url}")
            }
        }

        // The renamed repository is public: a build without a token must still
        // read the latest release and download its asset anonymously.
        AppUpdateRepository(UpdateVariant.TV, token = "", testTransport = publicTransport).use { repo ->
            val update = repo.latest()
            val dest = File(tempFolder.root, "anonymous/update.apk")
            repo.download(update, dest) {}
            assertTrue(UpdateFiles.verify(dest, update))
        }
        assertEquals(3, anonymousRequests.size)
        assertNull(anonymousRequests[0].header("Authorization"))
        assertNull(anonymousRequests[1].header("Authorization"))
        assertNull(anonymousRequests[2].header("Authorization"))

        // A malformed embedded token is still rejected before any request.
        AppUpdateRepository(UpdateVariant.TV, token = "github pat with space").use { repo ->
            try {
                repo.latest()
                fail("Expected malformed token error")
            } catch (e: IOException) {
                assertTrue(e.message!!.contains("格式无效"))
            }
        }

        val badRedirectTransport = Interceptor { chain ->
            val req = chain.request()
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(302)
                .message("Found")
                .header("Location", "https://evil.example/payload.apk")
                .body(ByteArray(0).toResponseBody(null))
                .build()
        }
        val tvUpdate = AppUpdate.parseLatestRelease(releaseJson(), UpdateVariant.TV)
        val rayneoUpdate = AppUpdate.parseLatestRelease(releaseJson(), UpdateVariant.RAYNEO)
        val picoUpdate = AppUpdate.parseLatestRelease(releaseJson(), UpdateVariant.PICO)

        AppUpdateRepository(UpdateVariant.TV, token = "github_pat_fake", testTransport = badRedirectTransport).use { repo ->
            // Cross-variant update MUST be rejected immediately.
            try {
                repo.download(rayneoUpdate, File(tempFolder.root, "cross.apk")) {}
                fail("Expected cross-variant rejection")
            } catch (e: IOException) {
                assertTrue(e.message!!.contains("更新资产信息不正确"))
            }

            try {
                repo.download(picoUpdate, File(tempFolder.root, "cross-pico.apk")) {}
                fail("Expected pico cross-variant rejection")
            } catch (e: IOException) {
                assertTrue(e.message!!.contains("更新资产信息不正确"))
            }

            // Untrusted CDN redirect host MUST be rejected.
            try {
                repo.download(tvUpdate, File(tempFolder.root, "bad-host.apk")) {}
                fail("Expected untrusted redirect host rejection")
            } catch (e: IOException) {
                assertTrue(e.message!!.contains("更新下载地址不受支持"))
            }
        }

        val auth401Transport = Interceptor { chain ->
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(401)
                .message("Unauthorized")
                .body(ByteArray(0).toResponseBody(null))
                .build()
        }
        AppUpdateRepository(UpdateVariant.TV, token = "github_pat_expired", testTransport = auth401Transport).use { repo ->
            try {
                repo.latest()
                fail("Expected 401 failure")
            } catch (e: IOException) {
                assertTrue(e.message!!.contains("凭据已失效"))
            }
        }
    }
}
