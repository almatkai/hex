package ly.anoma.hex.floating

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager
import android.widget.FrameLayout

/** Keeps microphone capture foreground while the separate, touchable Hex controls are visible. */
class FloatingMicActivity : Activity() {
    private val session by lazy { intent.getIntExtra("session", -1) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // An invisible window may pass touches to another app on Android 12+.
        window.attributes = window.attributes.apply { alpha = 0f }
        setContentView(FrameLayout(this))
    }

    override fun onResume() {
        super.onResume()
        window.decorView.post {
            if (!isFinishing) FloatingDictationService.current?.microphoneVisible(this, session) ?: finish()
        }
    }

    override fun onStop() {
        FloatingDictationService.current?.microphoneClosed(this, session)
        super.onStop()
    }
}
