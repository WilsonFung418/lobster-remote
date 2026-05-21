package com.lobsterremote

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import com.lobsterremote.service.RemoteService
import com.lobsterremote.service.LobsterAccessibilityService
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var gatewayUrlInput: EditText
    private lateinit var authTokenInput: EditText
    private lateinit var autoStartSwitch: Switch
    private lateinit var statusText: TextView
    private lateinit var connectButton: Button
    private lateinit var startServiceButton: Button

    private var mediaProjectionManager: MediaProjectionManager? = null

    companion object {
        private const val PERMISSION_REQUEST_CODE = 1001
        private const val NOTIFICATION_PERMISSION_CODE = 1002
    }

    private val mediaProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            // Store projection result and start service
            RemoteService.projectionResultCode = result.resultCode
            RemoteService.projectionResultData = result.data
            startRemoteService()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initViews()
        loadSettings()
        checkPermissions()
    }

    private fun initViews() {
        gatewayUrlInput = findViewById(R.id.gatewayUrlInput)
        authTokenInput = findViewById(R.id.authTokenInput)
        autoStartSwitch = findViewById(R.id.autoStartSwitch)
        statusText = findViewById(R.id.statusText)
        connectButton = findViewById(R.id.connectButton)
        startServiceButton = findViewById(R.id.startServiceButton)

        connectButton.setOnClickListener { saveAndConnect() }
        startServiceButton.setOnClickListener { requestScreenCapture() }
    }

    private fun loadSettings() {
        val prefs = getSharedPreferences("lobster_remote", Context.MODE_PRIVATE)
        gatewayUrlInput.setText(prefs.getString("gateway_url", ""))
        authTokenInput.setText(prefs.getString("auth_token", ""))
        autoStartSwitch.isChecked = prefs.getBoolean("auto_start", false)
        updateStatus()
    }

    private fun saveSettings() {
        val prefs = getSharedPreferences("lobster_remote", Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString("gateway_url", gatewayUrlInput.text.toString())
            putString("auth_token", authTokenInput.text.toString())
            putBoolean("auto_start", autoStartSwitch.isChecked)
            apply()
        }
    }

    private fun saveAndConnect() {
        saveSettings()
        requestScreenCapture()
    }

    private fun checkPermissions() {
        val permissions = mutableListOf<String>()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (permissions.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, permissions.toTypedArray(), NOTIFICATION_PERMISSION_CODE)
        }

        // Check accessibility service
        if (!isAccessibilityServiceEnabled()) {
            statusText.text = "⚠️ Accessibility service not enabled"
        }

        // Check notification listener
        if (!isNotificationListenerEnabled()) {
            statusText.text = "${statusText.text}\n⚠️ Notification listener not enabled"
        }
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val colonSplitter = android.text.TextUtils.SimpleStringSplitter(':')
        colonSplitter.setString(enabledServices)

        while (colonSplitter.hasNext()) {
            val componentName = colonSplitter.next()
            if (componentName.contains("LobsterAccessibilityService")) {
                return true
            }
        }
        return false
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val packageName = packageName
        val flat = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        return flat.contains(packageName)
    }

    private fun requestScreenCapture() {
        mediaProjectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjectionLauncher.launch(mediaProjectionManager!!.createScreenCaptureIntent())
    }

    private fun startRemoteService() {
        saveSettings()
        val intent = Intent(this, RemoteService::class.java).apply {
            putExtra("gateway_url", gatewayUrlInput.text.toString())
            putExtra("auth_token", authTokenInput.text.toString())
        }
        ContextCompat.startForegroundService(this, intent)
        updateStatus()
    }

    private fun updateStatus() {
        val prefs = getSharedPreferences("lobster_remote", Context.MODE_PRIVATE)
        val connected = prefs.getBoolean("connected", false)
        val gatewayUrl = prefs.getString("gateway_url", "")

        statusText.text = if (connected) {
            "✅ Connected to $gatewayUrl"
        } else {
            "⚠️ Not connected"
        }
    }

    fun openAccessibilitySettings(view: View) {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    fun openNotificationSettings(view: View) {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }
}