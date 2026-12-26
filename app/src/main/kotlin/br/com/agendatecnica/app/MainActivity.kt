package br.com.agendatecnica.app

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.nio.charset.StandardCharsets

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null
    private var pendingBackupContent: String? = null

    private val appStartUrl = "https://ais-pre-vsmv2jagswqr43qparm2oy-411006051149.us-west2.run.app"
    private val appHost = "ais-pre-vsmv2jagswqr43qparm2oy-411006051149.us-west2.run.app"

    private fun shouldOpenInsideWebView(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme == "file" || scheme == "about" || scheme == "blob" || scheme == "data") {
            return true
        }
        val host = uri.host?.lowercase() ?: return false
        if (appHost.isNotEmpty() && (host == appHost || host.endsWith(".$appHost"))) {
            return true
        }
        return host.endsWith(".run.app") ||
            host == "aistudio.google.com" ||
            host.endsWith(".aistudio.google.com") ||
            host == "accounts.google.com" ||
            host.endsWith(".googleusercontent.com") ||
            host.endsWith(".firebaseapp.com") ||
            host.endsWith(".web.app") ||
            host.endsWith(".googleapis.com") ||
            host.endsWith(".gstatic.com")
    }

    private val fileChooserLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val callback = fileUploadCallback
            fileUploadCallback = null
            if (callback == null) return@registerForActivityResult
            val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            callback.onReceiveValue(uris)
        }

    private val createBackupLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val content = pendingBackupContent
            pendingBackupContent = null
            if (result.resultCode == Activity.RESULT_OK && content != null) {
                result.data?.data?.let { uri ->
                    try {
                        contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(content.toByteArray(StandardCharsets.UTF_8))
                        }
                        Toast.makeText(this, "Backup salvo com sucesso.", Toast.LENGTH_SHORT).show()
                    } catch (_: Exception) {
                        Toast.makeText(this, "Não foi possível salvar o backup.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.parseColor("#2563EB")

        webView = WebView(this)
        setContentView(webView)

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            javaScriptCanOpenWindowsAutomatically = true
            loadWithOverviewMode = true
            useWideViewPort = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }

        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return false
                if (shouldOpenInsideWebView(uri)) {
                    return false
                }
                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                    true
                } catch (_: Exception) {
                    false
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: android.webkit.WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    val code = error?.errorCode ?: 0
                    if (code != WebViewClient.ERROR_UNSUPPORTED_SCHEME) {
                        view?.loadUrl("file:///android_asset/offline.html")
                    }
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val bridgeScript = """
                    (function() {
                      if (window.__androidBlobHooked) return;
                      window.__androidBlobHooked = true;
                      const origClick = HTMLAnchorElement.prototype.click;
                      HTMLAnchorElement.prototype.click = function() {
                        if (this.href && this.href.startsWith('blob:') && this.download && window.AndroidBridge) {
                          const filename = this.download;
                          fetch(this.href)
                            .then(function(r) { return r.text(); })
                            .then(function(text) { window.AndroidBridge.saveBackupFile(filename, text); })
                            .catch(function() {});
                          return;
                        }
                        return origClick.apply(this, arguments);
                      };
                    })();
                """.trimIndent()
                view?.evaluateJavascript(bridgeScript, null)
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                fileUploadCallback?.onReceiveValue(null)
                fileUploadCallback = filePathCallback
                val intent = fileChooserParams?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                return try {
                    fileChooserLauncher.launch(intent)
                    true
                } catch (_: Exception) {
                    fileUploadCallback = null
                    false
                }
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        webView.loadUrl(appStartUrl)
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun saveBackupFile(filename: String, content: String) {
            runOnUiThread {
                pendingBackupContent = content
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/json"
                    putExtra(Intent.EXTRA_TITLE, filename)
                }
                try {
                    createBackupLauncher.launch(intent)
                } catch (_: Exception) {
                    pendingBackupContent = null
                    Toast.makeText(
                        this@MainActivity,
                        "Não foi possível abrir o gerenciador de arquivos.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        @JavascriptInterface
        fun reloadApp() {
            runOnUiThread {
                webView.loadUrl(appStartUrl)
            }
        }
    }
}
