package com.sahukirana.customer

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Build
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
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var progress: ProgressBar
    private lateinit var rootLayout: FrameLayout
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

        // The exact live Netlify site used by the customer app.
        private const val APP_URL =
            "https://sahu-kirana-customer-app-1a61.netlify.app/"

        private const val APP_HOST =
            "sahu-kirana-customer-app-1a61.netlify.app"
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.rgb(7, 92, 42)
        window.navigationBarColor = Color.rgb(7, 92, 42)

        rootLayout = FrameLayout(this)

        rootLayout.setOnApplyWindowInsetsListener { view, insets ->
            val top: Int
            val bottom: Int

            if (Build.VERSION.SDK_INT >= 30) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                top = bars.top
                bottom = bars.bottom
            } else {
                @Suppress("DEPRECATION")
                run {
                    top = insets.systemWindowInsetTop
                    bottom = insets.systemWindowInsetBottom
                }
            }

            view.setPadding(0, top, 0, bottom)
            insets
        }

        webView = WebView(this).apply {
            alpha = 0f
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            setGeolocationEnabled(true)

            // Always request the current site content rather than relying on
            // an old WebView cache after a Netlify deployment.
            cacheMode = WebSettings.LOAD_NO_CACHE

            setSupportZoom(false)
            builtInZoomControls = false
            displayZoomControls = false
            textZoom = 100
            useWideViewPort = true
            loadWithOverviewMode = false
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }

        webView.webViewClient = object : WebViewClient() {

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return false

                // Keep the app's own Netlify site inside the app.
                if (uri.scheme == "https" && uri.host == APP_HOST) {
                    return false
                }

                // Open external links in the phone browser.
                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                    true
                } catch (_: Exception) {
                    true
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)

                // Do not force a viewport override here. The website's own
                // responsive viewport should control its layout.
                showStoreAfterSplash()
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    showStoreAfterSplash()
                    Toast.makeText(
                        this@MainActivity,
                        "Internet connection check karke app dobara kholen.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }

            override fun onReceivedHttpError(
                view: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceResponse?
            ) {
                super.onReceivedHttpError(view, request, errorResponse)
            }
        }

        webView.webChromeClient = object : WebChromeClient() {

            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progress.progress = newProgress
                progress.visibility =
                    if (newProgress >= 100) View.GONE else View.VISIBLE
            }

            // Website location permission.
            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                if (origin == null || !isAllowedAppOrigin(origin)) {
                    callback?.invoke(origin, false, false)
                    return
                }

                val fineGranted =
                    checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
                        PackageManager.PERMISSION_GRANTED
                val coarseGranted =
                    checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
                        PackageManager.PERMISSION_GRANTED

                if (fineGranted || coarseGranted) {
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

            // Website camera and microphone permissions.
            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return

                runOnUiThread {
                    if (!isAllowedAppOrigin(request.origin.toString())) {
                        request.deny()
                        return@runOnUiThread
                    }

                    val androidPermissions = mutableListOf<String>()

                    for (resource in request.resources) {
                        when (resource) {
                            PermissionRequest.RESOURCE_VIDEO_CAPTURE ->
                                androidPermissions.add(Manifest.permission.CAMERA)

                            PermissionRequest.RESOURCE_AUDIO_CAPTURE ->
                                androidPermissions.add(Manifest.permission.RECORD_AUDIO)

                            else -> {
                                request.deny()
                                return@runOnUiThread
                            }
                        }
                    }

                    val needed = androidPermissions.distinct().filter {
                        checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
                    }

                    if (needed.isEmpty()) {
                        request.grant(request.resources)
                    } else {
                        pendingWebPermission = request
                        requestPermissions(
                            needed.toTypedArray(),
                            WEB_PERMISSION_REQUEST
                        )
                    }
                }
            }

            // File, document and photo upload picker.
            override fun onShowFileChooser(
                view: WebView?,
                callback: ValueCallback<Array<Uri>>?,
                params: FileChooserParams?
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback

                val chooserIntent = try {
                    params?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    }
                } catch (_: Exception) {
                    Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    }
                }

                return try {
                    startActivityForResult(
                        Intent.createChooser(chooserIntent, "Select File or Photo"),
                        FILE_REQUEST
                    )
                    true
                } catch (_: Exception) {
                    fileCallback?.onReceiveValue(null)
                    fileCallback = null
                    false
                }
            }
        }

        progress = ProgressBar(
            this,
            null,
            android.R.attr.progressBarStyleHorizontal
        ).apply {
            max = 100
            progress = 0
        }

        rootLayout.addView(
            webView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        rootLayout.addView(
            progress,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dp(3),
                Gravity.TOP
            )
        )

        showBrandSplash(rootLayout)
        setContentView(rootLayout)
        rootLayout.requestApplyInsets()

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState)
        }
        if (webView.url.isNullOrEmpty()) {
            webView.loadUrl(APP_URL)
        }

        requestNotificationPermission()
    }

    private fun isAllowedAppOrigin(origin: String): Boolean {
        return try {
            val uri = Uri.parse(origin)
            uri.scheme == "https" && uri.host == APP_HOST
        } catch (_: Exception) {
            false
        }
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
        ).apply {
            topMargin = dp(14)
        }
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
        ).apply {
            topMargin = dp(7)
        }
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

        logo.animate().alpha(1f).scaleX(1f).scaleY(1f)
            .setDuration(650).start()
        title.animate().alpha(1f).setStartDelay(250)
            .setDuration(550).start()
        tagline.animate().alpha(1f).setStartDelay(450)
            .setDuration(550).start()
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

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                NOTIFICATION_REQUEST
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        when (requestCode) {
            GEO_REQUEST -> {
                val granted =
                    grantResults.any { it == PackageManager.PERMISSION_GRANTED }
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
                        grantResults.all {
                            it == PackageManager.PERMISSION_GRANTED
                        }

                    if (allGranted) {
                        request.grant(request.resources)
                    } else {
                        request.deny()
                    }
                }
            }
        }
    }

    @Deprecated("Deprecated in Android")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == FILE_REQUEST) {
            val result = if (resultCode == Activity.RESULT_OK) {
                WebChromeClient.FileChooserParams.parseResult(resultCode, data)
            } else {
                null
            }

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

    override fun onSaveInstanceState(outState: Bundle) {
        if (::webView.isInitialized) {
            webView.saveState(outState)
        }
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        fileCallback?.onReceiveValue(null)
        fileCallback = null

        pendingWebPermission?.deny()
        pendingWebPermission = null

        geoCallback?.invoke(geoOrigin, false, false)
        geoCallback = null
        geoOrigin = null

        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.webChromeClient = null
            webView.webViewClient = WebViewClient()
            webView.destroy()
        }

        super.onDestroy()
    }
}
