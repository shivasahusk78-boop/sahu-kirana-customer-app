package com.sahukirana.customer

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Bundle
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.webkit.*
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var progress: ProgressBar
    private var splashView: FrameLayout? = null

    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var geoCallback: GeolocationPermissions.Callback? = null
    private var geoOrigin: String? = null
    private var pendingWebPermission: PermissionRequest? = null

    companion object {
        private const val FILE_REQUEST = 101
        private const val GEO_REQUEST = 102
        private const val WEB_PERMISSION_REQUEST = 103
        private const val NOTIFICATION_REQUEST = 104

        private const val APP_URL =
            "https://sahu-kirana-customer-app.netlify.app/"
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(7, 92, 42)
        window.navigationBarColor = Color.rgb(7, 92, 42)

        val root = FrameLayout(this)

        root.setOnApplyWindowInsetsListener { view, insets ->
            val top: Int
            val bottom: Int

            if (android.os.Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                top = bars.top
                bottom = bars.bottom
            } else {
                top = insets.systemWindowInsetTop
                bottom = insets.systemWindowInsetBottom
            }

            view.setPadding(0, top, 0, bottom)
            insets
        }

        webView = WebView(this)
        webView.alpha = 0f

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            setGeolocationEnabled(true)
            cacheMode = WebSettings.LOAD_DEFAULT
            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            textZoom = 100
            useWideViewPort = true
            loadWithOverviewMode = false
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(false)
        }

        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)

                webView.evaluateJavascript(
                    """
                    (function() {
                        var meta = document.querySelector('meta[name="viewport"]');
                        if (!meta) {
                            meta = document.createElement('meta');
                            meta.name = 'viewport';
                            document.head.appendChild(meta);
                        }
                        meta.content = 'width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no';
                        document.documentElement.style.width = '100%';
                        document.documentElement.style.overflowX = 'hidden';
                    })();
                    """.trimIndent(),
                    null
                )

                showStoreAfterSplash()
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) showStoreAfterSplash()
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progress.progress = newProgress
                progress.visibility = if (newProgress >= 100) View.GONE else View.VISIBLE
            }

            // LOCATION PERMISSION
            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                if (origin == null || !origin.startsWith("https://sahu-kirana-customer-app.netlify.app")) {
                    callback?.invoke(origin, false, false)
                    return
                }

                val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                val coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

                if (fine || coarse) {
                    callback?.invoke(origin, true, false)
                } else {
                    geoCallback = callback
                    geoOrigin = origin
                    requestPermissions(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        ),
                        GEO_REQUEST
                    )
                }
            }

            // CAMERA AND MICROPHONE
            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                runOnUiThread {
                    if (request.origin.host != "sahu-kirana-customer-app.netlify.app") {
                        request.deny()
                        return@runOnUiThread
                    }

                    val permissions = mutableListOf<String>()
                    for (resource in request.resources) {
                        when (resource) {
                            PermissionRequest.RESOURCE_VIDEO_CAPTURE -> permissions.add(Manifest.permission.CAMERA)
                            PermissionRequest.RESOURCE_AUDIO_CAPTURE -> permissions.add(Manifest.permission.RECORD_AUDIO)
                            else -> {
                                request.deny()
                                return@runOnUiThread
                            }
                        }
                    }

                    val needed = permissions.distinct().filter {
                        checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
                    }
                    if (needed.isEmpty()) {
                        request.grant(request.resources)
                    } else {
                        pendingWebPermission = request
                        requestPermissions(needed.toTypedArray(), WEB_PERMISSION_REQUEST)
                    }
                }
            }

            // FILE AND PHOTO UPLOAD
            override fun onShowFileChooser(
                view: WebView?,
                callback: ValueCallback<Array<Uri>>?,
                params: FileChooserParams?
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
                return try {
                    startActivityForResult(
                        Intent.createChooser(intent, "Select File or Photo"),
                        FILE_REQUEST
                    )
                    true
                } catch (e: Exception) {
                    fileCallback?.onReceiveValue(null)
                    fileCallback = null
                    false
                }
            }
        }

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal)
        progress.max = 100
        progress.progress = 0

        root.addView(
            webView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        root.addView(
            progress,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dp(3)
            )
        )

        showBrandSplash(root)
        setContentView(root)
        root.requestApplyInsets()

        webView.loadUrl(APP_URL)
        requestNotificationPermission()
    }

    private fun showBrandSplash(root: FrameLayout) {
        val overlay = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(8, 123, 57))
            alpha = 1f
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_sahu_kirana)
            scaleX = 0.72f
            scaleY = 0.72f
            alpha = 0f
        }
        content.addView(logo, LinearLayout.LayoutParams(dp(112), dp(112)))

        val title = TextView(this).apply {
            text = "SAHU KIRANA"
            setTextColor(Color.WHITE)
            textSize = 25f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f
            gravity = Gravity.CENTER
            alpha = 0f
        }
        val titleParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        titleParams.topMargin = dp(14)
        content.addView(title, titleParams)

        val tagline = TextView(this).apply {
            text = "Roz ka saamaan, ab ghar par!"
            setTextColor(Color.rgb(230, 255, 237))
            textSize = 13f
            gravity = Gravity.CENTER
            alpha = 0f
        }
        val taglineParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        taglineParams.topMargin = dp(7)
        content.addView(tagline, taglineParams)

        overlay.addView(
            content,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER
            )
        )
        root.addView(
            overlay,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        splashView = overlay

        logo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(650).start()
        title.animate().alpha(1f).setStartDelay(250).setDuration(550).start()
        tagline.animate().alpha(1f).setStartDelay(450).setDuration(550).start()
    }

    private fun showStoreAfterSplash() {
        val overlay = splashView ?: run {
            webView.animate().alpha(1f).setDuration(250).start()
            return
        }
        splashView = null
        webView.animate().alpha(1f).setDuration(350).start()
        overlay.animate().alpha(0f).setDuration(350).withEndAction {
            (overlay.parent as? FrameLayout)?.removeView(overlay)
        }.start()
    }

    // NOTIFICATION PERMISSION
    private fun requestNotificationPermission() {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    NOTIFICATION_REQUEST
                )
            }
        }
    }

    // HANDLE ALL PERMISSION RESULTS
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when (requestCode) {
            GEO_REQUEST -> {
                val granted = grantResults.any { it == PackageManager.PERMISSION_GRANTED }
                geoCallback?.invoke(geoOrigin, granted, false)
                geoCallback = null
                geoOrigin = null
            }
            WEB_PERMISSION_REQUEST -> {
                val request = pendingWebPermission
                pendingWebPermission = null
                if (request != null) {
                    val allGranted =
                        permissions.isNotEmpty() &&
                        grantResults.size == permissions.size &&
                        grantResults.all { it == PackageManager.PERMISSION_GRANTED }
                    if (allGranted) request.grant(request.resources) else request.deny()
                }
            }
        }
    }

    // FILE PICKER RESULT
    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == FILE_REQUEST) {
            val result = if (resultCode == Activity.RESULT_OK) {
                WebChromeClient.FileChooserParams.parseResult(resultCode, data)
            } else null
            fileCallback?.onReceiveValue(result)
            fileCallback = null
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        fileCallback?.onReceiveValue(null)
        fileCallback = null
        pendingWebPermission?.deny()
        pendingWebPermission = null
        if (::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }
}