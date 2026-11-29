package com.birdiebuddy.birdiebuddyapi.domain.monitoring.service

import com.birdiebuddy.birdiebuddyapi.domain.monitoring.MonitoringMetricResponse
import com.birdiebuddy.birdiebuddyapi.domain.monitoring.MonitoringResponse
import com.birdiebuddy.birdiebuddyapi.domain.monitoring.MonitoringServerResponse
import com.birdiebuddy.birdiebuddyapi.domain.monitoring.MonitoringTargets
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import software.amazon.awssdk.core.exception.SdkException
import java.time.Instant

@Service
class MonitoringService(
    private val targets: MonitoringTargets,
    private val ec2Client: MonitoringEc2Client,
    private val cloudWatchClient: MonitoringCloudWatchClient
) {

    private val logger = LoggerFactory.getLogger(
        MonitoringService::class.java
    )

    private var cachedResponse: MonitoringResponse? = null

    @Synchronized
    fun getMonitoring(): MonitoringResponse {
        val checkedAt = Instant.now()

        // 최근 60초 안에 조회한 결과가 있으면 재사용
        val cached = cachedResponse

        if (cached != null &&
            checkedAt.isBefore(cached.checkedAt.plusSeconds(60))
        ) {
            return cached
        }

        try {
            val instanceIds = targets.servers.map { server ->
                server.instanceId
            }

            // 네 서버의 EC2 상태 조회
            val states = ec2Client.getInstanceStates(instanceIds)

            // 서버별로 CPU·메모리·디스크 지표 찾기
            val metricsByServer = targets.servers.associate { server ->
                server.instanceId to
                        cloudWatchClient.findMetrics(server.instanceId)
            }

            // 찾아낸 모든 지표의 측정값을 한 번에 조회
            val allMetrics = metricsByServer.values.flatten()

            val values = cloudWatchClient.getMetricValues(
                metrics = allMetrics,
                checkedAt = checkedAt
            )

            // 서버별 응답 DTO 생성
            val servers = targets.servers.map { server ->
                val state = states[server.instanceId] ?: "unknown"

                val metrics = metricsByServer[server.instanceId]
                    .orEmpty()

                fun getMetric(
                    metricName: String
                ): MonitoringMetricResponse {

                    val metric = metrics.firstOrNull {
                        it.metricName() == metricName
                    }

                    val result = values[metric]
                        ?: MonitoringMetricResponse(
                            latestValue = null,
                            latestMeasuredAt = null,
                            points = emptyList()
                        )

                    // 중지된 서버의 과거 값을 현재 사용률로 표시하지 않음
                    return if (state == "running") {
                        result
                    } else {
                        result.copy(latestValue = null)
                    }
                }

                MonitoringServerResponse(
                    name = server.name,
                    instanceId = server.instanceId,
                    instanceState = state,
                    cpu = getMetric("cpu_usage_active"),
                    memory = getMetric("mem_used_percent"),
                    disk = getMetric("disk_used_percent")
                )
            }

            val response = MonitoringResponse(
                checkedAt = checkedAt,
                servers = servers
            )

            cachedResponse = response
            return response

        } catch (exception: SdkException) {
            logger.error("AWS 모니터링 조회 실패", exception)

            throw ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                "AWS 모니터링 정보를 가져오지 못했습니다."
            )
        } catch (exception: IllegalStateException) {
            logger.error("모니터링 조회 결과 처리 실패", exception)

            throw ResponseStatusException(
                HttpStatus.BAD_GATEWAY,
                "모니터링 조회 결과를 확인하지 못했습니다."
            )
        }
    }
}