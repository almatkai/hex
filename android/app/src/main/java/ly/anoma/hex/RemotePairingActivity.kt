package ly.anoma.hex

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

class RemotePairingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val link = intent.dataString
        if (!BuildConfig.REMOTE_DICTATION || intent.action != Intent.ACTION_VIEW || link == null ||
            !link.startsWith("hex-remote://pair/") || link.length > 2048) {
            finish()
            return
        }
        setContent {
            HexTheme {
                Surface {
                    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
                        Action(stringResource(R.string.back)) { finish() }
                        RemoteSettings(link = link)
                    }
                }
            }
        }
    }
}
