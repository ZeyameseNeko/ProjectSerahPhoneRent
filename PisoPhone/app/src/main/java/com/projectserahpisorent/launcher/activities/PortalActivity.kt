package com.projectserahpisorent.launcher.activities

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.addCallback
import com.projectserahpisorent.launcher.R
import com.projectserahpisorent.launcher.services.SessionManager
import com.projectserahpisorent.launcher.utils.PrefsHelper

class PortalActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var btnClose: Button

    private var lastScrapedPeso = 0.0
    private var totalSessionPeso = 0 // Tracks the total money for THIS specific portal visit
    private var totalSessionSeconds = 0L // Tracks total time for logging accurately
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())

    private val SCRAPER_JS = """
        (function() {
            /* PHASE 1 — Insert Coin modal peso value */
            var modalSelectors = [
                '.sweet-alert', '#insert-coin-modal',
                '.modal-content', '[class*="insert"]', '[id*="insert"]'
            ];
            for (var i = 0; i < modalSelectors.length; i++) {
                var modal = document.querySelector(modalSelectors[i]);
                if (!modal) continue;
                var txt = modal.innerText || '';
                var pm = txt.match(/[₱P]\s*(\d+\.?\d*)\s*\n?\s*Inserted\s+Coin/i);
                if (pm) {
                    var p = parseFloat(pm[1]);
                    if (p > 0) return 'PESO:' + p;
                }
            }

            /* PHASE 2 — Dashboard timer (HH:MM:SS) — skip tables/lists */
            var walker = document.createTreeWalker(
                document.body, NodeFilter.SHOW_TEXT, null, false
            );
            var node;
            while (node = walker.nextNode()) {
                var parent = node.parentElement;
                if (!parent) continue;
                if (parent.closest('table,td,th,ul,ol,li,[class*="log"],[id*="log"]')) continue;
                var text = node.nodeValue.trim();
                var m = text.match(/^(\d{1,2}):(\d{2}):(\d{2})${'$'}(?!\s*[AaPp][Mm])(?!\s*\d{4})/);
                if (m && m[0] !== '00:00:00') return 'TIME:' + m[0];
            }
            return 'none';
        })();
    """.trimIndent()

    // ─── Scraper loop (every 3 s) ─────────────────────────────────────────────
    private val scraperTask = object : Runnable {
        override fun run() {
            if (isExiting || isFinishing) return
            
            val currentUrl = webView.url ?: ""
            if (currentUrl.contains("page=") && !currentUrl.endsWith("page=dashboard", ignoreCase = true)) {
                handler.postDelayed(this, 3000)
                return
            }

            webView.evaluateJavascript(SCRAPER_JS) { result ->
                if (isExiting || isFinishing) return@evaluateJavascript
                val raw = result.trim('"')
                if (raw != "none") {
                    handleScraperOutput(raw)
                } else {
                    // Modal is gone — check if we have any unlogged session money to commit
                    if (totalSessionPeso > 0) {
                        val totalMins = (totalSessionSeconds / 60).toInt()
                        Log.d("PORTAL_SCRAPER", "Modal gone, logging total: ₱$totalSessionPeso for $totalMins min")
                        SessionManager.logTransaction(this@PortalActivity, totalSessionPeso, totalMins)
                        totalSessionPeso = 0
                        totalSessionSeconds = 0
                    }
                    lastScrapedPeso = 0.0
                }
            }
            handler.postDelayed(this, 3000)
        }
    }

    // ─── Output handler ───────────────────────────────────────────────────────
    private fun handleScraperOutput(output: String) {
        when {
            output.startsWith("PESO:") -> {
                val peso = output.substringAfter("PESO:").toDoubleOrNull() ?: return
                if (peso <= 0) return

                if (peso < lastScrapedPeso) {
                    // This handles if the portal itself resets the counter
                    lastScrapedPeso = 0.0
                }

                if (peso <= lastScrapedPeso) return

                val deltaPeso = peso - lastScrapedPeso
                lastScrapedPeso = peso
                
                // Accumulate the money locally instead of logging immediately
                val deltaInt = Math.round(deltaPeso).toInt()
                totalSessionPeso += deltaInt

                val seconds = (deltaPeso * 300).toLong()
                totalSessionSeconds += seconds
                
                Log.d("PORTAL_SCRAPER", "Detection: +₱$deltaInt (Session Total: ₱$totalSessionPeso)")
                
                // Update the TIME immediately so user can see it on home, 
                // but pass amount=0 so it doesn't log to DB yet.
                SessionManager.startSession(this, seconds, 0)
            }
            output.startsWith("TIME:") -> {
                // Dashboard reached — commit any accumulated money if not already done
                if (totalSessionPeso > 0) {
                    val totalMins = (totalSessionSeconds / 60).toInt()
                    Log.d("PORTAL_SCRAPER", "Dashboard reached, logging total: ₱$totalSessionPeso for $totalMins min")
                    SessionManager.logTransaction(this@PortalActivity, totalSessionPeso, totalMins)
                    totalSessionPeso = 0
                    totalSessionSeconds = 0
                }
                lastScrapedPeso = 0.0
                handleScrapedTime(output.substringAfter("TIME:"))
            }
        }
    }

    private fun handleScrapedTime(timeStr: String) {
        val parts = timeStr.split(":")
        if (parts.size != 3) return
        val h = parts[0].toLongOrNull() ?: 0L
        val m = parts[1].toLongOrNull() ?: 0L
        val s = parts[2].toLongOrNull() ?: 0L
        val totalSeconds = (h * 3600) + (m * 60) + s
        if (totalSeconds > 0) {
            if (!SessionManager.isActive(this)) {
                // No session yet — start one with detected time
                SessionManager.startSession(this, totalSeconds, 0)
            } else {
                // Session exists — just update remaining time
                SessionManager.updateRemaining(this, totalSeconds)
            }
        }
    }

    // ─── Lifecycle ────────────────────────────────────────────────────────────
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_portal)

        webView = findViewById(R.id.webview_portal)
        btnClose = findViewById(R.id.btn_close_portal)
        btnClose.setOnClickListener { handleExit() }

        onBackPressedDispatcher.addCallback(this) {
            if (webView.canGoBack()) webView.goBack()
            else handleExit()
        }

        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?, request: WebResourceRequest?
            ): Boolean = false

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (isExiting || isFinishing) return
                handler.removeCallbacks(scraperTask)
                handler.post(scraperTask)
            }
        }

        val ip = PrefsHelper.getRouterIp(this)
        webView.loadUrl("http://$ip")
        try { sendBroadcast(Intent("com.projectserahpisorent.PORTAL_OPEN")) } catch (e: Exception) { }
    }

    private var isExiting = false

    // ─── Close / Back handler ─────────────────────────────────────────────────
    private fun handleExit() {
        if (isExiting) return
        
        val currentUrl = webView.url ?: ""
        val onSubPage = currentUrl.contains("page=") &&
                !currentUrl.endsWith("page=dashboard", ignoreCase = true)

        if (onSubPage) {
            Log.d("PORTAL", "On subpage, returning to dashboard")
            webView.loadUrl("http://${PrefsHelper.getRouterIp(this)}")
            return
        }

        isExiting = true
        Log.d("PORTAL", "Starting exit sequence...")

        // Final check: if we have session money, commit it now before exiting
        if (totalSessionPeso > 0) {
            val totalMins = (totalSessionSeconds / 60).toInt()
            Log.d("PORTAL", "Exiting, logging final total: ₱$totalSessionPeso for $totalMins min")
            SessionManager.logTransaction(this, totalSessionPeso, totalMins)
            // totals are reset by activity finish
        }

        // If session already active from live scraper, just go home
        if (SessionManager.isActive(this) || SessionManager.isAdminActive(this)) {
            Log.d("PORTAL", "Session already active — skipping exit scrape to prevent double earnings, going home")
            SessionManager.resumeIfNeeded(this) // Ensure timer loop is running
            unlockAndFinish()
            return
        }

        Log.d("PORTAL", "No active session — performing one-shot scrape")
        // No active session yet — do a final one-shot scrape
        webView.evaluateJavascript(SCRAPER_JS) { result ->
            Log.d("PORTAL_SCRAPER", "Exit scan result: $result")
            val raw = result.trim('"')
            var finalSeconds = 0L
            var finalPeso = 0
            val isPeso = raw.startsWith("PESO:")
            val isTime = raw.startsWith("TIME:")

            if (isPeso) {
                val peso = raw.substringAfter("PESO:").toDoubleOrNull() ?: 0.0
                finalPeso = Math.round(peso).toInt()
                finalSeconds = (peso * 300).toLong()
            } else if (isTime) {
                val parts = raw.substringAfter("TIME:").split(":")
                if (parts.size == 3) {
                    val h = parts[0].toLongOrNull() ?: 0L
                    val m = parts[1].toLongOrNull() ?: 0L
                    val s = parts[2].toLongOrNull() ?: 0L
                    finalSeconds = (h * 3600) + (m * 60) + s
                }
            }

            when {
                finalSeconds > 0 && isPeso -> {
                    Log.d("PORTAL", "Starting session: ${finalSeconds}s, ₱$finalPeso")
                    SessionManager.startSession(this, finalSeconds, finalPeso)
                    unlockAndFinish()
                }
                finalSeconds > 0 && isTime -> {
                    if (SessionManager.isActive(this)) {
                        val current = SessionManager.getRemainingSeconds(this)
                        if (finalSeconds > current) {
                            SessionManager.updateRemaining(this, finalSeconds)
                        }
                    } else {
                        SessionManager.startSession(this, finalSeconds, 0)
                    }
                    unlockAndFinish()
                }
                else -> {
                    Log.d("PORTAL", "No session detected, going to LockScreen")
                    startActivity(
                        Intent(this, LockScreenActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                    Intent.FLAG_ACTIVITY_CLEAR_TASK
                        }
                    )
                    finish()
                }
            }
        }
    }

    private fun unlockAndFinish() {
        Log.d("PORTAL", "unlockAndFinish: Stopping scraper and going Home")
        isExiting = true
        handler.removeCallbacks(scraperTask)
        
        try {
            webView.stopLoading()
            webView.loadUrl("about:blank")
        } catch (e: Exception) { }

        SessionManager.resumeIfNeeded(this)

        // The most reliable way to go to the Home screen in Kiosk mode
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        
        try {
            startActivity(homeIntent)
        } catch (e: Exception) {
            Log.e("PORTAL", "Failed to start Home intent: ${e.message}")
            // Fallback to explicit start
            startActivity(Intent(this, LauncherActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            })
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            try { stopLockTask() } catch (e: Exception) { }
            finishAndRemoveTask()
        } else {
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        Log.d("PORTAL", "onResume: isExiting=$isExiting")
        if (isExiting) {
             Log.w("PORTAL", "Resumed while exiting! Re-triggering finish.")
             finish()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(scraperTask)
        try { sendBroadcast(Intent("com.projectserahpisorent.PORTAL_CLOSED")) } catch (e: Exception) { }
        super.onDestroy()
    }
}