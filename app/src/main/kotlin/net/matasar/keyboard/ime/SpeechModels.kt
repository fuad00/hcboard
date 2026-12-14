package net.matasar.keyboard.ime

import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.Serializable

@Serializable
enum class VoiceLanguage { AUTOMATIC, RUSSIAN, ENGLISH;
    fun resolve(layout: String): VoiceModel = when (this) {
        RUSSIAN -> VoiceModel.RU
        ENGLISH -> VoiceModel.EN
        AUTOMATIC -> if (layout.substringBefore('_').substringBefore('-').equals("en", true))
            VoiceModel.EN else VoiceModel.RU
    }
}

enum class VoiceModel(val label: String, val filename: String) {
    RU("RU · GigaAM-Dev", "GigaAM-Dev-Q8_0.gguf"),
    EN("EN · Parakeet", "parakeet-unified-en-0.6b.gguf");

    val variants get() = VoiceAsset.entries.filter { it.model == this }
    fun file(root: File) = File(root, filename)
}

enum class VoiceAsset(
    val model: VoiceModel, val quant: String, val bytes: Long, val sha: String,
) {
    RUSSIAN(VoiceModel.RU, "Q8_0", 255076352L,
        "058bf20a7e3ad2184b25178aa4ec00fcaf6f7622d4563641521d0e98f6b7448b"),
    FAST(VoiceModel.EN, "Q8_0", 731357568L,
        "4b50b6dd862bf6e346929aaf4f5eaacec003bfa3f56462d6c874b41ef2f38795"),
    COMPACT(VoiceModel.EN, "Q5_K_M", 540795264L,
        "f9def6f9b4e83ab7d006df3e1b676dfa1f973a3b6da232a9c99fcaa66bcd2836");

    val filename get() = if (model == VoiceModel.RU) model.filename else "parakeet-unified-en-0.6b-$quant.gguf"
    val url get() = "https://huggingface.co/" + (if (model == VoiceModel.RU)
        "alesha-pro/GigaAM-Dev-GGUF/resolve/102584fc3d286fb9bbfdffdec223141fe8000a2f/"
        else "handy-computer/parakeet-unified-en-0.6b-gguf/resolve/843b1b175ace04f5a89d379c79e2518c0d065b25/") + filename
}

/** Only imported files are writable. Cache successful checks for unchanged private files. */
internal class ModelFiles(private val root: File) {
    private data class Stamp(val size: Long, val modified: Long)
    private fun File.stamp() = Stamp(length(), lastModified())
    private val checked = java.util.concurrent.ConcurrentHashMap<VoiceModel, Stamp>()

    suspend fun verify(model: VoiceModel): VoiceAsset? {
        val file = model.file(root)
        val stamp = file.stamp()
        val asset = model.variants.find { it.bytes == stamp.size } ?: return null
        if (checked[model] != stamp) {
            val hash = file.inputStream().use { digest(it, null, stamp.size) }
            if (hash != asset.sha || file.stamp() != stamp) return null
            checked[model] = stamp
        }
        return asset
    }

    suspend fun install(model: VoiceModel, input: InputStream): Boolean {
        val tmp = File.createTempFile("speech-", ".part", root)
        try {
            val hash = digest(input, tmp, model.variants.maxOf { it.bytes })
            val asset = model.variants.find { it.sha == hash && it.bytes == tmp.length() } ?: return false
            currentCoroutineContext().ensureActive()
            checked.remove(asset.model)
            return tmp.renameTo(model.file(root))
        } finally {
            tmp.delete()
        }
    }

    private suspend fun digest(input: InputStream, output: File?, max: Long): String? {
        val sha = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(65536)
        var total = 0L
        output?.outputStream().use { out ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                if (total > max) return null
                sha.update(buffer, 0, n)
                out?.write(buffer, 0, n)
            }
        }
        return sha.digest().joinToString("") { "%02x".format(it) }
    }
}
