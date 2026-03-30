package com.example.sensorstream

import android.app.Activity
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import kotlin.concurrent.thread
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class MainActivity : Activity(), SensorEventListener {

    private lateinit var sensorManager: SensorManager
    private var udpSocket: DatagramSocket? = null
    private lateinit var accelText: TextView
    private lateinit var gyroText: TextView
    private lateinit var ipInput: EditText
    private lateinit var startButton: Button

    private var serverIP: String? = null
    private val serverPort = 5005

    private var accelData = ""
    private var gyroData = ""
    private var isStreaming = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        accelText = findViewById(R.id.accelText)
        gyroText = findViewById(R.id.gyroText)
        ipInput = findViewById(R.id.ipInput)
        startButton = findViewById(R.id.startButton)

        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        udpSocket = DatagramSocket()

        startButton.setOnClickListener {
            val enteredIP = ipInput.text.toString().trim()
            if (enteredIP.isNotEmpty()) {
                serverIP = enteredIP
                isStreaming = true
                Toast.makeText(this, "Streaming to $serverIP:$serverPort", Toast.LENGTH_SHORT).show()
                registerSensors()
            } else {
                Toast.makeText(this, "Please enter Jetson IP first!", Toast.LENGTH_SHORT).show()
            }
        }

        Log.i("DEBUG", "App started and UI ready")
    }

    private fun registerSensors() {
        val linAccel = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        val gyro = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

        if (linAccel != null) {
            sensorManager.registerListener(this, linAccel, SensorManager.SENSOR_DELAY_GAME)
            Log.i("DEBUG", "Linear Acceleration registered")
        } else {
            accelText.text = "No linear acceleration sensor found!"
        }

        if (gyro != null) {
            sensorManager.registerListener(this, gyro, SensorManager.SENSOR_DELAY_GAME)
            Log.i("DEBUG", "Gyroscope registered")
        } else {
            gyroText.text = "No gyroscope found!"
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (!isStreaming || serverIP.isNullOrEmpty()) return
        event?.let {
            val msg: String

            when (it.sensor.type) {
                Sensor.TYPE_LINEAR_ACCELERATION -> {
                    accelData = "X=${"%.2f".format(it.values[0])}, " +
                            "Y=${"%.2f".format(it.values[1])}, " +
                            "Z=${"%.2f".format(it.values[2])}"
                    msg = "LINACCEL,$accelData"
                    runOnUiThread { accelText.text = accelData }
                }

                Sensor.TYPE_GYROSCOPE -> {
                    gyroData = "X=${"%.2f".format(it.values[0])}, " +
                            "Y=${"%.2f".format(it.values[1])}, " +
                            "Z=${"%.2f".format(it.values[2])}"
                    msg = "GYRO,$gyroData"
                    runOnUiThread { gyroText.text = gyroData }
                }

                else -> return
            }

            thread {
                try {
                    val packet = DatagramPacket(
                        msg.toByteArray(),
                        msg.length,
                        InetAddress.getByName(serverIP),
                        serverPort
                    )
                    udpSocket?.send(packet)
                } catch (e: Exception) {
                    Log.e("UDP_ERROR", e.toString())
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
        isStreaming = false
    }
}