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
import android.view.ViewGroup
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
            text = "Aștept date de la senzor..."
            setPadding(0, 0, 0, 32)
        }
        layout.addView(statusText)

        val permBtn = Button(this).apply {
            text = "1. Acordă permisiune Modify System Settings"
            setOnClickListener {
                if (!Settings.System.canWrite(this@MainActivity)) {
                    val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    startActivity(intent)
                } else {
                    Toast.makeText(this@MainActivity, "Permisiunea e deja acordată", Toast.LENGTH_SHORT).show()
                }
            }
        }
        layout.addView(permBtn)

        val label = TextView(this).apply {
            text = "\nCurbă (format: lux:brightness 1-255, câte o pereche pe linie):"
            setPadding(0, 24, 0, 8)
        }
        layout.addView(label)

        curveInput = EditText(this).apply {
            setText(BrightnessCurve.loadRaw(this@MainActivity))
            minLines = 7
        }
        layout.addView(curveInput)

        val saveStartBtn = Button(this).apply {
            text = "2. Salvează curba și Pornește serviciul"
            setOnClickListener {
                if (!Settings.System.canWrite(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Acordă întâi permisiunea!", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                BrightnessCurve.saveRaw(this@MainActivity, curveInput.text.toString())
                startForegroundService(Intent(this@MainActivity, BrightnessService::class.java))
                Toast.makeText(this@MainActivity, "Serviciu pornit / actualizat", Toast.LENGTH_SHORT).show()
            }
        }
        layout.addView(saveStartBtn)

        val stopBtn = Button(this).apply {
            text = "Oprește serviciul"
            setOnClickListener {
                stopService(Intent(this@MainActivity, BrightnessService::class.java))
                Toast.makeText(this@MainActivity, "Serviciu oprit", Toast.LENGTH_SHORT).show()
            }
        }
        layout.addView(stopBtn)

        val scroll = ScrollView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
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
        val hasPerm = if (Settings.System.canWrite(this)) "DA" else "NU"
        statusText.text = "Permisiune scriere: $hasPerm\nSenzor: %.1f lux\nTarget brightness: %d / 255".format(lux, target)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}