package net.matasar.keyboard.ime

import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import net.matasar.keyboard.settings.Settings
import kotlin.test.*

class BilingualSpeechTest {
    @Test fun legacySettingsAndLayoutSnapshot() {
        val old = Json.decodeFromString<Settings>("""{"heightScale":0.9,"liveDictation":false}""")
        assertFalse(old.liveDictation)
        assertTrue(old.developerTerms && old.vocabularyHelp)
        assertEquals(VoiceLanguage.AUTOMATIC, old.voiceLanguage)
        val recording = VoiceRequest(old.voiceLanguage.resolve("ru"), false, true, true)
        assertEquals(VoiceModel.EN, old.voiceLanguage.resolve("en_US"))
        assertEquals(VoiceModel.EN, old.voiceLanguage.resolve("en-GB"))
        assertEquals(VoiceModel.RU, recording.model)
        assertEquals(VoiceModel.EN, VoiceLanguage.ENGLISH.resolve("ru"))
        assertEquals(VoiceModel.RU, VoiceLanguage.RUSSIAN.resolve("en_US"))
    }

    @Test fun modelsHaveSeparateFilesAndPinnedAssets() {
        assertEquals("GigaAM-Dev-Q8_0.gguf", VoiceModel.RU.filename)
        assertNotEquals(VoiceModel.RU.filename, VoiceModel.EN.filename)
        assertEquals(2, VoiceModel.EN.variants.size)
        for (asset in VoiceAsset.entries) {
            assertTrue(asset.sha.matches(Regex("[0-9a-f]{64}")))
            assertTrue(asset.url.endsWith(asset.filename))
            assertFalse(asset.url.contains("/main/"))
        }
    }

    @Test fun invalidModelDoesNotReplaceExistingFile() = runBlocking {
        val root = Files.createTempDirectory("models").toFile()
        try {
            val models = ModelFiles(root)
            VoiceModel.entries.forEach { assertNull(models.verify(it)) }
            val file = VoiceModel.RU.file(root)
            file.writeText("old")
            assertFalse(models.install(VoiceModel.RU, "bad".byteInputStream()))
            assertEquals("old", file.readText())
            assertNull(models.verify(VoiceModel.EN))
            assertNull(models.verify(VoiceModel.RU))
            assertEquals(1, root.listFiles()!!.size)
            // Correct length alone is insufficient. Use a sparse file.
            RandomAccessFile(file, "rw").use { it.setLength(VoiceAsset.RUSSIAN.bytes) }
            assertNull(models.verify(VoiceModel.RU))
        } finally { root.deleteRecursively() }
    }

    @Test fun longNativeRecordingUsesUniqueBlocksAndFlushesEvenOnExactBoundary() {
        val blocks = StreamingBlocks()
        val frame = FloatArray(FRAME)
        var seen = 0
        var boundaries = 0
        fun consume(packet: SpeechWindow) {
            for (sample in packet.audio) {
                if (sample != (++seen).toFloat()) fail("Discontinuity at $seen")
            }
            if (packet.final) boundaries++
        }
        repeat(25 * 124) { index ->
            for (i in frame.indices) frame[i] = (index * FRAME + i + 1).toFloat()
            blocks.add(frame, FRAME)?.let(::consume)
        }
        val end = blocks.finish()!!
        assertEquals(0, end.audio.size)
        consume(end)
        assertNull(blocks.finish())
        assertEquals(AUDIO_RATE * 124, seen)
        assertEquals(3, boundaries)
    }

    @Test fun englishBoundaryPrefersQuietAndKeepsTail() {
        val blocks = StreamingBlocks()
        repeat(300) { blocks.add(FloatArray(FRAME) { 0.3f }, FRAME) }
        repeat(12) { blocks.add(FloatArray(FRAME), FRAME) }
        assertTrue(blocks.add(FloatArray(FRAME), FRAME)!!.final)
        blocks.add(FloatArray(FRAME), 33)
        assertEquals(33, blocks.finish()!!.audio.size)
    }

    @Test fun developerVocabularySupportsMixedSpeech() {
        val terms = Vocabulary(emptyList(), true)
        assertEquals("Запусти GitHub Actions и Claude Code, проверь vLLM.",
            terms.correct("Запусти гитхаб экшнс и клод код, проверь ви эл эл эм."))
        assertEquals("FastAPI, PostgreSQL, CI/CD and TypeScript.",
            terms.correct("fast api, postgre sql, ci cd and type script."))
        assertEquals("GitHub Actions", terms.correct("git hub actions"))
    }

    @Test fun noRewritingInsideAddressesIdentifiersOrOrdinaryWords() {
        val sentence = "github.com me@github.io /github/path github_cli notgithub полкотлина rust docker курорт"
        assertEquals(sentence, Vocabulary(emptyList(), true).correct(sentence))
        assertEquals("github", Vocabulary(emptyList(), false).correct("github"))
    }

    @Test fun customVocabularyOverridesBuiltinsAndCanBeDeleted() {
        val records = listOf(VoiceTerm("myProduct", listOf("my product", "гитхаб")))
        val terms = Vocabulary(records, true)
        assertEquals("myProduct myProduct", terms.correct("My Product гитхаб"))
        val root = Files.createTempDirectory("terms").toFile()
        try {
            VoiceTerms.save(root, records)
            assertEquals(records, VoiceTerms.load(root))
            VoiceTerms.save(root, listOf(VoiceTerm("Other")))
            assertEquals("Other", VoiceTerms.load(root).single().term)
            VoiceTerms.save(root, emptyList())
            assertTrue(VoiceTerms.load(root).isEmpty())
        } finally { root.deleteRecursively() }
    }

    @Test fun jsonRoundTripAndAbuseLimits() {
        val entries = listOf(VoiceTerm("C++", listOf("си плюс плюс", "c plus plus")))
        assertEquals(entries, VoiceTerms.read(VoiceTerms.encode(entries).inputStream()))
        assertEquals("C++", Vocabulary(entries, false).correct("Си плюс плюс"))
        assertFails { VoiceTerms.read("broken".byteInputStream()) }
        assertFails { VoiceTerms.read(ByteArray(530000).inputStream()) }
        assertFails { VoiceTerms.validate(listOf(VoiceTerm("abc", listOf("ABC")))) }
        assertFails { VoiceTerms.validate(listOf(VoiceTerm("x".repeat(81)))) }
        assertFails { VoiceTerms.validate(listOf(VoiceTerm("a\u0000b"))) }
    }
}
