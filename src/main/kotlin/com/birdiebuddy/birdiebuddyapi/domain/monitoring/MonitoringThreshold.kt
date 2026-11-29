package com.birdiebuddy.birdiebuddyapi.domain.monitoring

object MonitoringThreshold {

    fun transition(
        warningActive: Boolean,
        value: Double
    ): String? {

        return when {
            !value.isFinite() -> null

            !warningActive && value >= 90.0 -> "WARNING"

            warningActive && value < 85.0 -> "RECOVERY"

            else -> null
        }
    }
}