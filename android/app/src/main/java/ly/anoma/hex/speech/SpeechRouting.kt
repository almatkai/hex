package ly.anoma.hex.speech

/** The model a dictation runs on: today's ([Standard]), Labs › Faster English dictation's ([English]), or a language's own
 * ([OwnModel]: [Russian], [Kazakh]). */
internal enum class Engine { Standard, English, Russian, Kazakh }

/** Faster English dictation takes English, and only English, decided from the options captured when the dictation
 * started, so changing the language before it finishes doesn't move it. Paste in English (translating Spanish) stays
 * with today's model: the faster one only writes the English it hears. So does Automatic choosing among several
 * languages (Labs › Automatic listens for the language): which one was spoken is known only once today's model heard it.
 * Russian and Kazakh use their own model under the same conditions once it is on the phone ([downloaded]): having
 * downloaded it is the choice, so there is no switch, and without it nothing changes.
 * A model picked by hand ([SpeechOptions.model]) comes before all of that, whatever the language, once it is on the
 * phone; only a translated dictation still needs today's. */
internal fun engineFor(options: SpeechOptions, downloaded: Set<DictationLanguage> = emptySet()): Engine = when {
    options.translate -> Engine.Standard
    options.model != null && OwnModel.of(options.model.engine).let { it == null || it.language in downloaded } -> options.model.engine
    options.candidates.size > 1 -> Engine.Standard
    options.spoken == DictationLanguage.English -> if (options.fastEnglish) Engine.English else Engine.Standard
    options.spoken in downloaded -> OwnModel.of(options.spoken)?.engine ?: Engine.Standard
    else -> Engine.Standard
}

/** Why the faster model couldn't run: no verified file (missing, or failing its SHA-256), Android short of memory for
 * it (before loading it, or its load ran out), or a load that failed otherwise. */
internal enum class Unready { NoFile, LowMemory, LoadFailed }

/** What the faster model, or a language's own, did with a dictation. */
internal sealed interface EnglishResult {
    data class Text(val text: String) : EnglishResult
    data class Unavailable(val why: Unready) : EnglishResult
    /** It ran and failed, or the person discarded the dictation while it ran. */
    data object Failed : EnglishResult
    /** A language's own model ran and heard nothing, though the recording has a voice in it (MicCapture checked). */
    data object Empty : EnglishResult
}

/** The model that wrote a dictation, for Labs › Diagnostics' last dictation: today's, the faster one, or today's after the
 * faster one couldn't run ([Unready] says why) or failed. The Own ones say the same of a language's own model. */
internal enum class RanOn { Standard, Faster, NoFile, LowMemory, LoadFailed, FasterFailed, Own, OwnNotReady, OwnFailed, OwnEmpty }

/** What Labs › Automatic listens for the language chose for a dictation among [candidates] (the keyboard's language first):
 * the one it was written in ([chosen], an index), each candidate's probability among them and the choice's microseconds.
 * [probabilities] is null when there was one candidate, so nothing was chosen. */
internal class LanguageChoice(val candidates: List<DictationLanguage>, val chosen: Int, val probabilities: List<Double>?,
                              val micros: Long = 0) {
    val language get() = candidates[chosen]
}

/** A dictation's text (null when it failed), the model that wrote it and, with Labs › Automatic listens for the language,
 * what it chose. */
internal data class Decoded(val text: String?, val ran: RanOn = RanOn.Standard, val choice: LanguageChoice? = null) {
    /** A shortage of memory sent it to today's model. */
    val lowMemory get() = ran == RanOn.LowMemory
}

/** Runs the faster model, or a language's own, on [pcm] when [engine] says so ([english] is whichever it is). When it
 * can't, it fails or it hears nothing, the same audio goes to today's model, so nothing said is lost; only a dictation the
 * person discarded ([abandoned]) is not tried again. */
internal fun transcribe(engine: Engine, pcm: ShortArray, count: Int, abandoned: () -> Boolean,
                        english: (ShortArray, Int) -> EnglishResult, standard: (ShortArray, Int) -> String?): Decoded {
    if (engine == Engine.Standard) return Decoded(standard(pcm, count))
    if (engine != Engine.English) return when (val result = english(pcm, count)) {
        is EnglishResult.Text -> Decoded(result.text, RanOn.Own)
        is EnglishResult.Unavailable -> Decoded(standard(pcm, count), RanOn.OwnNotReady)
        EnglishResult.Empty -> Decoded(standard(pcm, count), RanOn.OwnEmpty)
        EnglishResult.Failed -> if (abandoned()) Decoded(null, RanOn.Own) else Decoded(standard(pcm, count), RanOn.OwnFailed)
    }
    return when (val result = english(pcm, count)) {
        is EnglishResult.Text -> Decoded(result.text, RanOn.Faster)
        is EnglishResult.Unavailable -> Decoded(standard(pcm, count), when (result.why) {
            Unready.NoFile -> RanOn.NoFile
            Unready.LowMemory -> RanOn.LowMemory
            Unready.LoadFailed -> RanOn.LoadFailed
        })
        EnglishResult.Failed, EnglishResult.Empty -> if (abandoned()) Decoded(null, RanOn.Faster) else Decoded(standard(pcm, count), RanOn.FasterFailed)
    }
}

/** Custom vocabulary for today's model: Whisper's initial prompt, as it has always been. The faster model takes the
 * terms themselves. */
internal fun whisperPrompt(vocabulary: List<String>) = vocabulary.takeIf { it.isNotEmpty() }?.joinToString(", ")

/** A dictation shows one note. The 1-minute stop ([recording]) explains words that are missing, so it wins. */
internal fun dictationNote(recording: String?, engine: String?) = recording ?: engine
