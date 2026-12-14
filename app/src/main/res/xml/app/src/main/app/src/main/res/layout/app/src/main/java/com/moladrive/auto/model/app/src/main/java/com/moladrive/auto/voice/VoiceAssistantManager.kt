package com.moladrive.auto.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.ToneGenerator
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import com.moladrive.auto.model.DriveState
import com.moladrive.auto.model.MolaStatus
import java.util.Locale

class VoiceAssistantManager(context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var isReady = false
    private var pendingMessage: String? = null

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val trResult = tts?.setLanguage(Locale("tr", "TR"))
            if (trResult == TextToSpeech.LANG_MISSING_DATA || trResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale.getDefault())
            }
            tts?.setSpeechRate(1.0f)
            tts?.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            isReady = true
            pendingMessage?.let {
                speak(it, playChime = false)
                pendingMessage = null
            }
        }
    }

    fun speak(message: String, playChime: Boolean = true) {
        if (playChime) {
            try {
                val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
                toneGen.startTone(ToneGenerator.TONE_PROP_BEEP2, 250)
            } catch (_: Exception) {
            }
        }
        if (isReady) {
            tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "MOLADRIVE_TTS")
        } else {
            pendingMessage = message
        }
    }

    fun buildStatusReport(status: MolaStatus): String {
        val drivenMin = status.driveSeconds / 60L
        return when (status.state) {
            DriveState.IDLE ->
                "MolaDrive Auto beklemede. Sürüş başlatmak için ekrana dokunun."
            DriveState.DRIVING ->
                "Sürüş aktif. Toplam $drivenMin dakika araç kullandınız. Mola zamanına ${status.remainingDriveMinutes} dakika kaldı. Hızınız saatte ${status.currentSpeedKmh.toInt()} kilometre."
            DriveState.BREAK_REQUIRED ->
                "Dikkat! Kesintisiz sürüş süreniz doldu. Güvenliğiniz için en yakın dinlenme tesisinde ${status.ruleMode.requiredBreakMinutes} dakika mola verin."
            DriveState.ON_BREAK ->
                "Moladasınız. Dinlenme sürenizin tamamlanmasına ${status.remainingBreakMinutes} dakika kaldı."
        }
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
    }
}
