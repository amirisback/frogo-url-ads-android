package com.frogobox.urlads

import android.os.Bundle
import android.widget.FrameLayout
import androidx.activity.ComponentActivity

/**
 * Minimal host Activity used only by `:url-ads-sdk` instrumentation E2E tests
 * to launch [com.frogobox.urlads.internal.ui.UrlInterstitialActivity] and host
 * live interactive SDK views on a real window.
 */
class TestHostActivity : ComponentActivity() {

    lateinit var rootContainer: FrameLayout
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        rootContainer = FrameLayout(this)
        setContentView(rootContainer)
    }
}
