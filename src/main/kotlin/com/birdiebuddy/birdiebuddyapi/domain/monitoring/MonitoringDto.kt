package com.birdiebuddy.birdiebuddyapi.domain.monitoring

import java.time.Instant

// 모니터링 화면 전체 응답
data class MonitoringResponse(
    val checkedAt: Instant,
    val servers: List<MonitoringServerResponse>
)

// 서버 한 대의 상태와 사용률
data class MonitoringServerResponse(
    val name: String,
    val instanceId: String,

    // EC2 상태: running, stopped, pending 등
    val instanceState: String,

    val cpu: MonitoringMetricResponse,
    val memory: MonitoringMetricResponse,
    val disk: MonitoringMetricResponse
)

// 지표 한 종류의 최신 값과 그래프 데이터
data class MonitoringMetricResponse(
    val latestValue: Double?,
    val latestMeasuredAt: Instant?,
    val points: List<MonitoringPointResponse>
)

// 그래프의 점 하나
data class MonitoringPointResponse(
    val measuredAt: Instant,
    val value: Double
)