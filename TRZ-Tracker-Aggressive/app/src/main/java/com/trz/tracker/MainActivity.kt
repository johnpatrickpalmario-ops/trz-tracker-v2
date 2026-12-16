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
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val red = Color.rgb(255, 18, 35)
    private val green = Color.rgb(42, 230, 45)
    private val white = Color.WHITE
    private val muted = Color.rgb(175, 180, 190)
    private val prefs by lazy { getSharedPreferences("trz_aggressive_records", MODE_PRIVATE) }

    private lateinit var root: FrameLayout
    private lateinit var content: LinearLayout
    private lateinit var carSpinner: Spinner
    private lateinit var speed: EditText
    private lateinit var voltage: EditText
    private lateinit var duration: EditText
    private lateinit var note: EditText
    private lateinit var history: LinearLayout
    private lateinit var timerText: TextView
    private lateinit var lapList: LinearLayout

    private var cars = mutableListOf("Black Saber")
    private var timerStarted = 0L
    private var elapsedBefore = 0L
    private var running = false
    private val laps = mutableListOf<Long>()
    private val handler = Handler(Looper.getMainLooper())

    private val tick = object : Runnable {
        override fun run() {
            if (running && ::timerText.isInitialized) {
                timerText.text = format(currentElapsed())
                handler.postDelayed(this, 35)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        cars = loadCars()
        showTracker()
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun text(value: String, size: Float, color: Int = white, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
        }

    private fun rounded(fill: Int, stroke: Int = Color.DKGRAY, radius: Int = 14): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), stroke)
        }

    private fun panel(): GradientDrawable = rounded(Color.argb(225, 5, 6, 9), Color.argb(210, 210, 25, 42), 17)

    private fun base(title: String) {
        root = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(20, 22, 28), Color.BLACK, Color.rgb(35, 5, 10)))
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(dp(13), dp(10), dp(13), dp(24))
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        scroll.addView(content)
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))
        content.addView(text("TRZ  /  TRACKER", 25f, white, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = .10f
            setShadowLayer(13f, 0f, 0f, red)
        }, LinearLayout.LayoutParams(-1, dp(52)))
        content.addView(text("TAMIYA RACING ZONE     •     PERFORMANCE LOG", 10f, muted, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = .12f
        }, LinearLayout.LayoutParams(-1, dp(27)))
        addTabs(title)
        setContentView(root)
    }

    private fun addTabs(active: String) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        listOf("TRACKER", "TIMER").forEach { name ->
            val selected = name == active
            val tab = TextView(this).apply {
                text = if (name == "TRACKER") "◉  TRACKER" else "◴  TIMER"
                gravity = Gravity.CENTER
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (selected) white else muted)
                background = rounded(if (selected) Color.rgb(125, 0, 13) else Color.argb(220, 5, 6, 9), if (selected) red else Color.DKGRAY, 13)
            }
            row.addView(tab, LinearLayout.LayoutParams(0, dp(50), 1f).apply { setMargins(dp(4), dp(5), dp(4), dp(5)) })
            tab.setOnClickListener { if (name == "TRACKER") showTracker() else showTimer() }
        }
        content.addView(row, LinearLayout.LayoutParams(-1, dp(58)))
    }

    private fun label(s: String): TextView = text(s, 13f, red, true).apply {
        letterSpacing = .10f
        setPadding(dp(3), dp(3), 0, dp(4))
    }

    private fun addSpace(height: Int) { content.addView(View(this), LinearLayout.LayoutParams(1, dp(height))) }

    private fun editField(hintText: String, inputType: Int, size: Float = 18f): EditText = EditText(this).apply {
        hint = hintText
        setSingleLine(true)
        textSize = size
        setTextColor(white)
        setHintTextColor(muted)
        gravity = Gravity.CENTER
        this.inputType = inputType
        background = null
        setPadding(dp(5), 0, dp(5), 0)
    }

    private fun inputFrame(edit: EditText): FrameLayout = FrameLayout(this).apply {
        background = rounded(Color.argb(190, 0, 0, 0), Color.DKGRAY, 10)
        addView(edit, FrameLayout.LayoutParams(-1, -1).apply { setMargins(dp(8), dp(4), dp(8), dp(4)) })
    }

    private fun showTracker() {
        base("TRACKER")
        addSpace(8)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = panel()
            setPadding(dp(12), dp(10), dp(12), dp(12))
        }
        content.addView(card, LinearLayout.LayoutParams(-1, -2))
        card.addView(label("🚘  CAR NAME"))
        val carRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        carSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, cars)
        }
        val carFrame = FrameLayout(this).apply {
            background = rounded(Color.argb(190, 0, 0, 0), Color.DKGRAY, 10)
            addView(carSpinner, FrameLayout.LayoutParams(-1, -1).apply { setMargins(dp(8), dp(3), dp(5), dp(3)) })
        }
        carRow.addView(carFrame, LinearLayout.LayoutParams(0, dp(52), 1f))
        val addCar = TextView(this).apply {
            text = "+"; textSize = 29f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setTextColor(white)
            background = rounded(Color.rgb(170, 0, 16), red, 10)
            setOnClickListener { addCarDialog() }
        }
        carRow.addView(addCar, LinearLayout.LayoutParams(dp(48), dp(48)).apply { setMargins(dp(7), 0, 0, 0) })
        card.addView(carRow)

        val metrics = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        val metricInputs = mutableListOf<EditText>()
        listOf("SPEED" to "km/h", "VOLTAGE" to "V", "TIME" to "sec").forEach { pair ->
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                background = rounded(Color.argb(235, 10, 11, 15), Color.rgb(100, 103, 111), 12)
                setPadding(dp(4), dp(7), dp(4), dp(6))
            }
            col.addView(text(pair.first, 13f, white, true).apply { gravity = Gravity.CENTER })
            val input = editField("0.0", 8194, 18f)
            metricInputs.add(input)
            col.addView(inputFrame(input), LinearLayout.LayoutParams(-1, dp(62)))
            col.addView(text(pair.second, 11f, muted).apply { gravity = Gravity.CENTER })
            metrics.addView(col, LinearLayout.LayoutParams(0, dp(130), 1f).apply { setMargins(dp(3), dp(8), dp(3), dp(8)) })
        }
        speed = metricInputs[0]; voltage = metricInputs[1]; duration = metricInputs[2]
        card.addView(metrics)
        card.addView(label("✎  NOTE / DESCRIPTION"))
        note = EditText(this).apply {
            hint = "Add run details..."; setHintTextColor(muted); setTextColor(white); textSize = 14f
            gravity = Gravity.TOP; minLines = 2; background = rounded(Color.argb(180, 0, 0, 0), Color.DKGRAY, 10)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        card.addView(note, LinearLayout.LayoutParams(-1, dp(64)).apply { setMargins(0, dp(3), 0, dp(5)) })
        addSpace(8)
        framedButton("▣   SAVE RUN", true) { saveRun() }
        framedButton("▤   CLEAR RECORDS", false) { confirmClearRecords() }
        val stats = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; background = panel(); setPadding(dp(8), dp(8), dp(8), dp(8)) }
        stats.addView(text("🏆  BEST SPEED\n${bestSpeed()} km/h", 14f, white, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, dp(62), 1f))
        stats.addView(View(this).apply { setBackgroundColor(Color.DKGRAY) }, LinearLayout.LayoutParams(dp(1), dp(42)))
        stats.addView(text("⚑  RUNS\n${records().length()}", 14f, white, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, dp(62), 1f))
        content.addView(stats, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(7), 0, dp(10)) })
        content.addView(text("▰  RUN HISTORY  •  PREVIOUS RECORDS", 14f, white, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(8)) })
        history = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(history, LinearLayout.LayoutParams(-1, -2))
        renderHistory()
    }

    private fun framedButton(caption: String, primary: Boolean, action: () -> Unit) {
        val box = FrameLayout(this).apply { background = rounded(if (primary) Color.rgb(145, 0, 16) else Color.rgb(45, 47, 53), if (primary) red else Color.DKGRAY, 12); isClickable = true; isFocusable = true }
        box.addView(text(caption, 18f, white, true).apply { gravity = Gravity.CENTER; if (primary) setShadowLayer(9f, 0f, 0f, red) }, FrameLayout.LayoutParams(-1, -1))
        box.setOnClickListener { box.startAnimation(AlphaAnimation(.65f, 1f).apply { duration = 180 }); action() }
        content.addView(box, LinearLayout.LayoutParams(-1, dp(if (primary) 66 else 60)).apply { setMargins(dp(3), dp(4), dp(3), dp(5)) })
    }

    private fun addCarDialog() {
        val field = EditText(this).apply { hint = "Enter car name" }
        AlertDialog.Builder(this).setTitle("ADD CAR").setView(field).setNegativeButton("CANCEL", null)
            .setPositiveButton("ADD") { _, _ ->
                val name = field.text.toString().trim()
                if (name.isNotEmpty() && !cars.contains(name)) { cars.add(name); saveCars(); showTracker(); carSpinner.setSelection(cars.indexOf(name)) }
            }.show()
    }

    private fun loadCars(): MutableList<String> {
        val saved = try { JSONArray(prefs.getString("cars", "[\"Black Saber\"]")) } catch (_: Exception) { JSONArray() }
        val result = mutableListOf<String>()
        for (i in 0 until saved.length()) saved.optString(i).takeIf { it.isNotBlank() }?.let { result.add(it) }
        if (result.isEmpty()) result.add("Black Saber")
        return result
    }

    private fun saveCars() { val array = JSONArray(); cars.forEach { array.put(it) }; prefs.edit().putString("cars", array.toString()).apply() }
    private fun records(): JSONArray = try { JSONArray(prefs.getString("records", "[]")) } catch (_: Exception) { JSONArray() }

    private fun bestSpeed(): String {
        var best = 0.0; val array = records()
        for (i in 0 until array.length()) best = maxOf(best, array.optJSONObject(i)?.optDouble("speed", 0.0) ?: 0.0)
        return String.format(Locale.US, "%.2f", best)
    }

    private fun saveRun() {
        val carName = carSpinner.selectedItem?.toString()?.trim().orEmpty()
        val s = speed.text.toString().toDoubleOrNull(); val v = voltage.text.toString().toDoubleOrNull(); val t = duration.text.toString().toDoubleOrNull()
        if (carName.isEmpty()) { Toast.makeText(this, "Add or select a car first", Toast.LENGTH_SHORT).show(); return }
        if (s == null && v == null && t == null) { speed.error = "Enter at least one measurement"; return }
        val array = records()
        array.put(JSONObject().put("car", carName).put("speed", s ?: 0.0).put("voltage", v ?: 0.0).put("time", t ?: 0.0)
            .put("note", note.text.toString()).put("date", SimpleDateFormat("MMM d, yyyy  h:mm a", Locale.getDefault()).format(Date())))
        prefs.edit().putString("records", array.toString()).apply(); showTracker()
    }

    private fun confirmClearRecords() {
        AlertDialog.Builder(this).setTitle("CLEAR RECORDS").setMessage("Delete all saved run records?")
            .setNegativeButton("CANCEL", null).setPositiveButton("CLEAR") { _, _ -> prefs.edit().remove("records").apply(); showTracker() }.show()
    }

    private fun renderHistory() {
        val array = records()
        for (i in array.length() - 1 downTo 0) {
            val item = array.optJSONObject(i) ?: continue
            val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = rounded(Color.argb(225, 5, 6, 9), Color.rgb(110, 25, 35), 13); setPadding(dp(12), dp(8), dp(12), dp(8)) }
            box.addView(text(item.optString("car"), 18f, red, true))
            box.addView(text(String.format(Locale.US, "%.1f km/h     |     %.2f V     |     %.1f sec", item.optDouble("speed"), item.optDouble("voltage"), item.optDouble("time")), 14f, white, true))
            box.addView(text(item.optString("date"), 11f, muted))
            if (item.optString("note").isNotBlank()) box.addView(text(item.optString("note"), 12f, muted))
            history.addView(box, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(4), 0, dp(5)) })
        }
    }

    private fun showTimer() {
        base("TIMER"); addSpace(16)
        val gauge = FrameLayout(this).apply { background = rounded(Color.argb(235, 0, 0, 0), red, 22); setPadding(dp(12), dp(15), dp(12), dp(15)) }
        timerText = text(format(currentElapsed()), 43f, white, true).apply { gravity = Gravity.CENTER; letterSpacing = .02f; setShadowLayer(13f, 0f, 0f, red) }
        gauge.addView(timerText, FrameLayout.LayoutParams(-1, dp(100)))
        content.addView(gauge, LinearLayout.LayoutParams(-1, dp(132)))
        addSpace(10)
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
        addTimerControl(controls, if (running) "■ STOP" else "▶ START", if (running) red else green) { if (running) stopTimer() else startTimer(); showTimer() }
        addTimerControl(controls, "⚑ LAP", Color.DKGRAY) { if (running) { laps.add(currentElapsed()); showTimer() } }
        addTimerControl(controls, "↻ RESET", Color.DKGRAY) { running = false; handler.removeCallbacks(tick); timerStarted = 0L; elapsedBefore = 0L; laps.clear(); showTimer() }
        content.addView(controls, LinearLayout.LayoutParams(-1, dp(58)))
        val lapHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(10), dp(9), dp(10), dp(9)); background = panel() }
        lapHeader.addView(text("🏁  LAP TIMES", 16f, white, true), LinearLayout.LayoutParams(0, dp(34), 1f))
        lapHeader.addView(text("LAPS: ${laps.size}", 12f, muted, true))
        content.addView(lapHeader, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(12), 0, dp(4)) })
        lapList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = rounded(Color.argb(220, 0, 0, 0), Color.rgb(120, 20, 32), 12); setPadding(dp(10), dp(5), dp(10), dp(5)) }
        content.addView(lapList, LinearLayout.LayoutParams(-1, -2)); renderLaps()
        val best = laps.minOrNull(); val average = if (laps.isNotEmpty()) laps.average().toLong() else 0L
        val bestLabel = if (best != null) format(best) else "--:--.---"
        val averageLabel = if (laps.isNotEmpty()) format(average) else "--:--.---"
        val stats = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; background = panel(); setPadding(dp(5), dp(8), dp(5), dp(8)) }
        stats.addView(text("🏆  BEST LAP\n$bestLabel", 13f, green, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, dp(62), 1f))
        stats.addView(View(this).apply { setBackgroundColor(Color.DKGRAY) }, LinearLayout.LayoutParams(dp(1), dp(42)))
        stats.addView(text("◷  AVERAGE\n$averageLabel", 13f, white, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, dp(62), 1f))
        content.addView(stats, LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, dp(8), 0, dp(12)) })
    }

    private fun addTimerControl(parent: LinearLayout, caption: String, color: Int, action: () -> Unit) {
        val button = TextView(this).apply {
            text = caption; textSize = 13f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; setTextColor(white)
            background = rounded(if (color == red || color == green) color else Color.rgb(45, 47, 53), if (color == red || color == green) color else Color.DKGRAY, 10)
            setOnClickListener { action() }
        }
        parent.addView(button, LinearLayout.LayoutParams(0, dp(48), 1f).apply { setMargins(dp(3), dp(3), dp(3), dp(3)) })
    }

    private fun startTimer() { if (!running) { timerStarted = SystemClock.elapsedRealtime(); running = true; handler.removeCallbacks(tick); handler.post(tick) } }
    private fun stopTimer() { if (running) { elapsedBefore = currentElapsed(); running = false; handler.removeCallbacks(tick) } }
    private fun currentElapsed(): Long = if (running) elapsedBefore + SystemClock.elapsedRealtime() - timerStarted else elapsedBefore

    private fun renderLaps() {
        if (!::lapList.isInitialized) return
        lapList.removeAllViews()
        if (laps.isEmpty()) {
            lapList.addView(text("No lap times yet. Start the timer and tap LAP.", 13f, muted).apply { gravity = Gravity.CENTER; setPadding(dp(4), dp(12), dp(4), dp(12)) })
            return
        }
        laps.forEachIndexed { index, lap ->
            val previous = if (index == 0) 0L else laps[index - 1]
            val split = lap - previous
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(5), dp(8), dp(5), dp(8)) }
            row.addView(text("LAP ${index + 1}", 14f, red, true), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(text("SPLIT  ${format(split)}", 12f, muted, true))
            row.addView(text("   ${format(lap)}", 13f, white, true))
            lapList.addView(row, LinearLayout.LayoutParams(-1, -2))
            if (index < laps.lastIndex) lapList.addView(View(this).apply { setBackgroundColor(Color.rgb(45, 45, 50)) }, LinearLayout.LayoutParams(-1, dp(1)))
        }
    }

    private fun format(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val minutes = safe / 60000L
        val seconds = (safe % 60000L) / 1000L
        val millis = safe % 1000L
        return String.format(Locale.US, "%02d:%02d.%03d", minutes, seconds, millis)
    }
}
