package com.example.aracpaneli

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import android.webkit.GeolocationPermissions
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.TextView

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var titleView: TextView
    private lateinit var artistView: TextView
    private lateinit var playBtn: Button
    private lateinit var permBtn: Button
    private lateinit var webView: WebView

    private val ticker = object : Runnable {
        override fun run() {
            updateMusic()
            handler.postDelayed(this, 1000)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_main)

        titleView = findViewById(R.id.songTitle)
        artistView = findViewById(R.id.songArtist)
        playBtn = findViewById(R.id.btnPlay)
        permBtn = findViewById(R.id.btnPermission)
        webView = findViewById(R.id.mapView)

        findViewById<Button>(R.id.btnPrev).setOnClickListener {
            activeController()?.transportControls?.skipToPrevious()
        }
        findViewById<Button>(R.id.btnNext).setOnClickListener {
            activeController()?.transportControls?.skipToNext()
        }
        playBtn.setOnClickListener {
            val c = activeController()
            if (c != null) {
                if (c.playbackState?.state == PlaybackState.STATE_PLAYING) {
                    c.transportControls.pause()
                } else {
                    c.transportControls.play()
                }
            }
        }
        permBtn.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        findViewById<Button>(R.id.btnReload).setOnClickListener {
            webView.loadUrl(mapUrl())
        }
        findViewById<Button>(R.id.btnMapsApp).setOnClickListener {
            val i = packageManager.getLaunchIntentForPackage("com.google.android.apps.maps")
            if (i != null) startActivity(i)
        }

        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.setGeolocationEnabled(true)
        webView.settings.userAgentString =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
        webView.webViewClient = WebViewClient()
        webView.webChromeClient = object : WebChromeClient() {
            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                callback?.invoke(origin, true, false)
            }
        }

        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ), 1
            )
        }
        webView.loadUrl(mapUrl())
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        webView.loadUrl(mapUrl())
    }

    override fun onResume() {
        super.onResume()
        handler.post(ticker)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
    }

    @Suppress("DEPRECATION")
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
        }
    }

    private fun mapUrl(): String {
        var extra = ""
        try {
            val lm = getSystemService(LOCATION_SERVICE) as LocationManager
            var best: android.location.Location? = null
            for (p in lm.getProviders(true)) {
                val l = lm.getLastKnownLocation(p)
                if (l != null && (best == null || l.time > best.time)) best = l
            }
            if (best != null) {
                extra = "&center=${best.latitude},${best.longitude}&zoom=15"
            }
        } catch (e: SecurityException) {
            // konum izni yoksa varsayılan görünüm
        }
        return "https://www.google.com/maps/@?api=1&map_action=map&layer=traffic$extra"
    }

    private fun hasListenerAccess(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?: return false
        return flat.contains(packageName)
    }

    private fun activeController(): MediaController? {
        if (!hasListenerAccess()) return null
        return try {
            val msm = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
            val list = msm.getActiveSessions(ComponentName(this, MediaListener::class.java))
            list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                ?: list.firstOrNull()
        } catch (e: SecurityException) {
            null
        }
    }

    private fun updateMusic() {
        if (!hasListenerAccess()) {
            permBtn.visibility = View.VISIBLE
            titleView.text = "Müzik kontrolü için izin ver"
            artistView.text = ""
            return
        }
        permBtn.visibility = View.GONE
        val c = activeController()
        if (c == null) {
            titleView.text = "Müzik çalmıyor"
            artistView.text = "Spotify / YouTube Music'ten bir şey başlat"
            playBtn.text = "OYNAT"
            return
        }
        val md = c.metadata
        titleView.text = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Bilinmeyen parça"
        artistView.text = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: ""
        playBtn.text =
            if (c.playbackState?.state == PlaybackState.STATE_PLAYING) "DURDUR" else "OYNAT"
    }
}
