package com.orec.recorder.ui

import android.Manifest
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.orec.recorder.R
import com.orec.recorder.databinding.ActivityMainBinding
import com.orec.recorder.service.RecorderService

class MainActivity : AppCompatActivity() {
    
    private lateinit var viewBinding: ActivityMainBinding
    private lateinit var sharedPreferences: SharedPreferences
    private lateinit var mediaProjectionManager: MediaProjectionManager
    
    private var recorderService: RecorderService? = null
    private var isServiceBound = false
    private var isRecording = false
    
    private val timerHandler = Handler(Looper.getMainLooper())
    private var recordingStartTime = 0L
    
    private var pulseAnimator: AnimatorSet? = null
    
    private val timerRunnable = object : Runnable {
        override fun run() {
            if (isRecording) {
                val elapsedMillis = System.currentTimeMillis() - recordingStartTime
                updateTimerDisplay(elapsedMillis)
                timerHandler.postDelayed(this, 1000)
            }
        }
    }
    
    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            Log.d("MainActivity", "Service connected")
            val serviceBinder = binder as RecorderService.RecorderBinder
            recorderService = serviceBinder.getService()
            isServiceBound = true
            
            recorderService?.onRecordingStateChanged = { recording ->
                runOnUiThread {
                    Log.d("MainActivity", "Recording state changed: $recording")
                }
            }
            
            recorderService?.onRecordingCompleted = { outputPath ->
                runOnUiThread {
                    Log.d("MainActivity", "Recording completed: $outputPath")
                    setRecordingState(false)
                    Toast.makeText(
                        this@MainActivity,
                        "Saved to: $outputPath",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            
            recorderService?.onRecordingErrorOccurred = { errorMessage ->
                runOnUiThread {
                    Log.e("MainActivity", "Recording error: $errorMessage")
                    setRecordingState(false)
                    Toast.makeText(
                        this@MainActivity,
                        errorMessage,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            
            if (recorderService?.isRecording() == true) {
                setRecordingState(true)
            }
        }
        
        override fun onServiceDisconnected(name: ComponentName?) {
            Log.d("MainActivity", "Service disconnected")
            recorderService = null
            isServiceBound = false
        }
    }
    
    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.entries.all { it.value }
        if (allGranted) {
            requestMediaProjection()
        } else {
            Toast.makeText(this, getString(R.string.permission_denied_message), Toast.LENGTH_SHORT).show()
        }
    }
    
    private val mediaProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        Log.d("MainActivity", "MediaProjection result: ${result.resultCode}")
        if (result.resultCode == RESULT_OK && result.data != null) {
            startRecordingService(result.resultCode, result.data!!)
        } else {
            Toast.makeText(this, "Screen capture permission denied", Toast.LENGTH_SHORT).show()
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewBinding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(viewBinding.root)
        
        window.statusBarColor = ContextCompat.getColor(this, R.color.gradientStart)
        window.navigationBarColor = ContextCompat.getColor(this, R.color.gradientEnd)
        
        sharedPreferences = getSharedPreferences("recording_settings", Context.MODE_PRIVATE)
        mediaProjectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        
        setupClickListeners()
        updateSettingsDisplay()
        setupButtonAnimation()
    }
    
    override fun onStart() {
        super.onStart()
        bindRecorderService()
    }
    
    override fun onResume() {
        super.onResume()
        updateSettingsDisplay()
    }
    
    override fun onStop() {
        super.onStop()
        unbindRecorderService()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        timerHandler.removeCallbacks(timerRunnable)
        pulseAnimator?.cancel()
    }
    
    private fun setupButtonAnimation() {
        viewBinding.recordButton.setOnTouchListener { view, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    view.animate().scaleX(0.9f).scaleY(0.9f).setDuration(100).start()
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    view.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                }
            }
            false
        }
    }
    
    private fun startPulseAnimation() {
        val pulseRing = viewBinding.pulseRing
        pulseRing.visibility = View.VISIBLE
        pulseRing.setBackgroundResource(R.drawable.bg_pulse_ring)
        
        val scaleX = ObjectAnimator.ofFloat(pulseRing, "scaleX", 1f, 1.3f)
        val scaleY = ObjectAnimator.ofFloat(pulseRing, "scaleY", 1f, 1.3f)
        val alpha = ObjectAnimator.ofFloat(pulseRing, "alpha", 1f, 0f)
        
        pulseAnimator = AnimatorSet().apply {
            playTogether(scaleX, scaleY, alpha)
            duration = 1000
            interpolator = AccelerateDecelerateInterpolator()
        }
        
        val handler = Handler(Looper.getMainLooper())
        val runnable = object : Runnable {
            override fun run() {
                if (isRecording) {
                    pulseRing.scaleX = 1f
                    pulseRing.scaleY = 1f
                    pulseRing.alpha = 1f
                    pulseAnimator?.start()
                    handler.postDelayed(this, 1200)
                }
            }
        }
        handler.post(runnable)
    }
    
    private fun stopPulseAnimation() {
        pulseAnimator?.cancel()
        viewBinding.pulseRing.setBackgroundResource(R.drawable.bg_button_ring)
        viewBinding.pulseRing.alpha = 1f
        viewBinding.pulseRing.scaleX = 1f
        viewBinding.pulseRing.scaleY = 1f
    }
    
    private fun setupClickListeners() {
        viewBinding.recordButton.setOnClickListener {
            Log.d("MainActivity", "Record button clicked, isRecording: $isRecording")
            if (isRecording) {
                stopRecording()
            } else {
                checkPermissionsAndStartRecording()
            }
        }
        
        viewBinding.settingsButton.setOnClickListener {
            if (!isRecording) {
                it.animate().rotation(90f).setDuration(200).withEndAction {
                    startActivity(Intent(this, SettingsActivity::class.java))
                    it.rotation = 0f
                }.start()
            }
        }
    }
    
    private fun checkPermissionsAndStartRecording() {
        val requiredPermissions = mutableListOf<String>()
        
        val audioSource = sharedPreferences.getString("audio_source", "none") ?: "none"
        if (audioSource == "microphone" || audioSource == "internal") {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) 
                != PackageManager.PERMISSION_GRANTED) {
                requiredPermissions.add(Manifest.permission.RECORD_AUDIO)
            }
        }
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) 
                != PackageManager.PERMISSION_GRANTED) {
                requiredPermissions.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        
        if (requiredPermissions.isNotEmpty()) {
            requestPermissionsLauncher.launch(requiredPermissions.toTypedArray())
        } else {
            requestMediaProjection()
        }
    }
    
    private fun requestMediaProjection() {
        Log.d("MainActivity", "Requesting MediaProjection")
        val projectionIntent = mediaProjectionManager.createScreenCaptureIntent()
        mediaProjectionLauncher.launch(projectionIntent)
    }
    
    private fun startRecordingService(resultCode: Int, data: Intent) {
        Log.d("MainActivity", "Starting recording service")
        
        val resolution = sharedPreferences.getString("resolution", "1920x1080") ?: "1920x1080"
        val resolutionParts = resolution.split("x")
        val videoWidth = resolutionParts.getOrNull(0)?.toIntOrNull() ?: 1920
        val videoHeight = resolutionParts.getOrNull(1)?.toIntOrNull() ?: 1080
        
        val frameRate = sharedPreferences.getString("fps", "30")?.toIntOrNull() ?: 30
        val videoBitrate = sharedPreferences.getString("bitrate", "8000000")?.toIntOrNull() ?: 8000000
        val audioSource = sharedPreferences.getString("audio_source", "none") ?: "none"
        
        Log.d("MainActivity", "Config: ${videoWidth}x${videoHeight}, $frameRate fps, $videoBitrate bps, audio: $audioSource")
        
        val serviceIntent = Intent(this, RecorderService::class.java)
        serviceIntent.action = RecorderService.ACTION_START_RECORDING
        serviceIntent.putExtra(RecorderService.EXTRA_RESULT_CODE, resultCode)
        serviceIntent.putExtra(RecorderService.EXTRA_RESULT_DATA, data)
        serviceIntent.putExtra(RecorderService.EXTRA_VIDEO_WIDTH, videoWidth)
        serviceIntent.putExtra(RecorderService.EXTRA_VIDEO_HEIGHT, videoHeight)
        serviceIntent.putExtra(RecorderService.EXTRA_FRAME_RATE, frameRate)
        serviceIntent.putExtra(RecorderService.EXTRA_VIDEO_BITRATE, videoBitrate)
        serviceIntent.putExtra(RecorderService.EXTRA_AUDIO_SOURCE, audioSource)
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        
        setRecordingState(true)
    }
    
    private fun stopRecording() {
        Log.d("MainActivity", "Stopping recording")
        val serviceIntent = Intent(this, RecorderService::class.java)
        serviceIntent.action = RecorderService.ACTION_STOP_RECORDING
        startService(serviceIntent)
        
        setRecordingState(false)
    }
    
    private fun setRecordingState(recording: Boolean) {
        Log.d("MainActivity", "setRecordingState: $recording")
        isRecording = recording
        
        if (recording) {
            viewBinding.recordButton.setBackgroundResource(R.drawable.bg_stop_button)
            viewBinding.recordButton.setImageResource(R.drawable.ic_stop)
            viewBinding.recordingStatusText.text = getString(R.string.recording_status_recording)
            viewBinding.recordingIndicator.setBackgroundResource(R.drawable.circle_indicator_active)
            viewBinding.settingsButton.isEnabled = false
            viewBinding.settingsButton.alpha = 0.3f
            
            recordingStartTime = System.currentTimeMillis()
            timerHandler.post(timerRunnable)
            startPulseAnimation()
            
            viewBinding.recordButton.animate()
                .scaleX(1.1f).scaleY(1.1f)
                .setDuration(200)
                .withEndAction {
                    viewBinding.recordButton.animate()
                        .scaleX(1f).scaleY(1f)
                        .setDuration(200)
                        .start()
                }
                .start()
        } else {
            viewBinding.recordButton.setBackgroundResource(R.drawable.bg_record_button)
            viewBinding.recordButton.setImageResource(R.drawable.ic_record)
            viewBinding.recordingStatusText.text = getString(R.string.recording_status_idle)
            viewBinding.recordingIndicator.setBackgroundResource(R.drawable.circle_indicator)
            viewBinding.settingsButton.isEnabled = true
            viewBinding.settingsButton.alpha = 1.0f
            
            timerHandler.removeCallbacks(timerRunnable)
            stopPulseAnimation()
        }
    }
    
    private fun updateTimerDisplay(elapsedMillis: Long) {
        val seconds = (elapsedMillis / 1000) % 60
        val minutes = (elapsedMillis / (1000 * 60)) % 60
        val hours = elapsedMillis / (1000 * 60 * 60)
        
        val timerText = String.format("%02d:%02d:%02d", hours, minutes, seconds)
        viewBinding.recordingTimerText.text = timerText
    }
    
    private fun updateSettingsDisplay() {
        val resolution = sharedPreferences.getString("resolution", "1920x1080") ?: "1920x1080"
        val fps = sharedPreferences.getString("fps", "30") ?: "30"
        val bitrate = sharedPreferences.getString("bitrate", "8000000") ?: "8000000"
        val audioSource = sharedPreferences.getString("audio_source", "none") ?: "none"
        
        viewBinding.currentResolutionText.text = resolution
        viewBinding.currentFpsText.text = "$fps FPS"
        
        val bitrateDisplay = when (bitrate) {
            "12000000" -> "12 Mbps"
            "8000000" -> "8 Mbps"
            "5000000" -> "5 Mbps"
            "2000000" -> "2 Mbps"
            else -> "${bitrate.toLongOrNull()?.div(1000000) ?: 8} Mbps"
        }
        viewBinding.currentBitrateText.text = bitrateDisplay
        
        val audioDisplay = when (audioSource) {
            "microphone" -> "Mic"
            "internal" -> "Internal"
            else -> "None"
        }
        viewBinding.currentAudioText.text = audioDisplay
    }
    
    private fun bindRecorderService() {
        Log.d("MainActivity", "Binding recorder service")
        val serviceIntent = Intent(this, RecorderService::class.java)
        bindService(serviceIntent, serviceConnection, Context.BIND_AUTO_CREATE)
    }
    
    private fun unbindRecorderService() {
        if (isServiceBound) {
            Log.d("MainActivity", "Unbinding recorder service")
            recorderService?.onRecordingStateChanged = null
            recorderService?.onRecordingCompleted = null
            recorderService?.onRecordingErrorOccurred = null
            unbindService(serviceConnection)
            isServiceBound = false
        }
    }
}
