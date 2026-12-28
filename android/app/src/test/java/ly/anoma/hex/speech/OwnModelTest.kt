package ly.anoma.hex.speech

import java.io.File
import java.security.MessageDigest
import java.util.zip.GZIPOutputStream
import kotlin.io.path.createTempDirectory
import ly.anoma.hex.diagnostics.ownModelsLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Russian's and Kazakh's own models: which dictations use them, what happens when they can't write one, and how their
 * gzipped downloads are unpacked. */
class OwnModelTest {
    private val both = setOf(DictationLanguage.Russian, DictationLanguage.Kazakh)
    private fun options(spoken: DictationLanguage, translate: Boolean = false, fastEnglish: Boolean = false,
                        candidates: List<DictationLanguage> = emptyList(), model: PhoneModel? = null) =
        SpeechOptions(Style.Polished, spoken, false, translate, fastEnglish = fastEnglish, candidates = candidates, model = model)

    @Test fun aDownloadedModelTakesItsLanguageAndOnlyThat() {
        assertEquals(Engine.Russian, engineFor(options(DictationLanguage.Russian), both))
        assertEquals(Engine.Kazakh, engineFor(options(DictationLanguage.Kazakh), both))
        for (other in DictationLanguage.entries - both) assertEquals(Engine.Standard, engineFor(options(other), both))
        assertEquals(Engine.English, engineFor(options(DictationLanguage.English, fastEnglish = true), both))
    }

    @Test fun theHexMenuNamesTheModelThatWillRun() {
        assertEquals("TinyASR EN-RU-UK", phoneModelName(engineFor(options(DictationLanguage.Russian), both), false, true))
        assertEquals("Whisper small", phoneModelName(engineFor(options(DictationLanguage.Russian)), true, true))
        val english = engineFor(options(DictationLanguage.English, fastEnglish = true), both)
        assertEquals("Parakeet 110M", phoneModelName(english, true, true))
        assertEquals("Whisper small", phoneModelName(english, false, true))
        assertEquals("Whisper tiny", phoneModelName(Engine.Standard, false, false))
    }

    @Test fun withoutTheDownloadNothingChanges() {
        for (language in DictationLanguage.entries) assertEquals(Engine.Standard, engineFor(options(language)))
        assertEquals(Engine.Standard, engineFor(options(DictationLanguage.Kazakh), setOf(DictationLanguage.Russian)))
    }

    @Test fun automaticChoosingAmongSeveralLanguagesStaysOnTheStandardModel() {
        val several = listOf(DictationLanguage.Russian, DictationLanguage.Kazakh)
        assertEquals(Engine.Standard, engineFor(options(DictationLanguage.Russian, candidates = several), both))
        // One candidate is no choice.
        assertEquals(Engine.Russian, engineFor(options(DictationLanguage.Russian, candidates = several.take(1)), both))
    }

    private fun run(result: EnglishResult, abandoned: Boolean = false): Pair<Decoded, Boolean> {
        var standard = false
        val decoded = transcribe(Engine.Russian, ShortArray(4), 4, { abandoned }, { _, _ -> result }, { _, _ -> standard = true; "standard" })
        return decoded to standard
    }

    @Test fun itsTextIsUsedAndEveryFailureGoesToTheStandardModel() {
        assertEquals(Decoded("привет", RanOn.Own) to false, run(EnglishResult.Text("привет")))
        assertEquals(Decoded("standard", RanOn.OwnNotReady) to true, run(EnglishResult.Unavailable(Unready.LoadFailed)))
        assertEquals(Decoded("standard", RanOn.OwnFailed) to true, run(EnglishResult.Failed))
        assertEquals(Decoded("standard", RanOn.OwnEmpty) to true, run(EnglishResult.Empty))
    }

    @Test fun aDiscardedDictationIsNotTriedAgain() {
        val (decoded, standard) = run(EnglishResult.Failed, abandoned = true)
        assertNull(decoded.text)
        assertFalse(standard)
    }

    @Test fun aGzippedDownloadIsUnpackedOnlyWhenItsContentsMatch() {
        val dir = createTempDirectory().toFile()
        val bytes = ByteArray(300_000) { (it * 31 % 251).toByte() }
        val archive = File(dir, "model.part").also { file -> GZIPOutputStream(file.outputStream()).use { it.write(bytes) } }
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val out = File(dir, "model.unpacking")
        fun unpack(size: Long, sha: String) = ModelStore.unpack(archive, out, ModelStore.Contents(size, sha))
        assertTrue(unpack(300_000, hash))
        assertTrue(out.readBytes().contentEquals(bytes))
        assertFalse("other contents", unpack(300_000, "0".repeat(64)))
        assertFalse("shorter than pinned", unpack(300_001, hash))
        // An archive that would fill the phone stops at the pinned size.
        assertFalse("longer than pinned", unpack(1_000, hash))
        assertTrue(out.length() <= 1_000)
        // Delete download while it unpacks: the next write stops it.
        assertThrows(ModelStore.Deleted::class.java) {
            ModelStore.unpack(archive, out, ModelStore.Contents(300_000, hash)) { throw ModelStore.Deleted() }
        }
    }

    @Test fun theInstalledFileIsTheUnpackedOne() {
        val dir = createTempDirectory().toFile()
        for (model in OwnModel.entries) {
            assertTrue(model.store.fileName.endsWith(".tzf"))
            // The archive's size is not the model's.
            File(dir, model.store.fileName).writeBytes(ByteArray(8))
            assertNull(model.store.installedIn(dir))
            assertTrue(model.store.wifiFirst)
        }
        assertEquals(listOf(33, 38), OwnModel.entries.map { it.store.megabytes })
    }

    @Test fun aPickedModelTakesEveryLanguage() {
        val several = listOf(DictationLanguage.English, DictationLanguage.Kazakh)
        for (model in PhoneModel.entries) for (spoken in DictationLanguage.entries) {
            assertEquals(model.engine, engineFor(options(spoken, fastEnglish = true, model = model), both))
            assertEquals(model.engine, engineFor(options(spoken, candidates = several, model = model), both))
            // Only today's model translates.
            assertEquals(Engine.Standard, engineFor(options(spoken, translate = true, model = model), both))
        }
    }

    @Test fun aPickedModelNotHereYetLeavesDictationAsAutomaticDoes() {
        val picked = PhoneModel.TinyKazakh
        assertEquals(Engine.Standard, engineFor(options(DictationLanguage.English, model = picked)))
        assertEquals(Engine.Russian, engineFor(options(DictationLanguage.Russian, model = picked), setOf(DictationLanguage.Russian)))
    }

    @Test fun everyModelHasItsOwnNameAndIsFoundByWhatIsSaved() {
        for (model in PhoneModel.entries) {
            assertEquals(model, PhoneModel.matching(model.name))
            assertEquals(model, PhoneModel.of(model.engine))
            assertEquals(model.title, phoneModelName(model.engine, true, true))
        }
        assertNull(PhoneModel.matching(null))
        assertNull(PhoneModel.matching("gone"))
    }

    /** What each language's request returns; and which were asked for. */
    private fun write(model: OwnModel, picked: Boolean, vararg heard: Pair<DictationLanguage, String?>): Pair<String?, List<DictationLanguage>> {
        val asked = mutableListOf<DictationLanguage>()
        return model.write(picked) { asked += it; heard.toMap()[it] } to asked
    }

    @Test fun thePickedRussianModelIsAskedForEnglishOnlyWhenRussianIsNotWhatWasSaid() {
        val ru = DictationLanguage.Russian
        val en = DictationLanguage.English
        assertEquals("Привет, Hex" to listOf(ru), write(OwnModel.Russian, true, ru to "Привет, Hex", en to "Garbage"))
        assertEquals("Hello there" to listOf(ru, en), write(OwnModel.Russian, true, ru to "", en to "Hello there"))
        assertEquals("Hello there" to listOf(ru, en), write(OwnModel.Russian, true, ru to "Hello", en to "Hello there"))
        assertEquals("Hello" to listOf(ru, en), write(OwnModel.Russian, true, ru to "Hello", en to ""))
        assertEquals(null to listOf(ru), write(OwnModel.Russian, true, ru to null))
        // By language, as before: Russian only.
        assertEquals("" to listOf(ru), write(OwnModel.Russian, false, ru to "", en to "Hello"))
        // The Kazakh model writes all of its languages asked for Kazakh.
        val kk = DictationLanguage.Kazakh
        assertEquals("Hello" to listOf(kk), write(OwnModel.Kazakh, true, kk to "Hello"))
    }

    @Test fun aPickedModelsTextIsFormattedInTheLanguageItIsIn() {
        val spoken = DictationLanguage.French
        assertEquals(DictationLanguage.English, writtenLanguage("Send it to Алия tomorrow", spoken))
        assertEquals(DictationLanguage.Russian, writtenLanguage("Отправь это в Slack завтра", spoken))
        assertEquals(DictationLanguage.Kazakh, writtenLanguage("Бүгін ауа райы жақсы", spoken))
        assertEquals(spoken, writtenLanguage("12:30", spoken))
    }

    @Test fun theReportSaysWhatIsUsed() {
        assertEquals("Language models: Russian downloaded, Kazakh not downloaded; the dictation language now uses Russian's own",
            ownModelsLine(setOf(DictationLanguage.Russian), Engine.Russian))
        assertEquals("Language models: Russian not downloaded, Kazakh not downloaded; the dictation language now uses no language's own",
            ownModelsLine(emptySet(), Engine.Standard))
    }
}
