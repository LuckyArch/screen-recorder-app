package com.orec.recorder.engine

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import androidx.core.content.ContextCompat
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

class AudioCaptureManager(
    private val context: Context
) {
    private var audioRecord: AudioRecord? = null
    private var audioEncoder: MediaCodec? = null
    private var captureThread: Thread? = null
    private val isCapturing = AtomicBoolean(false)
    
    private var audioTrackIndex = -1
    private var muxerStarted = false
    
    var onAudioDataAvailable: ((ByteBuffer, MediaCodec.BufferInfo) -> Unit)? = null
    var onAudioFormatChanged: ((MediaFormat) -> Unit)? = null
    
    companion object {
        private const val AUDIO_SAMPLE_RATE = 44100
        private const val AUDIO_CHANNEL_COUNT = 2
        private const val AUDIO_BIT_RATE = 128000
        private const val AUDIO_CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_STEREO
        private const val AUDIO_ENCODING = AudioFormat.ENCODING_PCM_16BIT
    }
    
    fun startMicrophoneCapture(): Boolean {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) 
            != PackageManager.PERMISSION_GRANTED) {
            return false
        }
        
        val minBufferSize = AudioRecord.getMinBufferSize(
            AUDIO_SAMPLE_RATE,
            AUDIO_CHANNEL_CONFIG,
            AUDIO_ENCODING
        )
        
        if (minBufferSize == AudioRecord.ERROR_BAD_VALUE || minBufferSize == AudioRecord.ERROR) {
            return false
        }
        
        val bufferSize = minBufferSize * 2
        
        audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            AUDIO_SAMPLE_RATE,
            AUDIO_CHANNEL_CONFIG,
            AUDIO_ENCODING,
            bufferSize
        )
        
        if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
            audioRecord?.release()
            audioRecord = null
            return false
        }
        
        setupAudioEncoder()
        startCaptureLoop(bufferSize)
        return true
    }
    
    fun startInternalAudioCapture(mediaProjection: MediaProjection): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return false
        }
        
        val minBufferSize = AudioRecord.getMinBufferSize(
            AUDIO_SAMPLE_RATE,
            AUDIO_CHANNEL_CONFIG,
            AUDIO_ENCODING
        )
        
        if (minBufferSize == AudioRecord.ERROR_BAD_VALUE || minBufferSize == AudioRecord.ERROR) {
            return false
        }
        
        val bufferSize = minBufferSize * 2
        
        val playbackConfig = AudioPlaybackCaptureConfiguration.Builder(mediaProjection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()
        
        val audioFormat = AudioFormat.Builder()
            .setEncoding(AUDIO_ENCODING)
            .setSampleRate(AUDIO_SAMPLE_RATE)
            .setChannelMask(AUDIO_CHANNEL_CONFIG)
            .build()
        
        audioRecord = AudioRecord.Builder()
            .setAudioPlaybackCaptureConfig(playbackConfig)
            .setAudioFormat(audioFormat)
            .setBufferSizeInBytes(bufferSize)
            .build()
        
        if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
            audioRecord?.release()
            audioRecord = null
            return false
        }
        
        setupAudioEncoder()
        startCaptureLoop(bufferSize)
        return true
    }
    
    private fun setupAudioEncoder() {
        val audioFormat = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC,
            AUDIO_SAMPLE_RATE,
            AUDIO_CHANNEL_COUNT
        )
        audioFormat.setInteger(MediaFormat.KEY_BIT_RATE, AUDIO_BIT_RATE)
        audioFormat.setInteger(
            MediaFormat.KEY_AAC_PROFILE, 
            MediaCodecInfo.CodecProfileLevel.AACObjectLC
        )
        audioFormat.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        
        audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        audioEncoder?.configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        audioEncoder?.start()
    }
    
    private fun startCaptureLoop(bufferSize: Int) {
        isCapturing.set(true)
        audioRecord?.startRecording()
        
        captureThread = Thread {
            val audioBuffer = ByteArray(bufferSize)
            val bufferInfo = MediaCodec.BufferInfo()
            
            while (isCapturing.get()) {
                val bytesRead = audioRecord?.read(audioBuffer, 0, bufferSize) ?: 0
                
                if (bytesRead > 0) {
                    feedDataToEncoder(audioBuffer, bytesRead)
                    drainEncoder(bufferInfo)
                }
            }
            
            drainEncoderEndOfStream(bufferInfo)
        }
        captureThread?.start()
    }
    
    private fun feedDataToEncoder(data: ByteArray, size: Int) {
        val encoder = audioEncoder ?: return
        
        val inputBufferIndex = encoder.dequeueInputBuffer(10000)
        if (inputBufferIndex >= 0) {
            val inputBuffer = encoder.getInputBuffer(inputBufferIndex)
            inputBuffer?.clear()
            inputBuffer?.put(data, 0, size)
            encoder.queueInputBuffer(inputBufferIndex, 0, size, System.nanoTime() / 1000, 0)
        }
    }
    
    private fun drainEncoder(bufferInfo: MediaCodec.BufferInfo) {
        val encoder = audioEncoder ?: return
        
        while (true) {
            val outputBufferIndex = encoder.dequeueOutputBuffer(bufferInfo, 0)
            
            when {
                outputBufferIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    onAudioFormatChanged?.invoke(encoder.outputFormat)
                }
                outputBufferIndex >= 0 -> {
                    val outputBuffer = encoder.getOutputBuffer(outputBufferIndex)
                    if (outputBuffer != null && bufferInfo.size > 0) {
                        onAudioDataAvailable?.invoke(outputBuffer, bufferInfo)
                    }
                    encoder.releaseOutputBuffer(outputBufferIndex, false)
                }
                else -> break
            }
        }
    }
    
    private fun drainEncoderEndOfStream(bufferInfo: MediaCodec.BufferInfo) {
        val encoder = audioEncoder ?: return
        
        val inputBufferIndex = encoder.dequeueInputBuffer(10000)
        if (inputBufferIndex >= 0) {
            encoder.queueInputBuffer(
                inputBufferIndex, 0, 0, 
                System.nanoTime() / 1000, 
                MediaCodec.BUFFER_FLAG_END_OF_STREAM
            )
        }
        
        while (true) {
            val outputBufferIndex = encoder.dequeueOutputBuffer(bufferInfo, 10000)
            if (outputBufferIndex >= 0) {
                val outputBuffer = encoder.getOutputBuffer(outputBufferIndex)
                if (outputBuffer != null && bufferInfo.size > 0) {
                    onAudioDataAvailable?.invoke(outputBuffer, bufferInfo)
                }
                encoder.releaseOutputBuffer(outputBufferIndex, false)
                
                if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                    break
                }
            } else {
                break
            }
        }
    }
    
    fun stopCapture() {
        isCapturing.set(false)
        
        try {
            captureThread?.join(2000)
        } catch (ignored: InterruptedException) {}
        
        captureThread = null
        
        try {
            audioRecord?.stop()
        } catch (ignored: IllegalStateException) {}
        
        audioRecord?.release()
        audioRecord = null
        
        try {
            audioEncoder?.stop()
        } catch (ignored: IllegalStateException) {}
        
        audioEncoder?.release()
        audioEncoder = null
    }
    
    fun isCapturing(): Boolean = isCapturing.get()
}
