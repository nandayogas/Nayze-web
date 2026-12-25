package com.nayze.studio.e2e

import android.webkit.WebView
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Menjalankan skenario E2E langsung di WebView Preview lewat evaluateJavascript.
 * Tidak memakai CDP. WebView didaftarkan oleh PreviewScreen.
 */
object E2eRunner {
    @Volatile
    var webView: WebView? = null

    @Volatile
    private var pending: CompletableDeferred<Boolean>? = null

    fun onPageFinished() {
        pending?.complete(true)
    }

    fun onPageError() {
        pending?.complete(false)
    }

    suspend fun run(url: String): List<String> {
        val wv = webView
            ?: return listOf("Preview belum pernah dibuka. Buka tab Preview, tunggu halamannya tampil, lalu coba lagi.")
        val lines = mutableListOf<String>()

        // Langkah 1: buka URL dan tunggu halaman selesai dimuat.
        val loaded = CompletableDeferred<Boolean>()
        pending = loaded
        withContext(Dispatchers.Main) { wv.loadUrl(url) }
        val result = withTimeoutOrNull(15_000) { loaded.await() }
        pending = null
        if (result != true) {
            val reason = if (result == false) "halaman gagal dimuat" else "timeout 15 detik"
            lines += "1. Buka URL: FAIL ($reason)"
            return lines
        }
        lines += "1. Buka URL: PASS"

        // Langkah 2: klik tombol.
        val click = eval(
            wv,
            "(function(){var b=document.querySelector('button.btn');if(!b)return 'missing';b.click();return 'ok';})()",
        )
        when (click) {
            "ok" -> lines += "2. Klik tombol: PASS"
            "missing" -> {
                lines += "2. Klik tombol: FAIL (button.btn tidak ada di halaman)"
                return lines
            }
            else -> {
                lines += "2. Klik tombol: FAIL ($click)"
                return lines
            }
        }
        delay(300)

        // Langkah 3: cek elemen #app h1 terlihat.
        val visible = eval(
            wv,
            "(function(){var e=document.querySelector('#app h1');if(!e)return 'missing';" +
                "var r=e.getBoundingClientRect();return (r.width>0&&r.height>0)?'visible':'hidden';})()",
        )
        lines += when (visible) {
            "visible" -> "3. Assert visible #app h1: PASS"
            "missing" -> "3. Assert visible #app h1: FAIL (elemen tidak ada)"
            "hidden" -> "3. Assert visible #app h1: FAIL (ada tapi tidak terlihat)"
            else -> "3. Assert visible #app h1: FAIL ($visible)"
        }
        return lines
    }

    private suspend fun eval(wv: WebView, js: String): String {
        val res = CompletableDeferred<String>()
        withContext(Dispatchers.Main) {
            wv.evaluateJavascript(js) { res.complete(it ?: "null") }
        }
        val raw = withTimeoutOrNull(5_000) { res.await() } ?: return "timeout"
        return raw.trim('"')
    }
}
