package com.moladrive.auto.service

import com.moladrive.auto.model.DriveState
import com.moladrive.auto.model.DrivingRuleMode
import com.moladrive.auto.model.MolaStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object MolaEngine {

    private val _status = MutableStateFlow(MolaStatus())
    val status: StateFlow<MolaStatus> = _status.asStateFlow()

    private var fifteenMinWarningSent = false
    private var breakAlertSent = false
    private var breakCompleteAlertSent = false

    fun startDriving(): String {
        val msg = "Sürüş başlatıldı. Güvenli yolculuklar dilerim."
        _status.update {
            it.copy(
                state = DriveState.DRIVING,
                lastVoiceMessage = msg
            )
        }
        return msg
    }

    fun startBreak(): String {
        breakCompleteAlertSent = false
        val req = _status.value.ruleMode.requiredBreakMinutes
        val msg = "Mola başladı. Önerilen dinlenme süresi $req dakika."
        _status.update {
            it.copy(
                state = DriveState.ON_BREAK,
                breakSeconds = 0L,
                currentSpeedKmh = 0f,
                lastVoiceMessage = msg
            )
        }
        return msg
    }

    fun finishBreakAndResume(): String {
        fifteenMinWarningSent = false
        breakAlertSent = false
        breakCompleteAlertSent = false
        val msg = "Mola tamamlandı, yeni sürüş periyodu başlatıldı."
        _status.update {
            it.copy(
                state = DriveState.DRIVING,
                driveSeconds = 0L,
                breakSeconds = 0L,
                lastVoiceMessage = msg
            )
        }
        return msg
    }

    fun stopAndReset(): String {
        fifteenMinWarningSent = false
        breakAlertSent = false
        breakCompleteAlertSent = false
        val msg = "Sürüş sonlandırıldı ve sayaçlar sıfırlandı."
        _status.value = MolaStatus(lastVoiceMessage = msg)
        return msg
    }

    fun toggleRuleMode(): String {
        val nextMode = if (_status.value.ruleMode == DrivingRuleMode.STANDARD) {
            DrivingRuleMode.COMMERCIAL_TACHO
        } else {
            DrivingRuleMode.STANDARD
        }
        val msg = "Sürüş kuralı değiştirildi: ${nextMode.label}"
        _status.update {
            it.copy(
                ruleMode = nextMode,
                lastVoiceMessage = msg
            )
        }
        return msg
    }

    fun updateLocationMetrics(speedKmh: Float, deltaDistanceKm: Double) {
        _status.update {
            it.copy(
                currentSpeedKmh = speedKmh.coerceAtLeast(0f),
                totalDistanceKm = it.totalDistanceKm + deltaDistanceKm.coerceAtLeast(0.0)
            )
        }
    }

    /**
     * Her 1 saniyede bir cagirilir. Sesli uyari gerekiyorsa mesaj dondurur.
     */
    fun tickOneSecond(): String? {
        val current = _status.value
        var voiceAlert: String? = null

        when (current.state) {
            DriveState.DRIVING, DriveState.BREAK_REQUIRED -> {
                val newDriveSec = current.driveSeconds + 1L
                val drivenMinutes = (newDriveSec / 60L).toInt()
                val remaining = current.ruleMode.maxDriveMinutes - drivenMinutes

                var nextState = current.state
                if (remaining == 15 && !fifteenMinWarningSent) {
                    fifteenMinWarningSent = true
                    voiceAlert = "Mola zamanına 15 dakika kaldı. Yakındaki dinlenme tesislerini planlayabilirsiniz."
                } else if (remaining <= 0) {
                    nextState = DriveState.BREAK_REQUIRED
                    if (!breakAlertSent) {
                        breakAlertSent = true
                        voiceAlert = "Dikkat! Sürüş süreniz doldu. Lütfen en yakın dinlenme tesisinde mola verin."
                    }
                }

                _status.update {
                    it.copy(
                        state = nextState,
                        driveSeconds = newDriveSec,
                        lastVoiceMessage = voiceAlert ?: it.lastVoiceMessage
                    )
                }
            }

            DriveState.ON_BREAK -> {
                val newBreakSec = current.breakSeconds + 1L
                val restedMinutes = (newBreakSec / 60L).toInt()
                if (restedMinutes >= current.ruleMode.requiredBreakMinutes && !breakCompleteAlertSent) {
                    breakCompleteAlertSent = true
                    voiceAlert = "Dinlenme süreniz doldu. Hazırsanız sürüşe devam edebilirsiniz."
                }
                _status.update {
                    it.copy(
                        breakSeconds = newBreakSec,
                        lastVoiceMessage = voiceAlert ?: it.lastVoiceMessage
                    )
                }
            }

            DriveState.IDLE -> Unit
        }

        return voiceAlert
    }
}
