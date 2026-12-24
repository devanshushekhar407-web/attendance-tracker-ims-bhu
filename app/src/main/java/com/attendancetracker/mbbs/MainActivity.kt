package com.attendancetracker.mbbs

import android.Manifest
import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.content.pm.PackageManager
import android.widget.Toast
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private val prefs by lazy { getSharedPreferences("attendance_tracker", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReminderScheduler.schedule(this)
        webView = WebView(this)
        setContentView(webView)
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.allowFileAccess = true
        webView.settings.allowContentAccess = false
        webView.webViewClient = WebViewClient()
        webView.webChromeClient = WebChromeClient()
        webView.addJavascriptInterface(AttendanceBridge(), "AndroidAttendance")
        webView.loadUrl("file:///android_asset/attendance_tracker.html")
    }

    inner class AttendanceBridge {
        @JavascriptInterface
        fun getSavedState(): String {
            val data = prefs.getString("data", "{}") ?: "{}"
            val group = prefs.getString("group", "A") ?: "A"
            return JSONObject().put("data", JSONObject(data)).put("group", group).toString()
        }

        @JavascriptInterface
        fun saveState(data: String, group: String, enabled: Boolean, time: String) {
            prefs.edit()
                .putString("data", data)
                .putString("group", group)
                .putBoolean("enabled", enabled)
                .putString("time", time)
                .apply()
            ReminderScheduler.schedule(this@MainActivity)
        }

        @JavascriptInterface
        fun isReminderEnabled(): String = prefs.getBoolean("enabled", false).toString()

        @JavascriptInterface
        fun getReminderTime(): String = prefs.getString("time", "07:00") ?: "07:00"

        @JavascriptInterface
        fun requestNotificationPermission() {
            runOnUiThread {
                if (Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 42)
                } else {
                    ReminderScheduler.schedule(this@MainActivity)
                    Toast.makeText(this@MainActivity, "Morning attendance reminder enabled", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 42 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            ReminderScheduler.schedule(this)
            Toast.makeText(this, "Morning attendance reminder enabled", Toast.LENGTH_SHORT).show()
        }
    }
}
