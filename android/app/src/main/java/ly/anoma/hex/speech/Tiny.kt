package ly.anoma.hex.speech

import android.content.Context
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** A language with a speech model of its own, downloaded when asked for in Dictation (or from Home while it is the
 * dictation language): TinyASR's, through libhextiny.so. Everything else, and these until their file is there, runs on
 * the standard model. */
internal enum class OwnModel(val language: DictationLanguage, val engine: Engine, val store: ModelStore, val beam: Int) {
    Russian(DictationLanguage.Russian, Engine.Russian, ModelStore.russian, 4),
    /** Greedy: on FLEURS' Kazakh recordings it made fewer errors than a beam of 4, which also left a quiet one empty. */
    Kazakh(DictationLanguage.Kazakh, Engine.Kazakh, ModelStore.kazakh, 1);

    companion object {
        fun of(language: DictationLanguage) = entries.firstOrNull { it.language == language }
        fun of(engine: Engine) = entries.firstOrNull { it.engine == engine }
        /** The languages whose model is on the phone. */
        fun downloaded(context: Context): Set<DictationLanguage> =
            entries.filter { it.store.installed(context) != null }.mapTo(mutableSetOf()) { it.language }
    }
}

/** TinyASR (rust/, cpp/hextiny.cpp), loaded the first time a downloaded model is used. */
internal object Tiny {
    init { System.loadLibrary("hextiny") }
    /** The model and its voice detector, or 0 when either can't be read. */
    external fun load(model: String, vad: String, threads: Int): Long
    external fun free(handle: Long)
    /** The text as UTF-8 (empty: it heard nothing), or null when it failed or [abort] stopped it. [vocabulary] is the
     * person's own words as UTF-8, used by a [beam] above 1. The decode stays on the cores [fastCores] has a bit for
     * (0: any core). */
    external fun decode(handle: Long, language: String, pcm: ShortArray, count: Int, beam: Int, vocabulary: Array<ByteArray>?,
                        fastCores: Long, job: Long): ByteArray?
    external fun abort(job: Long)

    private const val VAD = "silero-vad.onnx"

    /** The voice detector as a file: it ships in the APK, and a copy that differs is replaced. */
    fun vad(app: Context): File? = runCatching {
        val bytes = app.assets.open(VAD).use { it.readBytes() }
        val file = File(app.noBackupFilesDir, VAD)
        if (!file.isFile || !file.readBytes().contentEquals(bytes)) {
            val part = File(app.noBackupFilesDir, "$VAD.part")
            part.writeBytes(bytes)
            Files.move(part.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        }
        file
    }.getOrNull()
}
