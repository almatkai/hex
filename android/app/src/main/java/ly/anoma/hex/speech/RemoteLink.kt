package ly.anoma.hex.speech

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.Executors
import ly.anoma.hex.BuildConfig

/** Hex Remote's link to the preferred PC, kept current while Hex is in use. It asks the PC whenever Hex is used
 * ([touch]: the keyboard or the floating button appears, a dictation starts, the Hex menu opens) and whenever the
 * phone's network changes, which is how Tailscale going off and coming back shows: the phone finds the PC again by
 * itself, trying a few more times while the tailnet settles. Asking is also what wakes the path to the PC, so the
 * dictation after a reconnect doesn't pay for it. All of it on the main thread, except the request itself. */
internal object RemoteLink {
    /** How long an answer stands before using Hex asks again: shorter while the PC isn't there. */
    private const val FRESH_MS = 10_000L
    private const val FRESH_OFFLINE_MS = 3_000L
    /** The waits before asking again after the PC didn't answer; then the next use of Hex or network change asks. */
    private val RETRY_MS = longArrayOf(1_000, 2_000, 4_000, 8_000)

    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "Hex remote link").apply { isDaemon = true } }
    private val listeners = CopyOnWriteArraySet<() -> Unit>()
    private var watching = false
    /** Counts the checks started: an older one's answer and retries are dropped. */
    private var round = 0
    private var busy = false
    private var at = 0L
    private var changed: Runnable? = null

    /** What the preferred PC last answered; null before the first answer, and with no PC to ask. */
    @Volatile var status: RemoteStatus? = null
        private set
    /** Asking for the first answer. */
    val checking get() = busy && status == null

    /** [listener] runs on the main thread after each answer. */
    fun listen(listener: () -> Unit) { listeners.add(listener) }
    fun forget(listener: () -> Unit) { listeners.remove(listener) }

    /** Hex is being used: asks the PC unless it answered a moment ago. [force]: Check again. */
    fun touch(context: Context, force: Boolean = false) {
        if (!BuildConfig.REMOTE_DICTATION) return
        val app = context.applicationContext
        watch(app)
        val age = SystemClock.elapsedRealtime() - at
        val fresh = at != 0L && age < if (status is RemoteStatus.Online) FRESH_MS else FRESH_OFFLINE_MS
        if (force) status = null
        if (force || !fresh && !busy) check(app)
    }

    /** Asks again at every change of the phone's network, Tailscale's included: its tunnel is a network that comes
     * and goes, and its tailnet address arrives a moment after it. */
    private fun watch(app: Context) {
        if (watching) return
        watching = true
        runCatching {
            app.getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) = networkChanged(app)
                    override fun onLost(network: Network) = networkChanged(app)
                    override fun onLinkPropertiesChanged(network: Network, link: LinkProperties) = networkChanged(app)
                })
        }.onFailure { watching = false }
    }

    private fun networkChanged(app: Context) {
        main.post {
            changed?.let(main::removeCallbacks)
            // Several changes arrive together as a network settles: one check for all of them.
            changed = Runnable { check(app) }.also { main.postDelayed(it, 300) }
        }
    }

    private fun check(app: Context) {
        round++
        busy = true
        ask(app, round, 0)
    }

    private fun ask(app: Context, mine: Int, tries: Int) {
        worker.execute {
            val devices = RemoteDevices(app)
            val device = if (devices.enabled && !devices.phoneOnly) runCatching { devices.read().firstOrNull() }.getOrNull() else null
            val answer = device?.let { remoteStatus(app, it) }
            main.post {
                if (mine != round) return@post
                status = answer
                at = SystemClock.elapsedRealtime()
                // Tailscale off and a removed pairing don't change by waiting; a PC that didn't answer may be a
                // tailnet still coming up.
                val again = answer is RemoteStatus.Offline && tries < RETRY_MS.size &&
                    (answer.problem == RemoteProblem.Unreachable || answer.problem == RemoteProblem.Failed)
                if (again) main.postDelayed({ if (mine == round) ask(app, mine, tries + 1) }, RETRY_MS[tries])
                else busy = false
                listeners.forEach { it() }
            }
        }
    }
}
