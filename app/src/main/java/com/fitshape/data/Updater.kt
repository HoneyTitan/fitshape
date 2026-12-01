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
    private val manifestUrl: String = runCatching {
        context.getString(com.fitshape.R.string.update_manifest_url).trim()
    }.getOrDefault("")

    fun isConfigured(): Boolean = manifestUrl.isNotBlank() && UpdateManifest.isUrlAcceptable(manifestUrl)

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
        val raw = runCatching { httpGetText(manifestUrl) }.getOrElse {
            return@withContext UpdateState.Failed("检查更新失败：${it.message ?: "网络不可用"}")
        }
        val manifest = UpdateManifest.parse(raw)
            ?: return@withContext UpdateState.Failed("更新信息格式不正确")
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
        runCatching {
            val conn = (URL(manifest.apkUrl).openConnection() as HttpURLConnection).apply {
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
        }.getOrElse {
            out.delete()
            return@withContext UpdateState.Failed("下载失败：${it.message ?: "未知错误"}")
        }
        // 校验 sha256（清单给了才校验）
        if (manifest.sha256.isNotBlank()) {
            val actual = sha256Of(out)
            if (!UpdateManifest.shaMatches(manifest.sha256, actual)) {
                out.delete()
                return@withContext UpdateState.Failed("安装包校验失败，已丢弃")
            }
        }
        UpdateState.ReadyToInstall(out, manifest)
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
