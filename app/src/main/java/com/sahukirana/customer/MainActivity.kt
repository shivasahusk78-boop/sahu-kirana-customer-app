package com.sahukirana.customer

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Bundle
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.view.View
import android.view.WindowInsets
import android.webkit.*
import android.widget.FrameLayout
import android.widget.ProgressBar

class MainActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var progress: ProgressBar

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
    private const val APP_URL = "https://fantastic-souffle-27b01e.netlify.app/"
