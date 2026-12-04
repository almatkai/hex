package ly.anoma.hex.speech

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import java.io.IOException
import java.net.InetAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSink
import org.json.JSONObject

private val json = "application/json".toMediaType()
private val binary = "application/octet-stream".toMediaType()
private const val CHUNK_SAMPLES = 3200
private const val MAX_RESPONSE = 512L * 1024

private fun client(context: Context, url: HttpUrl): OkHttpClient {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    val network = manager.activeNetwork ?: throw IOException("Connect Tailscale on this phone.")
    val capabilities = manager.getNetworkCapabilities(network)
    val link = manager.getLinkProperties(network)
    val destination = InetAddress.getByName(url.host)
    if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) != true ||
        link == null || link.linkAddresses.none { tailnetAddress(it.address.hostAddress.orEmpty()) } ||
        link.routes.none { it.destination.prefixLength >= 10 && it.matches(destination) }) {
        throw IOException("Connect Tailscale on this phone.")
    }
    // A disconnected VPN must fail the request instead of switching to Wi-Fi or cellular.
    return OkHttpClient.Builder().socketFactory(network.socketFactory).proxy(Proxy.NO_PROXY)
        .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
        .connectTimeout(1500, TimeUnit.MILLISECONDS).readTimeout(3, TimeUnit.SECONDS)
        .writeTimeout(3, TimeUnit.SECONDS).build()
}

private fun request(url: HttpUrl, path: String) = Request.Builder().url(requireNotNull(url.resolve(path)))
private fun JSONObject.body() = toString().toRequestBody(json)

private fun Response.payload(): JSONObject {
    if (!isSuccessful) throw IOException("Hex returned HTTP ${code}.")
    val source = body?.source() ?: throw IOException("Missing response.")
    if (source.request(MAX_RESPONSE + 1)) throw IOException("Response is too large.")
    return JSONObject(source.readUtf8())
}

internal fun pairRemote(context: Context, pairing: RemotePairing, name: String): RemoteDevice {
    val client = client(context, pairing.url)
    try {
        val body = JSONObject().put("code", pairing.code)
            .put("name", android.os.Build.MODEL.take(24).ifBlank { "Android phone" })
        val command = request(pairing.url, "/pair").post(body.body()).build()
        return client.newCall(command).execute().use {
            val token = it.payload().getString("token")
            require(token.length in 16..256 && token.all { char -> char.code in 33..126 })
            RemoteDevice(pairing.url, name.trim().take(50).ifBlank { "Windows PC" }, token)
        }
    } finally {
        client.connectionPool.evictAll()
    }
}

/** Publish the length of the already recorded PCM without copying it or waiting on the network. */
internal class RemoteAudio(val pcm: ShortArray, private val clock: () -> Long = SystemClock::elapsedRealtime) {
    private val lock = java.lang.Object()
    private var size = 0
    private var finished = false
    private var cancelled = false
    private var deadline = Long.MAX_VALUE
    private var cancelNetwork: (() -> Unit)? = null

    fun publish(count: Int, end: Boolean = false) = synchronized(lock) {
        size = count
        finished = end
        if (end) deadline = clock() + 15_000
        lock.notifyAll()
    }

    fun cancel() {
        val stop = synchronized(lock) {
            cancelled = true
            lock.notifyAll()
            cancelNetwork
        }
        stop?.invoke()
    }

    fun onCancel(stop: (() -> Unit)?) {
        val stopNow = synchronized(lock) { cancelNetwork = stop; cancelled }
        if (stopNow) stop?.invoke()
    }

    fun isCancelled() = synchronized(lock) { cancelled }
    fun timeLeft() = synchronized(lock) { deadline - clock() }

    fun next(expected: Int): Pair<Int, Boolean> = synchronized(lock) {
        while (!finished && !cancelled && size < expected) lock.wait()
        if (cancelled) throw IOException("Dictation cancelled.")
        size to finished
    }
}

internal data class RemoteResult(val text: String, val language: String, val device: String)

internal fun transcribeRemotely(context: Context, devices: List<RemoteDevice>, audio: RemoteAudio,
                                requestedLanguage: String?, update: (String) -> Unit): RemoteResult? {
    for (device in devices) {
        if (audio.isCancelled() || audio.timeLeft() <= 0) return null
        try {
            return RemoteStream(context, device).run(audio, requestedLanguage, update)
        } catch (_: IOException) {
            // A new stream starts at sample zero. An ambiguous POST is never replayed in the old stream.
        } catch (_: org.json.JSONException) {
            // A malformed or incompatible host response has the same fallback as an unavailable host.
        }
    }
    return null
}

private class RemoteStream(context: Context, private val device: RemoteDevice) {
    private val client = client(context, device.url)
    private val events = client.newBuilder().readTimeout(22, TimeUnit.SECONDS).build()
    private val finishing = client.newBuilder().readTimeout(11, TimeUnit.SECONDS).build()
    private var streamPath: String? = null
    private var owner: String? = null
    @Volatile private var ended = false

    private fun command(path: String): Request.Builder {
        val request = request(device.url, path).header("Authorization", "Bearer ${device.token}")
        owner?.let { request.header("X-Hex-Stream-Token", it) }
        return request
    }

    fun run(audio: RemoteAudio, requestedLanguage: String?, update: (String) -> Unit): RemoteResult {
        var eventCall: Call? = null
        var finished = false
        audio.onCancel { ended = true; client.dispatcher.cancelAll() }
        try {
            if (audio.isCancelled()) throw IOException("Dictation cancelled.")
            val spec = JSONObject().put("sampleFormat", "s16le").put("sampleRate", 16000)
            val ready = client.newCall(command("/streams").post(spec.body()).build()).execute().use { it.payload() }
            val path = "/streams/${ready.getLong("id")}"
            streamPath = path
            owner = ready.getString("ownerToken")
            val language = ready.getString("language")
            if (requestedLanguage != null && language != "auto" && language != requestedLanguage) {
                throw IOException("This PC is set to a different language.")
            }
            update(device.name)
            eventCall = readEvents(path, update)
            var offset = 0
            while (true) {
                val (available, end) = audio.next(offset + CHUNK_SAMPLES)
                if (ended || audio.isCancelled() || audio.timeLeft() <= 0) throw IOException("Dictation ended.")
                // On failover, send up to one second per request until caught up to the live mic.
                val stop = minOf(available, offset + 16_000)
                if (stop > offset) upload(path, audio, offset, stop)
                offset = stop
                if (end && offset == available) break
            }
            val finish = finishing.newCall(command("$path/finish").post(ByteArray(0).toRequestBody()).build())
            finish.timeout().timeout(audio.timeLeft().coerceIn(1, 7_500), TimeUnit.MILLISECONDS)
            val text = finish.execute().use { it.payload().getString("text") }
            finished = true
            return RemoteResult(text, language, device.name)
        } finally {
            ended = true
            audio.onCancel(null)
            eventCall?.cancel()
            if (!finished) streamPath?.let(::cancel)
            client.connectionPool.evictAll()
        }
    }

    private fun upload(path: String, audio: RemoteAudio, from: Int, to: Int) {
        val data = object : RequestBody() {
            override fun contentType() = binary
            override fun contentLength() = (to - from) * 2L
            override fun writeTo(sink: BufferedSink) {
                for (i in from until to) sink.writeShortLe(audio.pcm[i].toInt())
            }
        }
        client.newCall(command("$path/audio").post(data).build()).execute().use {
            if (it.code != 204) throw IOException("Hex returned HTTP ${it.code}.")
        }
    }

    private fun readEvents(path: String, update: (String) -> Unit): Call =
        events.newCall(command("$path/events").build()).also { call ->
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) = Unit
                override fun onResponse(call: Call, response: Response) {
                    try {
                        response.use {
                            if (!it.isSuccessful) return
                            val body = it.body?.source() ?: return
                            while (!ended && !body.exhausted()) {
                                val line = body.readUtf8LineStrict(MAX_RESPONSE)
                                if (!line.startsWith("data: ")) continue
                                val event = JSONObject(line.substring(6))
                                val text = when (event.optString("type")) {
                                    "partial" -> listOf(event.optString("stable"), event.optString("tentative"))
                                        .joinToString(" ") { word -> word.trim() }.trim()
                                    "segment" -> event.optString("text")
                                    else -> ""
                                }
                                if (text.isNotBlank() && !ended) update("${device.name} · ${text.takeLast(200)}")
                            }
                        }
                    } catch (_: IOException) {
                        // The finish response is authoritative even when the event connection closes.
                    } catch (_: org.json.JSONException) {
                        // Preview is optional.
                    }
                }
            })
        }

    private fun cancel(path: String) {
        val call = client.newCall(command("$path/cancel").post(ByteArray(0).toRequestBody()).build())
        call.timeout().timeout(800, TimeUnit.MILLISECONDS)
        try { call.execute().close() } catch (_: IOException) { /* Lease expires at the host. */ }
    }
}
