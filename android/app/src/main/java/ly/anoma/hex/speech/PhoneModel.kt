package ly.anoma.hex.speech

import android.content.Context
import android.content.Intent
import ly.anoma.hex.MainActivity

/** The name of the model a dictation on this phone uses. [faster] and [small]: whether Labs › Faster English dictation's
 * download and the standard one are here; without them the standard model, then the bundled tiny one, stand in. */
internal fun phoneModelName(engine: Engine, faster: Boolean, small: Boolean): String = when {
    OwnModel.of(engine) != null -> "TinyASR"
    engine == Engine.English && faster -> "Parakeet 110M"
    small -> "Whisper small"
    else -> "Whisper tiny"
}

/** Hex menu's phone model: the one the next dictation uses in the language it would be in now. */
internal fun phoneModelName(context: Context, prefs: SpeechPreferences): String = phoneModelName(
    engineFor(prefs.options(null), OwnModel.downloaded(context)),
    ModelStore.english.installed(context) != null, ModelStore.small.installed(context) != null)

/** Settings › Dictation, where the phone's models are downloaded and deleted. */
internal fun openDictationSettings(context: Context) = context.startActivity(Intent(context, MainActivity::class.java)
    .putExtra(MainActivity.EXTRA_PAGE, MainActivity.PAGE_DICTATION)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
