package com.nayze.studio.ui.screens

import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.nayze.studio.data.Store
import com.nayze.studio.e2e.E2eRunner
import com.nayze.studio.runtime.NodeRuntime
import com.nayze.studio.ui.components.EmptyState
import com.nayze.studio.ui.components.runtimeReason
import com.nayze.studio.ui.theme.NzSurface

@Composable
fun PreviewScreen(runtime: NodeRuntime) {
    val url = Store.previewUrl
    var reloadTick by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                url ?: "Server belum berjalan",
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(NzSurface)
                    .padding(10.dp),
            )
            OutlinedButton(
                onClick = { reloadTick++ },
                enabled = url != null,
            ) {
                Text("Muat ulang")
            }
        }

        if (url == null) {
            EmptyState(
                "Preview belum tersedia",
                runtimeReason(runtime.status) + " Jalankan project dari tab Editor.",
            )
        } else {
            // key() membuat ulang WebView saat Muat ulang ditekan.
            key(reloadTick) {
                AndroidView(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    factory = { context ->
                        WebView(context).apply {
                            settings.javaScriptEnabled = true
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                                    E2eRunner.onPageFinished()
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    if (request?.isForMainFrame == true) E2eRunner.onPageError()
                                }
                            }
                            E2eRunner.webView = this
                            loadUrl(url)
                        }
                    },
                    update = { view ->
                        if (view.url != url) view.loadUrl(url)
                    },
                )
            }
        }
    }
}
