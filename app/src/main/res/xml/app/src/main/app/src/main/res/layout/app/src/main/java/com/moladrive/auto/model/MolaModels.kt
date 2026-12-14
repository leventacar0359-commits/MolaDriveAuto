package com.moladrive.auto.model

enum class DriveState {
    IDLE,
    DRIVING,
    BREAK_REQUIRED,
    ON_BREAK
}

enum class DrivingRuleMode(
    val label: String,
    val maxDriveMinutes: Int,
    val requiredBreakMinutes: Int
) {
    STANDARD("Standart (2 Saat / 15 Dk)", 120, 15),
    COMMERCIAL_TACHO("Ticari Takograf (4.5 Saat / 45 Dk)", 270, 45)
}

data class MolaStatus(
    val state: DriveState = DriveState.IDLE,
    val ruleMode: DrivingRuleMode = DrivingRuleMode.STANDARD,
    val driveSeconds: Long = 0L,
    val breakSeconds: Long = 0L,
    val currentSpeedKmh: Float = 0f,
    val totalDistanceKm: Double = 0.0,
    val lastVoiceMessage: String = "MolaDrive Auto hazır. Güvenli sürüşler."
) {
    val remainingDriveMinutes: Int
        get() {
            val drivenMin = (driveSeconds / 60L).toInt()
            return (ruleMode.maxDriveMinutes - drivenMin).coerceAtLeast(0)
        }

    val remainingBreakMinutes: Int
        get() {
            val restedMin = (breakSeconds / 60L).toInt()
            return (ruleMode.requiredBreakMinutes - restedMin).coerceAtLeast(0)
        }

    val isBreakRecommended: Boolean
        get() = (driveSeconds / 60L) >= ruleMode.maxDriveMinutes
}
