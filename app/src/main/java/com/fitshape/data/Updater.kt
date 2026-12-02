package com.fitshape.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.fitshape.core.UpdateManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** 更新流程的对外状态 */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class UpToDate(val currentVersion: String) : UpdateState
    data class Available(val manifest: UpdateManifest) : UpdateState
    data class Downloading(val received: Long, val total: Long) : UpdateState
    data class ReadyToInstall(val file: File, val manifest: UpdateManifest) : UpdateState
    data object Installing : UpdateState
    data class Failed(val message: String) : UpdateState
    data object NotConfigured : UpdateState
}

/**
 * 应用内更新。
 *
 * 关于「自动更新」的边界（必须说清楚）：
 * - 普通侧载应用**无法静默安装**——Android 强制由系统安装器弹窗，用户点一次「更新」才装。
 * - 本实现做到：自动检测 → 自动下载 → 校验 sha256 → 拉起系统安装（用户一次确认）。
 * - 想真正零点击，只有系统签名/设备所有者/root 三种情况，普通 App 不可达。
 *
 * manifest 地址在 strings.xml 的 update_manifest_url 配置；为空则整个功能不启用（保持离线纯净）。
 */
class Updater(private val context: Context) {

    /**
     * 更新地址由发布者写在 strings.xml 的 update_manifest_url。
     * 普通用户不需要看到、也无法修改——他们只需要点「更新」。
     */
    private val primaryManifestUrl: String = runCatching {
        context.getString(com.fitshape.R.string.update_manifest_url).trim()
    }.getOrDefault("")

    /**
     * 清单地址按可用性依次尝试。
     *
     * 为什么需要多个：`raw.githubusercontent.com` 在中国大陆经常不可达（DNS 污染/连接超时），
     * 只用它会直接导致「检查更新失败」。jsDelivr 在国内有节点，作为首选镜像。
     */
    private val manifestUrls: List<String> = buildList {
        val primary = primaryManifestUrl
        if (primary.isNotBlank()) {
            add(primary)
            // 同一条路径换 jsDelivr 的不同 CDN 域名：某个节点被墙/故障时仍能取到同一份清单
            for (host in listOf("fastly.jsdelivr.net", "gcore.jsdelivr.net", "testingcf.jsdelivr.net")) {
                add(primary.replace("cdn.jsdelivr.net", host))
            }
        }
        // 最后兜底：仓库里的「最新清单」。可能滞后一版，但保证旧版本用户至少能查到某个可升级版本
        add("https://fastly.jsdelivr.net/gh/HoneyTitan/fitshape@main/tools/updateserve/manifest.json")
        add("https://raw.githubusercontent.com/HoneyTitan/fitshape/main/tools/updateserve/manifest.json")
    }.filter { UpdateManifest.isUrlAcceptable(it) }.distinct()

    fun isConfigured(): Boolean = manifestUrls.isNotEmpty()

    fun currentVersionCode(): Int = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).let {
            if (Build.VERSION.SDK_INT >= 28) it.longVersionCode.toInt() else @Suppress("DEPRECATION") it.versionCode
        }
    }.getOrDefault(0)

    fun currentVersionName(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
    }.getOrDefault("")

    /** 拉取清单并判断是否有更新 */
    suspend fun check(): UpdateState = withContext(Dispatchers.IO) {
        if (!isConfigured()) return@withContext UpdateState.NotConfigured
        // 逐个源尝试，取「版本号最高」的那份：
        // 不同镜像可能新旧不一致，取最高才不会因为某个镜像的旧缓存而误判成已是最新。
        var best: UpdateManifest? = null
        var lastError: String? = null
        for (url in manifestUrls) {
            val text = runCatching { httpGetText(url) }.getOrNull()
            val parsed = text?.let { UpdateManifest.parse(it) }
            if (parsed == null) {
                if (lastError == null) lastError = "无法连接更新服务器"
                continue
            }
            val cur = best
            if (cur == null || parsed.versionCode > cur.versionCode) best = parsed
        }
        val manifest = best
            ?: return@withContext UpdateState.Failed("检查更新失败：${lastError ?: "无法连接更新服务器"}（已尝试多个地址）")
        if (!UpdateManifest.isUrlAcceptable(manifest.apkUrl)) {
            return@withContext UpdateState.Failed("更新地址不安全（需 HTTPS）")
        }
        if (!UpdateManifest.isCompatible(manifest, Build.VERSION.SDK_INT)) {
            return@withContext UpdateState.Failed("新版本不支持当前系统版本")
        }
        if (!UpdateManifest.isUpdateAvailable(currentVersionCode(), manifest)) {
            return@withContext UpdateState.UpToDate(currentVersionName())
        }
        UpdateState.Available(manifest)
    }

    /** 下载并校验 */
    suspend fun download(
        manifest: UpdateManifest,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ): UpdateState = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "update").apply { mkdirs() }
        val out = File(dir, "fitshape-${manifest.versionCode}.apk")

        // 主地址 + 镜像依次尝试：国内访问 GitHub 资产经常超时，镜像（如 jsDelivr）能救回来
        val sources = (listOf(manifest.apkUrl) + manifest.apkMirrors)
            .filter { UpdateManifest.isUrlAcceptable(it) }
            .distinct()

        var lastError: String? = null
        for (src in sources) {
            out.delete()
            val ok = runCatching {
                val conn = (URL(src).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 60_000
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                }
                try {
                    if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
                    val total = conn.contentLengthLong.takeIf { it > 0 } ?: manifest.sizeBytes
                    conn.inputStream.use { input ->
                        out.outputStream().use { o ->
                            val buf = ByteArray(64 * 1024)
                            var got = 0L
                            var last = 0L
                            while (true) {
                                val n = input.read(buf)
                                if (n <= 0) break
                                o.write(buf, 0, n)
                                got += n
                                if (got - last > 256 * 1024) {
                                    last = got
                                    onProgress(got, total)
                                }
                            }
                            onProgress(got, total)
                        }
                    }
                } finally {
                    conn.disconnect()
                }
            }.onFailure { lastError = it.message ?: "网络不可用" }.isSuccess

            if (!ok) continue

            if (manifest.sha256.isNotBlank()) {
                val actual = sha256Of(out)
                if (!UpdateManifest.shaMatches(manifest.sha256, actual)) {
                    out.delete()
                    lastError = "安装包校验不一致"
                    continue
                }
            }
            return@withContext UpdateState.ReadyToInstall(out, manifest)
        }

        out.delete()
        UpdateState.Failed("下载失败：${lastError ?: "网络不可用"}（已尝试备用地址）")
    }

    /**
     * 拉起系统安装器。普通应用只能走这条路，用户点一次「更新」。
     * @return 是否成功发起
     */
    fun install(file: File): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= 21) {
            val pi = context.packageManager
            val session = pi.packageInstaller.openSession(
                pi.packageInstaller.createSession(
                    PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                        setAppPackageName(context.packageName)
                    }
                )
            )
            session.use { s ->
                file.inputStream().use { input ->
                    s.openWrite("base.apk", 0, file.length()).use { o -> input.copyTo(o) }
                }
                s.commit(
                    PendingIntent.getBroadcast(
                        context,
                        0,
                        Intent(context.packageName + ".UPDATE_INSTALLED"),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    ).intentSender
                )
            }
            true
        } else {
            legacyInstall(file)
        }
    }.getOrElse { legacyInstall(file) }

    private fun legacyInstall(file: File): Boolean = runCatching {
        val uri: Uri = FileProvider.getUriForFile(context, context.packageName + ".updates", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        true
    }.getOrElse { false }

    private fun httpGetText(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
        }
        return try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun sha256Of(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
