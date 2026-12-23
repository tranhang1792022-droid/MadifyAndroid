package com.madify.browser

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.io.ByteArrayInputStream

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var urlInput: EditText
    private lateinit var progressBar: ProgressBar
    private lateinit var shieldBtn: Button

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121216"))
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(16, 12, 16, 12)
            setBackgroundColor(Color.parseColor("#1E1E24"))
        }

        val backBtn = Button(this).apply {
            text = "◀"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { if (webView.canGoBack()) webView.goBack() }
        }

        urlInput = EditText(this).apply {
            hint = "Search or enter URL..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_GO
            setBackgroundColor(Color.parseColor("#2A2A32"))
            setPadding(24, 16, 24, 16)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnEditorActionListener { _, actionId, event ->
                if (actionId == EditorInfo.IME_ACTION_GO ||
                    (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
                ) {
                    loadUrl(text.toString())
                    true
                } else false
            }
        }

        shieldBtn = Button(this).apply {
            text = "🛡 0"
            setTextColor(Color.parseColor("#FF7A2F"))
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { showSettingsDialog() }
        }

        topBar.addView(backBtn, LinearLayout.LayoutParams(110, LinearLayout.LayoutParams.WRAP_CONTENT))
        topBar.addView(urlInput)
        topBar.addView(shieldBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }

        webView = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val reqUrl = request?.url?.toString() ?: return false
                    if (RustCore.shouldBlockUrl(reqUrl)) {
                        runOnUiThread {
                            updateShieldCount()
                            Toast.makeText(this@MainActivity, "Blocked popup/ad: ${request.url?.host}", Toast.LENGTH_SHORT).show()
                        }
                        return true
                    }
                    return false
                }

                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val reqUrl = request?.url?.toString() ?: return null
                    if (RustCore.shouldBlockUrl(reqUrl)) {
                        runOnUiThread { updateShieldCount() }
                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                    }
                    return super.shouldInterceptRequest(view, request)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (!url.isNullOrEmpty()) {
                        urlInput.setText(url)
                    }
                    updateShieldCount()
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progressBar.progress = newProgress
                    progressBar.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
                }
            }
        }

        root.addView(topBar)
        root.addView(progressBar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 8))
        root.addView(webView)
        setContentView(root)

        loadUrl("https://duckduckgo.com")
    }

    private fun loadUrl(raw: String) {
        val trimmed = raw.trim()
        val target = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://duckduckgo.com/?q=${java.net.URLEncoder.encode(trimmed, "UTF-8")}"
        }
        webView.loadUrl(target)
    }

    private fun updateShieldCount() {
        val count = RustCore.getBlockedCount()
        val enabled = RustCore.isAdblockEnabled()
        shieldBtn.text = if (enabled) "🛡 $count" else "🛡 OFF"
    }

    private fun showSettingsDialog() {
        val dnsNames = arrayOf("System", "Cloudflare", "AdGuard", "Quad9", "Google")
        val adblock = RustCore.isAdblockEnabled()
        val blocked = RustCore.getBlockedCount()
        val ember = RustCore.getEmberMinutes()
        val mem = RustCore.getMemoryLimitMb()
        val dns = dnsNames.getOrElse(RustCore.getDnsProviderIndex()) { "Cloudflare" }

        val msg = TextView(this).apply {
            setPadding(48, 32, 48, 16)
            text = """
                Madify Core (Rust JNI)
                • Adblock: ${if (adblock) "ON" else "OFF"} (Blocked: $blocked)
                • Ember Tab Timer: $ember min
                • Memory Limit: $mem MB
                • DNS Provider: $dns
            """.trimIndent()
        }

        AlertDialog.Builder(this)
            .setTitle("Madify Settings")
            .setView(msg)
            .setPositiveButton(if (adblock) "Disable Adblock" else "Enable Adblock") { _, _ ->
                RustCore.setAdblockEnabled(!adblock)
                updateShieldCount()
                Toast.makeText(this, "Adblock ${if (!adblock) "ON" else "OFF"}", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }
}
