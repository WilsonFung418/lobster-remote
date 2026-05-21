package com.lobsterremote.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

class ShakeDetectorReceiver : BroadcastReceiver(), SensorEventListener {

    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var lastShakeTime: Long = 0
    private var shakeCount = 0

    companion object {
        private const val SHAKE_THRESHOLD = 15.0f
        private const val SHAKE_COUNT_THRESHOLD = 5
        private const val SHAKE_TIME_WINDOW = 1000L // 1 second
        private var listener: OnShakeListener? = null
    }

    interface OnShakeListener {
        fun onShake()
    }

    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                startListening(context)
            }
        }
    }

    private fun startListening(context: Context) {
        sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        accelerometer?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun setOnShakeListener(listener: OnShakeListener) {
        ShakeDetectorReceiver.listener = listener
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return

        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]

        val acceleration = sqrt((x * x + y * y + z * z).toDouble()).toFloat() - SensorManager.GRAVITY_EARTH

        if (acceleration > SHAKE_THRESHOLD) {
            val now = System.currentTimeMillis()

            if (now - lastShakeTime < SHAKE_TIME_WINDOW) {
                shakeCount++
            } else {
                shakeCount = 1
            }

            lastShakeTime = now

            if (shakeCount >= SHAKE_COUNT_THRESHOLD) {
                shakeCount = 0
                listener?.onShake()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Not used
    }

    fun stop(context: Context) {
        sensorManager?.unregisterListener(this)
    }
}