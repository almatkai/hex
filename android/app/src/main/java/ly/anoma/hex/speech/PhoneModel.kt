package ly.anoma.hex.speech

import android.content.Context

/** The speech models Dictation › Model on this phone offers, by the name their authors give them. One picked there takes
 * every dictation on this phone, whatever the dictation language; none picked (Automatic) leaves it to [engineFor].
 * [speaks]: the languages it writes, in their own names. */
internal enum class PhoneModel(val title: String, val engine: Engine, val store: ModelStore, val speaks: List<DictationLanguage>) {
    /** Trained on Kazakh and Kyrgyz, it writes Russian and English too, also mixed in one sentence. */
    TinyKazakh("TinyASR KK-KY", Engine.Kazakh, ModelStore.kazakh,
        listOf(DictationLanguage.Kazakh, DictationLanguage.Russian, DictationLanguage.English)),
    TinyRussian("TinyASR EN-RU-UK", Engine.Russian, ModelStore.russian, listOf(DictationLanguage.Russian, DictationLanguage.English)),
    Parakeet("Parakeet 110M", Engine.English, ModelStore.english, listOf(DictationLanguage.English)),
    Whisper("Whisper small", Engine.Standard, ModelStore.small, DictationLanguage.entries);

    companion object {
        fun matching(name: String?) = entries.firstOrNull { it.name == name }
        fun of(engine: Engine) = entries.first { it.engine == engine }
    }
}

/** The name of the model a dictation on this phone uses. [faster] and [small]: whether Labs › Faster English dictation's
 * download and the standard one are here; without them the standard model, then the bundled tiny one, stand in. */
internal fun phoneModelName(engine: Engine, faster: Boolean, small: Boolean): String = when {
    engine != Engine.Standard && (engine != Engine.English || faster) -> PhoneModel.of(engine).title
    small -> PhoneModel.Whisper.title
    else -> "Whisper tiny"
}

/** The model the next dictation uses, in the language it would be in now. */
internal fun phoneModelName(context: Context, prefs: SpeechPreferences): String = phoneModelName(
    engineFor(prefs.options(null), OwnModel.downloaded(context)),
    ModelStore.english.installed(context) != null, ModelStore.small.installed(context) != null)

/** Picks [model] for this phone's dictations (null: Automatic) and downloads it when it isn't here. Until it is, dictation
 * goes on as with Automatic. */
internal fun pickPhoneModel(context: Context, prefs: SpeechPreferences, model: PhoneModel?) {
    prefs.phoneModel = model
    val store = model?.store ?: return
    if (store.installed(context) == null) store.download(context.applicationContext)
}

/** The Hex menus' model page: Automatic (null) and every model, each with what stands beside it: the mark when it is the
 * one picked, else the size of one that isn't here yet, which a tap downloads. */
internal fun phoneModelChoices(context: Context, prefs: SpeechPreferences, chosen: String): List<Pair<PhoneModel?, String>> {
    val picked = prefs.phoneModel
    return (listOf(null) + PhoneModel.entries).map { model ->
        val missing = model != null && model.store.installed(context) == null
        val size = if (missing) "${model!!.store.megabytes} MB" else ""
        model to listOf(size, if (picked == model) chosen else "").filter { it.isNotEmpty() }.joinToString("  ")
    }
}

/** Deletes [model]'s download; it is no longer the one picked. */
internal fun deletePhoneModel(context: Context, prefs: SpeechPreferences, model: PhoneModel) {
    model.store.delete(context)
    if (prefs.phoneModel == model) prefs.phoneModel = null
}

/** The language of a [text] a picked TinyASR or Parakeet wrote, which may not be the dictation language ([spoken]):
 * formatting then follows what was said. The script with more letters decides: Latin is English, the only such language
 * they write; Cyrillic with Kazakh's own letters is Kazakh, other Cyrillic Russian. */
internal fun writtenLanguage(text: String, spoken: DictationLanguage): DictationLanguage {
    val cyrillic = text.count { it in '\u0400'..'\u04FF' }
    val latin = text.count { it in 'a'..'z' || it in 'A'..'Z' || it in '\u00C0'..'\u024F' }
    return when {
        cyrillic == 0 && latin == 0 -> spoken
        latin > cyrillic -> DictationLanguage.English
        text.any { it.lowercaseChar() in "әғқңөұүһі" } -> DictationLanguage.Kazakh
        else -> DictationLanguage.Russian
    }
}