package com.orec.recorder.ui

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.orec.recorder.R
import com.orec.recorder.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {
    
    private lateinit var viewBinding: ActivitySettingsBinding
    private lateinit var sharedPreferences: SharedPreferences
    
    private val resolutionValues = arrayOf("1920x1080", "1280x720", "854x480", "640x360")
    private val fpsValues = arrayOf("60", "30", "24", "15")
    private val bitrateValues = arrayOf("12000000", "8000000", "5000000", "2000000")
    private val audioSourceValues = arrayOf("none", "microphone", "internal")
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewBinding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(viewBinding.root)
        
        window.statusBarColor = ContextCompat.getColor(this, R.color.gradientStart)
        window.navigationBarColor = ContextCompat.getColor(this, R.color.gradientEnd)
        
        sharedPreferences = getSharedPreferences("recording_settings", Context.MODE_PRIVATE)
        
        setupBackButton()
        loadSavedSettings()
        setupSpinnerListeners()
    }
    
    private fun setupBackButton() {
        viewBinding.backButton.setOnClickListener {
            it.animate().scaleX(0.9f).scaleY(0.9f).setDuration(100).withEndAction {
                it.animate().scaleX(1f).scaleY(1f).setDuration(100).start()
                onBackPressedDispatcher.onBackPressed()
            }.start()
        }
    }
    
    private fun loadSavedSettings() {
        val savedResolution = sharedPreferences.getString("resolution", "1920x1080")
        val resolutionIndex = resolutionValues.indexOf(savedResolution)
        if (resolutionIndex >= 0) {
            viewBinding.resolutionSpinner.setSelection(resolutionIndex)
        }
        
        val savedFps = sharedPreferences.getString("fps", "30")
        val fpsIndex = fpsValues.indexOf(savedFps)
        if (fpsIndex >= 0) {
            viewBinding.fpsSpinner.setSelection(fpsIndex)
        }
        
        val savedBitrate = sharedPreferences.getString("bitrate", "8000000")
        val bitrateIndex = bitrateValues.indexOf(savedBitrate)
        if (bitrateIndex >= 0) {
            viewBinding.bitrateSpinner.setSelection(bitrateIndex)
        }
        
        val savedAudioSource = sharedPreferences.getString("audio_source", "none")
        val audioSourceIndex = audioSourceValues.indexOf(savedAudioSource)
        if (audioSourceIndex >= 0) {
            viewBinding.audioSourceSpinner.setSelection(audioSourceIndex)
        }
    }
    
    private fun setupSpinnerListeners() {
        viewBinding.resolutionSpinner.onItemSelectedListener = createSpinnerListener { position ->
            if (position in resolutionValues.indices) {
                savePreference("resolution", resolutionValues[position])
            }
        }
        
        viewBinding.fpsSpinner.onItemSelectedListener = createSpinnerListener { position ->
            if (position in fpsValues.indices) {
                savePreference("fps", fpsValues[position])
            }
        }
        
        viewBinding.bitrateSpinner.onItemSelectedListener = createSpinnerListener { position ->
            if (position in bitrateValues.indices) {
                savePreference("bitrate", bitrateValues[position])
            }
        }
        
        viewBinding.audioSourceSpinner.onItemSelectedListener = createSpinnerListener { position ->
            if (position in audioSourceValues.indices) {
                savePreference("audio_source", audioSourceValues[position])
            }
        }
    }
    
    private fun createSpinnerListener(onItemSelected: (Int) -> Unit): AdapterView.OnItemSelectedListener {
        return object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                onItemSelected(position)
            }
            
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }
    
    private fun savePreference(key: String, value: String) {
        sharedPreferences.edit().putString(key, value).apply()
    }
}
