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
import androidx.core.view.WindowCompat
import java.nio.charset.StandardCharsets
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null
    private var pendingBackupContent: String? = null
    private lateinit var googleSignInClient: GoogleSignInClient
    private val googleWebClientId = "703155557582-808lbdqv8p1lt8b7dv1nqm44k18ebcv4.apps.googleusercontent.com"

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
        return host.endsWith(".firebaseapp.com") ||
            host.endsWith(".web.app") ||
            host.endsWith(".googleapis.com") ||
            host.endsWith(".gstatic.com")
    }

    private val googleSignInLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (!::webView.isInitialized) return@registerForActivityResult
            try {
                val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                val account = task.getResult(ApiException::class.java)
                val idToken = account?.idToken
                if (!idToken.isNullOrBlank()) {
                    val quotedToken = JSONObject.quote(idToken)
                    webView.evaluateJavascript(
                        "window.__onAndroidGoogleAuthSuccess && window.__onAndroidGoogleAuthSuccess($quotedToken);",
                        null
                    )
                } else {
                    val msg = JSONObject.quote("Não foi possível obter o token da conta Google.")
                    webView.evaluateJavascript(
                        "window.__onAndroidGoogleAuthError && window.__onAndroidGoogleAuthError('missing_token', $msg);",
                        null
                    )
                }
            } catch (e: ApiException) {
                val statusCode = e.statusCode
                if (result.resultCode == Activity.RESULT_CANCELED && statusCode == 12501) {
                    webView.evaluateJavascript(
                        "window.__onAndroidGoogleAuthError && window.__onAndroidGoogleAuthError('cancelled', '');",
                        null
                    )
                } else {
                    val codeStr = JSONObject.quote(statusCode.toString())
                    val msgStr = JSONObject.quote("Falha no login Google nativo (código $statusCode).")
                    webView.evaluateJavascript(
                        "window.__onAndroidGoogleAuthError && window.__onAndroidGoogleAuthError($codeStr, $msgStr);",
                        null
                    )
                }
            } catch (_: Exception) {
                val msgStr = JSONObject.quote("Não foi possível concluir o login com o Google.")
                webView.evaluateJavascript(
                    "window.__onAndroidGoogleAuthError && window.__onAndroidGoogleAuthError('unknown', $msgStr);",
                    null
                )
            }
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

        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.statusBarColor = Color.parseColor("#2563EB")

        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(googleWebClientId)
            .requestEmail()
            .build()
        googleSignInClient = GoogleSignIn.getClient(this, gso)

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

        @JavascriptInterface
        fun startGoogleSignIn() {
            runOnUiThread {
                if (googleWebClientId.isBlank()) {
                    val msg = JSONObject.quote("Client ID do Google não configurado neste APK.")
                    webView.evaluateJavascript(
                        "window.__onAndroidGoogleAuthError && window.__onAndroidGoogleAuthError('missing_client_id', $msg);",
                        null
                    )
                    return@runOnUiThread
                }
                googleSignInClient.signOut().addOnCompleteListener {
                    try {
                        googleSignInLauncher.launch(googleSignInClient.signInIntent)
                    } catch (_: Exception) {
                        val msg = JSONObject.quote("Não foi possível abrir as contas Google do aparelho.")
                        webView.evaluateJavascript(
                            "window.__onAndroidGoogleAuthError && window.__onAndroidGoogleAuthError('launch_failed', $msg);",
                            null
                        )
                    }
                }
            }
        }

        @JavascriptInterface
        fun signOutGoogle() {
            runOnUiThread {
                try {
                    googleSignInClient.signOut()
                } catch (_: Exception) {}
            }
        }
    }
}
