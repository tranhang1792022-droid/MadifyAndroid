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
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.io.ByteArrayInputStream

class MainActivity : AppCompatActivity() {

    private data class BrowserTab(
        val id: Int,
        var title: String,
        var url: String,
        val webView: WebView
    )

    private val tabs = mutableListOf<BrowserTab>()
    private var activeTabIndex = 0
    private var nextTabId = 1
    private var themeIndex = 0

    private val themeNames = arrayOf("Volcano Dark", "Soft Light", "Ocean Blue", "Neon Purple", "Forest Green")
    private val themeBarColors = arrayOf("#1E1E24", "#E8E8EE", "#0F2537", "#1D1128", "#10281B")
    private val themeAccentColors = arrayOf("#FF7A2F", "#E02A55", "#00A8E8", "#B5179E", "#2EC4B6")
    private val themeBgColors = arrayOf("#121216", "#F7F7FA", "#091824", "#12091A", "#091A11")

    private lateinit var rootLayout: LinearLayout
    private lateinit var topBarLayout: LinearLayout
    private lateinit var bottomBarLayout: LinearLayout
    private lateinit var webContainer: FrameLayout
    private lateinit var tabSwitcherOverlay: LinearLayout
    private lateinit var tabSearchInput: EditText
    private lateinit var tabGrid: GridLayout
    private lateinit var tabCountBtn: Button
    private lateinit var urlInput: EditText
    private lateinit var progressBar: ProgressBar
    private lateinit var shieldBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#121216"))
        }

        // Top navigation bar
        topBarLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(12, 10, 12, 10)
            setBackgroundColor(Color.parseColor("#1E1E24"))
        }

        val reloadBtn = iconButton("↻") {
            currentWebView()?.reload()
        }

        urlInput = EditText(this).apply {
            hint = "Search Google or enter URL..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_GO
            setBackgroundColor(Color.parseColor("#2A2A32"))
            setPadding(20, 14, 20, 14)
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

        val searchBtn = iconButton("🔍") {
            loadUrl(urlInput.text.toString())
        }

        val addTabBtn = iconButton("＋") {
            createNewTab("https://www.google.com")
        }

        topBarLayout.addView(urlInput)
        topBarLayout.addView(searchBtn, LinearLayout.LayoutParams(80, LinearLayout.LayoutParams.WRAP_CONTENT))
        topBarLayout.addView(reloadBtn, LinearLayout.LayoutParams(80, LinearLayout.LayoutParams.WRAP_CONTENT))
        topBarLayout.addView(addTabBtn, LinearLayout.LayoutParams(80, LinearLayout.LayoutParams.WRAP_CONTENT))

        // Bottom navigation bar (<, >, Home, [N], Menu)
        bottomBarLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8, 8, 8, 8)
            setBackgroundColor(Color.parseColor("#1E1E24"))
        }

        val backBtn = iconButton("‹") {
            currentWebView()?.let { if (it.canGoBack()) it.goBack() }
        }.apply { textSize = 22f }

        val forwardBtn = iconButton("›") {
            currentWebView()?.let { if (it.canGoForward()) it.goForward() }
        }.apply { textSize = 22f }

        val homeBtn = iconButton("⌂") {
            loadUrl("https://www.google.com")
        }.apply { textSize = 22f }

        tabCountBtn = Button(this).apply {
            text = "[1]"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { toggleTabSwitcher() }
        }

        shieldBtn = Button(this).apply {
            text = "≡"
            textSize = 22f
            setTextColor(Color.parseColor("#FF7A2F"))
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { showSettingsDialog() }
        }

        val navLp = { LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) }
        bottomBarLayout.addView(backBtn, navLp())
        bottomBarLayout.addView(forwardBtn, navLp())
        bottomBarLayout.addView(homeBtn, navLp())
        bottomBarLayout.addView(tabCountBtn, navLp())
        bottomBarLayout.addView(shieldBtn, navLp())

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            visibility = View.GONE
        }

        val contentFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        webContainer = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }

        tabGrid = GridLayout(this).apply {
            columnCount = 2
            setPadding(16, 8, 16, 16)
        }

        val tabGridScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
            addView(tabGrid)
        }

        tabSearchInput = EditText(this).apply {
            hint = "🔍 Tìm kiếm tab..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            setSingleLine(true)
            setBackgroundColor(Color.parseColor("#2A2A32"))
            setPadding(24, 16, 24, 16)
            val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            lp.setMargins(16, 16, 16, 8)
            layoutParams = lp
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    renderTabStrip()
                }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
        }

        val tabBottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 16, 24, 16)
            setBackgroundColor(Color.parseColor("#1E1E24"))
        }
        val newTabBottomBtn = Button(this).apply {
            text = "＋ Tab mới"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#4CAF50"))
            setOnClickListener {
                createNewTab("https://duckduckgo.com")
                tabSwitcherOverlay.visibility = View.GONE
            }
        }
        val doneTabBtn = Button(this).apply {
            text = "Xong"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#2A2A32"))
            setOnClickListener { tabSwitcherOverlay.visibility = View.GONE }
        }
        tabBottomBar.addView(newTabBottomBtn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        tabBottomBar.addView(doneTabBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            setMargins(16, 0, 0, 0)
        })

        tabSwitcherOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setBackgroundColor(Color.parseColor("#F2121216"))
            visibility = View.GONE
            addView(tabSearchInput)
            addView(tabGridScroll)
            addView(tabBottomBar)
        }

        contentFrame.addView(webContainer)
        contentFrame.addView(tabSwitcherOverlay)

        rootLayout.addView(topBarLayout)
        rootLayout.addView(progressBar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 8))
        rootLayout.addView(contentFrame)
        rootLayout.addView(bottomBarLayout)
        setContentView(rootLayout)

        restoreSession()
    }

    private fun iconButton(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(4, 0, 4, 0)
            setOnClickListener { onClick() }
        }
    }

    private fun currentWebView(): WebView? = tabs.getOrNull(activeTabIndex)?.webView

    @SuppressLint("SetJavaScriptEnabled")
    private fun createNewTab(initialUrl: String) {
        val tabId = nextTabId++
        val wv = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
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
                    val idx = tabs.indexOfFirst { it.id == tabId }
                    if (idx >= 0) {
                        if (!url.isNullOrEmpty()) tabs[idx].url = url
                        val pageTitle = view?.title?.takeIf { it.isNotBlank() } ?: tabs[idx].url
                        tabs[idx].title = pageTitle
                        if (idx == activeTabIndex && !url.isNullOrEmpty()) {
                            urlInput.setText(url)
                        }
                        renderTabStrip()
                        saveSession()
                    }
                    updateShieldCount()
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    val idx = tabs.indexOfFirst { it.id == tabId }
                    if (idx == activeTabIndex) {
                        progressBar.progress = newProgress
                        progressBar.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
                    }
                }
            }
        }

        val tab = BrowserTab(tabId, "New Tab", initialUrl, wv)
        tabs.add(tab)
        switchToTab(tabs.size - 1)
        wv.loadUrl(initialUrl)
    }

    private fun switchToTab(index: Int) {
        if (index !in tabs.indices) return
        activeTabIndex = index
        webContainer.removeAllViews()
        webContainer.addView(tabs[index].webView)
        urlInput.setText(tabs[index].url)
        renderTabStrip()
        saveSession()
    }

    private fun closeTab(index: Int) {
        if (tabs.size <= 1) {
            tabs[0].webView.loadUrl("https://duckduckgo.com")
            saveSession()
            return
        }
        val removed = tabs.removeAt(index)
        removed.webView.destroy()
        if (activeTabIndex >= tabs.size) {
            activeTabIndex = tabs.size - 1
        }
        switchToTab(activeTabIndex)
        saveSession()
    }

    private fun saveSession() {
        val prefs = getSharedPreferences("madify_session", MODE_PRIVATE)
        val urls = tabs.joinToString("\n") { it.url }
        val titles = tabs.joinToString("\n") { it.title.replace("\n", " ") }
        prefs.edit()
            .putString("tab_urls", urls)
            .putString("tab_titles", titles)
            .putInt("active_tab", activeTabIndex)
            .putInt("theme_index", themeIndex)
            .apply()
    }

    private fun restoreSession() {
        val prefs = getSharedPreferences("madify_session", MODE_PRIVATE)
        themeIndex = prefs.getInt("theme_index", 0).coerceIn(0, themeNames.lastIndex)
        applyTheme()
        val rawUrls = prefs.getString("tab_urls", null)
        val rawTitles = prefs.getString("tab_titles", null)
        if (rawUrls.isNullOrBlank()) {
            createNewTab("https://duckduckgo.com")
            return
        }
        val urls = rawUrls.split("\n").filter { it.isNotBlank() }
        val titles = rawTitles?.split("\n") ?: emptyList()
        if (urls.isEmpty()) {
            createNewTab("https://duckduckgo.com")
            return
        }
        urls.forEachIndexed { idx, u ->
            createNewTab(u)
            if (idx < titles.size && titles[idx].isNotBlank()) {
                tabs.last().title = titles[idx]
            }
        }
        val savedActive = prefs.getInt("active_tab", 0).coerceIn(0, tabs.lastIndex)
        switchToTab(savedActive)
    }

    private fun toggleTabSwitcher() {
        if (tabSwitcherOverlay.visibility == View.VISIBLE) {
            tabSwitcherOverlay.visibility = View.GONE
        } else {
            renderTabStrip()
            tabSwitcherOverlay.visibility = View.VISIBLE
        }
    }

    private fun renderTabStrip() {
        tabCountBtn.text = "[${tabs.size}]"
        tabGrid.removeAllViews()
        val query = if (::tabSearchInput.isInitialized) tabSearchInput.text.toString().trim().lowercase() else ""
        val cardWidth = (resources.displayMetrics.widthPixels - 64) / 2
        tabs.forEachIndexed { idx, tab ->
            if (query.isNotEmpty() && !tab.title.lowercase().contains(query) && !tab.url.lowercase().contains(query)) {
                return@forEachIndexed
            }
            val isSelected = idx == activeTabIndex
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(20, 20, 20, 20)
                setBackgroundColor(if (isSelected) Color.parseColor("#FF7A2F") else Color.parseColor("#2A2A32"))
                val lp = GridLayout.LayoutParams().apply {
                    width = cardWidth
                    height = 240
                    setMargins(8, 8, 8, 8)
                }
                layoutParams = lp
                setOnClickListener {
                    switchToTab(idx)
                    tabSwitcherOverlay.visibility = View.GONE
                }
            }

            val header = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val titleView = TextView(this).apply {
                text = tab.title.take(18)
                setTextColor(Color.WHITE)
                textSize = 14f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val closeBtn = TextView(this).apply {
                text = "✕"
                setTextColor(Color.WHITE)
                textSize = 16f
                setPadding(12, 4, 4, 4)
                setOnClickListener { closeTab(idx) }
            }
            header.addView(titleView)
            header.addView(closeBtn)

            val urlView = TextView(this).apply {
                text = tab.url
                setTextColor(Color.LTGRAY)
                textSize = 11f
                maxLines = 3
                setPadding(0, 12, 0, 0)
            }

            card.addView(header)
            card.addView(urlView)
            tabGrid.addView(card)
        }
    }

    private fun loadUrl(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return
        val target = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://duckduckgo.com/?q=${java.net.URLEncoder.encode(trimmed, "UTF-8")}"
        }
        tabs.getOrNull(activeTabIndex)?.let {
            it.url = target
            it.webView.loadUrl(target)
        }
    }

    private fun applyTheme() {
        rootLayout.setBackgroundColor(Color.parseColor(themeBgColors[themeIndex]))
        topBarLayout.setBackgroundColor(Color.parseColor(themeBarColors[themeIndex]))
        bottomBarLayout.setBackgroundColor(Color.parseColor(themeBarColors[themeIndex]))
        shieldBtn.setTextColor(Color.parseColor(themeAccentColors[themeIndex]))
    }

    private fun updateShieldCount() {
        tabCountBtn.text = "[${tabs.size}]"
    }

    private fun showSettingsDialog() {
        val dnsNames = arrayOf("System", "Cloudflare", "AdGuard", "Quad9", "Google")

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 32, 48, 16)
        }

        val adblockCheck = CheckBox(this).apply {
            text = "Adblock & Popup Shield (Blocked: ${RustCore.getBlockedCount()})"
            isChecked = RustCore.isAdblockEnabled()
        }

        val emberLabel = TextView(this).apply {
            text = "Ember Tab Timer: ${RustCore.getEmberMinutes()} min"
            setPadding(0, 20, 0, 4)
        }
        val emberSeek = SeekBar(this).apply {
            max = 55 // 5..60
            progress = (RustCore.getEmberMinutes() - 5).coerceIn(0, 55)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    emberLabel.text = "Ember Tab Timer: ${p + 5} min"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val memLabel = TextView(this).apply {
            text = "Memory Limit: ${RustCore.getMemoryLimitMb()} MB"
            setPadding(0, 20, 0, 4)
        }
        val memSeek = SeekBar(this).apply {
            max = 3968 // 128..4096
            progress = (RustCore.getMemoryLimitMb() - 128).coerceIn(0, 3968)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    memLabel.text = "Memory Limit: ${p + 128} MB"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val dnsLabel = TextView(this).apply {
            text = "Encrypted DNS Provider:"
            setPadding(0, 20, 0, 4)
        }
        val dnsSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, dnsNames)
            setSelection(RustCore.getDnsProviderIndex().coerceIn(0, dnsNames.lastIndex))
        }

        val themeLabel = TextView(this).apply {
            text = "Theme / Giao diện:"
            setPadding(0, 20, 0, 4)
        }
        val themeSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, themeNames)
            setSelection(themeIndex.coerceIn(0, themeNames.lastIndex))
        }

        val sleepBtn = Button(this).apply {
            text = "🔥 Fire Meter: Sleep Other Tabs (${tabs.size - 1})"
            setOnClickListener {
                tabs.forEachIndexed { idx, tab ->
                    if (idx != activeTabIndex) tab.webView.onPause()
                }
                Toast.makeText(this@MainActivity, "Slept ${tabs.size - 1} background tabs", Toast.LENGTH_SHORT).show()
            }
        }

        container.addView(adblockCheck)
        container.addView(emberLabel)
        container.addView(emberSeek)
        container.addView(memLabel)
        container.addView(memSeek)
        container.addView(dnsLabel)
        container.addView(dnsSpinner)
        container.addView(themeLabel)
        container.addView(themeSpinner)
        container.addView(sleepBtn)

        AlertDialog.Builder(this)
            .setTitle("Madify Settings")
            .setView(container)
            .setPositiveButton("Save") { _, _ ->
                RustCore.setAdblockEnabled(adblockCheck.isChecked)
                RustCore.setEmberMinutes(emberSeek.progress + 5)
                RustCore.setMemoryLimitMb(memSeek.progress + 128)
                RustCore.setDnsProviderIndex(dnsSpinner.selectedItemPosition)
                themeIndex = themeSpinner.selectedItemPosition
                applyTheme()
                updateShieldCount()
                Toast.makeText(this, "Settings saved", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val wv = currentWebView()
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            super.onBackPressed()
        }
    }
}
