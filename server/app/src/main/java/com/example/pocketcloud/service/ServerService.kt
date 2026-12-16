package com.example.pocketcloud.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.pocketcloud.data.FileRepository
import com.example.pocketcloud.data.PreferencesManager
import com.example.pocketcloud.domain.model.ConnectionLog
import com.example.pocketcloud.security.AuthManager
import com.example.pocketcloud.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.InetAddress
import java.net.NetworkInterface

class ServerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var fileRepository: FileRepository
    private lateinit var authManager: AuthManager
    private lateinit var ktorServer: KtorServer

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    companion object {
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "server_service_channel"
        private const val ACTION_STOP = "ACTION_STOP_SERVER"

        private val _isRunning = MutableStateFlow(false)
        val isRunning = _isRunning.asStateFlow()

        private val _serverIp = MutableStateFlow("")
        val serverIp = _serverIp.asStateFlow()

        private val _serverPort = MutableStateFlow(8080)
        val serverPort = _serverPort.asStateFlow()

        private val _connectionLogs = MutableStateFlow<List<ConnectionLog>>(emptyList())
        val connectionLogs = _connectionLogs.asStateFlow()

        private val _serverStartTime = MutableStateFlow(0L)
        val serverStartTime = _serverStartTime.asStateFlow()

        private val _activeConnections = MutableStateFlow(0)
        val activeConnections = _activeConnections.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, ServerService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ServerService::class.java)
            context.stopService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        preferencesManager = PreferencesManager(this)
        fileRepository = FileRepository()
        authManager = AuthManager(preferencesManager)
        ktorServer = KtorServer(preferencesManager, fileRepository, authManager)

        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        startServer()
        return START_STICKY
    }

    private fun startServer() {
        if (_isRunning.value) return

        val port = preferencesManager.getPort()
        _serverPort.value = port
        _serverIp.value = getLocalIpAddress() ?: "Unknown"

        startForeground(NOTIFICATION_ID, createNotification())

        try {
            ktorServer.start(port)
            _isRunning.value = true
            _serverStartTime.value = System.currentTimeMillis()
            acquireLocks()
            
            serviceScope.launch {
                ktorServer.connectionLogs.collect { log ->
                    _connectionLogs.update { current ->
                        (listOf(log) + current).take(50)
                    }

                    _activeConnections.update { it + 1 }
                    // Decrement after 30 s — coerceAtLeast(0) prevents negative values
                    // if the counter was reset by onDestroy() before the delay fires.
                    launch(Dispatchers.IO) {
                        delay(30_000L)
                        _activeConnections.update { (it - 1).coerceAtLeast(0) }
                    }
                    
                    if (preferencesManager.isShowNotificationsEnabled()) {
                        updateNotification("${log.method} ${log.endpoint} from ${log.clientIp}")
                    }
                }
            }
        } catch (e: Exception) {
            _isRunning.value = false
            stopSelf()
        }
    }

    private fun acquireLocks() {
        wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager).run {
            newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PocketCloud::ServerWakeLock").apply {
                // Sin timeout — el lock se libera manualmente en releaseLocks().
                // Un timeout fijo cortaria transferencias largas.
                acquire()
            }
        }
        wifiLock = (getSystemService(Context.WIFI_SERVICE) as WifiManager).run {
            // WIFI_MODE_FULL_LOW_LATENCY mantiene la radio WiFi encendida
            // al maximo rendimiento y evita que Android reduzca la tasa
            // de transferencia durante uploads/downloads largos.
            // FULL_HIGH_PERF fue deprecado en Android 12.
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            else
                @Suppress("DEPRECATION") WifiManager.WIFI_MODE_FULL_HIGH_PERF
            createWifiLock(mode, "PocketCloud::ServerWifiLock").apply { acquire() }
        }
    }

    private fun releaseLocks() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wifiLock?.let { if (it.isHeld) it.release() }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "Server Service Channel",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }

    private fun createNotification(status: String = "Running"): Notification {
        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, notificationIntent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, ServerService::class.java).apply { action = ACTION_STOP }
        val stopPendingIntent = PendingIntent.getService(
            this, 0, stopIntent,
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("PocketCloud Server")
            .setContentText("Status: $status | IP: ${_serverIp.value}:${_serverPort.value}")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop Server", stopPendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(status: String) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, createNotification(status))
    }

    private fun getLocalIpAddress(): String? {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                val addresses = iface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement()
                    if (!addr.isLoopbackAddress && addr.hostAddress?.contains(".") == true) {
                        return addr.hostAddress
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    override fun onDestroy() {
        super.onDestroy()
        ktorServer.stop()
        releaseLocks()
        serviceScope.cancel()
        _isRunning.value = false
        _serverStartTime.value = 0L
        _serverIp.value = ""
        _activeConnections.value = 0
        _serverPort.value = 8080
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
