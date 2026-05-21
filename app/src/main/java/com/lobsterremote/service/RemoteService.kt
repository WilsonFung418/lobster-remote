package com.lobsterremote.service

import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Base64
import android.view.Display
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.google.gson.Gson
import com.lobsterremote.LobsterRemoteApp
import com.lobsterremote.MainActivity
import com.lobsterremote.R
import com.lobsterremote.model.CommandResult
import com.lobsterremote.model.RawCommand
import com.lobsterremote.model.RemoteCommand
import okhttp3.*
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.TimeUnit

class RemoteService : Service() {

    private var webSocket: WebSocket? = null
    private var mediaProjection: MediaProjection? = null
    private var accessibilityService: LobsterAccessibilityService? = null
    private var notificationService: NotificationInterceptorService? = null

    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(30, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()
    private val taskQueue = ConcurrentLinkedQueue<RemoteCommand>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isProcessing = false

    private var gatewayUrl: String = ""
    private var authToken: String = ""

    companion object {
        var projectionResultCode: Int = 0
        var projectionResultData: Intent? = null

        private const val NOTIFICATION_ID = 1001
    }

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIFICATION_ID, createNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        gatewayUrl = intent?.getStringExtra("gateway_url") ?: ""
        authToken = intent?.getStringExtra("auth_token") ?: ""

        if (gatewayUrl.isNotEmpty()) {
            connectWebSocket()
        }

        // Setup media projection if we have results
        if (projectionResultCode != 0 && projectionResultData != null) {
            setupMediaProjection()
        }

        processQueue()
        return START_STICKY
    }

    private fun createNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, LobsterRemoteApp.CHANNEL_ID)
            .setContentTitle("🦐 Lobster Remote Active")
            .setContentText("Connected and ready to receive commands")
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun connectWebSocket() {
        val wsUrl = if (gatewayUrl.startsWith("http")) {
            gatewayUrl.replace("http", "ws") + "/ws"
        } else {
            "ws://$gatewayUrl/ws"
        }

        val request = Request.Builder()
            .url(wsUrl)
            .addHeader("Authorization", "Bearer $authToken")
            .build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                saveConnected(true)
                sendResult(CommandResult(null, true, null, mapOf("status" to "connected")))
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleMessage(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                saveConnected(false)
                // Reconnect after delay
                mainHandler.postDelayed({ connectWebSocket() }, 5000)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                saveConnected(false)
            }
        })
    }

    private fun handleMessage(text: String) {
        try {
            val rawCommand = gson.fromJson(text, RawCommand::class.java)
            val command = rawCommand.toRemoteCommand()
            taskQueue.add(command)
            processQueue()
        } catch (e: Exception) {
            sendResult(CommandResult(null, false, "Invalid JSON: ${e.message}"))
        }
    }

    private fun processQueue() {
        if (isProcessing || taskQueue.isEmpty()) return

        isProcessing = true
        val command = taskQueue.poll()

        mainHandler.post {
            try {
                executeCommand(command)
            } catch (e: Exception) {
                sendResult(CommandResult(command.id, false, e.message))
            }
            isProcessing = false
            processQueue()
        }
    }

    private fun executeCommand(command: RemoteCommand) {
        when (command) {
            is RemoteCommand.OpenApp -> openApp(command.packageName)
            is RemoteCommand.Tap -> tap(command.x, command.y)
            is RemoteCommand.Type -> type(command.text)
            is RemoteCommand.Scroll -> scroll(command.direction)
            is RemoteCommand.Screenshot -> takeScreenshot()
            is RemoteCommand.SendNotification -> showNotification(command.title, command.text)
            is RemoteCommand.Dial -> dial(command.number)
            is RemoteCommand.Unknown -> sendResult(CommandResult(command.id, false, "Unknown action: ${command.action}"))
        }
    }

    private fun openApp(packageName: String) {
        try {
            val intent = packageManager.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                sendResult(CommandResult(null, true, null, mapOf("action" to "open_app", "package" to packageName)))
            } else {
                sendResult(CommandResult(null, false, "App not found: $packageName"))
            }
        } catch (e: Exception) {
            sendResult(CommandResult(null, false, e.message))
        }
    }

    private fun tap(x: Int, y: Int) {
        accessibilityService?.performTap(x, y)
            ?: sendResult(CommandResult(null, false, "Accessibility service not available"))
    }

    private fun type(text: String) {
        accessibilityService?.performType(text)
            ?: sendResult(CommandResult(null, false, "Accessibility service not available"))
    }

    private fun scroll(direction: String) {
        accessibilityService?.performScroll(direction)
            ?: sendResult(CommandResult(null, false, "Accessibility service not available"))
    }

    private fun takeScreenshot() {
        val bitmap = captureScreen()
        if (bitmap != null) {
            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            val base64 = Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
            sendResult(CommandResult(null, true, null, mapOf("screenshot" to base64)))
            bitmap.recycle()
        } else {
            sendResult(CommandResult(null, false, "Failed to capture screen"))
        }
    }

    private fun captureScreen(): Bitmap? {
        if (mediaProjection == null) return null

        try {
            val displayMetrics = resources.displayMetrics
            val width = displayMetrics.widthPixels
            val height = displayMetrics.heightPixels

            val virtualDisplay = mediaProjection!!.createVirtualDisplay(
                "LobsterRemote", width, height,
                displayMetrics.densityDpi,
                android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                null, null, null
            )

            // Capture using surface
            // This is simplified - real implementation would use ImageReader
            val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            // Return placeholder for now - real implementation needs ImageReader
            return null
        } catch (e: Exception) {
            return null
        }
    }

    private fun showNotification(title: String, text: String) {
        val notification = NotificationCompat.Builder(this, LobsterRemoteApp.CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_notification)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        notificationManager.notify(System.currentTimeMillis().toInt(), notification)

        sendResult(CommandResult(null, true, null, mapOf("action" to "notification")))
    }

    private fun dial(number: String) {
        try {
            val intent = Intent(Intent.ACTION_CALL).apply {
                data = android.net.Uri.parse("tel:$number")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
            sendResult(CommandResult(null, true, null, mapOf("action" to "dial", "number" to number)))
        } catch (e: SecurityException) {
            // Fall back to dial intent if CALL_PHONE not permitted
            val intent = Intent(Intent.ACTION_DIAL).apply {
                data = android.net.Uri.parse("tel:$number")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
            sendResult(CommandResult(null, true, null, mapOf("action" to "dial", "number" to number, "fallback" to true)))
        } catch (e: Exception) {
            sendResult(CommandResult(null, false, e.message))
        }
    }

    private fun sendResult(result: CommandResult) {
        val json = gson.toJson(result)
        webSocket?.send(json)
    }

    private fun setupMediaProjection() {
        if (projectionResultData == null) return

        val mediaProjectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjection = mediaProjectionManager.getMediaProjection(projectionResultCode!!, projectionResultData!!)
    }

    private fun saveConnected(connected: Boolean) {
        getSharedPreferences("lobster_remote", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("connected", connected)
            .apply()
    }

    fun setAccessibilityService(service: LobsterAccessibilityService) {
        this.accessibilityService = service
    }

    fun setNotificationService(service: NotificationInterceptorService) {
        this.notificationService = service
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        webSocket?.close(1000, "Service stopped")
        mediaProjection?.stop()
        super.onDestroy()
    }
}