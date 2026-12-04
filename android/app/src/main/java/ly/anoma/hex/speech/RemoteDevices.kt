package ly.anoma.hex.speech

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.security.KeyStore
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject

internal data class RemoteDevice(val url: HttpUrl, val name: String, val token: String)

internal fun tailnetAddress(host: String): Boolean {
    val parts = host.split('.')
    if (parts.size != 4) return false
    val bytes = parts.map {
        val value = it.toIntOrNull() ?: return false
        if (it != value.toString()) return false
        value
    }
    return bytes.all { it in 0..255 } && bytes[0] == 100 && bytes[1] in 64..127
}

private fun remoteUrl(value: String): HttpUrl {
    val url = requireNotNull(value.toHttpUrlOrNull())
    require(url.scheme == "http" && tailnetAddress(url.host) && url.port >= 1024 &&
        url.encodedPath == "/" && url.query == null && url.fragment == null &&
        url.username.isEmpty() && url.password.isEmpty())
    return url
}

internal data class RemotePairing(val url: HttpUrl, val code: String) {
    companion object {
        fun parse(text: String): RemotePairing {
            require(text.length <= 2048)
            val data = JSONObject(text)
            require(data.getString("type") == "hex-remote-pair" && data.getInt("version") == 1)
            val code = data.getString("code")
            require(code.length in 16..128 && code.all { it.isLetterOrDigit() || it == '_' || it == '-' })
            return RemotePairing(remoteUrl(data.getString("url")), code)
        }
    }
}

internal class RemoteDevices(context: Context) {
    private val prefs = context.getSharedPreferences("remote-dictation", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(value) { prefs.edit().putBoolean("enabled", value).apply() }

    var phoneOnly: Boolean
        get() = prefs.getBoolean("phone-only", false)
        set(value) { prefs.edit().putBoolean("phone-only", value).apply() }

    val hasDevices get() = prefs.getInt("device-count", 0) > 0

    fun read(): List<RemoteDevice> {
        val saved = prefs.getString("devices", null) ?: return emptyList()
        val bytes = Base64.decode(saved, Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        val devices = JSONArray(cipher.doFinal(bytes, 12, bytes.size - 12).decodeToString())
        return List(devices.length()) { index ->
            val device = devices.getJSONObject(index)
            RemoteDevice(remoteUrl(device.getString("url")), device.getString("name"), device.getString("token"))
        }
    }

    fun write(devices: List<RemoteDevice>) {
        val data = JSONArray(devices.map {
            JSONObject().put("url", it.url.toString()).put("name", it.name).put("token", it.token)
        })
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        check(cipher.iv.size == 12)
        val encoded = Base64.encodeToString(cipher.iv + cipher.doFinal(data.toString().encodeToByteArray()), Base64.NO_WRAP)
        check(prefs.edit().putString("devices", encoded).putInt("device-count", devices.size).commit())
    }

    private fun key(): SecretKey = synchronized(keyLock) {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY, null) as? SecretKey) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply {
                init(KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            }.generateKey()
    }

    companion object {
        private const val KEY = "hex-remote-devices"
        private val keyLock = Any()
    }
}
