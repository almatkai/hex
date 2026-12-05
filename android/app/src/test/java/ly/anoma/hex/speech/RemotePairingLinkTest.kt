package ly.anoma.hex.speech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RemotePairingLinkTest {
    private val code = "hex_fixture_pairing_code"

    @Test fun readsTailnetEndpointAndCode() {
        val pairing = RemotePairing.parse("hex-remote://pair/100.64.1.2:47821/$code")
        assertEquals("http://100.64.1.2:47821/", pairing.url.toString())
        assertEquals(code, pairing.code)
    }

    @Test fun rejectsUntrustedEndpointsAndAmbiguousLinks() {
        for (link in listOf(
            "hex-remote://pair/192.168.1.2:47821/$code",
            "hex-remote://pair/100.64.1.2:80/$code",
            "hex-remote://pair/100.64.1.2:47821/$code?extra=1",
            "hex-remote://pair/100.64.1.2:47821/$code/extra",
            "hex-remote://pair/100.64.1.2:47821/%68ex_fixture_pairing_code",
        )) assertThrows(IllegalArgumentException::class.java) { RemotePairing.parse(link) }
    }
}
