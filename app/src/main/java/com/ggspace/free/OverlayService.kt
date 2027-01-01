package com.ggspace.free

import android.app.*
import android.content.*
import android.graphics.*
import android.media.AudioManager
import android.os.IBinder
import android.provider.Settings
import android.view.*
import android.widget.*
import kotlinx.coroutines.*
import kotlin.math.abs

class CrossView(c: Context) : View(c) {
    var s = State()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val cx = width / 2f; val cy = height / 2f; val r = s.size * d / 2
        p.color = COLORS[s.color]; p.alpha = (s.alpha * 255).toInt(); p.strokeWidth = s.thick * d
        p.style = if (s.shape == 1) Paint.Style.FILL else Paint.Style.STROKE
        when (s.shape) {
            0 -> { canvas.drawLine(cx - r, cy, cx + r, cy, p); canvas.drawLine(cx, cy - r, cx, cy + r, p) }
            1 -> canvas.drawCircle(cx, cy, r / 3, p)
            else -> { canvas.drawCircle(cx, cy, r, p); canvas.drawPoint(cx, cy, p) }
        }
    }
}

class OverlayService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val wm by lazy { getSystemService(WindowManager::class.java) }
    private var cross: CrossView? = null
    private var panel: View? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("gg", "GG Panel", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, "gg").setSmallIcon(R.drawable.ic_logo)
            .setContentTitle("GG SPACE paneli açık").build())
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        val view = CrossView(this)
        val side = (80 * resources.displayMetrics.density).toInt()
        val lp = params(side, side, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE).apply {
            gravity = Gravity.CENTER
            alpha = 0.8f // Android 12+ daha opak katmanda dokunuşu engeller
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        wm.addView(view, lp)
        cross = view
        scope.launch {
            Repository(applicationContext).state.collect {
                view.s = it; view.visibility = if (it.on) View.VISIBLE else View.GONE
                lp.x = it.x.toInt(); lp.y = it.y.toInt()
                wm.updateViewLayout(view, lp); view.invalidate()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (panel == null && cross != null) showPanel()
        return START_NOT_STICKY
    }

    private fun params(w: Int, h: Int, extra: Int) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or extra,
        PixelFormat.TRANSLUCENT
    )

    private fun showPanel() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xDD141A33.toInt()) }
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val head = TextView(this).apply { text = "GG"; textSize = 20f; setTextColor(COLORS[0]); setPadding(32, 20, 32, 20) }
        val lp = params(-2, -2, 0).apply { gravity = Gravity.TOP or Gravity.START; y = 200 }
        fun button(label: String, action: () -> Unit) =
            body.addView(Button(this).apply { text = label; setOnClickListener { action() } })
        fun volume(dir: Int) = getSystemService(AudioManager::class.java)
            .adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI)
        button("Nişangâh aç/kapat") { scope.launch { Repository(applicationContext).update { it.copy(on = !it.on) } } }
        button("Ses +") { volume(AudioManager.ADJUST_RAISE) }
        button("Ses −") { volume(AudioManager.ADJUST_LOWER) }
        button("Paneli gizle") { panel?.let(wm::removeView); panel = null }
        button("Tümünü durdur") { stopSelf() }
        var startX = 0f; var startY = 0f; var originX = 0; var originY = 0; var moved = false
        head.setOnTouchListener { v, e ->
            val dx = e.rawX - startX; val dy = e.rawY - startY
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { startX = e.rawX; startY = e.rawY; originX = lp.x; originY = lp.y; moved = false }
                MotionEvent.ACTION_MOVE -> if (moved || abs(dx) > 16 || abs(dy) > 16) {
                    moved = true; lp.x = originX + dx.toInt(); lp.y = originY + dy.toInt(); wm.updateViewLayout(box, lp)
                }
                MotionEvent.ACTION_UP -> if (!moved) {
                    v.performClick(); body.visibility = if (body.visibility == View.GONE) View.VISIBLE else View.GONE
                }
            }
            true
        }
        box.addView(head); box.addView(body)
        wm.addView(box, lp); panel = box
    }

    override fun onDestroy() {
        scope.cancel()
        panel?.let(wm::removeView); cross?.let(wm::removeView)
        super.onDestroy()
    }
}
