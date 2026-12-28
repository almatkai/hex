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
/** How long a PC may take to load the model a dictation asked for before the phone transcribes it itself. */
private const val MODEL_SWITCH_MS = 20_000L
/** How often a dictation tries its PCs again while none is there, and for how long a short one keeps trying. */
private const val RETRY_EVERY_MS = 700L
private const val RETRY_FOR_MS = 3_000L

private fun client(context: Context, url: HttpUrl): OkHttpClient {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    val network = manager.activeNetwork ?: throw RemoteFailure(RemoteProblem.NoTailscale, "Connect Tailscale on this phone.")
    val capabilities = manager.getNetworkCapabilities(network)
    val link = manager.getLinkProperties(network)
    val destination = InetAddress.getByName(url.host)
    if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) != true ||
        link == null || link.linkAddresses.none { tailnetAddress(it.address.hostAddress.orEmpty()) } ||
        link.routes.none { it.destination.prefixLength >= 10 && it.matches(destination) }) {
        throw RemoteFailure(RemoteProblem.NoTailscale, "Connect Tailscale on this phone.")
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
    private val began = clock()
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

    /** Waits before the PCs are tried again, and says whether to: while the recording goes on, and for a short
     * dictation until [RETRY_FOR_MS] after it began, so one spoken right after Tailscale came back still reaches
     * the PC. Past that the phone transcribes it without more waiting. */
    fun waitToRetry(): Boolean = synchronized(lock) {
        fun open() = !cancelled && (!finished || clock() - began < RETRY_FOR_MS)
        // Each recorded chunk wakes this lock: the wait is counted, not taken on trust.
        val until = clock() + RETRY_EVERY_MS
        while (open() && clock() < until) lock.wait(until - clock())
        open()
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

/** What a dictation asks the PC to transcribe with: its language, and the PC model chosen for that language in the
 * Hex menu (null: the PC's own choice for the language). */
internal data class RemoteWanted(val language: String, val model: String?)

/** Why a PC didn't transcribe a dictation, so the note under it can say more than "unavailable". */
internal enum class RemoteProblem {
    /** Tailscale is off on this phone. */
    NoTailscale,
    /** Hex on the PC didn't answer: closed, asleep, or off the tailnet. */
    Unreachable,
    /** The PC no longer knows this phone: its pairing was removed there. */
    Unpaired,
    /** The PC has no installed model for the language, or an older Hex that can't switch to it. */
    NoModel,
    /** It answered and then failed or took too long. */
    Failed,
}

/** A request that failed for a reason worth telling apart. */
private class RemoteFailure(val problem: RemoteProblem, message: String) : IOException(message)

private fun problemOf(error: Exception): RemoteProblem = when {
    error is RemoteFailure -> error.problem
    error is java.net.ConnectException || error is java.net.SocketTimeoutException ||
        error is java.net.NoRouteToHostException || error is java.net.UnknownHostException -> RemoteProblem.Unreachable
    else -> RemoteProblem.Failed
}

/** Tries the paired PCs in order. [failed] gets why the last one tried didn't transcribe, when none did. */
internal fun transcribeRemotely(context: Context, devices: List<RemoteDevice>, audio: RemoteAudio,
                                wanted: RemoteWanted, failed: (RemoteProblem) -> Unit = {},
                                update: (String) -> Unit): RemoteResult? {
    while (true) {
        var again = devices.isNotEmpty()
        for (device in devices) {
            if (audio.isCancelled() || audio.timeLeft() <= 0) return null
            try {
                return RemoteStream(context, device).run(audio, wanted, update)
            } catch (error: IOException) {
                // A new stream starts at sample zero. An ambiguous POST is never replayed in the old stream.
                val problem = problemOf(error)
                failed(problem)
                again = again && (problem == RemoteProblem.NoTailscale || problem == RemoteProblem.Unreachable)
            } catch (_: org.json.JSONException) {
                // A malformed or incompatible host response has the same fallback as an unavailable host.
                failed(RemoteProblem.Failed)
                again = false
            }
        }
        // No PC was there: Tailscale may be coming back, or the PC waking. The recording goes on meanwhile and
        // nothing is lost, so the PCs are tried again until it is over; a stream opened late gets it from the start.
        if (!again || !audio.waitToRetry()) return null
    }
}

/** A model installed on the PC and the languages it transcribes. */
internal data class RemoteModel(val id: String, val name: String, val languages: List<String>)

/** What the Hex menu shows about the preferred PC. */
internal sealed interface RemoteStatus {
    /** Hex on the PC answered. [model] and [language] are what it dictates with now ([loaded]: in memory); [models]
     * are the installed ones a phone may switch to ([switchable]). An older Hex answers with none of these. */
    data class Online(val device: String, val model: String? = null, val language: String? = null,
                      val loaded: Boolean = false, val switchable: Boolean = false,
                      val models: List<RemoteModel> = emptyList()) : RemoteStatus {
        val modelName get() = models.firstOrNull { it.id == model }?.name
    }
    data class Offline(val device: String, val problem: RemoteProblem) : RemoteStatus
}

/** Asks the PC what it dictates with. Blocking: at most a few seconds, never on the main thread. */
internal fun remoteStatus(context: Context, device: RemoteDevice): RemoteStatus {
    val client = try { client(context, device.url) } catch (_: IOException) {
        return RemoteStatus.Offline(device.name, RemoteProblem.NoTailscale)
    }
    fun get(path: String) = client.newCall(request(device.url, path).header("Authorization", "Bearer ${device.token}").build())
    try {
        get("/selection").execute().use { response ->
            if (response.code == 401) return RemoteStatus.Offline(device.name, RemoteProblem.Unpaired)
            if (response.isSuccessful) {
                val data = response.payload()
                val list = data.optJSONArray("models")
                val models = List(list?.length() ?: 0) { index ->
                    val model = list!!.getJSONObject(index)
                    val languages = model.optJSONArray("languages")
                    RemoteModel(model.getString("id"), model.getString("name"),
                        List(languages?.length() ?: 0) { languages!!.getString(it) })
                }
                return RemoteStatus.Online(device.name, data.optString("model").ifEmpty { null },
                    data.optString("language").ifEmpty { null }, data.optBoolean("loaded"),
                    data.optBoolean("switchable"), models)
            }
        }
        // A Hex from before phones could choose the model: it answers, and dictates with whatever it has loaded.
        get("/health").execute().use { response ->
            return when {
                response.code == 401 -> RemoteStatus.Offline(device.name, RemoteProblem.Unpaired)
                response.isSuccessful -> RemoteStatus.Online(device.name)
                else -> RemoteStatus.Offline(device.name, RemoteProblem.Failed)
            }
        }
    } catch (error: IOException) {
        return RemoteStatus.Offline(device.name, problemOf(error))
    } catch (_: org.json.JSONException) {
        return RemoteStatus.Offline(device.name, RemoteProblem.Failed)
    } finally {
        client.connectionPool.evictAll()
    }
}

private class RemoteStream(context: Context, private val device: RemoteDevice) {
    private val client = client(context, device.url)
    private val events = client.newBuilder().readTimeout(22, TimeUnit.SECONDS).build()
    private val finishing = client.newBuilder().readTimeout(11, TimeUnit.SECONDS).build()
    private var streamPath: String? = null
    private var owner: String? = null
    /** The language the PC held when it refused a stream for another. */
    private var held: String? = null
    @Volatile private var ended = false

    private fun command(path: String): Request.Builder {
        val request = request(device.url, path).header("Authorization", "Bearer ${device.token}")
        owner?.let { request.header("X-Hex-Stream-Token", it) }
        return request
    }

    /** Opens a stream for [spec], or null while the PC holds another model or language than the one it names. */
    private fun create(spec: JSONObject): JSONObject? =
        client.newCall(command("/streams").post(spec.body()).build()).execute().use { response ->
            when (response.code) {
                401 -> throw RemoteFailure(RemoteProblem.Unpaired, "This PC no longer knows this phone.")
                409 -> {
                    val refusal = runCatching { JSONObject(response.body?.string().orEmpty()) }.getOrDefault(JSONObject())
                    if (refusal.optString("code") != "model-mismatch") throw IOException("Hex returned ${refusal.optString("code")}.")
                    held = refusal.optString("language")
                    null
                }
                else -> response.payload()
            }
        }

    /** Asks the PC to hold [wanted]'s model and language. It answers at once and loads the model on its own; the
     * stream opens once it holds it. An older Hex has no such route and keeps what it has loaded. */
    private fun select(wanted: RemoteWanted) {
        val url = requireNotNull(device.url.resolve("/selection")).newBuilder().addQueryParameter("language", wanted.language)
        wanted.model?.let { url.addQueryParameter("model", it) }
        val ask = Request.Builder().url(url.build()).header("Authorization", "Bearer ${device.token}")
            .post(ByteArray(0).toRequestBody()).build()
        client.newCall(ask).execute().use { response ->
            if (!response.isSuccessful) throw RemoteFailure(RemoteProblem.NoModel, "This PC has no model for the language.")
        }
    }

    fun run(audio: RemoteAudio, wanted: RemoteWanted, update: (String) -> Unit): RemoteResult {
        var eventCall: Call? = null
        var finished = false
        audio.onCancel { ended = true; client.dispatcher.cancelAll() }
        try {
            if (audio.isCancelled()) throw IOException("Dictation cancelled.")
            val spec = JSONObject().put("sampleFormat", "s16le").put("sampleRate", 16000).put("language", wanted.language)
            wanted.model?.let { spec.put("model", it) }
            var ready = create(spec)
            // A PC whose model detects the language itself needs no switch for one the phone didn't pick a model for.
            if (ready == null && wanted.model == null && held == "auto") {
                spec.remove("language")
                ready = create(spec)
            }
            if (ready == null) {
                spec.put("language", wanted.language)
                // The PC dictates with another model or language: it switches while the phone keeps recording, and
                // the audio recorded meanwhile is sent once the stream opens.
                select(wanted)
                update(device.name)
                val deadline = SystemClock.elapsedRealtime() + MODEL_SWITCH_MS
                while (ready == null) {
                    if (ended || audio.isCancelled() || audio.timeLeft() <= 0) throw IOException("Dictation ended.")
                    if (SystemClock.elapsedRealtime() > deadline) {
                        throw RemoteFailure(RemoteProblem.NoModel, "This PC didn't load the model in time.")
                    }
                    try { Thread.sleep(300) } catch (_: InterruptedException) { throw IOException("Dictation ended.") }
                    ready = create(spec)
                }
            }
            val path = "/streams/${ready.getLong("id")}"
            streamPath = path
            owner = ready.getString("ownerToken")
            val language = ready.getString("language")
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
