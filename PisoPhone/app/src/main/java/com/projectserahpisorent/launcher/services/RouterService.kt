package com.projectserahpisorent.launcher.services

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log
import com.projectserahpisorent.launcher.utils.PrefsHelper
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class RouterService : Service() {

    companion object {
        const val ACTION_POLL_STATUS     = "com.projectserahpisorent.POLL_STATUS"
        const val ACTION_DISCONNECT      = "com.projectserahpisorent.DISCONNECT"
        const val ACTION_COIN_REJECTED   = "com.projectserahpisorent.COIN_REJECTED"

        private const val TAG = "RouterService"
        private const val POLL_INTERVAL_MS = 8_000L // Fast polling for initial sync
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var pollJob: Job? = null
    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(5, TimeUnit.SECONDS)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_POLL_STATUS -> startPolling()
            ACTION_DISCONNECT  -> {
                stopPolling()
                disconnectFromWifi5()
            }
        }
        return START_NOT_STICKY
    }

    private fun disconnectFromWifi5() {
        scope.launch {
            val ip = PrefsHelper.getRouterIp(applicationContext)
            // WiFi5-Soft Logout/Disconnect endpoints
            val logoutEndpoints = listOf(
                "/logout",
                "/index.php?logout=1",
                "/status?logout=1",
                "/cgi-bin/logout",
                "/api/v1/logout"
            )
            
            for (path in logoutEndpoints) {
                try {
                    val req = Request.Builder().url("http://$ip$path").get().build()
                    client.newCall(req).execute().use { _ ->
                        Log.d(TAG, "Logout request sent to $path")
                    }
                } catch (e: Exception) {}
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }

    private fun pollStatus() {
        scope.launch {
            val ip = PrefsHelper.getRouterIp(applicationContext)
            
            // Aggressive scan of all possible data sources on the router
            val endpoints = listOf(
                "/", // Scrape the main page (highly likely to have the green timer)
                "/index.php",
                "/status", 
                "/api/status", 
                "/get_time", 
                "/api/v1/status",
                "/status.php",
                "/cgi-bin/status"
            )
            
            for (path in endpoints) {
                try {
                    val req = Request.Builder().url("http://$ip$path").get().build()
                    client.newCall(req).execute().use { response ->
                        if (response.code in 200..399) {
                            val body = response.body?.string() ?: ""
                            val seconds = parseRemaining(body)
                            if (seconds != null && seconds > 0) {
                                Log.d(TAG, "Sync SUCCESS at $path: $seconds seconds")
                                SessionManager.updateRemaining(applicationContext, seconds)
                                return@launch // Stop scanning once we find a valid time
                            }
                        }
                    }
                } catch (e: Exception) {
                    // Fail silently and try next endpoint
                }
            }
        }
    }

    private fun parseRemaining(body: String): Long? {
        // ULTIMATE Master Scraper for WiFi5-Soft:
        // 1. Logs are always inside <table> / <td> tags. 
        // 2. We remove anything that looks like a log entry before searching.
        val cleanBody = body.replace(Regex("""<tr.*?>.*?</tr>""", RegexOption.DOT_MATCHES_ALL), "")
        
        // 3. Search for HH:MM:SS patterns in the remaining clean text.
        val hmsRegex = Regex("""(\d{1,2}):(\d{1,2}):(\d{1,2})(?!\s*[AP]M)""", RegexOption.IGNORE_CASE)
        
        val matches = hmsRegex.findAll(cleanBody)
        for (match in matches) {
            val h = match.groupValues[1].toLongOrNull() ?: 0L
            val m = match.groupValues[2].toLongOrNull() ?: 0L
            val s = match.groupValues[3].toLongOrNull() ?: 0L
            val total = (h * 3600) + (m * 60) + s
            if (total > 0 && total < 86400) return total // Filter out impossible times
        }

        // Fallback to JSON parsing if no HTML time pattern found
        try {
            val json = JSONObject(body)
            val keys = listOf("time", "duration", "seconds", "remaining", "remaining_time", "left", "minute")
            for (key in keys) {
                if (json.has(key)) {
                    val v = json.optLong(key, -1L)
                    if (v > 0) return if (key == "minute") v * 60 else v
                }
            }
        } catch (e: Exception) {}

        return null
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                pollStatus()
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private fun stopPolling() { pollJob?.cancel(); pollJob = null }

    private fun handleDisconnect() {
        stopPolling()
        SessionManager.endSession(applicationContext)
    }
}
