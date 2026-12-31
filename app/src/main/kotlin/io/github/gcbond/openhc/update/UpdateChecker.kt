package io.github.gcbond.openhc.update

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * 检查更新：读 GitHub 的 release 接口，比较版本号，把 APK 下载到缓存目录。
 *
 * 全程用 `HttpURLConnection`，不引第三方库（车机上装的东西越少越好）。接口和 APK 都按镜像顺序试：
 * 国内车机直连 `api.github.com` 常常连不上，先试直连、再试两个公共反代，哪个先成都行。
 *
 * 只用主线程以外调用（[check]、[download] 都是阻塞的）。
 */
object UpdateChecker {

    /** 仓库地址（例如 `https://github.com/wudaokun888-source/HWCar`）解析出来的 owner/repo。 */
    class Repo(val owner: String, val name: String) {
        val apiUrl: String get() = "https://api.github.com/repos/$owner/$name/releases/latest"
        val pageUrl: String get() = "https://github.com/$owner/$name/releases/latest"

        companion object {
            /** 从仓库网页地址解析；解析不出来返回 null。 */
            fun parse(url: String): Repo? {
                val path = url.trim().removePrefix("https://").removePrefix("http://")
                    .removePrefix("github.com/").trimEnd('/')
                val parts = path.split('/').filter { it.isNotEmpty() }
                if (parts.size < 2) return null
                return Repo(parts[0], parts[1].removeSuffix(".git"))
            }
        }
    }

    /** 一次检查的结果。 */
    sealed interface Result {
        data object UpToDate : Result
        data class Available(val release: Release) : Result
        data class Failed(val reason: String) : Result
    }

    /** 一个新版本。 */
    data class Release(
        val tag: String,
        val version: String,
        val notes: String,
        val apkUrl: String,
        val sizeBytes: Long,
        val pageUrl: String,
    )

    /** 公共反代，按顺序试。前面直连也试。 */
    private val MIRRORS = listOf(
        "https://ghfast.top/",
        "https://gh-proxy.com/",
    )

    private const val TIMEOUT_MS = 12_000

    /**
     * 检查有没有比 [currentVersion]（形如 `1.3.13`）更新的版本。
     * 不联网、连不上、返回不像 release 的都归到 [Result.Failed]，调用方把原因原样给用户看。
     */
    fun check(repo: Repo, currentVersion: String): Result {
        val body = fetchText(repo.apiUrl) ?: return Result.Failed("连不上更新服务器")
        val release = runCatching { parse(body, repo) }.getOrNull()
            ?: return Result.Failed("更新信息读不出来")
        return if (isNewer(release.version, currentVersion)) Result.Available(release) else Result.UpToDate
    }

    /**
     * 下载 APK 到 [dir]，返回文件。同一份文件已下载过（大小一致）就直接复用，不用重下。
     * [onProgress] 收到 0..100，或者 -1 表示总长度未知。
     */
    fun download(release: Release, dir: File, onProgress: (Int) -> Unit): File {
        dir.mkdirs()
        val target = File(dir, "HWCar-${release.version}.apk")
        if (target.isFile && target.length() == release.sizeBytes && release.sizeBytes > 0) {
            onProgress(100)
            return target
        }
        var lastError = "下载失败"
        for (base in listOf("") + MIRRORS) {
            val url = base + release.apkUrl
            runCatching {
                streamTo(url, target, onProgress)
                if (release.sizeBytes > 0 && target.length() != release.sizeBytes) {
                    throw IllegalStateException("下载不完整（${target.length()}/${release.sizeBytes} 字节）")
                }
                return target
            }.onFailure {
                lastError = it.message ?: "下载失败"
                target.delete()
            }
        }
        throw IllegalStateException(lastError)
    }

    /** 打开安装界面要用的 File 类型（放缓存目录，避免占用户空间）。 */
    fun cacheDir(context: Context): File = File(context.cacheDir, "update")

    // ------------------------------------------------------------------ 内部

    private fun streamTo(url: String, target: File, onProgress: (Int) -> Unit) {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("服务器返回 $code")
            // 用头字符串自己转：contentLengthLong 要 API 24，本应用最低支持 23。
            val total = conn.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
            var done = 0L
            conn.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n <= 0) break
                        output.write(buffer, 0, n)
                        done += n
                        onProgress(if (total > 0) ((done * 100) / total).toInt() else -1)
                    }
                }
            }
            onProgress(100)
        } finally {
            conn.disconnect()
        }
    }

    private fun parse(body: String, repo: Repo): Release {
        val json = JSONObject(body)
        val tag = json.optString("tag_name")
        val apk = json.optJSONArray("assets")?.let { assets ->
            (0 until assets.length())
                .map { assets.getJSONObject(it) }
                .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) }
        }
        val url = apk?.optString("browser_download_url").orEmpty()
        require(url.isNotEmpty()) { "这个版本没有 APK" }
        return Release(
            tag = tag,
            version = tag.removePrefix("v").removePrefix("V"),
            notes = json.optString("body").trim(),
            apkUrl = url,
            sizeBytes = apk?.optLong("size") ?: 0L,
            pageUrl = json.optString("html_url").ifEmpty { repo.pageUrl },
        )
    }

    private fun fetchText(url: String): String? {
        for (base in listOf("") + MIRRORS) {
            val text = runCatching {
                val conn = (URL(base + url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = TIMEOUT_MS
                    readTimeout = TIMEOUT_MS
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept", "application/vnd.github+json")
                }
                try {
                    if (conn.responseCode !in 200..299) null else conn.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
            if (text != null) return text
        }
        return null
    }

    /**
     * 版本号比较：按点分段比数字，`1.3.14` 比 `1.3.13` 新。段数不同按 0 补（`1.4` 等于 `1.4.0`）。
     * 不是纯数字的老式 tag 退化成字符串比较，避免抛异常。
     */
    fun isNewer(candidate: String, current: String): Boolean {
        val a = segments(candidate) ?: return candidate > current
        val b = segments(current) ?: return candidate > current
        val n = maxOf(a.size, b.size)
        for (i in 0 until n) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun segments(text: String): List<Int>? {
        val parts = text.trim().split('.', '-', '+')
        if (parts.isEmpty()) return null
        return parts.map { part ->
            val digits = part.takeWhile { it.isDigit() }
            if (digits.isEmpty()) return null
            digits.toLongOrNull()?.toInt() ?: return null
        }
    }

    private const val USER_AGENT = "HWCar-UpdateChecker"
}
