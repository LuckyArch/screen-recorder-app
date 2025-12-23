package com.orec.recorder.engine

data class RecordingConfiguration(
    val videoWidth: Int = 1920,
    val videoHeight: Int = 1080,
    val frameRate: Int = 30,
    val videoBitrate: Int = 8000000,
    val audioSource: AudioSourceType = AudioSourceType.NONE
)

enum class AudioSourceType {
    NONE,
    MICROPHONE,
    INTERNAL
}
