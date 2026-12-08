package com.rheo.groundwork

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.webkit.WebViewAssetLoader
import org.json.JSONObject

/**
 * Groundwork for Android: one screen that shows the shared Groundwork page (web/groundwork.html).
 * The page is served from inside the app at a private https address, so its saved projects
 * (browser storage) stay put between launches. A small bridge lets the page save files,
 * copy text and answer the Back button.
 */
class MainActivity : ComponentActivity() {

    private lateinit var web: WebView
    private var pendingChooser: ValueCallback<Array<Uri>>? = null
    private var pendingSave: Pair<String, ByteArray>? = null

    // "Import a file": Android's file picker.
    private val pickFile = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        pendingChooser?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
        pendingChooser = null
    }

    // Android 9 and older: the person picks where the file goes (no storage permission needed).
    private val createDoc = registerForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val job = pendingSave
        pendingSave = null
        if (uri == null || job == null) {
            notice("The file was not saved.")
        } else {
            runCatching { contentResolver.openOutputStream(uri)?.use { it.write(job.second) } ?: error("no stream") }
                .onSuccess { notice("Saved ${job.first}") }
                .onFailure { notice("The file could not be saved.") }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Draw behind the status and navigation bars, then pad the page so nothing sits under them.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !night
            isAppearanceLightNavigationBars = !night
        }

        val frame = FrameLayout(this)
        frame.setBackgroundColor(getColor(R.color.page_bg))
        web = WebView(this)
        web.setBackgroundColor(getColor(R.color.page_bg))
        frame.addView(web, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        setContentView(frame)
        ViewCompat.setOnApplyWindowInsetsListener(frame) { v, insets ->
            val b = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime()
            )
            v.setPadding(b.left, b.top, b.right, b.bottom)
            WindowInsetsCompat.CONSUMED
        }

        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            // Follow the phone's font-size setting (the page sizes its text in rem).
            textZoom = (resources.configuration.fontScale * 100).toInt()
        }
        web.addJavascriptInterface(Bridge(), "GroundworkAndroid")

        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                loader.shouldInterceptRequest(request.url)

            // Stay on the Groundwork page; open any outside link in the browser.
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (request.url.host == HOST) return false
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
                return true
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams
            ): Boolean {
                pendingChooser?.onReceiveValue(null)
                pendingChooser = filePathCallback
                return try {
                    pickFile.launch("*/*")
                    true
                } catch (e: Exception) {
                    pendingChooser = null
                    false
                }
            }
        }

        // Back steps out one level inside Groundwork; at the project list it closes the app.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                web.evaluateJavascript("(window.gwBack&&gwBack())===true") { handled ->
                    if (handled != "true") finish()
                }
            }
        })

        web.loadUrl(START)
    }

    override fun onResume() {
        super.onResume()
        web.onResume()
    }

    override fun onPause() {
        // Write any change from the last moment before Android can stop the app.
        web.evaluateJavascript("window.flushSave&&flushSave()", null)
        web.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }

    private fun notice(msg: String) {
        web.post { web.evaluateJavascript("window.gwNotice&&gwNotice(${JSONObject.quote(msg)})", null) }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveToDownloads(name: String, mime: String, bytes: ByteArray) {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Groundwork")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        if (uri == null) {
            notice("The file could not be saved.")
            return
        }
        try {
            contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("no stream")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            contentResolver.update(uri, values, null, null)
            notice("Saved to Downloads/Groundwork: $name")
        } catch (e: Exception) {
            contentResolver.delete(uri, null, null)
            notice("The file could not be saved.")
        }
    }

    /** What the page may ask the app to do. Nothing else is reachable from the page. */
    private inner class Bridge {
        @JavascriptInterface
        fun saveFile(name: String, mime: String, base64: String) {
            val bytes = try {
                Base64.decode(base64, Base64.DEFAULT)
            } catch (e: IllegalArgumentException) {
                notice("The file could not be saved.")
                return
            }
            val safe = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "groundwork-file" }
            runOnUiThread {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    saveToDownloads(safe, mime, bytes)
                } else {
                    pendingSave = safe to bytes
                    createDoc.launch(safe)
                }
            }
        }

        @JavascriptInterface
        fun copy(text: String): Boolean {
            runOnUiThread {
                getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("Groundwork", text))
            }
            return true
        }
    }

    private companion object {
        const val HOST = "appassets.androidplatform.net"
        const val START = "https://$HOST/assets/groundwork.html"
    }
}
