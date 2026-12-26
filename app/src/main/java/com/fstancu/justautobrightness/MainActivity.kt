package com.fstancu.justautobrightness

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var lightSensor: Sensor? = null
    private lateinit var statusText: TextView
    private lateinit var curveInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        }

        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }

        statusText = TextView(this).apply {
            textSize = 16f
            text = getString(R.string.waiting_for_sensor)
            setPadding(0, 0, 0, 32)
        }
        layout.addView(statusText)

        val permBtn = Button(this).apply {
            text = getString(R.string.grant_write_settings)
            setOnClickListener {
                if (!Settings.System.canWrite(this@MainActivity)) {
                    val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    startActivity(intent)
                } else {
                    Toast.makeText(
                        this@MainActivity,
                        R.string.permission_already_granted,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        layout.addView(permBtn)

        val label = TextView(this).apply {
            text = getString(R.string.curve_format)
            setPadding(0, 24, 0, 8)
        }
        layout.addView(label)

        curveInput = EditText(this).apply {
            setText(BrightnessCurve.loadRaw(this@MainActivity))
            minLines = 7
        }
        layout.addView(curveInput)

        val saveStartBtn = Button(this).apply {
            text = getString(R.string.save_and_start)
            setOnClickListener {
                if (!Settings.System.canWrite(this@MainActivity)) {
                    Toast.makeText(
                        this@MainActivity,
                        R.string.grant_permission_first,
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnClickListener
                }
                BrightnessCurve.saveRaw(this@MainActivity, curveInput.text.toString())
                startForegroundService(Intent(this@MainActivity, BrightnessService::class.java))
                Toast.makeText(
                    this@MainActivity,
                    R.string.service_started,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        layout.addView(saveStartBtn)

        val stopBtn = Button(this).apply {
            text = getString(R.string.stop_service)
            setOnClickListener {
                stopService(Intent(this@MainActivity, BrightnessService::class.java))
                Toast.makeText(this@MainActivity, R.string.service_stopped, Toast.LENGTH_SHORT).show()
            }
        }
        layout.addView(stopBtn)

        val scroll = ScrollView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setOnApplyWindowInsetsListener { view, insets ->
                val systemBars = getSystemBarInsets(insets)
                view.setPadding(
                    systemBars[0],
                    systemBars[1],
                    systemBars[2],
                    systemBars[3]
                )
                insets
            }
            addView(layout)
        }
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        lightSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_LIGHT) return
        val lux = event.values[0]
        val points = BrightnessCurve.parse(curveInput.text.toString())
        val target = BrightnessCurve.mapLuxToBrightness(lux, points)
        val hasPerm = getString(
            if (Settings.System.canWrite(this)) R.string.permission_yes else R.string.permission_no
        )
        statusText.text = getString(R.string.sensor_status, hasPerm, lux, target)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun enableEdgeToEdge() {
        val isNightMode = (resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            val lightSystemBarAppearance =
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(
                if (isNightMode) 0 else lightSystemBarAppearance,
                lightSystemBarAppearance
            )
        } else {
            @Suppress("DEPRECATION")
            val lightSystemBarFlags = if (isNightMode) 0 else
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                    lightSystemBarFlags
                )
        }
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
    }

    private fun getSystemBarInsets(insets: WindowInsets): IntArray {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val systemBars = insets.getInsets(WindowInsets.Type.systemBars())
            intArrayOf(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
        } else {
            @Suppress("DEPRECATION")
            intArrayOf(
                insets.systemWindowInsetLeft,
                insets.systemWindowInsetTop,
                insets.systemWindowInsetRight,
                insets.systemWindowInsetBottom
            )
        }
    }
}