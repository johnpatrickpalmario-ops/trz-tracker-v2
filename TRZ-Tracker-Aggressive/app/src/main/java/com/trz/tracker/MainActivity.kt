package com.trz.tracker

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
import android.view.animation.TranslateAnimation
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

class MainActivity : Activity() {
    private val red = Color.rgb(255, 20, 35)
    private val white = Color.WHITE
    private val muted = Color.rgb(175, 179, 187)
    private val prefs by lazy { getSharedPreferences("trz_aggressive_records", MODE_PRIVATE) }
    private lateinit var root: FrameLayout
    private lateinit var content: LinearLayout
    private lateinit var car: EditText
    private lateinit var speed: EditText
    private lateinit var voltage: EditText
    private lateinit var duration: EditText
    private lateinit var note: EditText
    private lateinit var history: LinearLayout
    private lateinit var timerText: TextView
    private lateinit var lapList: LinearLayout
    private var timerStarted = 0L
    private var elapsedBefore = 0L
    private var running = false
    private val laps = mutableListOf<Long>()
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable { override fun run() { if (running) { timerText.text = format(elapsedBefore + SystemClock.elapsedRealtime() - timerStarted); handler.postDelayed(this, 35) } } }

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); window.statusBarColor = Color.BLACK; window.navigationBarColor = Color.BLACK; showTracker() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun text(value: String, size: Float, color: Int = white, bold: Boolean = false): TextView = TextView(this).apply { text = value; textSize = size; setTextColor(color); if (bold) typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); gravity = Gravity.CENTER_VERTICAL }
    private fun panel(): GradientDrawable = GradientDrawable().apply { setColor(Color.argb(218, 12, 13, 16)); cornerRadius = dp(16).toFloat(); setStroke(dp(1), Color.argb(130, 160, 165, 175)) }
    private fun base(title: String): LinearLayout {
        root = FrameLayout(this)
        root.setBackgroundResource(R.drawable.trz_background)
        val scroll = ScrollView(this).apply { isFillViewport = true; clipToPadding = false; setPadding(dp(15), dp(18), dp(15), dp(30)) }
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        scroll.addView(content)
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        val heading = text("TRZ  /  $title", 23f, white, true).apply { gravity = Gravity.CENTER; setShadowLayer(12f, 0f, 0f, red); letterSpacing = .08f }
        content.addView(heading, LinearLayout.LayoutParams(-1, dp(48)))
        val sub = text("TAMIYA RACING ZONE     •     PERFORMANCE LOG", 10f, muted, true).apply { gravity = Gravity.CENTER; letterSpacing = .12f }
        content.addView(sub, LinearLayout.LayoutParams(-1, dp(28)))
        setContentView(root)
        return content
    }
    private fun spacer(h: Int) { content.addView(View(this), LinearLayout.LayoutParams(1, dp(h))) }
    private fun label(s: String): TextView = text(s, 13f, red, true).apply { letterSpacing = .1f; setPadding(dp(4), 0, 0, dp(3)) }
    private fun framedButton(caption: String, action: () -> Unit) {
        val box = FrameLayout(this).apply { setBackgroundResource(R.drawable.trz_button); isClickable = true; isFocusable = true }
        val t = text(caption, 18f, white, true).apply { gravity = Gravity.CENTER; letterSpacing = .08f; setShadowLayer(8f, 0f, 0f, red) }
        box.addView(t, FrameLayout.LayoutParams(-1, -1))
        box.setOnClickListener { val a = AlphaAnimation(.65f, 1f).apply { duration = 220 }; box.startAnimation(a); action() }
        content.addView(box, LinearLayout.LayoutParams(-1, dp(66)).apply { setMargins(0, dp(4), 0, dp(4)) })
    }
    private fun tabs(active: String) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        listOf("TRACKER", "TIMER").forEach { name ->
            val b = TextView(this).apply { text = name; gravity = Gravity.CENTER; textSize = 15f; typeface = Typeface.DEFAULT_BOLD; setTextColor(if (name == active) red else white); background = GradientDrawable().apply { setColor(Color.argb(185, 8, 9, 12)); cornerRadius = dp(10).toFloat(); setStroke(dp(1), if (name == active) red else Color.DKGRAY) } }
            row.addView(b, LinearLayout.LayoutParams(0, dp(46), 1f).apply { setMargins(dp(4), 0, dp(4), 0) }); b.setOnClickListener { if (name == "TRACKER") showTracker() else showTimer() }
        }
        content.addView(row, LinearLayout.LayoutParams(-1, dp(52)))
    }
    private fun showTracker() {
        base("TRACKER"); tabs("TRACKER"); spacer(8)
        val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = panel(); setPadding(dp(13), dp(12), dp(13), dp(12)) }
        content.addView(card, LinearLayout.LayoutParams(-1, -2))
        card.addView(label("CAR NAME"))
        car = EditText(this).apply { setSingleLine(true); textSize = 18f; setTextColor(white); setHintTextColor(Color.LTGRAY); hint = "e.g. DASH-1"; inputType = 1; gravity = Gravity.CENTER; background = null; setPadding(dp(8), 0, dp(8), dp(2)) }
        card.addView(makeFrame(car), LinearLayout.LayoutParams(-1, dp(76)))
        val metrics = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("SPEED" to "km/h", "VOLTAGE" to "Volts", "TIME" to "Seconds").forEachIndexed { i, pair ->
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; background = GradientDrawable().apply { setColor(Color.argb(220, 23, 25, 29)); cornerRadius = dp(12).toFloat(); setStroke(dp(1), Color.DKGRAY) }; setPadding(dp(4), dp(7), dp(4), dp(5)) }
            col.addView(text(pair.first, 13f, white, true).apply { gravity = Gravity.CENTER })
            val input = EditText(this).apply { setSingleLine(); gravity = Gravity.CENTER; textSize = 19f; setTextColor(white); setHintTextColor(muted); hint = "0.0"; inputType = 8194; background = null }
            
val frame = FrameLayout(this).apply { setBackgroundResource(R.drawable.input_frame); addView(input, FrameLayout.LayoutParams(-1, -1).apply { setMargins(dp(8), dp(5), dp(8), dp(5)) }) }

            col.addView(frame, LinearLayout.LayoutParams(-1, dp(68))); col.addView(text(pair.second, 11f, muted).apply { gravity = Gravity.CENTER })
            metrics.addView(col, LinearLayout.LayoutParams(0, dp(130), 1f).apply { setMargins(dp(3), dp(8), dp(3), dp(8)) })
            when (i) { 0 -> speed = input; 1 -> voltage = input; else -> duration = input }
        }
        card.addView(metrics)
        card.addView(label("NOTE / DESCRIPTION  •  OPTIONAL"))
        note = EditText(this).apply { hint = "Add run details..."; setHintTextColor(muted); setTextColor(white); textSize = 14f; gravity = Gravity.TOP; minLines = 2; background = GradientDrawable().apply { setColor(Color.argb(170, 0, 0, 0)); cornerRadius = dp(10).toFloat(); setStroke(dp(1), Color.DKGRAY) }; setPadding(dp(12), dp(10), dp(12), dp(10)) }
        card.addView(note, LinearLayout.LayoutParams(-1, dp(66)).apply { setMargins(0, dp(4), 0, dp(8)) })
        framedButton("SAVE RUN") { saveRun() }
        framedButton("CLEAR RECORDS") { AlertDialog.Builder(this).setMessage("Clear all saved run records?").setNegativeButton("CANCEL", null).setPositiveButton("CLEAR") { _, _ -> prefs.edit().remove("records").apply(); showTracker() }.show() }
        val stats = text("BEST SPEED: ${bestSpeed()} km/h       RUNS: ${records().length()}", 13f, white, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(8)) }
        content.addView(stats, LinearLayout.LayoutParams(-1, dp(40)))
        content.addView(text("RUN HISTORY  •  PREVIOUS RECORDS", 14f, white, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(8)) })
        history = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; content.addView(history, LinearLayout.LayoutParams(-1, -2)); renderHistory()
    }
    private fun makeFrame(edit: EditText): View {
        val old = edit.parent as? ViewGroup
        val frame = FrameLayout(this).apply { setBackgroundResource(R.drawable.input_frame); addView(edit, FrameLayout.LayoutParams(-1, -1).apply { setMargins(dp(15), dp(8), dp(15), dp(10)) }) }
        old?.removeView(frame)
        return frame
    }
    private fun records(): JSONArray = try { JSONArray(prefs.getString("records", "[]")) } catch (_: Exception) { JSONArray() }
    private fun bestSpeed(): String { var best = 0.0; val a = records(); for (i in 0 until a.length()) best = maxOf(best, a.optJSONObject(i)?.optDouble("speed", 0.0) ?: 0.0); return String.format(Locale.US, "%.1f", best) }
    private fun saveRun() {
        val c = car.text.toString().trim(); val s = speed.text.toString().toString().toDoubleOrNull(); val v = voltage.text.toString().toDoubleOrNull(); val t = duration.text.toString().toDoubleOrNull()
        if (c.isEmpty()) { car.error = "Enter car name"; return }; if (s == null && v == null && t == null) { speed.error = "Enter at least one measurement"; return }
        val a = records(); a.put(JSONObject().put("car", c).put("speed", s ?: 0.0).put("voltage", v ?: 0.0).put("time", t ?: 0.0).put("note", note.text.toString()).put("date", java.text.SimpleDateFormat("MMM d, yyyy  h:mm a", Locale.getDefault()).format(java.util.Date())))
        prefs.edit().putString("records", a.toString()).apply(); showTracker()
    }
    private fun renderHistory() {
        val a = records(); for (i in a.length() - 1 downTo 0) { val o = a.optJSONObject(i) ?: continue
            val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = GradientDrawable().apply { setColor(Color.argb(218, 12, 13, 16)); cornerRadius = dp(13).toFloat(); setStroke(dp(1), Color.DKGRAY) }; setPadding(dp(13), dp(8), dp(13), dp(8)) }
            box.addView(text(o.optString("car"), 18f, red, true)); box.addView(text(String.format(Locale.US, "%.1f km/h     |     %.2f V     |     %.1f sec", o.optDouble("speed"), o.optDouble("voltage"), o.optDouble("time")), 14f, white, true)); box.addView(text(o.optString("date"), 11f, muted)); if (o.optString("note").isNotBlank()) box.addView(text(o.optString("note"), 12f, muted)); history.addView(box, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(5)) })
        }
    }
    private fun showTimer() {
        base("STOPWATCH"); tabs("TIMER"); spacer(30)
        val gauge = FrameLayout(this).apply { background = GradientDrawable().apply { setColor(Color.argb(220, 8, 9, 12)); cornerRadius = dp(90).toFloat(); setStroke(dp(3), red) }; setPadding(dp(20), dp(35), dp(20), dp(35)) }
        timerText = text(format(elapsedBefore), 42f, white, true).apply { gravity = Gravity.CENTER; setShadowLayer(15f, 0f, 0f, red) }; gauge.addView(timerText, FrameLayout.LayoutParams(-1, dp(95))); content.addView(gauge, LinearLayout.LayoutParams(-1, dp(170)))
        spacer(18); framedButton(if (running) "STOP" else "START") { if (running) stopTimer() else startTimer(); showTimer() }
        framedButton("LAP") { if (running) { laps.add(elapsedBefore + SystemClock.elapsedRealtime() - timerStarted); showTimer() } }
        framedButton("RESET") { running = false; handler.removeCallbacks(tick); elapsedBefore = 0; laps.clear(); showTimer() }
        content.addView(text("LAP HISTORY", 16f, red, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(20), 0, dp(8)) }); lapList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; content.addView(lapList)
        laps.forEachIndexed { i, ms -> lapList.addView(text("LAP ${i + 1}       ${format(ms)}", 16f, white, true).apply { setPadding(dp(18), dp(8), 0, dp(8)); background = panel() }, LinearLayout.LayoutParams(-1, dp(44)).apply { setMargins(0, dp(3), 0, dp(3)) }) }
        if (running) { timerText.text = format(elapsedBefore + SystemClock.elapsedRealtime() - timerStarted); handler.post(tick) }
    }
    private fun startTimer() { if (!running) { timerStarted = SystemClock.elapsedRealtime(); running = true; handler.post(tick) } }
    private fun stopTimer() { if (running) { elapsedBefore += SystemClock.elapsedRealtime() - timerStarted; running = false; handler.removeCallbacks(tick) } }
    private fun format(ms: Long): String { val m = ms / 60000; val s = (ms % 60000) / 1000; val x = ms % 1000; return String.format(Locale.US, "%02d:%02d.%03d", m, s, x) }
    override fun onDestroy() { handler.removeCallbacks(tick); super.onDestroy() }
}
