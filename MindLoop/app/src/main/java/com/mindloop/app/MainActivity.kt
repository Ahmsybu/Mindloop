package com.mindloop.app

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences(SwitchMonitorService.PREFS, MODE_PRIVATE) }
    private lateinit var noteInput: EditText
    private lateinit var thresholdLabel: TextView
    private var threshold = 5

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        threshold = prefs.getInt(SwitchMonitorService.KEY_THRESHOLD, 5)
        buildScreen()
        requestNotificationPermissionIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        updateStatus()
    }

    private fun buildScreen() {
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(26), dp(22), dp(24))
            setBackgroundColor(0xFFF7F7F2.toInt())
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(content)
        outer.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        content.addView(label("MindLoop", 30, true, 0xFF17251F.toInt()))
        content.addView(label("A small reminder to return to what matters.", 15, false, 0xFF53635B.toInt()).apply {
            setPadding(0, dp(4), 0, dp(22))
        })

        content.addView(label("TODAY'S NOTE", 12, true, 0xFF527364.toInt()))
        noteInput = EditText(this).apply {
            minLines = 3
            maxLines = 5
            gravity = Gravity.TOP
            textSize = 16f
            hint = "What do you want to remember today?"
            setText(prefs.getString(SwitchMonitorService.KEY_NOTE, "Study Spring Boot."))
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setBackgroundColor(0xFFFFFFFF.toInt())
        }
        content.addView(noteInput, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(8)
            bottomMargin = dp(12)
        })

        val saveButton = button("Save today's note") {
            prefs.edit().putString(SwitchMonitorService.KEY_NOTE, noteInput.text.toString().trim()).apply()
            Toast.makeText(this, "Note saved", Toast.LENGTH_SHORT).show()
        }
        content.addView(saveButton)

        content.addView(label("DETECTION", 12, true, 0xFF527364.toInt()).apply {
            setPadding(0, dp(26), 0, dp(4))
        })
        thresholdLabel = label("", 16, true, 0xFF17251F.toInt())
        content.addView(thresholdLabel)
        val seek = SeekBar(this).apply {
            max = 7 // 3..10 transitions
            progress = (threshold - 3).coerceIn(0, 7)
        }
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                threshold = progress + 3
                thresholdLabel.text = "$threshold app switches within 2 minutes"
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {
                prefs.edit().putInt(SwitchMonitorService.KEY_THRESHOLD, threshold).apply()
            }
        })
        content.addView(seek)

        content.addView(label("Reminder cooldown: 30 minutes", 13, false, 0xFF53635B.toInt()).apply {
            setPadding(0, dp(2), 0, dp(16))
        })

        content.addView(label("SETUP", 12, true, 0xFF527364.toInt()))
        val status = label("", 14, false, 0xFF17251F.toInt())
        status.tag = "status"
        content.addView(status.apply { setPadding(0, dp(8), 0, dp(10)) })

        content.addView(button("Enable app-switch detection") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        content.addView(button("Test reminder") {
            SwitchMonitorService.showReminder(this, "This is a test. Your daily note is working.")
        }.apply { setBackgroundColor(0xFFE3EAE5.toInt()); setTextColor(0xFF17251F.toInt()) })

        content.addView(label(
            "Privacy: MindLoop only uses app package names and event times to count switches. " +
                "It does not request permission to read screen content, messages, or keystrokes. " +
                "Your note and settings stay on this phone.",
            12, false, 0xFF53635B.toInt()
        ).apply { setPadding(0, dp(22), 0, dp(8)) })

        setContentView(outer)
        thresholdLabel.text = "$threshold app switches within 2 minutes"
    }

    private fun updateStatus() {
        val component = ComponentName(this, SwitchMonitorService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.split(':')?.any { it.equals(component, ignoreCase = true) } == true
        findViewByIdStatus()?.text = if (enabled) {
            "Detection: ENABLED. Android is allowing MindLoop to observe app-window changes."
        } else {
            "Detection: NOT ENABLED. Tap the button above, find MindLoop, and switch it on."
        }
    }

    private fun findViewByIdStatus(): TextView? {
        fun search(view: android.view.View): TextView? {
            if (view is TextView && view.tag == "status") return view
            if (view is ViewGroup) for (i in 0 until view.childCount) search(view.getChildAt(i))?.let { return it }
            return null
        }
        return search(window.decorView)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 44)
        }
    }

    private fun label(text: String, size: Int, bold: Boolean, color: Int) = TextView(this).apply {
        this.text = text
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun button(text: String, action: () -> Unit) = Button(this).apply {
        this.text = text
        isAllCaps = false
        textSize = 15f
        setOnClickListener { action() }
        layoutParams = LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(8)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
