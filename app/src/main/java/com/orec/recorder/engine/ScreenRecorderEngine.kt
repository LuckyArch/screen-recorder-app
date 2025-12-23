package com.orec.recorder.engine

import android.content.ContentValues
import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.view.Surface
import java.io.File
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class ScreenRecorderEngine(
    private val context: Context
) {
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var videoEncoder: MediaCodec? = null
    private var mediaMuxer: MediaMuxer? = null
    private var inputSurface: Surface? = null
    
    private var audioCaptureManager: AudioCaptureManager? = null
    
    private var videoTrackIndex = -1
    private var audioTrackIndex = -1
    private val muxerStarted = AtomicBoolean(false)
    private val isRecording = AtomicBoolean(false)
    
    private var encoderThread: Thread? = null
    private var configuration: RecordingConfiguration = RecordingConfiguration()
    private var outputFilePath: String = ""
    
    private val mainHandler = Handler(Looper.getMainLooper())
    
    var onRecordingStarted: (() -> Unit)? = null
    var onRecordingStopped: ((String) -> Unit)? = null
    var onRecordingError: ((String) -> Unit)? = null
    
    companion object {
        private const val TAG = "ScreenRecorderEngine"
        private const val VIDEO_MIME_TYPE = MediaFormat.MIMETYPE_VIDEO_AVC
        private const val VIRTUAL_DISPLAY_NAME = "ScreenRecorder"
        private const val IFRAME_INTERVAL = 1
    }
    
    fun setConfiguration(config: RecordingConfiguration) {
        configuration = config
    }
    
    fun startRecording(projection: MediaProjection, screenDensity: Int): Boolean {
        Log.d(TAG, "startRecording called")
        
        if (isRecording.get()) {
            Log.w(TAG, "Already recording")
            return false
        }
        
        mediaProjection = projection
        
        try {
            setupOutputFile()
            Log.d(TAG, "Output file setup complete: $outputFilePath")
            
            setupVideoEncoder()
            Log.d(TAG, "Video encoder setup complete")
            
            setupVirtualDisplay(screenDensity)
            Log.d(TAG, "Virtual display setup complete")
            
            setupAudioCapture()
            Log.d(TAG, "Audio capture setup complete (if enabled)")
            
            startEncoderLoop()
            Log.d(TAG, "Encoder loop started")
            
            isRecording.set(true)
            
            mainHandler.post {
                onRecordingStarted?.invoke()
            }
            
            return true
        } catch (exception: Exception) {
            Log.e(TAG, "Failed to start recording", exception)
            releaseResources()
            mainHandler.post {
                onRecordingError?.invoke("Recording failed: ${exception.message}")
            }
            return false
        }
    }
    
    private fun setupOutputFile() {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val fileName = "OREC_$timestamp.mp4"
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/OREC")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            
            val contentResolver = context.contentResolver
            val videoUri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, contentValues)
            
            if (videoUri == null) {
                throw IllegalStateException("Failed to create MediaStore entry")
            }
            
            val fileDescriptor = contentResolver.openFileDescriptor(videoUri, "rw")
            if (fileDescriptor == null) {
                throw IllegalStateException("Failed to open file descriptor")
            }
            
            mediaMuxer = MediaMuxer(fileDescriptor.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            outputFilePath = videoUri.toString()
            
        } else {
            val moviesDirectory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            val recordingsDirectory = File(moviesDirectory, "OREC")
            
            if (!recordingsDirectory.exists()) {
                recordingsDirectory.mkdirs()
            }
            
            val outputFile = File(recordingsDirectory, fileName)
            outputFilePath = outputFile.absolutePath
            
            mediaMuxer = MediaMuxer(outputFilePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        }
        
        Log.d(TAG, "Output file path: $outputFilePath")
    }
    
    private fun setupVideoEncoder() {
        var width = configuration.videoWidth
        var height = configuration.videoHeight
        
        if (width > 1280 || height > 720) {
            width = 1280
            height = 720
            Log.d(TAG, "Reduced resolution to ${width}x${height} for compatibility")
        }
        
        if (width % 2 != 0) width -= 1
        if (height % 2 != 0) height -= 1
        
        val videoFormat = MediaFormat.createVideoFormat(VIDEO_MIME_TYPE, width, height)
        
        videoFormat.setInteger(MediaFormat.KEY_BIT_RATE, configuration.videoBitrate)
        videoFormat.setInteger(MediaFormat.KEY_FRAME_RATE, configuration.frameRate)
        videoFormat.setInteger(
            MediaFormat.KEY_COLOR_FORMAT,
            MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
        )
        videoFormat.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, IFRAME_INTERVAL)
        
        Log.d(TAG, "Video format: ${width}x${height}, ${configuration.frameRate}fps, ${configuration.videoBitrate}bps")
        
        videoEncoder = MediaCodec.createEncoderByType(VIDEO_MIME_TYPE)
        videoEncoder?.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        
        inputSurface = videoEncoder?.createInputSurface()
        videoEncoder?.start()
        
        Log.d(TAG, "Video encoder started successfully")
    }
    
    private fun setupVirtualDisplay(screenDensity: Int) {
        val surface = inputSurface ?: throw IllegalStateException("Input surface is null")
        
        var width = configuration.videoWidth
        var height = configuration.videoHeight
        
        if (width > 1280 || height > 720) {
            width = 1280
            height = 720
        }
        
        if (width % 2 != 0) width -= 1
        if (height % 2 != 0) height -= 1
        
        virtualDisplay = mediaProjection?.createVirtualDisplay(
            VIRTUAL_DISPLAY_NAME,
            width,
            height,
            screenDensity,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            surface,
            null,
            null
        )
        
        Log.d(TAG, "Virtual display created: ${width}x${height}, density: $screenDensity")
    }
    
    private fun setupAudioCapture() {
        if (configuration.audioSource == AudioSourceType.NONE) {
            Log.d(TAG, "Audio capture disabled")
            return
        }
        
        audioCaptureManager = AudioCaptureManager(context)
        
        audioCaptureManager?.onAudioFormatChanged = { format ->
            synchronized(this) {
                val muxer = mediaMuxer ?: return@synchronized
                audioTrackIndex = muxer.addTrack(format)
                Log.d(TAG, "Audio track added: $audioTrackIndex")
                checkAndStartMuxer()
            }
        }
        
        audioCaptureManager?.onAudioDataAvailable = { buffer, bufferInfo ->
            writeAudioData(buffer, bufferInfo)
        }
        
        when (configuration.audioSource) {
            AudioSourceType.MICROPHONE -> {
                if (!audioCaptureManager!!.startMicrophoneCapture()) {
                    Log.w(TAG, "Failed to start microphone capture")
                    audioCaptureManager = null
                } else {
                    Log.d(TAG, "Microphone capture started")
                }
            }
            AudioSourceType.INTERNAL -> {
                val projection = mediaProjection
                if (projection != null) {
                    if (!audioCaptureManager!!.startInternalAudioCapture(projection)) {
                        Log.w(TAG, "Failed to start internal audio capture")
                        audioCaptureManager = null
                    } else {
                        Log.d(TAG, "Internal audio capture started")
                    }
                } else {
                    audioCaptureManager = null
                }
            }
            AudioSourceType.NONE -> {}
        }
    }
    
    private fun startEncoderLoop() {
        encoderThread = Thread {
            Log.d(TAG, "Encoder loop thread started")
            val bufferInfo = MediaCodec.BufferInfo()
            
            try {
                while (isRecording.get()) {
                    drainVideoEncoder(bufferInfo)
                    Thread.sleep(10)
                }
                
                Log.d(TAG, "Encoder loop ending, draining final frames")
                drainVideoEncoderEndOfStream(bufferInfo)
            } catch (e: Exception) {
                Log.e(TAG, "Encoder loop error", e)
            }
            
            Log.d(TAG, "Encoder loop thread finished")
        }
        encoderThread?.start()
    }
    
    private fun drainVideoEncoder(bufferInfo: MediaCodec.BufferInfo) {
        val encoder = videoEncoder ?: return
        
        try {
            val outputBufferIndex = encoder.dequeueOutputBuffer(bufferInfo, 10000)
            
            when {
                outputBufferIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    synchronized(this) {
                        val muxer = mediaMuxer ?: return
                        videoTrackIndex = muxer.addTrack(encoder.outputFormat)
                        Log.d(TAG, "Video track added: $videoTrackIndex")
                        checkAndStartMuxer()
                    }
                }
                outputBufferIndex >= 0 -> {
                    val outputBuffer = encoder.getOutputBuffer(outputBufferIndex)
                    if (outputBuffer != null && bufferInfo.size > 0) {
                        writeVideoData(outputBuffer, bufferInfo)
                    }
                    encoder.releaseOutputBuffer(outputBufferIndex, false)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error draining video encoder", e)
        }
    }
    
    private fun drainVideoEncoderEndOfStream(bufferInfo: MediaCodec.BufferInfo) {
        val encoder = videoEncoder ?: return
        
        try {
            encoder.signalEndOfInputStream()
            
            var retryCount = 0
            while (retryCount < 100) {
                val outputBufferIndex = encoder.dequeueOutputBuffer(bufferInfo, 10000)
                
                if (outputBufferIndex >= 0) {
                    val outputBuffer = encoder.getOutputBuffer(outputBufferIndex)
                    if (outputBuffer != null && bufferInfo.size > 0) {
                        writeVideoData(outputBuffer, bufferInfo)
                    }
                    encoder.releaseOutputBuffer(outputBufferIndex, false)
                    
                    if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        Log.d(TAG, "End of stream reached")
                        break
                    }
                } else {
                    retryCount++
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error draining end of stream", e)
        }
    }
    
    private fun checkAndStartMuxer() {
        if (muxerStarted.get()) return
        
        val hasVideoTrack = videoTrackIndex >= 0
        val hasAudioTrack = audioTrackIndex >= 0 || configuration.audioSource == AudioSourceType.NONE
        
        Log.d(TAG, "checkAndStartMuxer: video=$hasVideoTrack, audio=$hasAudioTrack")
        
        if (hasVideoTrack && hasAudioTrack) {
            try {
                mediaMuxer?.start()
                muxerStarted.set(true)
                Log.d(TAG, "MediaMuxer started successfully")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start muxer", e)
            }
        }
    }
    
    private fun writeVideoData(buffer: ByteBuffer, bufferInfo: MediaCodec.BufferInfo) {
        if (!muxerStarted.get() || videoTrackIndex < 0) return
        
        synchronized(this) {
            try {
                mediaMuxer?.writeSampleData(videoTrackIndex, buffer, bufferInfo)
            } catch (e: Exception) {
                Log.e(TAG, "Error writing video data", e)
            }
        }
    }
    
    private fun writeAudioData(buffer: ByteBuffer, bufferInfo: MediaCodec.BufferInfo) {
        if (!muxerStarted.get() || audioTrackIndex < 0) return
        
        synchronized(this) {
            try {
                mediaMuxer?.writeSampleData(audioTrackIndex, buffer, bufferInfo)
            } catch (e: Exception) {
                Log.e(TAG, "Error writing audio data", e)
            }
        }
    }
    
    fun stopRecording() {
        Log.d(TAG, "stopRecording called")
        
        if (!isRecording.get()) {
            Log.w(TAG, "Not recording")
            return
        }
        
        isRecording.set(false)
        
        audioCaptureManager?.stopCapture()
        audioCaptureManager = null
        
        try {
            encoderThread?.join(5000)
        } catch (e: InterruptedException) {
            Log.w(TAG, "Interrupted while waiting for encoder thread")
        }
        
        encoderThread = null
        
        val savedPath = outputFilePath
        
        releaseResources()
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && savedPath.startsWith("content://")) {
            try {
                val uri = android.net.Uri.parse(savedPath)
                val contentValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                context.contentResolver.update(uri, contentValues, null, null)
                Log.d(TAG, "MediaStore entry finalized")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to finalize MediaStore entry", e)
            }
        }
        
        Log.d(TAG, "Recording stopped, saved to: $savedPath")
        
        mainHandler.post {
            onRecordingStopped?.invoke(savedPath)
        }
    }
    
    private fun releaseResources() {
        Log.d(TAG, "Releasing resources")
        
        virtualDisplay?.release()
        virtualDisplay = null
        
        inputSurface?.release()
        inputSurface = null
        
        try {
            videoEncoder?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping video encoder", e)
        }
        
        videoEncoder?.release()
        videoEncoder = null
        
        try {
            if (muxerStarted.get()) {
                mediaMuxer?.stop()
                Log.d(TAG, "MediaMuxer stopped")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping muxer", e)
        }
        
        mediaMuxer?.release()
        mediaMuxer = null
        
        mediaProjection?.stop()
        mediaProjection = null
        
        videoTrackIndex = -1
        audioTrackIndex = -1
        muxerStarted.set(false)
        
        Log.d(TAG, "Resources released")
    }
    
    fun isRecording(): Boolean = isRecording.get()
    
    fun getOutputFilePath(): String = outputFilePath
}
