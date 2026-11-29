package com.birdiebuddy.birdiebuddyapi.domain.monitoring.scheduler

import com.birdiebuddy.birdiebuddyapi.domain.monitoring.service.MonitoringEventService
import com.birdiebuddy.birdiebuddyapi.domain.monitoring.service.MonitoringService
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
@ConditionalOnProperty(
    name = ["monitoring.events.enabled"],
    havingValue = "true",
    matchIfMissing = true
)
class MonitoringEventScheduler(
    private val monitoringService: MonitoringService,
    private val eventService: MonitoringEventService
) {

    private val logger = LoggerFactory.getLogger(
        MonitoringEventScheduler::class.java
    )

    @Scheduled(
        initialDelay = 10000,
        fixedDelay = 60000
    )
    fun collect() {
        try {
            val snapshot = monitoringService.getMonitoring()

            eventService.record(snapshot)

        } catch (exception: Exception) {
            logger.error(
                "모니터링 이벤트 수집 실패",
                exception
            )
        }
    }
}