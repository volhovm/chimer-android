package dev.volhovm.chimer

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.graphics.Color
import android.os.Bundle
import android.text.format.DateFormat
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** The list of chimes. Each change is saved and scheduled at once. */
class MainActivity : Activity() {
    private lateinit var store: Store
    private lateinit var list: LinearLayout
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
    private val nextFormat = DateTimeFormatter.ofPattern("EEE HH:mm")

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        // A force stop clears all alarms of the app, and no broadcast tells the app about it. Opening the app repairs them.
        Scheduler.scheduleAll(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(text("Add chime", 22f).apply { setOnClickListener { pickTime(LocalTime.of(9, 0)) { add(it) } } })
            addView(View(this@MainActivity), LinearLayout.LayoutParams(0, 0, 1f))
            addView(text("Test bell", 22f).apply { setOnClickListener { BellService.ring(this@MainActivity, 1) } })
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                view.setPadding(dp(24) + bars.left, dp(24) + bars.top, dp(24) + bars.right, dp(24) + bars.bottom)
                insets
            }
            addView(buttons)
            addView(ScrollView(this@MainActivity).apply { addView(list) }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        }
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        list.removeAllViews()
        val now = ZonedDateTime.now()
        store.chimes.sortedBy { it.time }.forEach { list.addView(row(it, now)) }
    }

    private fun row(chime: Chime, now: ZonedDateTime): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, dp(24), 0, dp(8))

        addView(LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(text(chime.time.format(timeFormat), 48f, dim = !chime.enabled).apply {
                setOnClickListener { pickTime(chime.time) { update(chime.copy(time = it)) } }
            })
            addView(View(this@MainActivity), LinearLayout.LayoutParams(0, 0, 1f))
            addView(Switch(this@MainActivity).apply {
                isChecked = chime.enabled
                setOnCheckedChangeListener { _, on -> update(chime.copy(enabled = on)) }
            })
        })

        addView(LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            DayOfWeek.entries.forEach { day ->
                addView(text(day.getDisplayName(TextStyle.NARROW, Locale.getDefault()), 22f, dim = day !in chime.days).apply {
                    setPadding(0, dp(8), dp(20), dp(8))
                    setOnClickListener {
                        update(chime.copy(days = if (day in chime.days) chime.days - day else chime.days + day))
                    }
                })
            }
        })

        addView(LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(text("Strikes", 18f, dim = true).apply { setPadding(0, dp(8), dp(16), dp(8)) })
            (1..MAX_STRIKES).forEach { n ->
                addView(text("$n", 22f, dim = n != chime.strikes).apply {
                    setPadding(0, dp(8), dp(20), dp(8))
                    setOnClickListener { update(chime.copy(strikes = n)) }
                })
            }
            addView(View(this@MainActivity), LinearLayout.LayoutParams(0, 0, 1f))
            addView(text("Delete", 18f, dim = true).apply { setOnClickListener { confirmDelete(chime) } })
        })

        val next = chime.nextAfter(now)
        addView(text(if (next == null) "Does not ring" else "Next: ${next.format(nextFormat)}", 16f, dim = true))
    }

    private fun text(value: String, size: Float, dim: Boolean = false) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(if (dim) Color.GRAY else Color.WHITE)
    }

    private fun pickTime(initial: LocalTime, onPick: (LocalTime) -> Unit) {
        TimePickerDialog(this, { _, hour, minute -> onPick(LocalTime.of(hour, minute)) }, initial.hour, initial.minute, DateFormat.is24HourFormat(this)).show()
    }

    private fun add(time: LocalTime) {
        val id = (store.chimes.maxOfOrNull { it.id } ?: 0) + 1
        update(Chime(id, time, DayOfWeek.entries.toSet(), strikes = 1, enabled = true))
    }

    /** Saves the chime, replacing the chime with the same id, and sets its alarm. */
    private fun update(chime: Chime) {
        store.chimes = store.chimes.filter { it.id != chime.id } + chime
        Scheduler.schedule(this, chime)
        render()
    }

    private fun confirmDelete(chime: Chime) {
        AlertDialog.Builder(this)
            .setMessage("Delete the chime at ${chime.time.format(timeFormat)}?")
            .setPositiveButton("Delete") { _, _ ->
                Scheduler.cancel(this, chime.id)
                store.chimes = store.chimes.filter { it.id != chime.id }
                render()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private companion object {
        const val MAX_STRIKES = 3
    }
}
