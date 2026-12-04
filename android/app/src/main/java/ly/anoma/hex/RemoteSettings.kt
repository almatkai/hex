package ly.anoma.hex

import android.content.ClipboardManager
import android.content.Context
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.units.dp
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ly.anoma.hex.speech.RemoteDevice
import ly.anoma.hex.speech.RemoteDevices
import ly.anoma.hex.speech.RemotePairing
import ly.anoma.hex.speech.pairRemote

@Composable
internal fun RemoteSettings() {
    val context = LocalContext.current
    val storage = remember(context) { RemoteDevices(context) }
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(storage.enabled) }
    var phoneOnly by remember { mutableStateOf(storage.phoneOnly) }
    var devices by remember { mutableStateOf(emptyList<RemoteDevice>()) }
    var pairing by remember { mutableStateOf<RemotePairing?>(null) }
    var name by remember { mutableStateOf("") }
    var note by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }

    fun work(error: Int = R.string.remote_storage_error, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        note = null
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { note = error }
            finally { busy = false }
        }
    }
    LaunchedEffect(storage) {
        work {
            devices = withContext(Dispatchers.IO) { storage.read() }
            loaded = true
        }
    }
    fun save(list: List<RemoteDevice>) = work {
        withContext(Dispatchers.IO) { storage.write(list) }
        devices = list
    }
    val photo = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) work(R.string.remote_bad_pairing) {
            pairing = withContext(Dispatchers.IO) { RemotePairing.parse(readPairingQr(context, uri)) }
        }
    }
    Card {
        Toggle(stringResource(R.string.remote_title), stringResource(R.string.remote_detail), enabled, enabled = !busy,
            noteLines = Int.MAX_VALUE) {
            storage.enabled = it
            enabled = it
            if (!it) pairing = null
        }
        if (enabled) {
            Rule()
            Toggle(stringResource(R.string.remote_phone_only), stringResource(R.string.remote_phone_detail),
                phoneOnly, noteLines = Int.MAX_VALUE) { storage.phoneOnly = it; phoneOnly = it }
            devices.forEachIndexed { index, device ->
                Rule()
                Entry(device.name, if (index == 0) stringResource(R.string.remote_preferred) else
                    stringResource(R.string.remote_fallback_number, index + 1), value = "")
                if (!busy) Row(Modifier.padding(horizontal = 4.dp)) {
                    if (index > 0) Action(stringResource(R.string.remote_move_up)) {
                        val ordered = devices.toMutableList()
                        ordered.add(index - 1, ordered.removeAt(index))
                        save(ordered)
                    }
                    Action(stringResource(R.string.remote_remove)) { save(devices - device) }
                }
            }
            Rule()
            Entry(stringResource(R.string.remote_pair_title), stringResource(R.string.remote_pair_detail),
                value = "", noteLines = Int.MAX_VALUE)
            if (!busy && loaded && devices.size < 8) {
                Row(Modifier.padding(horizontal = 4.dp)) {
                    Action(stringResource(R.string.remote_paste)) {
                        work(R.string.remote_bad_pairing) {
                            val clip = context.getSystemService(ClipboardManager::class.java).primaryClip
                            pairing = RemotePairing.parse(clip?.getItemAt(0)?.text?.toString().orEmpty())
                        }
                    }
                    Action(stringResource(R.string.remote_qr_image)) { photo.launch("image/*") }
                }
                pairing?.let { pending ->
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        Entry(pending.url.host, value = "")
                        OutlinedTextField(name, { name = it.take(50) }, Modifier.fillMaxWidth(), singleLine = true,
                            label = { Label(stringResource(R.string.remote_device_name)) })
                        Action(stringResource(R.string.remote_connect)) {
                            work(R.string.remote_connect_error) {
                                devices = withContext(Dispatchers.IO) {
                                    val device = pairRemote(context, pending, name)
                                    val updated = devices.filterNot { it.url == device.url } + device
                                    storage.write(updated)
                                    updated
                                }
                                pairing = null
                                name = ""
                            }
                        }
                    }
                }
            }
        }
        if (busy) Entry(stringResource(R.string.remote_working), value = "")
        note?.let { Entry(stringResource(it), value = "", titleLines = Int.MAX_VALUE) }
    }
}

private fun readPairingQr(context: Context, uri: Uri): String {
    val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val sample = (maxOf(info.size.width, info.size.height) + 1599) / 1600
        decoder.setTargetSampleSize(maxOf(1, sample))
    }
    try {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val source = RGBLuminanceSource(width, height, pixels)
        return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text
    } finally { bitmap.recycle() }
}
