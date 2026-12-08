package br.com.flyai.web

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.SpannableString
import android.text.Spanned
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.concurrent.thread

val BG = Color.parseColor("#1B1B1F")
val BAR = Color.parseColor("#2A2A31")
val PBAR = Color.parseColor("#2B1D4D")
val FIELD = Color.parseColor("#17171B")
val TX = Color.parseColor("#ECEEF4")
val MU = Color.parseColor("#9A9DB0")
val ACC = Color.parseColor("#FB542B")
val CARD = Color.parseColor("#26262E")
val BLUE = Color.parseColor("#0553FF")

class Tab(val priv: Boolean) {
    var web: WebView? = null
    var ntp: View? = null
    var title = "Nova guia"
    var url = ""
    var cat = ""
    var blocked = 0
    var desktop = false
}

class News(val title: String, val link: String, val source: String, val date: String)

class MainActivity : AppCompatActivity() {

    private val MP = ViewGroup.LayoutParams.MATCH_PARENT
    private val WC = ViewGroup.LayoutParams.WRAP_CONTENT
    private val AI_URL = "https://flyai-com-br.onrender.com"
    private val DESKTOP_UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private val ENGINES = linkedMapOf(
        "Google" to "https://www.google.com/search?q=",
        "DuckDuckGo" to "https://duckduckgo.com/?q=",
        "Brave Search" to "https://search.brave.com/search?q=",
        "Bing" to "https://www.bing.com/search?q=",
        "Yahoo" to "https://search.yahoo.com/search?p=",
        "Ecosia" to "https://www.ecosia.org/search?q=",
        "Startpage" to "https://www.startpage.com/do/search?q=",
        "Qwant" to "https://www.qwant.com/?q="
    )
    private val SITES = listOf(
        Triple("YouTube", "https://www.youtube.com", "#E62117"),
        Triple("Wikipédia", "https://pt.wikipedia.org", "#636466"),
        Triple("GitHub", "https://github.com", "#24292F"),
        Triple("Fly AI", "https://flyai-com-br.onrender.com", "#7B4DFF"),
        Triple("X", "https://x.com", "#111111")
    )
    private val CATS = listOf(
        "Principais" to "", "Brasil" to "NATION", "Mundo" to "WORLD", "Tecnologia" to "TECHNOLOGY",
        "Esportes" to "SPORTS", "Negócios" to "BUSINESS", "Ciência" to "SCIENCE", "Saúde" to "HEALTH",
        "Entretenimento" to "ENTERTAINMENT"
    )
    private val ADS: Set<String> = ("doubleclick.net googlesyndication.com googleadservices.com google-analytics.com googletagmanager.com " +
        "googletagservices.com adservice.google.com scorecardresearch.com hotjar.com outbrain.com taboola.com criteo.com criteo.net " +
        "adnxs.com rubiconproject.com pubmatic.com openx.net amazon-adsystem.com adsrvr.org quantserve.com mixpanel.com clarity.ms " +
        "ads-twitter.com snap.licdn.com ads.linkedin.com bat.bing.com analytics.tiktok.com mc.yandex.ru adform.net casalemedia.com " +
        "moatads.com 2mdn.net advertising.com bluekai.com demdex.net krxd.net everesttech.net mathtag.com tapad.com smartadserver.com " +
        "teads.tv zedo.com yieldmo.com sharethrough.com adsafeprotected.com imrworldwide.com chartbeat.com fullstory.com mouseflow.com " +
        "crazyegg.com media.net serving-sys.com bidswitch.net rlcdn.com ads.yahoo.com").split(" ").toHashSet()

    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var topBar: LinearLayout
    private lateinit var content: FrameLayout
    private lateinit var urlBox: EditText
    private lateinit var shieldTv: TextView
    private lateinit var tabsBtn: TextView
    private lateinit var progress: ProgressBar
    private lateinit var findBar: LinearLayout
    private lateinit var findInput: EditText

    private val tabs = mutableListOf<Tab>()
    private var cur: Tab? = null
    private val upgraded = hashSetOf<String>()
    private val httpOk = hashSetOf<String>()
    private val handler = Handler(Looper.getMainLooper())
    private var customView: View? = null
    private var customCb: WebChromeClient.CustomViewCallback? = null
    private var fileCb: ValueCallback<Array<Uri>>? = null

    // ---------- utilidades ----------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun flag(k: String) = prefs.getBoolean(k, true)
    private fun engine() = prefs.getString("engine", "Google") ?: "Google"
    private fun bg(color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(r).toFloat() }
    private fun tv(text: String, size: Float = 14f, color: Int = TX): TextView {
        val t = TextView(this)
        t.text = text
        t.textSize = size
        t.setTextColor(color)
        return t
    }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    private fun hideKb() {
        (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(urlBox.windowToken, 0)
    }
    private fun isBlocked(h: String): Boolean {
        val p = h.split(".")
        for (i in 0 until p.size - 1) if (ADS.contains(p.subList(i, p.size).joinToString("."))) return true
        return false
    }
    private fun isLocal(h: String) = h == "localhost" || h.startsWith("127.") || h.startsWith("10.") || h.startsWith("192.168.") || h.endsWith(".local")

    private fun toUrl(s0: String): String {
        val s = s0.trim()
        if (Regex("^https?://\\S+", RegexOption.IGNORE_CASE).matches(s)) return s
        if (Regex("^\\S+\\.\\S{2,}$").matches(s)) return "https://$s"
        return (ENGINES[engine()] ?: ENGINES.values.first()) + URLEncoder.encode(s, "UTF-8")
    }

    // ---------- ciclo de vida ----------
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        prefs = getSharedPreferences("fly", MODE_PRIVATE)
        CookieManager.getInstance().setAcceptCookie(true)
        window.statusBarColor = BAR

        topBar = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(BAR)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        shieldTv = tv("🛡", 16f).apply {
            setPadding(dp(8), 0, dp(8), 0)
            setOnClickListener { showPrivacy() }
        }
        urlBox = EditText(this).apply {
            setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            hint = "Pesquise ou digite um endereço"
            setHintTextColor(MU)
            setTextColor(TX)
            textSize = 14f
            background = bg(FIELD, 18)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            imeOptions = EditorInfo.IME_ACTION_GO
            setSelectAllOnFocus(true)
            setOnEditorActionListener { v, _, _ ->
                if (v.text.isNotBlank()) { navigate(v.text.toString()); hideKb() }
                true
            }
        }
        tabsBtn = tv("1", 13f).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { setStroke(dp(2), TX); cornerRadius = dp(6).toFloat() }
            setOnClickListener { showTabs() }
        }
        val menuBtn = tv("⋮", 22f).apply {
            setPadding(dp(10), 0, dp(10), 0)
            setOnClickListener { showMenu(it) }
        }
        topBar.addView(shieldTv)
        topBar.addView(urlBox, LinearLayout.LayoutParams(0, WC, 1f))
        topBar.addView(tabsBtn, LinearLayout.LayoutParams(dp(30), dp(30)).apply { leftMargin = dp(8) })
        topBar.addView(menuBtn)

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100; visibility = View.GONE }
        content = FrameLayout(this)

        findInput = EditText(this).apply {
            setSingleLine()
            hint = "Localizar na página"
            setHintTextColor(MU)
            setTextColor(TX)
            doAfterTextChanged {
                val q = it?.toString() ?: ""
                if (q.isEmpty()) cur?.web?.clearMatches() else cur?.web?.findAllAsync(q)
            }
        }
        findBar = LinearLayout(this).apply {
            visibility = View.GONE
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(BAR)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            addView(findInput, LinearLayout.LayoutParams(0, WC, 1f))
            addView(tv("↑", 20f).apply { setPadding(dp(14), 0, dp(14), 0); setOnClickListener { cur?.web?.findNext(false) } })
            addView(tv("↓", 20f).apply { setPadding(dp(14), 0, dp(14), 0); setOnClickListener { cur?.web?.findNext(true) } })
            addView(tv("✕", 18f).apply { setPadding(dp(14), 0, dp(6), 0); setOnClickListener { closeFind() } })
        }

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(BG) }
        root.addView(topBar)
        root.addView(progress, LinearLayout.LayoutParams(MP, dp(3)))
        root.addView(content, LinearLayout.LayoutParams(MP, 0, 1f))
        root.addView(findBar)
        setContentView(root)

        val first = intent?.data?.toString()
        newTab(first)
        handler.post(ticker)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.data?.let { newTab(it.toString()) }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (tabs.any { it.priv }) clearData(false, true, true)
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        val t = cur
        if (customView != null) { hideCustom(); return }
        if (findBar.visibility == View.VISIBLE) { closeFind(); return }
        val w = t?.web
        if (w != null && w.canGoBack()) { w.goBack(); return }
        if (t != null && tabs.size > 1) { closeTab(t); return }
        if (t != null && w != null) {
            content.removeAllViews(); w.destroy(); t.web = null; t.url = ""; showTab(t); return
        }
        super.onBackPressed()
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(rc: Int, res: Int, data: Intent?) {
        super.onActivityResult(rc, res, data)
        if (rc == 77) {
            fileCb?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data))
            fileCb = null
        }
    }

    private val ticker = object : Runnable {
        override fun run() {
            val t = cur
            shieldTv.text = if (t != null && t.blocked > 0) "🛡${t.blocked}" else "🛡"
            handler.postDelayed(this, 1000)
        }
    }

    // ---------- guias ----------
    private fun newTab(url: String? = null, priv: Boolean = false) {
        val t = Tab(priv)
        tabs.add(t)
        if (url != null) { ensureWeb(t).loadUrl(url) }
        showTab(t)
    }

    private fun ensureWeb(t: Tab): WebView {
        t.web?.let { return it }
        val w = makeWeb(t)
        t.web = w
        t.ntp = null
        return w
    }

    private fun showTab(t: Tab) {
        cur = t
        content.removeAllViews()
        val v: View = t.web ?: (t.ntp ?: buildNtp(t).also { t.ntp = it })
        content.addView(v, FrameLayout.LayoutParams(MP, MP))
        val c = if (t.priv) PBAR else BAR
        topBar.setBackgroundColor(c)
        window.statusBarColor = c
        if (!urlBox.hasFocus()) urlBox.setText(if (t.web != null) t.url else "")
        tabsBtn.text = tabs.size.toString()
        progress.visibility = View.GONE
    }

    private fun closeTab(t: Tab) {
        val i = tabs.indexOf(t)
        tabs.remove(t)
        content.removeAllViews()
        t.web?.destroy()
        if (tabs.isEmpty()) newTab() else showTab(tabs[maxOf(0, i - 1)])
        if (t.priv && tabs.none { it.priv }) clearData(false, true, true)
    }

    private fun navigate(input: String) {
        var u = toUrl(input)
        if (flag("https") && u.startsWith("http://")) {
            val uri = Uri.parse(u)
            val h = uri.host ?: ""
            if (!httpOk.contains(h) && uri.port == -1 && !isLocal(h)) {
                upgraded.add(h)
                u = "https://" + u.substring(7)
            }
        }
        val t = cur ?: return
        ensureWeb(t).loadUrl(u)
        showTab(t)
    }

    private fun showTabs() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(8), dp(8), dp(8), dp(8)) }
        lateinit var dlg: AlertDialog
        tabs.toList().forEach { t ->
            val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(8), dp(10), dp(8), dp(10)) }
            val name = tv((if (t.priv) "🕶 " else "") + (if (t.web != null) t.title else "Nova guia"), 15f, if (t === cur) ACC else TX)
            name.maxLines = 1
            name.ellipsize = TextUtils.TruncateAt.END
            row.addView(name, LinearLayout.LayoutParams(0, WC, 1f))
            row.addView(tv("✕", 18f).apply {
                setPadding(dp(12), 0, dp(4), 0)
                setOnClickListener { closeTab(t); dlg.dismiss(); showTabs() }
            })
            row.setOnClickListener { showTab(t); dlg.dismiss() }
            box.addView(row)
        }
        val sv = ScrollView(this)
        sv.addView(box)
        dlg = AlertDialog.Builder(this).setTitle("Guias (${tabs.size})").setView(sv)
            .setPositiveButton("Nova guia") { _, _ -> newTab() }
            .setNeutralButton("Nova privada") { _, _ -> newTab(null, true) }
            .create()
        dlg.show()
    }

    // ---------- WebView ----------
    @SuppressLint("SetJavaScriptEnabled")
    private fun makeWeb(t: Tab): WebView {
        val w = WebView(this)
        val s = w.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.setSupportZoom(true)
        s.builtInZoomControls = true
        s.displayZoomControls = false
        s.useWideViewPort = true
        s.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        if (t.priv) s.cacheMode = WebSettings.LOAD_NO_CACHE
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, !flag("cookies"))

        w.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val r = request ?: return null
                if (flag("shields") && !r.isForMainFrame && isBlocked(r.url.host ?: "")) {
                    t.blocked++
                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                }
                return null
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val u = request?.url ?: return false
                val sch = u.scheme ?: return false
                if (sch == "http" && flag("https") && !isLocal(u.host ?: "") && u.port == -1 && !httpOk.contains(u.host ?: "")) {
                    upgraded.add(u.host ?: "")
                    view?.loadUrl(u.buildUpon().scheme("https").build().toString())
                    return true
                }
                if (sch != "http" && sch != "https" && sch != "about" && sch != "data" && sch != "blob") {
                    try { startActivity(Intent(Intent.ACTION_VIEW, u)) } catch (e: Exception) { }
                    return true
                }
                return false
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                t.url = url ?: ""
                t.blocked = 0
                if (cur === t && !urlBox.hasFocus()) urlBox.setText(t.url)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                t.title = view?.title ?: (url ?: "")
                addHist(t, t.title, url)
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                val r = request ?: return
                val h = r.url.host ?: return
                if (r.isForMainFrame && r.url.scheme == "https" && upgraded.contains(h)) {
                    httpOk.add(h)
                    view?.loadUrl(r.url.buildUpon().scheme("http").build().toString())
                }
            }
        }

        w.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, p: Int) {
                if (cur === t) {
                    progress.progress = p
                    progress.visibility = if (p in 1..99) View.VISIBLE else View.GONE
                }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                t.title = title ?: t.title
            }

            override fun onShowCustomView(view: View?, cb: WebChromeClient.CustomViewCallback?) {
                if (view == null) return
                customView = view
                customCb = cb
                (window.decorView as FrameLayout).addView(view, FrameLayout.LayoutParams(MP, MP))
                window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            }

            override fun onHideCustomView() { hideCustom() }

            override fun onShowFileChooser(webView: WebView?, cb: ValueCallback<Array<Uri>>?, params: WebChromeClient.FileChooserParams?): Boolean {
                val i = params?.createIntent() ?: return false
                fileCb?.onReceiveValue(null)
                fileCb = cb
                return try {
                    startActivityForResult(i, 77)
                    true
                } catch (e: Exception) {
                    fileCb = null
                    false
                }
            }
        }

        w.setDownloadListener { url, ua, cd, mime, _ ->
            try {
                val r = DownloadManager.Request(Uri.parse(url))
                r.setMimeType(mime)
                r.addRequestHeader("User-Agent", ua)
                CookieManager.getInstance().getCookie(url)?.let { r.addRequestHeader("Cookie", it) }
                val name = URLUtil.guessFileName(url, cd, mime)
                r.setTitle(name)
                r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
                (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(r)
                toast("Baixando $name")
            } catch (e: Exception) {
                toast("Não foi possível baixar")
            }
        }

        w.setOnLongClickListener {
            val h = w.hitTestResult
            val ex = h.extra
            if ((h.type == WebView.HitTestResult.SRC_ANCHOR_TYPE || h.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) && ex != null) {
                AlertDialog.Builder(this).setItems(arrayOf<CharSequence>("Abrir em nova guia", "Abrir em guia privada", "Copiar link")) { _, i ->
                    when (i) {
                        0 -> newTab(ex, false)
                        1 -> newTab(ex, true)
                        else -> (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("link", ex))
                    }
                }.show()
                true
            } else false
        }
        return w
    }

    private fun hideCustom() {
        val v = customView ?: return
        (window.decorView as FrameLayout).removeView(v)
        customCb?.onCustomViewHidden()
        customView = null
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
    }

    private fun setDesktop(t: Tab, on: Boolean) {
        t.desktop = on
        t.web?.let { w ->
            w.settings.userAgentString = if (on) DESKTOP_UA else null
            w.settings.loadWithOverviewMode = on
            w.reload()
        }
    }

    // ---------- nova guia (página inicial) ----------
    private fun chip(label: String, on: Boolean, onClick: () -> Unit): TextView {
        val c = tv(label, 13f, if (on) Color.WHITE else MU)
        c.setPadding(dp(14), dp(7), dp(14), dp(7))
        c.background = bg(if (on) ACC else Color.parseColor("#33FFFFFF"), 16)
        c.setOnClickListener { onClick() }
        return c
    }

    private fun lp(bottom: Int = 0, right: Int = 0) = LinearLayout.LayoutParams(WC, WC).apply { bottomMargin = dp(bottom); rightMargin = dp(right) }

    private fun buildNtp(t: Tab): View {
        val sv = ScrollView(this)
        sv.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.parseColor(if (t.priv) "#3A1D6E" else "#2A1B52"), Color.parseColor("#14142B"), Color.parseColor("#0D0E1A"))
        )
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(28), dp(16), dp(40))
        }
        sv.addView(col, FrameLayout.LayoutParams(MP, WC))

        // logo flyweb
        val logo = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        logo.addView(ImageView(this).apply { setImageResource(R.mipmap.ic_launcher) }, LinearLayout.LayoutParams(dp(56), dp(56)))
        val name = SpannableString("flyweb")
        name.setSpan(ForegroundColorSpan(BLUE), 3, 6, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        val logoTxt = tv("", 40f)
        logoTxt.text = name
        logoTxt.typeface = Typeface.DEFAULT_BOLD
        logoTxt.setPadding(dp(12), 0, 0, 0)
        logo.addView(logoTxt)
        col.addView(logo, lp(bottom = 4))

        col.addView(TextClock(this).apply {
            format24Hour = "HH:mm"
            format12Hour = "HH:mm"
            textSize = 44f
            setTextColor(TX)
        }, lp(bottom = 16))

        // pesquisa
        val search = EditText(this).apply {
            setSingleLine()
            hint = "Pesquisar na web ou digitar um endereço"
            setHintTextColor(MU)
            setTextColor(TX)
            background = bg(Color.parseColor("#33FFFFFF"), 24)
            setPadding(dp(18), dp(12), dp(18), dp(12))
            imeOptions = EditorInfo.IME_ACTION_GO
            setOnEditorActionListener { v, _, _ ->
                if (v.text.isNotBlank()) { navigate(v.text.toString()); hideKb() }
                true
            }
        }
        col.addView(search, LinearLayout.LayoutParams(MP, WC).apply { bottomMargin = dp(12) })

        // buscadores
        val engScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val engRow = LinearLayout(this)
        engScroll.addView(engRow)
        fun refreshEngines() {
            engRow.removeAllViews()
            ENGINES.keys.forEach { n ->
                engRow.addView(chip(n, n == engine()) { prefs.edit().putString("engine", n).apply(); refreshEngines() }, lp(right = 8))
            }
        }
        refreshEngines()
        col.addView(engScroll, LinearLayout.LayoutParams(MP, WC).apply { bottomMargin = dp(24) })

        // atalhos
        val tiles = LinearLayout(this).apply { gravity = Gravity.CENTER }
        SITES.forEach { (n, u, c) ->
            val tile = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
            val circle = tv(n.substring(0, 1), 20f, Color.WHITE)
            circle.gravity = Gravity.CENTER
            circle.typeface = Typeface.DEFAULT_BOLD
            circle.background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor(c)) }
            tile.addView(circle, LinearLayout.LayoutParams(dp(52), dp(52)))
            tile.addView(tv(n, 11f, MU).apply { gravity = Gravity.CENTER; maxLines = 1 })
            tile.setOnClickListener { navigate(u) }
            tiles.addView(tile, LinearLayout.LayoutParams(dp(68), WC))
        }
        col.addView(tiles, LinearLayout.LayoutParams(MP, WC).apply { bottomMargin = dp(28) })

        if (t.priv) {
            val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = bg(CARD, 12); setPadding(dp(16), dp(14), dp(16), dp(14)) }
            card.addView(tv("🕶 Guia privada", 16f).apply { typeface = Typeface.DEFAULT_BOLD })
            card.addView(tv("Nesta guia o histórico não é salvo e o cache não é usado. Ao fechar todas as guias privadas, os cookies e dados de sites são apagados. Os sites e a sua operadora ainda podem ver o que você acessa.", 13f, MU).apply { setPadding(0, dp(6), 0, 0) })
            col.addView(card, LinearLayout.LayoutParams(MP, WC))
            return sv
        }

        // notícias
        col.addView(tv("Notícias", 20f).apply { typeface = Typeface.DEFAULT_BOLD }, LinearLayout.LayoutParams(MP, WC).apply { bottomMargin = dp(8) })
        val catScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val catRow = LinearLayout(this)
        catScroll.addView(catRow)
        col.addView(catScroll, LinearLayout.LayoutParams(MP, WC).apply { bottomMargin = dp(12) })
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(list, LinearLayout.LayoutParams(MP, WC))

        fun loadNews(c: String) {
            list.removeAllViews()
            list.addView(tv("Carregando notícias…", 14f, MU))
            thread {
                val items = try { fetchNews(c) } catch (e: Exception) { emptyList() }
                runOnUiThread {
                    list.removeAllViews()
                    if (items.isEmpty()) list.addView(tv("Não foi possível carregar as notícias. Verifique sua internet.", 14f, MU))
                    items.forEach { n ->
                        val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = bg(CARD, 12); setPadding(dp(14), dp(12), dp(14), dp(12)) }
                        card.addView(tv(n.source + " · " + ago(n.date), 12f, MU))
                        card.addView(tv(n.title, 15f).apply { typeface = Typeface.DEFAULT_BOLD; setPadding(0, dp(6), 0, 0) })
                        card.setOnClickListener { navigate(n.link) }
                        list.addView(card, LinearLayout.LayoutParams(MP, WC).apply { bottomMargin = dp(10) })
                    }
                }
            }
        }
        fun refreshCats() {
            catRow.removeAllViews()
            CATS.forEach { (n, c) ->
                catRow.addView(chip(n, c == t.cat) { t.cat = c; refreshCats(); loadNews(c) }, lp(right = 8))
            }
        }
        refreshCats()
        loadNews(t.cat)
        return sv
    }

    private fun dec(s: String) = s.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'")

    private fun fetchNews(cat: String): List<News> {
        val base = if (cat.isEmpty()) "https://news.google.com/rss" else "https://news.google.com/rss/headlines/section/topic/$cat"
        val c = URL("$base?hl=pt-BR&gl=BR&ceid=BR:pt-419").openConnection() as HttpURLConnection
        c.connectTimeout = 10000
        c.readTimeout = 10000
        c.setRequestProperty("User-Agent", "Mozilla/5.0")
        val xml = c.inputStream.bufferedReader().readText()
        val out = ArrayList<News>()
        for (m in Regex("<item>([\\s\\S]*?)</item>").findAll(xml)) {
            if (out.size >= 30) break
            val b = m.groupValues[1]
            fun g(tag: String): String {
                val r = Regex("<$tag[^>]*>([\\s\\S]*?)</$tag>").find(b) ?: return ""
                return dec(r.groupValues[1].replace("<![CDATA[", "").replace("]]>", "").trim())
            }
            val src = g("source")
            var title = g("title")
            if (src.isNotEmpty() && title.endsWith(" - $src")) title = title.dropLast(src.length + 3)
            out.add(News(title, g("link"), src, g("pubDate")))
        }
        return out
    }

    private fun ago(s: String): String = try {
        val d = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.ENGLISH).parse(s)!!
        val m = maxOf(0L, (System.currentTimeMillis() - d.time) / 60000)
        when {
            m < 60 -> "$m min"
            m < 1440 -> "${m / 60} h"
            else -> "${m / 1440} d"
        }
    } catch (e: Exception) { "" }

    // ---------- histórico e favoritos ----------
    private fun load(k: String): JSONArray = try { JSONArray(prefs.getString(k, "[]") ?: "[]") } catch (e: Exception) { JSONArray() }

    private fun save(k: String, a: JSONArray) { prefs.edit().putString(k, a.toString()).apply() }

    private fun addHist(t: Tab, title: String?, url: String?) {
        if (t.priv || url == null || !url.startsWith("http")) return
        val a = load("hist")
        if (a.length() > 0 && a.getJSONObject(0).getString("u") == url) return
        val n = JSONArray()
        n.put(JSONObject().put("t", title ?: url).put("u", url))
        for (i in 0 until minOf(a.length(), 299)) n.put(a.get(i))
        save("hist", n)
    }

    private fun isBm(u: String): Boolean {
        val a = load("bm")
        for (i in 0 until a.length()) if (a.getJSONObject(i).getString("u") == u) return true
        return false
    }

    private fun toggleBm(t: Tab) {
        if (!t.url.startsWith("http")) return
        val a = load("bm")
        val n = JSONArray()
        var had = false
        for (i in 0 until a.length()) { if (a.getJSONObject(i).getString("u") == t.url) had = true else n.put(a.get(i)) }
        if (!had) {
            val head = JSONArray()
            head.put(JSONObject().put("t", t.title).put("u", t.url))
            for (i in 0 until n.length()) head.put(n.get(i))
            save("bm", head)
            toast("Adicionado aos favoritos")
        } else {
            save("bm", n)
            toast("Removido dos favoritos")
        }
    }

    private fun showList(title: String, key: String, extra: String?, extraAct: (() -> Unit)?) {
        val a = load(key)
        if (a.length() == 0) { toast("Nada por aqui ainda"); return }
        val labels = Array<CharSequence>(a.length()) { i -> a.getJSONObject(i).getString("t") + "\n" + a.getJSONObject(i).getString("u") }
        val b = AlertDialog.Builder(this).setTitle(title)
            .setItems(labels) { _, i -> navigate(a.getJSONObject(i).getString("u")) }
            .setNegativeButton("Fechar", null)
        if (extra != null) b.setNeutralButton(extra) { _, _ -> extraAct?.invoke() }
        b.show()
    }

    // ---------- menu e diálogos ----------
    private fun showMenu(anchor: View) {
        val t = cur ?: return
        val p = PopupMenu(this, anchor)
        val m = p.menu
        m.add(0, 1, 0, "Nova guia")
        m.add(0, 2, 0, "Nova guia privada")
        m.add(0, 3, 0, "✨ Fly AI")
        m.add(0, 4, 0, "Histórico")
        m.add(0, 5, 0, if (isBm(t.url)) "Remover dos favoritos" else "Adicionar aos favoritos")
        m.add(0, 6, 0, "Favoritos")
        m.add(0, 7, 0, "Downloads")
        m.add(0, 8, 0, "Localizar na página")
        m.add(0, 9, 0, if (t.desktop) "✓ Versão para computador" else "Versão para computador")
        m.add(0, 10, 0, "Compartilhar")
        m.add(0, 11, 0, "Avançar")
        m.add(0, 12, 0, "Recarregar")
        m.add(0, 13, 0, "Escudos e privacidade")
        m.add(0, 14, 0, "Excluir dados de navegação…")
        m.add(0, 15, 0, "Configurações")
        m.add(0, 16, 0, "Sair")
        p.setOnMenuItemClickListener { onMenu(it.itemId); true }
        p.show()
    }

    private fun onMenu(id: Int) {
        val t = cur ?: return
        when (id) {
            1 -> newTab()
            2 -> newTab(null, true)
            3 -> newTab(AI_URL)
            4 -> showList("Histórico", "hist", "Limpar histórico") { prefs.edit().remove("hist").apply(); toast("Histórico limpo") }
            5 -> toggleBm(t)
            6 -> showList("Favoritos", "bm", null, null)
            7 -> startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
            8 -> if (t.web != null) { findBar.visibility = View.VISIBLE; findInput.requestFocus() }
            9 -> setDesktop(t, !t.desktop)
            10 -> if (t.url.isNotEmpty()) startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, t.url) }, "Compartilhar"))
            11 -> t.web?.let { if (it.canGoForward()) it.goForward() }
            12 -> t.web?.reload()
            13 -> showPrivacy()
            14 -> showClear()
            15 -> showSettings()
            16 -> finishAffinity()
        }
    }

    private fun closeFind() {
        findBar.visibility = View.GONE
        cur?.web?.clearMatches()
    }

    private fun applyCookies() {
        tabs.forEach { t -> t.web?.let { CookieManager.getInstance().setAcceptThirdPartyCookies(it, !flag("cookies")) } }
    }

    private fun showPrivacy() {
        val keys = arrayOf("shields", "https", "cookies")
        val on = BooleanArray(3) { flag(keys[it]) }
        AlertDialog.Builder(this).setTitle("🛡 Escudos e privacidade")
            .setMultiChoiceItems(arrayOf<CharSequence>("Bloquear anúncios e rastreadores", "Atualizar para HTTPS automaticamente", "Bloquear cookies de terceiros"), on) { _, i, c ->
                prefs.edit().putBoolean(keys[i], c).apply()
                applyCookies()
            }
            .setPositiveButton("OK", null).show()
    }

    private fun showClear() {
        val on = booleanArrayOf(true, true, true)
        AlertDialog.Builder(this).setTitle("Excluir dados de navegação")
            .setMultiChoiceItems(arrayOf<CharSequence>("Histórico de navegação", "Cookies e dados de sites", "Imagens e arquivos em cache"), on) { _, i, c -> on[i] = c }
            .setPositiveButton("Limpar dados") { _, _ -> clearData(on[0], on[1], on[2]); toast("Dados apagados") }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun clearData(h: Boolean, c: Boolean, k: Boolean) {
        if (h) prefs.edit().remove("hist").apply()
        if (c) {
            CookieManager.getInstance().removeAllCookies(null)
            WebStorage.getInstance().deleteAllData()
        }
        if (k) tabs.forEach { it.web?.clearCache(true) }
    }

    private fun showSettings() {
        val names = ENGINES.keys.toTypedArray<CharSequence>()
        val idx = ENGINES.keys.indexOf(engine()).coerceAtLeast(0)
        AlertDialog.Builder(this).setTitle("Mecanismo de busca padrão")
            .setSingleChoiceItems(names, idx) { d, w ->
                prefs.edit().putString("engine", ENGINES.keys.elementAt(w)).apply()
                d.dismiss()
                cur?.let { if (it.web == null) { it.ntp = null; showTab(it) } }
            }
            .setNegativeButton("Fechar", null).show()
    }
}
