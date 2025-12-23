package com.orec.recorder.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.orec.recorder.R
import com.orec.recorder.engine.AudioSourceType
import com.orec.recorder.engine.RecordingConfiguration
import com.orec.recorder.engine.ScreenRecorderEngine
import com.orec.recorder.ui.MainActivity

class RecorderService : Service() {
    
    private lateinit var screenRecorderEngine: ScreenRecorderEngine
    private var mediaProjection: MediaProjection? = null
    private var isServiceRunning = false
    
    private val serviceBinder = RecorderBinder()
    private val mainHandler = Handler(Looper.getMainLooper())
    
    var onRecordingStateChanged: ((Boolean) -> Unit)? = null
    var onRecordingCompleted: ((String) -> Unit)? = null
    var onRecordingErrorOccurred: ((String) -> Unit)? = null
    
    private val mediaProjectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            Log.d(TAG, "MediaProjection stopped by system")
            mainHandler.post {
                if (isServiceRunning) {
                    handleStopRecording()
                }
            }
        }
    }
    
    companion object {
        private const val TAG = "RecorderService"
        
        const val ACTION_START_RECORDING = "com.orec.recorder.START_RECORDING"
        const val ACTION_STOP_RECORDING = "com.orec.recorder.STOP_RECORDING"
        
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        const val EXTRA_VIDEO_WIDTH = "video_width"
        const val EXTRA_VIDEO_HEIGHT = "video_height"
        const val EXTRA_FRAME_RATE = "frame_rate"
        const val EXTRA_VIDEO_BITRATE = "video_bitrate"
        const val EXTRA_AUDIO_SOURCE = "audio_source"
        
        private const val NOTIFICATION_CHANNEL_ID = "screen_recorder_channel"
        private const val NOTIFICATION_ID = 1001
        
        const val BROADCAST_RECORDING_STARTED = "com.orec.recorder.RECORDING_STARTED"
        const val BROADCAST_RECORDING_STOPPED = "com.orec.recorder.RECORDING_STOPPED"
        const val BROADCAST_RECORDING_ERROR = "com.orec.recorder.RECORDING_ERROR"
        const val EXTRA_OUTPUT_PATH = "output_path"
        const val EXTRA_ERROR_MESSAGE = "error_message"
    }
    
    inner class RecorderBinder : Binder() {
        fun getService(): RecorderService = this@RecorderService
    }
    
    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Service onCreate")
        screenRecorderEngine = ScreenRecorderEngine(this)
        
        screenRecorderEngine.onRecordingStarted = {
            Log.d(TAG, "Recording started callback")
            mainHandler.post {
                onRecordingStateChanged?.invoke(true)
            }
        }
        
        screenRecorderEngine.onRecordingStopped = { outputPath ->
            Log.d(TAG, "Recording stopped callback, path: $outputPath")
            mainHandler.post {
                onRecordingCompleted?.invoke(outputPath)
            }
            stopForegroundService()
        }
        
        screenRecorderEngine.onRecordingError = { errorMessage ->
            Log.e(TAG, "Recording error callback: $errorMessage")
            mainHandler.post {
                onRecordingErrorOccurred?.invoke(errorMessage)
            }
            stopForegroundService()
        }
    }
    
    override fun onBind(intent: Intent?): IBinder {
        Log.d(TAG, "Service onBind")
        return serviceBinder
    }
    
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand: action=${intent?.action}")
        
        when (intent?.action) {
            ACTION_START_RECORDING -> handleStartRecording(intent)
            ACTION_STOP_RECORDING -> handleStopRecording()
        }
        return START_NOT_STICKY
    }
    
    private fun handleStartRecording(intent: Intent) {
        Log.d(TAG, "handleStartRecording, isServiceRunning=$isServiceRunning")
        
        if (isServiceRunning) {
            Log.w(TAG, "Service already running, ignoring start request")
            return
        }
        
        createNotificationChannel()
        startForegroundWithNotification()
        
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }
        
        Log.d(TAG, "resultCode=$resultCode, resultData=$resultData")
        
        if (resultData == null) {
            Log.e(TAG, "MediaProjection data is null")
            mainHandler.post {
                onRecordingErrorOccurred?.invoke("MediaProjection data is null")
            }
            stopForegroundService()
            return
        }
        
        val videoWidth = intent.getIntExtra(EXTRA_VIDEO_WIDTH, 1280)
        val videoHeight = intent.getIntExtra(EXTRA_VIDEO_HEIGHT, 720)
        val frameRate = intent.getIntExtra(EXTRA_FRAME_RATE, 30)
        val videoBitrate = intent.getIntExtra(EXTRA_VIDEO_BITRATE, 8000000)
        val audioSourceName = intent.getStringExtra(EXTRA_AUDIO_SOURCE) ?: "none"
        
        Log.d(TAG, "Config: ${videoWidth}x${videoHeight}, $frameRate fps, $videoBitrate bps, audio: $audioSourceName")
        
        val audioSource = when (audioSourceName) {
            "microphone" -> AudioSourceType.MICROPHONE
            "internal" -> AudioSourceType.INTERNAL
            else -> AudioSourceType.NONE
        }
        
        val configuration = RecordingConfiguration(
            videoWidth = videoWidth,
            videoHeight = videoHeight,
            frameRate = frameRate,
            videoBitrate = videoBitrate,
            audioSource = audioSource
        )
        
        val mediaProjectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        
        try {
            mediaProjection = mediaProjectionManager.getMediaProjection(resultCode, resultData)
            Log.d(TAG, "MediaProjection obtained: $mediaProjection")
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                mediaProjection?.registerCallback(mediaProjectionCallback, mainHandler)
                Log.d(TAG, "MediaProjection callback registered (Android 14+)")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get MediaProjection", e)
            mainHandler.post {
                onRecordingErrorOccurred?.invoke("Failed to get MediaProjection: ${e.message}")
            }
            stopForegroundService()
            return
        }
        
        if (mediaProjection == null) {
            Log.e(TAG, "MediaProjection is null")
            mainHandler.post {
                onRecordingErrorOccurred?.invoke("Failed to get MediaProjection")
            }
            stopForegroundService()
            return
        }
        
        val screenDensity = getScreenDensity()
        Log.d(TAG, "Screen density: $screenDensity")
        
        screenRecorderEngine.setConfiguration(configuration)
        
        val started = screenRecorderEngine.startRecording(mediaProjection!!, screenDensity)
        Log.d(TAG, "Recording started: $started")
        
        if (!started) {
            Log.e(TAG, "Failed to start recording")
            mainHandler.post {
                onRecordingErrorOccurred?.invoke("Failed to start recording")
            }
            stopForegroundService()
            return
        }
        
        isServiceRunning = true
        mainHandler.post {
            onRecordingStateChanged?.invoke(true)
        }
    }
    
    private fun handleStopRecording() {
        Log.d(TAG, "handleStopRecording, isServiceRunning=$isServiceRunning")
        
        if (!isServiceRunning) {
            Log.w(TAG, "Service not running, ignoring stop request")
            return
        }
        
        screenRecorderEngine.stopRecording()
        isServiceRunning = false
    }
    
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            channel.description = getString(R.string.notification_channel_description)
            channel.setShowBadge(false)
            
            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
            Log.d(TAG, "Notification channel created")
        }
    }
    
    private fun startForegroundWithNotification() {
        val notification = createNotification()
        
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            Log.d(TAG, "Started foreground service")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start foreground service", e)
            mainHandler.post {
                onRecordingErrorOccurred?.invoke("Failed to start foreground service: ${e.message}")
            }
        }
    }
    
    private fun createNotification(): Notification {
        val mainActivityIntent = Intent(this, MainActivity::class.java)
        mainActivityIntent.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        
        val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        
        val contentPendingIntent = PendingIntent.getActivity(
            this, 0, mainActivityIntent, pendingIntentFlags
        )
        
        val stopIntent = Intent(this, RecorderService::class.java)
        stopIntent.action = ACTION_STOP_RECORDING
        
        val stopPendingIntent = PendingIntent.getService(
            this, 1, stopIntent, pendingIntentFlags
        )
        
        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(getString(R.string.notification_recording))
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(contentPendingIntent)
            .addAction(
                android.R.drawable.ic_media_pause,
                getString(R.string.notification_action_stop),
                stopPendingIntent
            )
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
    
    private fun getScreenDensity(): Int {
        val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val displayMetrics = DisplayMetrics()
        
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getMetrics(displayMetrics)
        
        return displayMetrics.densityDpi
    }
    
    private fun stopForegroundService() {
        Log.d(TAG, "Stopping foreground service")
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                mediaProjection?.unregisterCallback(mediaProjectionCallback)
            } catch (e: Exception) {
                Log.w(TAG, "Error unregistering callback", e)
            }
        }
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
        isServiceRunning = false
    }
    
    fun isRecording(): Boolean = screenRecorderEngine.isRecording()
    
    override fun onDestroy() {
        Log.d(TAG, "Service onDestroy")
        super.onDestroy()
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            try {
                mediaProjection?.unregisterCallback(mediaProjectionCallback)
            } catch (e: Exception) {
                Log.w(TAG, "Error unregistering callback in onDestroy", e)
            }
        }
        
        if (screenRecorderEngine.isRecording()) {
            screenRecorderEngine.stopRecording()
        }
        mediaProjection?.stop()
        mediaProjection = null
    }
}
