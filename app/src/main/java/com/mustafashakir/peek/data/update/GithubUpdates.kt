package com.mustafashakir.peek.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.mustafashakir.peek.data.security.LocalKeys
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject

internal data class Release(val tag: String, val asset: Long, val size: Long, val sha256: String)
internal class UpdateError(val reason: String) : IOException(reason)

internal object GithubUpdates {
    const val REPO = "hitsofttech/vista-android"
    private const val API = "https://api.github.com/repos/$REPO/releases"
    private val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .callTimeout(120, TimeUnit.SECONDS).build()
    private val downloads = Mutex()
    private val tagPattern = Regex("v([0-9]{1,5})[.]([0-9]{1,5})[.]([0-9]{1,5})")

    private fun version(tag: String): Long {
        val parts = tagPattern.matchEntire(tag)?.groupValues?.drop(1)
            ?: throw UpdateError("Unexpected release version.")
        return parts.fold(0L) { n, part -> n * 100000 + part.toLong() }
    }

    fun parse(data: JSONObject, installed: String): Release? {
        val tag = data.getString("tag_name")
        if (data.optBoolean("draft") || data.optBoolean("prerelease") || version(tag) <= version("v$installed")) return null
        val assets = data.getJSONArray("assets")
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.singleOrNull {
            it.optString("name") == "Vista-${tag.drop(1)}.apk" && it.optString("state") == "uploaded"
        } ?: throw UpdateError("This release has no matching Vista APK.")
        val size = apk.getLong("size")
        val digest = apk.optString("digest")
        if (size !in 1L..250_000_000L || !digest.matches(Regex("sha256:[a-f0-9]{64}")))
            throw UpdateError("The release is missing a valid size or SHA-256 digest.")
        return Release(tag, apk.getLong("id"), size, digest.substringAfter(':'))
    }

    private fun request(context: Context, asset: Long? = null): Response {
        val token = LocalKeys(context).get()
            ?: throw UpdateError("Save a read-only GitHub token for this private repository first.")
        val path = if (asset == null) "latest" else "assets/$asset"
        val req = Request.Builder().url("$API/$path")
            .header("Authorization", "Bearer $token")
            .header("Accept", if (asset == null) "application/vnd.github+json" else "application/octet-stream")
            .header("User-Agent", "Vista-Android").build()
        val result = http.newCall(req).execute()
        if (result.isSuccessful) return result
        result.use {
            if (it.code in listOf(401, 403, 404)) throw UpdateError(
                "GitHub denied access or no release exists. Check Contents read access for $REPO.")
            if (asset != null && it.isRedirect) {
                val target = it.header("Location")?.toHttpUrlOrNull()
                if (target == null || !target.isHttps || target.port != 443 || target.username.isNotEmpty() ||
                    target.password.isNotEmpty() || target.host !in setOf("release-assets.githubusercontent.com",
                        "objects.githubusercontent.com", "github-releases.githubusercontent.com"))
                    throw UpdateError("Unexpected download host.")
                // Deliberately start a new request with no Authorization header.
                return http.newCall(Request.Builder().url(target).build()).execute()
            }
            throw UpdateError("GitHub returned HTTP ${it.code}. Try again later.")
        }
    }

    @Suppress("DEPRECATION")
    fun current(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    suspend fun check(context: Context): Release? = withContext(Dispatchers.IO) {
        request(context).use { parse(JSONObject(requireNotNull(it.body).string()), current(context)) }
    }

    @Suppress("DEPRECATION")
    private fun signatures(info: PackageInfo) = if (Build.VERSION.SDK_INT >= 28)
        info.signingInfo?.apkContentsSigners.orEmpty().toSet() else info.signatures.orEmpty().toSet()

    @Suppress("DEPRECATION")
    fun validate(context: Context, file: File, tag: String) {
        val manager = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val installed = manager.getPackageInfo(context.packageName, flags)
        val candidate = manager.getPackageArchiveInfo(file.path, flags)
            ?: throw UpdateError("Android could not read this APK.")
        if (candidate.packageName != context.packageName || tag != "v${candidate.versionName}" ||
            PackageInfoCompat.getLongVersionCode(candidate) <= PackageInfoCompat.getLongVersionCode(installed) ||
            signatures(candidate).isEmpty() || signatures(candidate) != signatures(installed))
            throw UpdateError("APK identity, signing certificate or upgrade version did not match.")
    }

    suspend fun download(context: Context, release: Release): File = withContext(Dispatchers.IO) {
        downloads.withLock {
            val folder = File(context.cacheDir, "updates").apply { mkdirs() }
            val part = File(folder, "pending.apk")
            val apk = File(folder, "Vista-${release.asset}.apk")
            try {
                val digest = MessageDigest.getInstance("SHA-256")
                var length = 0L
                request(context, release.asset).use { response ->
                    if (!response.isSuccessful) throw UpdateError("Release download failed.")
                    requireNotNull(response.body).byteStream().use { input ->
                        part.outputStream().buffered().use { output ->
                            val buffer = ByteArray(65536)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val n = input.read(buffer)
                                if (n == -1) break
                                length += n
                                if (length > release.size) throw UpdateError("APK size mismatch.")
                                digest.update(buffer, 0, n)
                                output.write(buffer, 0, n)
                            }
                        }
                    }
                }
                val hash = digest.digest().joinToString("") { "%02x".format(it) }
                if (length != release.size || hash != release.sha256) throw UpdateError("APK integrity check failed.")
                validate(context, part, release.tag)
                if (!part.renameTo(apk)) throw UpdateError("Unable to store verified update.")
                apk
            } finally {
                part.delete()
            }
        }
    }

    fun install(context: Context, apk: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        return true
    }
}
