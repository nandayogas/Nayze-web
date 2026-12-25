package com.nayze.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import com.nayze.studio.data.Store
import com.nayze.studio.runtime.EmbeddedNodeRuntime
import com.nayze.studio.ui.theme.NayzeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CDP hanya untuk build debug. Build rilis tidak membuka WebView untuk debugging.
        if (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            android.webkit.WebView.setWebContentsDebuggingEnabled(true)
        }
        enableEdgeToEdge()
        Store.load(applicationContext)
        setContent {
            val runtime = remember { EmbeddedNodeRuntime(applicationContext) }
            NayzeTheme {
                NayzeApp(runtime)
            }
        }
    }
}
