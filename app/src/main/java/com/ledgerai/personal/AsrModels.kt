package com.ledgerai.personal

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

internal enum class AsrEngineFamily { QWEN3_ASR, WHISPER_MULTILINGUAL }

internal data class AsrModelArtifact(
    val relativePath: String,
    val size: Long,
    val sha256: String,
    val url: String
)

internal data class AsrModelPack(
    val id: String,
    val tier: String,
    val name: String,
    val family: AsrEngineFamily,
    val license: String,
    val artifacts: List<AsrModelArtifact>
) {
    val totalSize: Long get() = artifacts.sumOf { it.size }
    val sizeMb: Int get() = (totalSize / 1_000_000L).toInt()
    val label: String get() = "$tier · $name"
}

internal object AsrModels {
    private const val QWEN_BASE =
        "https://huggingface.co/csukuangfj2/sherpa-onnx-qwen3-asr-0.6B-int8-2026-03-25/resolve/main"
    private const val WHISPER_BASE =
        "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-small/resolve/main"

    val qwen3Asr = AsrModelPack(
        id = "qwen3_asr_0_6b",
        tier = "Recommended",
        name = "Qwen3-ASR 0.6B INT8",
        family = AsrEngineFamily.QWEN3_ASR,
        license = "Apache-2.0",
        artifacts = listOf(
            AsrModelArtifact("conv_frontend.onnx", 44_148_281L, "d22dc4423e0940e49884e903d2ea2f7e5567c14fc1aed97e4e26d6b8f208ef9e", "$QWEN_BASE/conv_frontend.onnx"),
            AsrModelArtifact("encoder.int8.onnx", 182_491_662L, "60748d3e6744a57c9c91e1b17424a6c2990567e8adceb0783940c03ed98fa9d9", "$QWEN_BASE/encoder.int8.onnx"),
            AsrModelArtifact("decoder.int8.onnx", 755_914_231L, "4f6885be5959ae26af3089d38ee7972c5fafbeeb1cf8d5e76eab6d8b61ca5771", "$QWEN_BASE/decoder.int8.onnx"),
            AsrModelArtifact("tokenizer/vocab.json", 2_776_833L, "ca10d7e9fb3ed18575dd1e277a2579c16d108e32f27439684afa0e10b1440910", "$QWEN_BASE/tokenizer/vocab.json"),
            AsrModelArtifact("tokenizer/merges.txt", 1_671_853L, "8831e4f1a044471340f7c0a83d7bd71306a5b867e95fd870f74d0c5308a904d5", "$QWEN_BASE/tokenizer/merges.txt"),
            AsrModelArtifact("tokenizer/tokenizer_config.json", 12_487L, "4942d005604266809309cabc9f4e9cb89ce855d59b14681fdc0e1cc62ea26c4c", "$QWEN_BASE/tokenizer/tokenizer_config.json")
        )
    )

    val whisperSmall = AsrModelPack(
        id = "whisper_small",
        tier = "Compact",
        name = "Whisper Small INT8",
        family = AsrEngineFamily.WHISPER_MULTILINGUAL,
        license = "MIT",
        artifacts = listOf(
            AsrModelArtifact("small-encoder.int8.onnx", 112_442_483L, "4cbe7b22fa9026b843b60a68640c747de05bafb1a11b57edc0e66c232d9f33a9", "$WHISPER_BASE/small-encoder.int8.onnx"),
            AsrModelArtifact("small-decoder.int8.onnx", 262_226_114L, "acad50b5c782696e91b55914cc5ab4f756f1532f76e22aa6fc615f39fb69a8ee", "$WHISPER_BASE/small-decoder.int8.onnx"),
            AsrModelArtifact("small-tokens.txt", 816_730L, "b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126", "$WHISPER_BASE/small-tokens.txt")
        )
    )

    val all = listOf(qwen3Asr, whisperSmall)

    fun get(id: String?): AsrModelPack = all.firstOrNull { it.id == id } ?: qwen3Asr
}

internal class AsrModelManager(private val context: Context) {
    private val settings = context.getSharedPreferences("settings", 0)
    private val prefs = context.getSharedPreferences("asr_pack", 0)
    private val rootDir = File(context.getExternalFilesDir(null) ?: context.noBackupFilesDir, "asr-models").apply { mkdirs() }
    private val lock = Mutex()
    private var downloadJob: Job? = null

    val selectedPack: AsrModelPack get() = AsrModels.get(settings.getString("asrModel", AsrModels.qwen3Asr.id))

    private val _status = MutableStateFlow(initialStatus())
    val status = _status.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    val progress = _progress.asStateFlow()

    private val _downloading = MutableStateFlow(false)
    val downloading = _downloading.asStateFlow()

    private fun initialStatus(): String =
        if (installed(selectedPack)) "Ready · ${selectedPack.name}" else "Not installed · ${selectedPack.name}"

    fun packDir(pack: AsrModelPack = selectedPack): File = File(rootDir, pack.id)

    fun installed(pack: AsrModelPack = selectedPack): Boolean {
        val dir = packDir(pack)
        val stamp = prefs.getString("verified-${pack.id}", "")
        val expectedStamp = pack.artifacts.joinToString("|") { it.sha256 }
        if (stamp != expectedStamp) return false
        return pack.artifacts.all { art ->
            val f = File(dir, art.relativePath)
            f.isFile && f.length() == art.size
        }
    }

    fun select(pack: AsrModelPack) {
        if (_downloading.value) return
        settings.edit().putString("asrModel", pack.id).apply()
        _status.value = initialStatus()
    }

    fun firstInstalledPack(): AsrModelPack? {
        if (installed(selectedPack)) return selectedPack
        return AsrModels.all.firstOrNull { installed(it) }
    }

    fun refreshStatus() {
        if (!_downloading.value) {
            _status.value = initialStatus()
        }
    }

    fun startDownload(scope: CoroutineScope, wifiOnly: Boolean = true, pack: AsrModelPack = selectedPack) {
        if (_downloading.value || installed(pack)) return
        downloadJob = scope.launch {
            lock.withLock {
                _downloading.value = true
                _progress.value = 0f
                val stagingDir = File(rootDir, ".staging-${pack.id}").apply { mkdirs() }
                try {
                    withContext(Dispatchers.IO) {
                        require(rootDir.usableSpace > pack.totalSize + 150_000_000L) {
                            "Free at least ${pack.sizeMb + 150} MB before downloading ${pack.name}."
                        }
                        if (wifiOnly && !isUnmeteredWifi()) {
                            error("Connect to Wi-Fi or turn off Wi-Fi only to download ${pack.name}.")
                        }
                        var completedBytes = 0L
                        val total = pack.totalSize.coerceAtLeast(1L)
                        for (art in pack.artifacts) {
                            ensureActive()
                            val dest = File(stagingDir, art.relativePath)
                            dest.parentFile?.mkdirs()
                            if (dest.isFile && dest.length() == art.size && sha256(dest) == art.sha256) {
                                completedBytes += art.size
                                _progress.value = (completedBytes.toFloat() / total).coerceIn(0f, 1f)
                                continue
                            }
                            _status.value = "Downloading ${dest.name}…"
                            downloadFile(art, dest) { fileBytes ->
                                _progress.value = ((completedBytes + fileBytes).toFloat() / total).coerceIn(0f, 1f)
                            }
                            _status.value = "Verifying ${dest.name}…"
                            require(dest.length() == art.size) { "Size mismatch for ${art.relativePath}" }
                            require(sha256(dest) == art.sha256) { "Checksum mismatch for ${art.relativePath}" }
                            completedBytes += art.size
                            _progress.value = (completedBytes.toFloat() / total).coerceIn(0f, 1f)
                        }
                        val targetDir = packDir(pack)
                        targetDir.deleteRecursively()
                        check(stagingDir.renameTo(targetDir)) { "Could not activate ${pack.name}" }
                        prefs.edit()
                            .putString("verified-${pack.id}", pack.artifacts.joinToString("|") { it.sha256 })
                            .apply()
                    }
                    _status.value = "Ready · ${pack.name}"
                } catch (c: CancellationException) {
                    _status.value = "Download paused · ${pack.name}"
                    throw c
                } catch (e: Exception) {
                    _status.value = e.message ?: "Download failed · retry"
                } finally {
                    _downloading.value = false
                }
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
    }

    /** Registers a pre-provisioned verified directory on device (used by local import & device QA). */
    suspend fun activateVerifiedDirectory(dir: File, pack: AsrModelPack = selectedPack): Boolean = lock.withLock {
        withContext(Dispatchers.IO) {
            val valid = pack.artifacts.all { art ->
                val f = File(dir, art.relativePath)
                f.isFile && f.length() == art.size && sha256(f) == art.sha256
            }
            if (!valid) return@withContext false
            val target = packDir(pack)
            if (target.canonicalPath != dir.canonicalPath) {
                target.deleteRecursively()
                target.mkdirs()
                pack.artifacts.forEach { art ->
                    val src = File(dir, art.relativePath)
                    val dst = File(target, art.relativePath)
                    dst.parentFile?.mkdirs()
                    src.copyTo(dst, overwrite = true)
                }
            }
            prefs.edit().putString("verified-${pack.id}", pack.artifacts.joinToString("|") { it.sha256 }).apply()
            settings.edit().putString("asrModel", pack.id).apply()
            _status.value = "Ready · ${pack.name}"
            true
        }
    }

    suspend fun remove(pack: AsrModelPack = selectedPack) = lock.withLock {
        cancelDownload()
        withContext(Dispatchers.IO) {
            packDir(pack).deleteRecursively()
            File(rootDir, ".staging-${pack.id}").deleteRecursively()
            prefs.edit().remove("verified-${pack.id}").apply()
        }
        _progress.value = 0f
        _status.value = initialStatus()
    }

    private fun isUnmeteredWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun downloadFile(art: AsrModelArtifact, dest: File, onBytes: (Long) -> Unit) {
        val part = File(dest.parentFile, "${dest.name}.part")
        var existing = if (part.isFile) part.length() else 0L
        val conn = (URL(art.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            if (existing in 1L until art.size) {
                setRequestProperty("Range", "bytes=$existing-")
            } else {
                existing = 0L
            }
        }
        try {
            val code = conn.responseCode
            val resumeOk = code == HttpURLConnection.HTTP_PARTIAL
            if (!resumeOk) existing = 0L
            require(code in 200..299) { "HTTP $code downloading ${dest.name}" }
            conn.inputStream.buffered(65_536).use { input ->
                FileOutputStream(part, resumeOk).buffered(65_536).use { output ->
                    val buf = ByteArray(65_536)
                    var total = existing
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        total += n
                        onBytes(total)
                    }
                }
            }
            if (dest.exists()) dest.delete()
            check(part.renameTo(dest)) { "Could not save ${dest.name}" }
        } finally {
            conn.disconnect()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).buffered(1_048_576).use { input ->
            val buf = ByteArray(1_048_576)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
