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

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun text(value: String, size: Float, color: Int = white, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
        }

    private fun panel(): GradientDrawable = GradientDrawable().apply {
        setColor(Color.argb(225, 5, 6, 9))
        cornerRadius = dp(17).toFloat()
        setStroke(dp(1), Color.argb(210, 210, 25, 42))
    }

    private fun base(title: String): LinearLayout {
        root = FrameLayout(this)
        root.setBackgroundResource(R.drawable.trz_background)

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

        val heading = text("TRZ  /  TRACKER", 25f, white, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = .10f
            setShadowLayer(13f, 0f, 0f, red)
        }
        content.addView(heading, LinearLayout.LayoutParams(-1, dp(52)))

        val sub = text("TAMIYA RACING ZONE     •     PERFORMANCE LOG", 10f, muted, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = .12f
        }
        content.addView(sub, LinearLayout.LayoutParams(-1, dp(27)))
        addTabs(title)
        setContentView(root)
        return content
    }

    private fun addTabs(active: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        listOf("TRACKER", "TIMER").forEach { name ->
            val selected = name == active
            val tab = TextView(this).apply {
                text = if (name == "TRACKER") "◉  TRACKER" else "◴  TIMER"
                gravity = Gravity.CENTER
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (selected) white else muted)
                background = GradientDrawable().apply {
                    setColor(if (selected) Color.rgb(125, 0, 13) else Color.argb(220, 5, 6, 9))
                    cornerRadius = dp(13).toFloat()
                    setStroke(dp(1), if (selected) red else Color.DKGRAY)
                }
            }
            row.addView(tab, LinearLayout.LayoutParams(0, dp(50), 1f).apply {
                setMargins(dp(4), dp(5), dp(4), dp(5))
            })
            tab.setOnClickListener { if (name == "TRACKER") showTracker() else showTimer() }
        }
        content.addView(row, LinearLayout.LayoutParams(-1, dp(58)))
    }

    private fun label(s: String): TextView = text(s, 13f, red, true).apply {
        letterSpacing = .10f
        setPadding(dp(3), dp(3), 0, dp(4))
    }

    private fun addSpace(height: Int) {
        content.addView(View(this), LinearLayout.LayoutParams(1, dp(height)))
    }

    private fun makeFrame(edit: EditText, margins: Int = 8): FrameLayout =
        FrameLayout(this).apply {
            setBackgroundResource(R.drawable.input_frame)
            addView(edit, FrameLayout.LayoutParams(-1, -1).apply {
                setMargins(dp(margins), dp(5), dp(margins), dp(5))
            })
        }

    private fun editField(hintText: String, inputType: Int, size: Float = 18f): EditText =
        EditText(this).apply {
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
        val carRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        carSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, cars)
            background = null
        }
        val carFrame = FrameLayout(this).apply {
            setBackgroundResource(R.drawable.input_frame)
            addView(carSpinner, FrameLayout.LayoutParams(-1, -1).apply {
                setMargins(dp(10), dp(3), dp(5), dp(3))
            })
        }
        carRow.addView(carFrame, LinearLayout.LayoutParams(0, dp(52), 1f))

        val addCar = TextView(this).apply {
            text = "+"
            textSize = 29f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(white)
            background = GradientDrawable().apply {
                setColor(Color.rgb(170, 0, 16))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), red)
            }
            setOnClickListener { addCarDialog() }
        }
        carRow.addView(addCar, LinearLayout.LayoutParams(dp(48), dp(48)).apply {
            setMargins(dp(7), 0, 0, 0)
        })
        card.addView(carRow)

        val metrics = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val metricInputs = mutableListOf<EditText>()
        listOf("SPEED" to "km/h", "VOLTAGE" to "V", "TIME" to "sec").forEach { pair ->
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(Color.argb(235, 10, 11, 15))
                    cornerRadius = dp(12).toFloat()
                    setStroke(dp(1), Color.rgb(100, 103, 111))
                }
                setPadding(dp(4), dp(7), dp(4), dp(6))
            }
            col.addView(text(pair.first, 13f, white, true).apply { gravity = Gravity.CENTER })
            val input = editField("0.0", 8194, 18f)
            metricInputs.add(input)
            col.addView(makeFrame(input, 5), LinearLayout.LayoutParams(-1, dp(62)))
            col.addView(text(pair.second, 11f, muted).apply { gravity = Gravity.CENTER })
            metrics.addView(col, LinearLayout.LayoutParams(0, dp(130), 1f).apply {
                setMargins(dp(3), dp(8), dp(3), dp(8))
            })
        }
        speed = metricInputs[0]
        voltage = metricInputs[1]
        duration = metricInputs[2]
        card.addView(metrics)

        card.addView(label("✎  NOTE / DESCRIPTION"))
        note = EditText(this).apply {
            hint = "Add run details..."
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 14f
            gravity = Gravity.TOP
            minLines = 2
            background = GradientDrawable().apply {
                setColor(Color.argb(180, 0, 0, 0))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), Color.DKGRAY)
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        card.addView(note, LinearLayout.LayoutParams(-1, dp(64)).apply {
            setMargins(0, dp(3), 0, dp(5))
        })

        addSpace(8)
        framedButton("▣   SAVE RUN", true) { saveRun() }
        framedButton("▤   CLEAR RECORDS", false) { confirmClearRecords() }

        val stats = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = panel()
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        stats.addView(text("🏆  BEST SPEED\n${bestSpeed()} km/h", 14f, white, true).apply {
            gravity = Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1f)
        }, LinearLayout.LayoutParams(0, dp(62), 1f))
        val divider = View(this).apply { setBackgroundColor(Color.DKGRAY) }
        stats.addView(divider, LinearLayout.LayoutParams(dp(1), dp(42)))
        stats.addView(text("⚑  RUNS\n${records().length()}", 14f, white, true).apply {
            gravity = Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1f)
        }, LinearLayout.LayoutParams(0, dp(62), 1f))
        content.addView(stats, LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(0, dp(7), 0, dp(10))
        })

        content.addView(text("▰  RUN HISTORY  •  PREVIOUS RECORDS", 14f, white, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(8))
        })
        history = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(history, LinearLayout.LayoutParams(-1, -2))
        renderHistory()
    }

    private fun framedButton(caption: String, primary: Boolean, action: () -> Unit) {
        val box = FrameLayout(this).apply {
            setBackgroundResource(R.drawable.trz_button)
            isClickable = true
            isFocusable = true
        }
        val title = text(caption, 18f, white, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = .06f
            if (primary) setShadowLayer(9f, 0f, 0f, red)
        }
        box.addView(title, FrameLayout.LayoutParams(-1, -1))
        box.setOnClickListener {
            box.startAnimation(AlphaAnimation(.65f, 1f).apply { duration = 180 })
            action()
        }
        content.addView(box, LinearLayout.LayoutParams(-1, dp(if (primary) 66 else 60)).apply {
            setMargins(dp(3), dp(4), dp(3), dp(5))
        })
    }

    private fun addCarDialog() {
        val field = EditText(this).apply { hint = "Enter car name" }
        AlertDialog.Builder(this)
            .setTitle("ADD CAR")
            .setView(field)
            .setNegativeButton("CANCEL", null)
            .setPositiveButton("ADD") { _, _ ->
                val name = field.text.toString().trim()
                if (name.isNotEmpty() && !cars.contains(name)) {
                    cars.add(name)
                    saveCars()
                    showTracker()
                    carSpinner.setSelection(cars.indexOf(name))
                }
            }.show()
    }

    private fun loadCars(): MutableList<String> {
        val saved = try {
            JSONArray(prefs.getString("cars", "[\"Black Saber\"]"))
        } catch (_: Exception) {
            JSONArray()
        }
        val result = mutableListOf<String>()
        for (i in 0 until saved.length()) {
            saved.optString(i).takeIf { it.isNotBlank() }?.let { result.add(it) }
        }
        if (result.isEmpty()) result.add("Black Saber")
        return result
    }

    private fun saveCars() {
        val array = JSONArray()
        cars.forEach { array.put(it) }
        prefs.edit().putString("cars", array.toString()).apply()
    }

    private fun records(): JSONArray = try {
        JSONArray(prefs.getString("records", "[]"))
    } catch (_: Exception) {
        JSONArray()
    }

    private fun bestSpeed(): String {
        var best = 0.0
        val array = records()
        for (i in 0 until array.length()) {
            best = maxOf(best, array.optJSONObject(i)?.optDouble("speed", 0.0) ?: 0.0)
        }
        return String.format(Locale.US, "%.2f", best)
    }

    private fun saveRun() {
        val carName = carSpinner.selectedItem?.toString()?.trim().orEmpty()
        val s = speed.text.toString().toDoubleOrNull()
        val v = voltage.text.toString().toDoubleOrNull()
        val t = duration.text.toString().toDoubleOrNull()

        if (carName.isEmpty()) {
            Toast.makeText(this, "Add or select a car first", Toast.LENGTH_SHORT).show()
            return
        }
        if (s == null && v == null && t == null) {
            speed.error = "Enter at least one measurement"
            return
        }

        val array = records()
        array.put(JSONObject()
            .put("car", carName)
            .put("speed", s ?: 0.0)
            .put("voltage", v ?: 0.0)
            .put("time", t ?: 0.0)
            .put("note", note.text.toString())
            .put("date", SimpleDateFormat("MMM d, yyyy  h:mm a", Locale.getDefault()).format(Date())))
        prefs.edit().putString("records", array.toString()).apply()
        showTracker()
    }

    private fun confirmClearRecords() {
        AlertDialog.Builder(this)
            .setTitle("CLEAR RECORDS")
            .setMessage("Delete all saved run records?")
            .setNegativeButton("CANCEL", null)
            .setPositiveButton("CLEAR") { _, _ ->
                prefs.edit().remove("records").apply()
                showTracker()
            }
            .show()
    }

    private fun renderHistory() {
        val array = records()
        for (i in array.length() - 1 downTo 0) {
            val item = array.optJSONObject(i) ?: continue
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    setColor(Color.argb(225, 5, 6, 9))
                    cornerRadius = dp(13).toFloat()
                    setStroke(dp(1), Color.rgb(110, 25, 35))
                }
                setPadding(dp(12), dp(8), dp(12), dp(8))
            }
            box.addView(text(item.optString("car"), 18f, red, true))
            box.addView(text(
                String.format(Locale.US, "%.1f km/h     |     %.2f V     |     %.1f sec",
                    item.optDouble("speed"), item.optDouble("voltage"), item.optDouble("time")),
                14f, white, true
            ))
            box.addView(text(item.optString("date"), 11f, muted))
            if (item.optString("note").isNotBlank()) {
                box.addView(text(item.optString("note"), 12f, muted))
            }
            history.addView(box, LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(0, dp(4), 0, dp(5))
            })
        }
    }

    private fun showTimer() {
        base("TIMER")
        addSpace(16)

        val gauge = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.argb(235, 0, 0, 0))
                cornerRadius = dp(22).toFloat()
                setStroke(dp(2), red)
            }
            setPadding(dp(12), dp(15), dp(12), dp(15))
        }
        timerText = text(format(currentElapsed()), 43f, white, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = .02f
            setShadowLayer(13f, 0f, 0f, red)
        }
        gauge.addView(timerText, FrameLayout.LayoutParams(-1, dp(100)))
        content.addView(gauge, LinearLayout.LayoutParams(-1, dp(132)))

        addSpace(10)
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        addTimerControl(controls, if (running) "■ STOP" else "▶ START", if (running) red else green) {
            if (running) stopTimer() else startTimer()
            showTimer()
        }
        addTimerControl(controls, "⚑ LAP", Color.DKGRAY) {
            if (running) {
                laps.add(currentElapsed())
                showTimer()
            }
        }
        addTimerControl(controls, "↻ RESET", Color.DKGRAY) {
            running = false
            handler.removeCallbacks(tick)
            timerStarted = 0L
            elapsedBefore = 0L
            laps.clear()
            showTimer()
        }
        content.addView(controls, LinearLayout.LayoutParams(-1, dp(58)))

        val lapHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(9), dp(10), dp(9))
            background = panel()
        }
        lapHeader.addView(text("🏁  LAP TIMES", 16f, white, true), LinearLayout.LayoutParams(0, dp(34), 1f))
        lapHeader.addView(text("LAPS: ${laps.size}", 12f, muted, true))
        content.addView(lapHeader, LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(0, dp(12), 0, dp(4))
        })

        lapList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.argb(220, 0, 0, 0))
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), Color.rgb(120, 20, 32))
            }
            setPadding(dp(10), dp(5), dp(10), dp(5))
        }
        content.addView(lapList, LinearLayout.LayoutParams(-1, -2))
        renderLaps()

        
        val best = laps.minOrNull()
        val average = if (laps.isNotEmpty()) laps.average().toLong() else 0L
        val bestLapLabel = if (best != null) format(best) else "--:--.---"
        val averageLapLabel = if (laps.isNotEmpty()) format(average) else "--:--.---"

        val stats = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = panel()
            setPadding(dp(5), dp(8), dp(5), dp(8))
        }

        val bestLapView = text("🏆 BEST LAP\n$bestLapLabel", 13f, green, true).apply {
            gravity = Gravity.CENTER
        }
        stats.addView(bestLapView, LinearLayout.LayoutParams(0, dp(62), 1f))

        val averageView = text("◷ AVERAGE LAP\n$averageLapLabel", 13f, white, true).apply {
            gravity = Gravity.CENTER
        }
        stats.addView(averageView, LinearLayout.LayoutParams(0, dp(62), 1f))

        content.addView(stats, LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(0, dp(10), 0, dp(15))
        })
    }

    private fun addTimerControl(
        parent: LinearLayout,
        caption: String,
        color: Int,
        action: () -> Unit
    ) {
        val button = TextView(this).apply {
            text = caption
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(white)
            background = GradientDrawable().apply {
                setColor(Color.argb(220, 5, 6, 9))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), color)
            }
            setOnClickListener { action() }
        }

        parent.addView(button, LinearLayout.LayoutParams(0, dp(48), 1f).apply {
            setMargins(dp(3), 0, dp(3), 0)
        })
    }

    private fun currentElapsed(): Long {
        return elapsedBefore + if (running) {
            SystemClock.elapsedRealtime() - timerStarted
        } else {
            0L
        }
    }

    private fun startTimer() {
        if (running) return
        timerStarted = SystemClock.elapsedRealtime()
        running = true
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    private fun stopTimer() {
        if (!running) return
        elapsedBefore = currentElapsed()
        running = false
        handler.removeCallbacks(tick)
    }

    private fun format(ms: Long): String {
        val minutes = ms / 60000
        val seconds = (ms % 60000) / 1000
        val millis = ms % 1000
        return String.format(
            Locale.US,
            "%02d:%02d.%03d",
            minutes,
            seconds,
            millis
        )
    }

    private fun renderLaps() {
        lapList.removeAllViews()

        if (laps.isEmpty()) {
            lapList.addView(
                text("No lap times yet", 13f, muted).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, dp(15), 0, dp(15))
                }
            )
            return
        }

        laps.forEachIndexed { index, lap ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(8), dp(8), dp(8), dp(8))
            }

            row.addView(
                text("LAP ${index + 1}", 14f, white, true),
                LinearLayout.LayoutParams(0, dp(38), 1f)
            )

            row.addView(
                text(format(lap), 15f, green, true)
            )

            lapList.addView(
                row,
                LinearLayout.LayoutParams(-1, -2)
            )
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        super.onDestroy()
    }
}

        val average = if (laps.isNotEmpty()) laps.average().toLong() else 0L
        val bestLapLabel = if (best != null) format(best) else "--:--.---"
        val averageLapLabel = if (laps.isNotEmpty()) format(average) else "--:--.---"

        val stats = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = panel()
            setPadding(dp(5), dp(8), dp(5), dp(8))
        }
        val bestLapView = text("🏆  BEST LAP\n$bestLapLabel", 13f, green, true).apply {
            gravity = Gravity.CENTER
        }
        stats.addView(bestLapView, LinearLay
