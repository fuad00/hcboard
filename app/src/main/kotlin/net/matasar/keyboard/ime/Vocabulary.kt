package net.matasar.keyboard.ime

import java.io.File
import java.io.InputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
internal data class VoiceTerm(val term: String, val aliases: List<String> = emptyList())

internal object VoiceTerms {
    private const val MAX_BYTES = 512 * 1024
    val developer = """
        GitHub|git hub|гитхаб|гит хаб
        GitHub Actions|git hub actions|гитхаб экшнс
        GitLab|git lab|гитлаб
        Kubernetes|кубернетес|кубернетис
        Docker
        PostgreSQL|postgre sql|постгрескьюэль
        Redis
        ClickHouse|click house|кликхаус
        NVIDIA|энвидиа
        CUDA
        PyTorch|pie torch|пайторч
        TensorFlow|tensor flow|тензорфлоу
        vLLM|v l l m|ви эл эл эм
        llama.cpp|llama dot cpp|лама точка си плюс плюс
        GGUF|g g u f
        Hugging Face|хаггинг фейс
        OpenAI|open ai|опен эй ай
        ChatGPT|chat gpt|чат джипити
        Codex
        Claude Code|клод код|клод кот
        Anthropic|антропик
        MCP|m c p|эм си пи
        API|a p i|эй пи ай
        SDK|s d k|эс ди кей
        SSH|s s h|эс эс эйч
        CI/CD|ci cd|си ай си ди
        DevOps|dev ops|девопс
        Android|андроид
        Kotlin|котлин
        Jetpack Compose|джетпак компоуз
        Rust
        Python|пайтон
        TypeScript|type script|тайпскрипт
        JavaScript|java script|джаваскрипт
        FastAPI|fast api|фаст апи
        Proxmox|проксмокс
        WireGuard|wire guard|вайргард
        Cloudflare|cloud flare|клаудфлер
        WebRTC|web rtc
        OAuth|оаут
        GraphQL|graph ql|графкьюэль
        Gradle|грейдл
        SQLite
        Node.js|node js|ноуд джей эс
        VS Code|ви эс код
        iKeyboard|ай кейборд
    """.trimIndent().lines().map { line ->
        val parts = line.split('|')
        VoiceTerm(parts.first(), parts.drop(1))
    }

    fun validate(entries: List<VoiceTerm>): List<VoiceTerm> {
        require(entries.size <= 200)
        val seen = mutableSetOf<String>()
        for (entry in entries) {
            require(entry.aliases.size <= 8)
            for (name in listOf(entry.term) + entry.aliases) {
                require(name.length in 2..80 && name == name.trim() && name.any { it.isLetterOrDigit() })
                require(name.none { it.isISOControl() } && seen.add(name.lowercase()))
            }
        }
        return entries
    }

    fun encode(entries: List<VoiceTerm>): ByteArray =
        Json.encodeToString(validate(entries)).encodeToByteArray().also { require(it.size <= MAX_BYTES) }

    fun read(input: InputStream): List<VoiceTerm> {
        val data = ByteArray(MAX_BYTES + 1)
        var used = 0
        while (used < data.size) {
            val n = input.read(data, used, data.size - used)
            if (n < 0) break
            used += n
        }
        require(used <= MAX_BYTES)
        return validate(Json.decodeFromString(data.decodeToString(0, used, throwOnInvalidSequence = true)))
    }

    private fun file(root: File) = File(root, "speech-vocabulary.json")
    fun load(root: File) = file(root).let { if (it.exists()) it.inputStream().use(::read) else emptyList() }
    fun save(root: File, entries: List<VoiceTerm>) {
        val tmp = File.createTempFile("terms", ".part", root)
        try {
            tmp.writeBytes(encode(entries))
            check(tmp.renameTo(file(root)))
        } finally {
            tmp.delete()
        }
    }
}

/** User spellings win. Never match inside identifiers, URLs or longer words. */
internal class Vocabulary(custom: List<VoiceTerm>, developer: Boolean) {
    private val protected = setOf("rust", "docker", "redis", "codex", "python", "android")
    private val occupied = custom.flatMap { listOf(it.term) + it.aliases }.map { it.lowercase() }.toSet()
    val entries = custom + if (!developer) emptyList() else VoiceTerms.developer
        .filterNot { it.term.lowercase() in occupied }
        .map { it.copy(aliases = it.aliases.filterNot { a -> a.lowercase() in occupied }) }
    private val replacements = buildMap {
        for (item in this@Vocabulary.entries) {
            if (item in custom || item.term.lowercase() !in protected) put(item.term.lowercase(), item.term)
            item.aliases.forEach { put(it.lowercase(), item.term) }
        }
    }
    private val pattern = if (replacements.isEmpty()) null else Regex(
        """(?<![\p{L}\p{N}_@./\\-])(""" +
            replacements.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) } +
            """)(?![\p{L}\p{N}_@/\\-]|\.[\p{L}\p{N}])""", RegexOption.IGNORE_CASE)
    fun correct(text: String): String = pattern?.replace(text) {
        replacements[it.value.lowercase()] ?: it.value
    } ?: text
}
