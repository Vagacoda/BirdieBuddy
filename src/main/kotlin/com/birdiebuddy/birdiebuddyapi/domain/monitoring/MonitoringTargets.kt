package com.birdiebuddy.birdiebuddyapi.domain.monitoring

import org.springframework.stereotype.Component

// 조회할 서버 한 대의 정보
data class MonitoringTarget(
    val name: String,
    val instanceId: String
)

// 모니터링 대상 서버 목록
@Component
class MonitoringTargets {

    val servers = listOf(
        MonitoringTarget(
            name = "WEB",
            instanceId = "i-075345c86ed8ccf14"
        ),
        MonitoringTarget(
            name = "WAS-A",
            instanceId = "i-08fc8b8b81bba13f1"
        ),
        MonitoringTarget(
            name = "WAS-B",
            instanceId = "i-01d47f102cb71b3ac"
        ),
        MonitoringTarget(
            name = "DB",
            instanceId = "i-0bb8d649806d7a63e"
        )
    )
}