package com.nayze.studio.ui.screens

import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.nayze.studio.data.Store
import com.nayze.studio.runtime.NodeRuntime
import com.nayze.studio.ui.components.EmptyState
import com.nayze.studio.ui.components.runtimeReason
import com.nayze.studio.ui.theme.NzSurface

@Composable
fun PreviewScreen(runtime: NodeRuntime) {
    val url = Store.previewUrl

    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            url ?: "Server belum berjalan",
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(NzSurface)
                .padding(10.dp),
        )

        if (url == null) {
            EmptyState(
                "Preview belum tersedia",
                runtimeReason(runtime.status) + " Jalankan project dari tab Editor.",
            )
        } else {
            AndroidView(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = true
                        webViewClient = WebViewClient()
                    }
                },
                update = { view ->
                    if (view.url != url) view.loadUrl(url)
                },
            )
        }
    }
}
