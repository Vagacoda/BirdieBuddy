package com.birdiebuddy.birdiebuddyapi.domain.monitoring

import java.time.Instant

data class MonitoringEventResponse(
    val id: Long,
    val instanceId: String,
    val serverName: String,
    val metricName: String,
    val eventType: String,
    val measuredValue: Double,
    val occurredAt: Instant
)