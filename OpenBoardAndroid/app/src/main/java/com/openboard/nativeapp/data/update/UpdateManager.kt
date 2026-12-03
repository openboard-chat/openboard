package com.openboard.nativeapp.data.update

import android.app.AlertDialog
import android.app.ProgressDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.Log
import android.view.LayoutInflater
import android.widget.*
import androidx.core.content.FileProvider
import com.google.gson.JsonObject
import com.openboard.nativeapp.data.api.RetrofitClient
import com.openboard.nativeapp.data.local.SessionManager
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

object UpdateManager {

    private const val TAG = "UpdateManager"
    private const val PREF_MIRROR_KEY = "custom_github_mirror"
    private const val DEFAULT_MIRROR = "https://gh-proxy.com/"

    // 候选镜像（2026-12 实测）：
    //   gh-proxy.com      → 206，约 1s 给出首字节，20MB 包 ~200KB/s  ✅
    //   github.com 直连   → 302 到 release-assets，~14KB/s，基本不可用
    //   ghproxy.net       → 206 但要 10s+，实测常 403
    // 已删除：mirror.ghproxy.com / hub.gitmirror.com / kkgithub.com —— 三者实测只剩超时。
    val MIRROR_CANDIDATES = listOf(
        "GhProxy 加速" to "https://gh-proxy.com/",
        "GitHub 官方直连" to "https://github.com/",
        "GhProxy.net" to "https://ghproxy.net/"
    )

    // 已下线的节点：老用户 SharedPreferences 里可能还存着，读到就忽略。
    private val DEAD_MIRRORS = setOf(
        "https://mirror.ghproxy.com/",
        "https://hub.gitmirror.com/",
        "https://kkgithub.com/"
    )

    fun getSelectedMirror(context: Context): String {
        val prefs = context.getSharedPreferences("update_prefs", Context.MODE_PRIVATE)
        val saved = prefs.getString(PREF_MIRROR_KEY, null)
        // 旧版本默认值就是 ghproxy.net（当时还能用，现在 403），
        // 保持原样会让所有老用户卡在这个坏节点上，因此一并迁移。
        if (saved.isNullOrBlank() || saved in DEAD_MIRRORS || saved == "https://ghproxy.net/") {
            return DEFAULT_MIRROR
        }
        return saved
    }

    fun setSelectedMirror(context: Context, mirrorUrl: String) {
        val prefs = context.getSharedPreferences("update_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString(PREF_MIRROR_KEY, mirrorUrl).apply()
    }

    /**
     * Auto speed-test among mirror candidates and pick the fastest one with lowest latency.
     *
     * probeUrl 应该是**真实的 APK 地址**：只有真能取到 200/206 才算这个节点可用。
     * 旧实现探测的是 `{prefix}https://github.com`，而代理对这类路径一律回 404，
     * 再配上 `code < 500` 的判定 → 一个根本下不了包的节点也会被当成"最快"。
     */
    fun testMirrorsSpeed(
        context: Context,
        probeUrl: String = "",
        onResult: (fastestName: String, fastestUrl: String, latencyMs: Long) -> Unit
    ) {
        CoroutineScope(Dispatchers.IO).launch {
            val client = OkHttpClient.Builder()
                .connectTimeout(5, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .build()

            // 并发探测，最坏 8s 出结果；串行跑 3 个节点要 20s+，用户早关弹窗了。
            val results = MIRROR_CANDIDATES.map { (name, prefix) ->
                async {
                    val target = if (probeUrl.isBlank()) "https://github.com" else applyMirror(probeUrl, prefix)
                    val startTime = System.currentTimeMillis()
                    try {
                        val req = Request.Builder()
                            .url(target)
                            .header("Range", "bytes=0-1023")
                            .get()
                            .build()
                        val resp = client.newCall(req).execute()
                        val code = resp.code
                        resp.close()
                        val duration = System.currentTimeMillis() - startTime
                        if (code == 200 || code == 206) {
                            Log.i(TAG, "Mirror $name ok: ${duration}ms")
                            Triple(name, prefix, duration)
                        } else {
                            Log.w(TAG, "Mirror $name unusable: HTTP $code")
                            null
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Mirror $name failed: ${e.message}")
                        null
                    }
                }
            }.awaitAll().filterNotNull()

            val best = results.minByOrNull { it.third }
            val bestName = best?.first ?: "GitHub 官方直连"
            val bestUrl = best?.second ?: "https://github.com/"
            val bestLatency = best?.third ?: 999

            if (best != null) setSelectedMirror(context, bestUrl)
            withContext(Dispatchers.Main) {
                onResult(bestName, bestUrl, bestLatency)
            }
        }
    }

    /**
     * Check update from server API
     */
    fun checkUpdate(context: Context, isAutoCheck: Boolean = false) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val apiService = RetrofitClient.getApiService()
                val response = apiService.checkUpdate().execute()
                if (response.isSuccessful && response.body() != null) {
                    val body = response.body()!!
                    if (body.status == "success") {
                        val latestVersion = body.latest ?: "v10.4.0"
                        // ⚠️ 兜底不要指向某个具体 APK 文件。以前这里写死
                        //    releases/download/v10.0.0/app-debug.apk —— 那个 asset 早已不存在，
                        //    一旦走了兜底就是 404。
                        //    现在退回 Release 页，配合下面「非 .apk 就用浏览器打开」的分支，
                        //    至少用户能自己找到包，不会装到一个 HTML。
                        val rawDownloadUrl = body.downloadUrl
                            ?: "https://github.com/openboard-chat/openboard/releases/latest"
                        // 服务端附带的加速直链（gh-proxy 完整 URL）。老服务端不返回 → null，
                        // 此时回退链退化为「用户自选节点 → 自动测速」。
                        val serverMirrorUrl = body.mirrorUrl
                        val changelog = body.body ?: "v10.4.0：新图标、系统公告修复、首屏流量降 82.6%"
                        
                        // Compare version
                        val currentVersion = getAppVersionName(context)
                        val hasUpdate = compareVersions(latestVersion.replace("v", ""), currentVersion.replace("v", "")) > 0

                        withContext(Dispatchers.Main) {
                            if (hasUpdate) {
                                showUpdateDialog(context, latestVersion, changelog, rawDownloadUrl, serverMirrorUrl)
                            } else if (!isAutoCheck) {
                                Toast.makeText(context, "当前已是最新版本 ($currentVersion)", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                } else if (!isAutoCheck) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "检查更新失败，请稍后重试", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Check update error", e)
                if (!isAutoCheck) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "网络连线异常: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun showUpdateDialog(
        context: Context,
        version: String,
        notes: String,
        rawDownloadUrl: String,
        serverMirrorUrl: String? = null
    ) {
        val builder = AlertDialog.Builder(context)
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 40, 50, 20)
        }

        val tvTitle = TextView(context).apply {
            text = "🚀 发现新版本 $version"
            textSize = 20f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(0xFF1565C0.toInt())
            setPadding(0, 0, 0, 20)
        }

        val tvNotes = TextView(context).apply {
            text = "【更新说明】\n$notes"
            textSize = 14f
            setTextColor(0xFF333333.toInt())
            setPadding(0, 0, 0, 20)
        }

        val tvMirrorLabel = TextView(context).apply {
            text = "🌐 当前镜像节点 (支持自动测速与自定义):"
            textSize = 12f
            setTextColor(0xFF666666.toInt())
        }

        val etMirror = EditText(context).apply {
            setText(getSelectedMirror(context))
            textSize = 13f
        }

        val btnSpeedTest = Button(context).apply {
            text = "⚡ 节点后台自动测速"
            textSize = 12f
            setOnClickListener {
                text = "⏳ 正在测速中..."
                isEnabled = false
                testMirrorsSpeed(context, rawDownloadUrl) { bestName, bestUrl, latency ->
                    etMirror.setText(bestUrl)
                    text = "⚡ 最快: $bestName (${latency}ms)"
                    isEnabled = true
                    Toast.makeText(context, "已自动选择最快节点: $bestName (${latency}ms)", Toast.LENGTH_SHORT).show()
                }
            }
        }

        layout.addView(tvTitle)
        layout.addView(tvNotes)
        layout.addView(tvMirrorLabel)
        layout.addView(etMirror)
        layout.addView(btnSpeedTest)

        builder.setView(layout)
        builder.setPositiveButton("🚀 立即更新下载") { dialog, _ ->
            val selectedMirror = etMirror.text.toString().trim()
            setSelectedMirror(context, selectedMirror)
            val finalUrl = applyMirror(rawDownloadUrl, selectedMirror)
            // 只有指向 .apk 才走下载安装；否则（Release 页 / 其它）交给浏览器，
            // 避免把网页当安装包下载下来再提示"解析失败"。
            if (finalUrl.endsWith(".apk", ignoreCase = true)) {
                // 第四个参数 originUrl 必须是官方原始地址：回退链要靠它重新拼镜像前缀，
                // 若传成已拼好前缀的 finalUrl，applyMirror 会原样返回，测速那一步就废了。
                downloadAndInstallApk(context, finalUrl, serverMirrorUrl, 0, rawDownloadUrl)
            } else {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(finalUrl)))
                } catch (e: Exception) {
                    Toast.makeText(context, "无法打开浏览器，请手动访问 GitHub Releases", Toast.LENGTH_LONG).show()
                }
            }
            dialog.dismiss()
        }
        builder.setNegativeButton("稍后再说") { dialog, _ ->
            dialog.dismiss()
        }

        builder.create().show()
    }

    private fun applyMirror(downloadUrl: String, mirrorPrefix: String): String {
        if (mirrorPrefix.isBlank() || mirrorPrefix == "https://github.com/") return downloadUrl
        val cleanPrefix = if (mirrorPrefix.endsWith("/")) mirrorPrefix else "$mirrorPrefix/"
        return if (downloadUrl.startsWith("https://github.com/")) {
            "${cleanPrefix}$downloadUrl"
        } else {
            downloadUrl
        }
    }

    private fun downloadAndInstallApk(
        context: Context,
        downloadUrl: String,
        serverMirrorUrl: String? = null,
        attempt: Int = 0,
        originUrl: String = downloadUrl
    ) {
        val progressDialog = ProgressDialog(context).apply {
            setTitle("正在下载更新包")
            setMessage(if (attempt == 0) "正在下载新版本 APK，请稍候..." else "正在通过备用通道重试（第 $attempt 次）...")
            setProgressStyle(ProgressDialog.STYLE_HORIZONTAL)
            max = 100
            setCancelable(false)
            show()
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val client = OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(60, TimeUnit.SECONDS)
                    .build()

                val req = Request.Builder().url(downloadUrl).build()
                val resp = client.newCall(req).execute()

                if (!resp.isSuccessful) {
                    val code = resp.code
                    resp.close()
                    withContext(Dispatchers.Main) {
                        progressDialog.dismiss()
                        tryNextSource(context, originUrl, serverMirrorUrl, attempt, "下载失败 (HTTP $code)")
                    }
                    return@launch
                }

                val body = resp.body ?: throw Exception("Empty response body")
                val totalLength = body.contentLength()
                // 文件名不写版本号：以前硬编码 OpenBoard_v10.0.0.apk，
                // 下的是 10.4 的包却叫 10.0.0，用户装完看着像没更新。
                val apkFile = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "OpenBoard-update.apk")
                if (apkFile.exists()) apkFile.delete()

                val input = body.byteStream()
                val output = FileOutputStream(apkFile)
                val buffer = ByteArray(8192)
                var read: Int
                var downloaded: Long = 0

                while (input.read(buffer).also { read = it } != -1) {
                    output.write(buffer, 0, read)
                    downloaded += read
                    if (totalLength > 0) {
                        val progress = ((downloaded * 100) / totalLength).toInt()
                        withContext(Dispatchers.Main) {
                            progressDialog.progress = progress
                        }
                    }
                }

                output.flush()
                output.close()
                input.close()

                withContext(Dispatchers.Main) {
                    progressDialog.dismiss()
                    installApk(context, apkFile)
                }

            } catch (e: Exception) {
                Log.e(TAG, "Download APK failed", e)
                withContext(Dispatchers.Main) {
                    progressDialog.dismiss()
                    tryNextSource(context, originUrl, serverMirrorUrl, attempt, "下载中断: ${e.message}")
                }
            }
        }
    }

    /**
     * 下载失败后的回退顺序，最多 2 次重试，不会无限递归：
     *   ① 服务端下发的加速直链（gh-proxy 完整 URL）—— 最稳，不需要测速
     *   ② 自动测速挑一个还能返回 200/206 的节点
     *   ③ 都不行 → 打开 Release 页面让用户手动下载
     */
    private fun tryNextSource(
        context: Context,
        originUrl: String,
        serverMirrorUrl: String?,
        attempt: Int,
        reason: String
    ) {
        if (attempt == 0 && !serverMirrorUrl.isNullOrBlank() && serverMirrorUrl != originUrl) {
            Toast.makeText(context, "$reason，改用加速通道重试…", Toast.LENGTH_SHORT).show()
            downloadAndInstallApk(context, serverMirrorUrl, null, 1, originUrl)
            return
        }
        if (attempt < 2) {
            Toast.makeText(context, "$reason，正在自动测速切换节点…", Toast.LENGTH_SHORT).show()
            testMirrorsSpeed(context, originUrl) { name, bestUrl, _ ->
                val next = applyMirror(originUrl, bestUrl)
                if (next == originUrl || next == serverMirrorUrl) {
                    Toast.makeText(context, "所有节点均不可用（$reason），请手动访问 Release 页面下载", Toast.LENGTH_LONG).show()
                    openReleasePage(context)
                } else {
                    Log.i(TAG, "Retry #${attempt + 1} via $name -> $next")
                    downloadAndInstallApk(context, next, null, attempt + 1, originUrl)
                }
            }
            return
        }
        Toast.makeText(context, "下载失败（$reason），请手动访问 Release 页面下载", Toast.LENGTH_LONG).show()
        openReleasePage(context)
    }

    private fun openReleasePage(context: Context) {
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/openboard-chat/openboard/releases/latest"))
            )
        } catch (e: Exception) {
            Log.e(TAG, "Cannot open release page", e)
        }
    }

    private fun installApk(context: Context, apkFile: File) {
        if (!apkFile.exists()) return
        val intent = Intent(Intent.ACTION_VIEW)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val apkUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            intent.setDataAndType(apkUri, "application/vnd.android.package-archive")
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else {
            intent.setDataAndType(Uri.fromFile(apkFile), "application/vnd.android.package-archive")
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun getAppVersionName(context: Context): String {
        return try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            info.versionName ?: "10.0.0"
        } catch (e: Exception) {
            "10.0.0"
        }
    }

    private fun compareVersions(v1: String, v2: String): Int {
        val p1 = v1.split(".").mapNotNull { it.toIntOrNull() }
        val p2 = v2.split(".").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(p1.size, p2.size)
        for (i in 0 until maxLen) {
            val num1 = p1.getOrElse(i) { 0 }
            val num2 = p2.getOrElse(i) { 0 }
            if (num1 != num2) {
                return num1.compareTo(num2)
            }
        }
        return 0
    }
}
