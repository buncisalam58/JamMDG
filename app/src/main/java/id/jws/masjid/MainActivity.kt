package id.jws.masjid

import android.app.*
import android.content.*
import android.os.*
import android.view.View
import android.view.WindowManager
import android.webkit.*
import java.util.Calendar

class MainActivity : Activity() {
    private lateinit var web: WebView

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        val server = shared(applicationContext)
        web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.mediaPlaybackRequiresUserGesture = false
        web.webViewClient = object : WebViewClient() {
            // Layar TV dilayani langsung dari aplikasi, tidak lewat jaringan
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
                if (r.url.host != "jws.local") return null
                val path = r.url.path ?: "/"
                return try {
                    when {
                        path == "/" -> WebResourceResponse("text/html", "utf-8", assets.open("display.html"))
                        path == "/api/state" -> WebResourceResponse("application/json", "utf-8",
                            server.state().toString().byteInputStream())
                        path.startsWith("/img/") -> WebResourceResponse("image/*", null,
                            java.io.File(filesDir, path.removePrefix("/img/").replace("/", "")).inputStream())
                        else -> null
                    }
                } catch (e: Exception) { null }
            }
        }
        web.webChromeClient = WebChromeClient()
        web.addJavascriptInterface(this, "Android")
        setContentView(web)
        web.loadUrl("http://jws.local/")
        web.requestFocus()
    }

    companion object {
        private var running: Server? = null

        // Satu server per proses; pindah port bila 8080 dipakai aplikasi lain
        fun shared(c: Context): Server = running ?: run {
            for (p in listOf(8080, 8081, 8888, 9090)) {
                try { return Server(c, p).also { it.start(); running = it } } catch (e: java.io.IOException) { }
            }
            Server(c, 0)
        }
    }

    @JavascriptInterface
    fun awake(on: Boolean, wakeAt: String) = runOnUiThread {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            scheduleWake(wakeAt)
        }
    }

    private fun scheduleWake(hm: String) {
        try {
            val (h, m) = hm.split(":").map { it.toInt() }
            val c = Calendar.getInstance()
            c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, m); c.set(Calendar.SECOND, 0)
            if (c.timeInMillis <= System.currentTimeMillis()) c.add(Calendar.DATE, 1)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
            val pi = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), flags)
            (getSystemService(Context.ALARM_SERVICE) as AlarmManager)
                .setAlarmClock(AlarmManager.AlarmClockInfo(c.timeInMillis, pi), pi)
        } catch (e: Exception) { }
    }

    override fun onWindowFocusChanged(f: Boolean) {
        super.onWindowFocusChanged(f)
        if (f) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    override fun onDestroy() { web.destroy(); super.onDestroy() }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED)
            c.startActivity(Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
