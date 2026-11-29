package com.birdiebuddy.birdiebuddyapi.domain.monitoring.service

import com.birdiebuddy.birdiebuddyapi.domain.monitoring.*
import org.springframework.data.domain.PageRequest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant

@Service
class MonitoringEventService(
    private val jdbcTemplate: JdbcTemplate,
    private val stateRepository: MonitoringMetricStateRepository,
    private val eventRepository: MonitoringEventRepository
) {

    @Transactional
    fun record(snapshot: MonitoringResponse) {

        // 두 WAS가 같은 순서로 DB 행을 잠그도록 서버 순서를 고정
        val servers = snapshot.servers.sortedBy {
            it.instanceId
        }

        for (server in servers) {

            if (server.instanceState != "running") {
                continue
            }

            val metrics = listOf(
                "cpu" to server.cpu,
                "memory" to server.memory,
                "disk" to server.disk
            )

            for ((name, metric) in metrics) {

                val latestValue = metric.latestValue
                val latestMeasuredAt = metric.latestMeasuredAt

                // 최신 측정값이 없으면 경고·회복 판정을 보류
                if (latestValue == null || latestMeasuredAt == null) {
                    continue
                }

                val key = "${server.instanceId}:$name"

                // 최초 상태 행 생성. 이미 있으면 그대로 유지
                jdbcTemplate.update(
                    """
                    INSERT IGNORE INTO monitoring_metric_state
                        (state_key, warning_active)
                    VALUES (?, false)
                    """.trimIndent(),
                    key
                )

                // 상태 행을 잠근 뒤 마지막 처리 시각 확인
                val state = checkNotNull(
                    stateRepository.findLocked(key)
                )

                val last = state.lastMeasuredAt

                val points = if (last == null) {

                    // 처음에는 최신 측정값부터 감시
                    listOf(
                        MonitoringPointResponse(
                            measuredAt = latestMeasuredAt,
                            value = latestValue
                        )
                    )

                } else {

                    // 이후에는 아직 처리하지 않은 측정값을 시간순으로 검사
                    metric.points
                        .filter { it.measuredAt.isAfter(last) }
                        .sortedBy { it.measuredAt }
                }

                for (point in points) {

                    if (!point.value.isFinite() ||
                        point.measuredAt.isAfter(snapshot.checkedAt)
                    ) {
                        continue
                    }

                    val type = MonitoringThreshold.transition(
                        warningActive = state.warningActive,
                        value = point.value
                    )

                    if (type != null) {

                        eventRepository.save(
                            MonitoringEventEntity(
                                instanceId = server.instanceId,
                                serverName = server.name,
                                metricName = name,
                                eventType = type,
                                measuredValue = point.value,
                                occurredAt = point.measuredAt
                            )
                        )

                        state.warningActive = type == "WARNING"
                    }

                    state.lastMeasuredAt = point.measuredAt
                }
            }
        }

        // 이벤트 기록은 30일간 보관
        eventRepository.deleteByOccurredAtBefore(
            Instant.now().minus(Duration.ofDays(30))
        )
    }

    @Transactional(readOnly = true)
    fun recent(): List<MonitoringEventResponse> {

        // 최근 24시간 중 최신 200건 조회
        val events = eventRepository
            .findByOccurredAtGreaterThanEqualOrderByOccurredAtDescIdDesc(
                Instant.now().minus(Duration.ofHours(24)),
                PageRequest.of(0, 200)
            )

        return events.map { event ->
            MonitoringEventResponse(
                id = checkNotNull(event.id),
                instanceId = event.instanceId,
                serverName = event.serverName,
                metricName = event.metricName,
                eventType = event.eventType,
                measuredValue = event.measuredValue,
                occurredAt = event.occurredAt
            )
        }
    }
}