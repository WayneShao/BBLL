package com.xx.blbl.update

import android.os.Build
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * The three independently built BBLL channels.
 *
 * They share a human-readable version but strictly isolate update channels:
 * a TV build must never download or install a RayNeo/PICO APK, and vice versa.
 */
enum class UpdateVariant(
    val key: String,
    val assetName: String,
    val packageName: String,
    val displayName: String,
) {
    TV("tv", "BBLL-tv-release.apk", "com.xx.blbl", "电视版"),
    RAYNEO("rayneo", "BBLL-rayneo-release.apk", "com.wayneshao.bbll", "眼镜版"),
    PICO("pico", "BBLL-pico-release.apk", "com.wayneshao.bbll.pico", "PICO 空间版");

    companion object {
        @JvmStatic
        fun fromKey(key: String): UpdateVariant =
            entries.firstOrNull { it.key == key.lowercase(Locale.ROOT) }
                ?: throw IllegalArgumentException("未知更新通道")
    }
}

data class AppUpdate(
    val versionCode: Long,
    val versionName: String,
    val minSdk: Int,
    val tag: String,
    val variant: UpdateVariant,
    val packageName: String,
    val fileName: String,
    val size: Long,
    val sha256: String,
    val notes: String,
    val assetId: Long = 0L,
) {
    fun newerThan(installedCode: Long, sdk: Int): Boolean =
        versionCode > installedCode && minSdk <= sdk

    val downloadUrl: String get() = "$RELEASES/download/$tag/$fileName"
    val assetApiUrl: String get() = "https://api.github.com/repos/$REPOSITORY/releases/assets/$assetId"

    companion object {
        /**
         * Public repository (formerly `WayneShao/BBLL-RayNeo`). GitHub keeps
         * redirecting the old name, but generated URLs must use the new one so
         * release assets and their digests stay directly addressable.
         */
        const val REPOSITORY = "WayneShao/BBLL"
        const val RELEASES = "https://github.com/$REPOSITORY/releases"
        const val RELEASE_API = "https://api.github.com/repos/$REPOSITORY/releases/latest"

        const val MAX_APK_BYTES = 80L * 1024 * 1024

        const val MARKER = "<!-- bbll-update "
        private val TAG = Regex("v?([0-9]+\\.[0-9]+\\.[0-9]+)")
        private val SHA256 = Regex("[0-9a-fA-F]{64}")
        private val POSITIVE_INT = Regex("[1-9][0-9]*")

        /**
         * Parses GitHub's latest-release response. The release body must carry
         * structured update metadata for the requested channel so channel/version
         * mismatches are rejected before anything is downloaded.
         */
        @JvmStatic
        fun parseLatestRelease(json: String, variant: UpdateVariant): AppUpdate {
            val release = JsonParser.parseString(json).asJsonObject
            require(!optBoolean(release, "draft") && !optBoolean(release, "prerelease")) {
                "只接受正式发布版本"
            }
            val tag = requireString(release, "tag_name")
            val tagMatch = TAG.matchEntire(tag)
                ?: throw IllegalArgumentException("Release 版本号格式不正确")
            val versionName = tagMatch.groupValues[1]

            val body = optString(release, "body")
            val start = body.indexOf(MARKER)
            require(start >= 0) { "Release 缺少更新元数据" }
            val end = body.indexOf(" -->", start + MARKER.length)
            require(end > start && body.indexOf(MARKER, start + MARKER.length) < 0) {
                "Release 更新元数据格式不正确"
            }
            val metadata = JsonParser.parseString(body.substring(start + MARKER.length, end)).asJsonObject
            require(requireInt(metadata, "schema") == 1) { "Release 更新元数据版本不受支持" }
            val variantsObj = metadata.getAsJsonObject("variants")
                ?: throw IllegalArgumentException("Release 缺少变体信息")
            val entry = variantsObj.getAsJsonObject(variant.key)
                ?: throw IllegalArgumentException("Release 缺少当前通道元数据")
            require(requireString(entry, "packageName") == variant.packageName) { "更新包名不匹配" }
            require(requireString(entry, "versionName") == versionName) { "更新版本名不匹配" }
            val versionCode = requireLong(entry, "versionCode")
            val minSdk = requireInt(entry, "minSdk")
            require(versionCode in 1L..Int.MAX_VALUE.toLong() && minSdk in 21..100) {
                "更新版本号或最低系统版本不正确"
            }

            val assets = release.getAsJsonArray("assets")
                ?: throw IllegalArgumentException("Release 缺少资产列表")
            val matches = assets.mapNotNull { if (it.isJsonObject) it.asJsonObject else null }
                .filter { optString(it, "name") == variant.assetName }
            require(matches.size == 1) { "Release 缺少当前版本安装包或出现重复资产" }
            val asset = matches.single()
            require(optString(asset, "state", "uploaded") == "uploaded") { "安装包尚未上传完成" }

            val digest = requireString(asset, "digest")
            require(digest.matches(Regex("sha256:[0-9a-fA-F]{64}"))) { "Release 缺少 SHA-256 摘要" }
            val size = requireLong(asset, "size")
            require(size in 1L..MAX_APK_BYTES) { "安装包大小异常" }

            val idElement = asset.get("id")
            val idText = extractIntegralText(idElement)
            require(idText != null && POSITIVE_INT.matches(idText)) { "Release 资产 ID 不正确" }
            val assetId = idText.toLongOrNull()?.takeIf { it > 0L }
                ?: throw IllegalArgumentException("Release 资产 ID 不正确")

            val update = AppUpdate(
                versionCode = versionCode,
                versionName = versionName,
                minSdk = minSdk,
                tag = tag,
                variant = variant,
                packageName = variant.packageName,
                fileName = variant.assetName,
                size = size,
                sha256 = digest.substringAfter(':').lowercase(Locale.ROOT),
                notes = body.substringBefore(MARKER).trim().take(1500),
                assetId = assetId,
            )
            require(update.sha256.matches(SHA256))
            if (asset.has("url") && !asset.get("url").isJsonNull) {
                require(requireString(asset, "url") == update.assetApiUrl) {
                    "Release 资产 API 地址不受支持"
                }
            }
            if (asset.has("browser_download_url") && !asset.get("browser_download_url").isJsonNull) {
                require(requireString(asset, "browser_download_url") == update.downloadUrl) {
                    "Release 下载地址不受支持"
                }
            }
            return update
        }

        private fun optBoolean(obj: JsonObject, key: String): Boolean {
            val el = obj.get(key) ?: return false
            return el.isJsonPrimitive && el.asJsonPrimitive.isBoolean && el.asBoolean
        }

        private fun optString(obj: JsonObject, key: String, default: String = ""): String {
            val el = obj.get(key) ?: return default
            return if (el.isJsonPrimitive && el.asJsonPrimitive.isString) el.asString else default
        }

        private fun requireString(obj: JsonObject, key: String): String {
            val el = obj.get(key) ?: throw IllegalArgumentException("缺少字段 $key")
            require(el.isJsonPrimitive && el.asJsonPrimitive.isString) { "字段 $key 格式不正确" }
            return el.asString
        }

        private fun requireInt(obj: JsonObject, key: String): Int {
            val text = extractIntegralText(obj.get(key))
                ?: throw IllegalArgumentException("字段 $key 格式不正确")
            return text.toIntOrNull() ?: throw IllegalArgumentException("字段 $key 数值越界")
        }

        private fun requireLong(obj: JsonObject, key: String): Long {
            val text = extractIntegralText(obj.get(key))
                ?: throw IllegalArgumentException("字段 $key 格式不正确")
            return text.toLongOrNull() ?: throw IllegalArgumentException("字段 $key 数值越界")
        }

        private fun extractIntegralText(el: JsonElement?): String? {
            if (el == null || !el.isJsonPrimitive || !el.asJsonPrimitive.isNumber) return null
            val raw = el.asString
            return if (Regex("-?[0-9]+").matches(raw)) raw else null
        }
    }
}

/** Streaming SHA-256 and exact-size verification protects the update cache. */
object UpdateFiles {
    @JvmStatic
    fun verify(file: File, update: AppUpdate): Boolean {
        if (!file.isFile || file.length() != update.size) return false
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(32768)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) } == update.sha256
    }

    @JvmStatic
    fun receive(
        input: InputStream,
        destination: File,
        update: AppUpdate,
        progress: (Int) -> Unit = {},
    ) {
        val partial = File(destination.parentFile, destination.name + ".part")
        destination.parentFile?.mkdirs()
        try {
            partial.outputStream().use { output ->
                val buffer = ByteArray(32768)
                var total = 0L
                var lastPercent = -1
                while (true) {
                    if (Thread.currentThread().isInterrupted) throw IOException("下载已取消")
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > update.size) throw IOException("安装包长度异常")
                    output.write(buffer, 0, read)
                    val percent = (total * 100L / update.size).toInt()
                    if (percent != lastPercent) {
                        lastPercent = percent
                        progress(percent)
                    }
                }
                output.fd.sync()
            }
            if (!verify(partial, update)) throw IOException("安装包校验未通过，请重新下载")
            moveReplacing(partial, destination)
        } finally {
            partial.delete()
        }
    }

    private fun moveReplacing(source: File, destination: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                Files.move(
                    source.toPath(),
                    destination.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(source.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } else {
            if (destination.exists() && !destination.delete()) {
                throw IOException("无法替换旧安装包缓存")
            }
            if (!source.renameTo(destination)) {
                throw IOException("保存更新安装包失败")
            }
        }
    }
}

/** Network seam used by AppUpdater and unit tests. */
interface AppUpdateSource : Closeable {
    @Throws(IOException::class)
    fun latest(): AppUpdate

    @Throws(IOException::class)
    fun download(update: AppUpdate, file: File, progress: (Int) -> Unit)

    fun cancel()
}

/**
 * Fixed-repository GitHub Releases client.
 *
 * The repository is public, so releases are readable anonymously; a build may
 * still embed a read-only token, which is sent ONLY on initial requests to the
 * fixed GitHub API endpoint (latest release / asset metadata). Redirects to
 * GitHub's attachment CDN are followed manually from scratch without
 * Authorization or cookies.
 */
class AppUpdateRepository(
    private val variant: UpdateVariant,
    private val token: String = "",
    configure: (OkHttpClient.Builder) -> Unit = {},
    testTransport: Interceptor? = null,
) : AppUpdateSource {
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .addNetworkInterceptor { chain ->
            enforceTransportPolicy(chain.request())
            chain.proceed(chain.request())
        }
        .apply {
            if (testTransport != null) {
                addInterceptor { chain ->
                    enforceTransportPolicy(chain.request())
                    testTransport.intercept(chain)
                }
            }
        }
        .apply(configure)
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(true)
        .build()

    private fun request(url: HttpUrl, binary: Boolean, authenticate: Boolean): Request {
        validateUrl(url)
        val builder = Request.Builder().url(url)
            .header("User-Agent", "BBLL-Updater")
            .header("Accept", if (binary) "application/octet-stream" else "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("Cache-Control", "no-cache")
        if (authenticate) {
            if (!isRepositoryApi(url)) throw IOException("更新认证地址不受支持")
            if (token.isBlank()) throw IOException("此安装包未配置私有更新凭据，请安装维护者提供的新版客户端")
            if (token.any { it.code !in 33..126 }) throw IOException("私有更新凭据格式无效，请重新构建客户端")
            builder.header("Authorization", "Bearer $token")
        }
        return builder.build()
    }

    private fun enforceTransportPolicy(request: Request) {
        val url = request.url
        // Follow GitHub's CDN redirects, never cleartext or arbitrary release hosts.
        validateUrl(url)
        if (request.header("Authorization") != null && !isRepositoryApi(url)) {
            throw IOException("更新认证地址不受支持")
        }
    }

    private fun validateUrl(url: HttpUrl) {
        if (url.scheme != "https" ||
            url.port != 443 ||
            url.username.isNotEmpty() ||
            url.password.isNotEmpty() ||
            url.fragment != null ||
            !(isRepositoryApi(url) || url.host in CDN_HOSTS)
        ) {
            throw IOException("更新下载地址不受支持")
        }
    }

    private fun isRepositoryApi(url: HttpUrl): Boolean =
        url.host == "api.github.com" &&
            url.query == null &&
            (url.toString() == AppUpdate.RELEASE_API ||
                url.encodedPath.matches(ASSET_API_PATH))

    private fun httpFailure(status: Int): IOException = IOException(
        when (status) {
            401, 403 -> if (token.isBlank()) {
                "更新服务请求受限，请稍后重试"
            } else {
                "更新凭据已失效或权限不足，请联系维护者更新客户端"
            }
            404 -> "更新版本不可访问，请稍后重试或联系维护者"
            else -> "更新服务暂时不可用，请稍后重试（HTTP $status）"
        },
    )

    override fun latest(): AppUpdate {
        val call = http.newCall(
            request(
                AppUpdate.RELEASE_API.toHttpUrl(),
                binary = false,
                authenticate = token.isNotBlank(),
            ),
        )
        call.timeout().timeout(25, TimeUnit.SECONDS)
        return call.execute().use { response ->
            if (!response.isSuccessful) {
                throw httpFailure(response.code)
            }
            val bytes = response.body?.byteStream()?.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    if (out.size() + read > 65536) throw IOException("更新信息过大")
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            } ?: throw IOException("更新信息为空")
            try {
                AppUpdate.parseLatestRelease(bytes.toString(Charsets.UTF_8), variant)
            } catch (_: Exception) {
                throw IOException("GitHub 最新 Release 信息格式不正确")
            }
        }
    }

    override fun download(update: AppUpdate, file: File, progress: (Int) -> Unit) {
        if (update.variant != variant ||
            update.packageName != variant.packageName ||
            update.fileName != variant.assetName ||
            update.assetId <= 0L ||
            update.size !in 1L..AppUpdate.MAX_APK_BYTES ||
            !update.sha256.matches(LOWER_SHA256)
        ) {
            throw IOException("更新资产信息不正确")
        }
        if (UpdateFiles.verify(file, update)) return
        var url = update.assetApiUrl.toHttpUrl()
        for (hop in 0..MAX_REDIRECT_HOPS) {
            http.newCall(
                request(url, binary = true, authenticate = hop == 0 && token.isNotBlank()),
            ).execute().use { response ->
                if (response.code in REDIRECT_CODES) {
                    if (hop == MAX_REDIRECT_HOPS) throw IOException("更新下载重定向过多")
                    val next = response.header("Location")?.let(url::resolve)
                        ?: throw IOException("更新下载重定向无效")
                    validateUrl(next)
                    // Rebuild each hop from scratch: no auth/cookies survive, even a bounce to the API.
                    url = next
                } else {
                    if (!response.isSuccessful) throw httpFailure(response.code)
                    val body = response.body ?: throw IOException("安装包为空")
                    if (body.contentLength() >= 0L && body.contentLength() != update.size) {
                        throw IOException("安装包长度异常")
                    }
                    body.byteStream().use { UpdateFiles.receive(it, file, update, progress) }
                    return
                }
            }
        }
    }

    override fun cancel() {
        http.dispatcher.cancelAll()
    }

    override fun close() {
        try {
            cancel()
        } finally {
            try {
                http.connectionPool.evictAll()
            } finally {
                http.dispatcher.executorService.shutdown()
            }
        }
    }

    private companion object {
        const val MAX_REDIRECT_HOPS = 5
        val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
        val LOWER_SHA256 = Regex("[0-9a-f]{64}")
        val ASSET_API_PATH = Regex("/repos/${AppUpdate.REPOSITORY}/releases/assets/[1-9][0-9]*")
        val CDN_HOSTS = setOf(
            "release-assets.githubusercontent.com",
            "objects.githubusercontent.com",
        )
    }
}
