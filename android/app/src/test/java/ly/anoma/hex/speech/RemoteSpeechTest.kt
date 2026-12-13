package ly.anoma.hex.speech

import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class RemoteSpeechTest {
    @Test fun restrictedToTailnetIpv4() {
        for (host in listOf("100.64.0.1", "100.127.255.254")) assertTrue(host, tailnetAddress(host))
        for (host in listOf("100.63.0.1", "100.128.0.1", "100.64.0.256", "127.0.0.1", "100.64.example.com",
            "100.64.0.1@172.16.0.1", "::ffff:100.64.0.1")) assertFalse(host, tailnetAddress(host))
    }

    @Test fun failoverCanReadTheWholeRecordingAndTheFinalShortBlock() {
        var now = 100L
        val audio = RemoteAudio(shortArrayOf(1, 2, 3, 0)) { now }
        audio.publish(2)
        assertEquals(2 to false, audio.next(2))
        audio.publish(3, end = true)
        assertEquals(3 to true, audio.next(4))
        assertArrayEquals(shortArrayOf(1, 2, 3, 0), audio.pcm)
        now += 500
        assertEquals(14_500L, audio.timeLeft())
    }

    @Test fun pcsAreTriedAgainOnlyWhileTheDictationRecordsOrJustBegan() {
        var now = 0L
        val audio = RemoteAudio(shortArrayOf(1)) { now }
        audio.publish(1, end = true)
        now = 3_000
        assertFalse(audio.waitToRetry())
        val cancelled = RemoteAudio(shortArrayOf(1)) { 0 }
        cancelled.cancel()
        assertFalse(cancelled.waitToRetry())
    }

    @Test fun cancelledAudioCannotBeReplayed() {
        val audio = RemoteAudio(shortArrayOf(1)) { 0 }
        var closed = false
        audio.onCancel { closed = true }
        audio.cancel()
        assertTrue(closed)
        assertThrows(IOException::class.java) { audio.next(1) }
    }
}
