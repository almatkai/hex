package ly.anoma.hex

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import ly.anoma.hex.speech.DictationLanguage
import ly.anoma.hex.speech.ModelStore
import ly.anoma.hex.speech.OwnModel

/** The languages with a speech model of their own, the one dictated now first. */
internal fun ownModels(spoken: DictationLanguage) = OwnModel.entries.sortedByDescending { it.language == spoken }

/** Russian's or Kazakh's own speech model: its download, on this tap only, then Delete download. Nothing else turns it
 * on: once it is here, that language uses it. [listening]: Automatic chooses among several languages, and those dictations
 * use the standard model. */
@Composable internal fun OwnModelRow(model: OwnModel, listening: Boolean) {
    val context = LocalContext.current
    val store = model.store
    val state = store.state.collectAsState().value
    val name = model.language.label
    val note = when (state) {
        ModelStore.State.Available -> stringResource(R.string.own_model_available, store.megabytes)
        ModelStore.State.WaitingForWifi -> stringResource(R.string.fast_english_waiting_wifi, store.megabytes)
        is ModelStore.State.Loading -> stringResource(R.string.fast_english_loading, store.megabytes, state.percent)
        is ModelStore.State.Retry -> stringResource(fastEnglishProblem(state.problem))
        ModelStore.State.Ready -> stringResource(if (listening) R.string.own_model_listening else R.string.own_model_ready)
    }
    val label = when (state) {
        ModelStore.State.Available -> R.string.model_download
        ModelStore.State.WaitingForWifi -> R.string.model_use_mobile_data
        is ModelStore.State.Loading -> null
        is ModelStore.State.Retry -> R.string.model_try_again
        ModelStore.State.Ready -> R.string.fast_english_delete
    }
    Entry(stringResource(R.string.own_model, name), note, label?.let { stringResource(it) } ?: "", when (state) {
        ModelStore.State.Available, is ModelStore.State.Retry -> ({ store.download(context) })
        ModelStore.State.WaitingForWifi -> ({ store.useMobileData(context) })
        is ModelStore.State.Loading -> null
        ModelStore.State.Ready -> ({ store.delete(context) })
    }, titleLines = 2, noteLines = Int.MAX_VALUE)
}

/** On Home while the dictation language has a model of its own that isn't here yet: said where dictation starts. */
@Composable internal fun OwnModelCard(spoken: DictationLanguage, listening: Boolean) {
    val model = OwnModel.of(spoken) ?: return
    if (listening || model.store.state.collectAsState().value == ModelStore.State.Ready) return
    Card { OwnModelRow(model, false) }
}
