package ly.anoma.hex

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ly.anoma.hex.speech.DictationLanguage
import ly.anoma.hex.speech.Engine
import ly.anoma.hex.speech.ModelStore
import ly.anoma.hex.speech.OwnModel
import ly.anoma.hex.speech.PhoneModel
import ly.anoma.hex.speech.SpeechPreferences
import ly.anoma.hex.speech.deletePhoneModel
import ly.anoma.hex.speech.engineFor
import ly.anoma.hex.speech.phoneModelName
import ly.anoma.hex.speech.pickPhoneModel

/** The model the next dictation on this phone uses, once a download, a deletion or a setting changes it. */
@Composable internal fun modelInUse(speech: SpeechPreferences): String {
    PhoneModel.entries.forEach { it.store.state.collectAsState().value }
    return phoneModelName(LocalContext.current, speech)
}

/** What a model writes: its languages in their own names, or that it takes them all. */
@Composable private fun PhoneModel.languages() =
    if (engine == Engine.Standard) stringResource(R.string.phone_model_every_language)
    else speaks.joinToString(stringResource(R.string.language_list_separator)) { it.label }

/** Dictation › Model on this phone: Automatic, then every model. A tap picks one, downloading it first when it isn't
 * here; the mark is the choice, and "In use" is what the next dictation really runs on. Downloads are deleted below. */
@Composable internal fun PhoneModelPage(speech: SpeechPreferences, picked: PhoneModel?) {
    val context = LocalContext.current
    val inUse = modelInUse(speech)
    Card {
        Entry(stringResource(R.string.settings_automatic), if (picked == null) stringResource(R.string.phone_model_automatic, inUse) else null,
            if (picked == null) "✓" else "", { pickPhoneModel(context, speech, null) })
        for (model in PhoneModel.entries) {
            val state = model.store.state.collectAsState().value
            val size = model.store.megabytes
            val status = when (state) {
                ModelStore.State.Ready -> stringResource(if (inUse == model.title) R.string.phone_model_in_use else R.string.phone_model_ready)
                ModelStore.State.Available -> stringResource(R.string.phone_model_size, size)
                ModelStore.State.WaitingForWifi -> stringResource(R.string.fast_english_waiting_wifi, size)
                is ModelStore.State.Loading -> stringResource(R.string.fast_english_loading, size, state.percent)
                is ModelStore.State.Retry -> stringResource(fastEnglishProblem(state.problem))
            }
            Rule()
            Entry(model.title, model.languages() + "\n" + status, if (picked == model) "✓" else "",
                { pickPhoneModel(context, speech, model) }, noteLines = Int.MAX_VALUE)
        }
    }
    Label(stringResource(R.string.phone_model_detail) + " " + stringResource(R.string.phone_model_translate), muted = true, size = 14,
        lines = Int.MAX_VALUE, mod = Modifier.padding(horizontal = 16.dp))
    // The standard model stays: every dictation another can't write falls back to it.
    val here = PhoneModel.entries.filter { it != PhoneModel.Whisper && it.store.state.collectAsState().value != ModelStore.State.Available }
    if (here.isNotEmpty()) Card {
        here.forEachIndexed { i, model ->
            if (i != 0) Rule()
            when (model.store.state.collectAsState().value) {
                ModelStore.State.WaitingForWifi -> Entry(model.title, value = stringResource(R.string.model_use_mobile_data),
                    action = { model.store.useMobileData(context) })
                is ModelStore.State.Retry -> Entry(model.title, value = stringResource(R.string.model_try_again),
                    action = { model.store.download(context) })
                else -> Entry(model.title, value = stringResource(R.string.fast_english_delete),
                    action = { deletePhoneModel(context, speech, model) })
            }
        }
    }
}

/** On Home while the dictation language has a model of its own that isn't here yet and none is picked by hand: its
 * download, on this tap only, said where dictation starts. [listening]: Automatic chooses among several languages, and
 * those dictations use the standard model. */
@Composable internal fun OwnModelCard(spoken: DictationLanguage, listening: Boolean, picked: PhoneModel?) {
    val store = OwnModel.of(spoken)?.store ?: return
    val state = store.state.collectAsState().value
    if (listening || picked != null || state == ModelStore.State.Ready) return
    val context = LocalContext.current
    val note = when (state) {
        ModelStore.State.WaitingForWifi -> stringResource(R.string.fast_english_waiting_wifi, store.megabytes)
        is ModelStore.State.Loading -> stringResource(R.string.fast_english_loading, store.megabytes, state.percent)
        is ModelStore.State.Retry -> stringResource(fastEnglishProblem(state.problem))
        else -> stringResource(R.string.own_model_available, store.megabytes)
    }
    val action = modelAction(state)
    Card {
        Entry(stringResource(R.string.own_model, spoken.label), note, action?.let { stringResource(it) } ?: "", if (action == null) null else ({
            if (state == ModelStore.State.WaitingForWifi) store.useMobileData(context) else store.download(context)
        }), titleLines = 2, noteLines = Int.MAX_VALUE)
    }
}