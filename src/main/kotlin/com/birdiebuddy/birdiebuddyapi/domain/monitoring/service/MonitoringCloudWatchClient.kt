package com.birdiebuddy.birdiebuddyapi.domain.monitoring.service

import org.springframework.stereotype.Component
import software.amazon.awssdk.services.cloudwatch.CloudWatchClient
import software.amazon.awssdk.services.cloudwatch.model.DimensionFilter
import software.amazon.awssdk.services.cloudwatch.model.ListMetricsRequest
import software.amazon.awssdk.services.cloudwatch.model.Metric
import com.birdiebuddy.birdiebuddyapi.domain.monitoring.MonitoringMetricResponse
import com.birdiebuddy.birdiebuddyapi.domain.monitoring.MonitoringPointResponse
import software.amazon.awssdk.services.cloudwatch.model.GetMetricDataRequest
import software.amazon.awssdk.services.cloudwatch.model.MetricDataQuery
import software.amazon.awssdk.services.cloudwatch.model.MetricStat
import software.amazon.awssdk.services.cloudwatch.model.ScanBy
import java.time.Duration
import java.time.Instant


@Component
class MonitoringCloudWatchClient(
    private val cloudWatchClient: CloudWatchClient
) {

    fun findMetrics(instanceId: String): List<Metric> {

        val request = ListMetricsRequest.builder()
            .namespace("BirdieBuddy/Monitoring")
            .dimensions(
                DimensionFilter.builder()
                    .name("InstanceId")
                    .value(instanceId)
                    .build()
            )
            .build()

        val metricNames = setOf(
            "cpu_usage_active",
            "mem_used_percent",
            "disk_used_percent"
        )

        return cloudWatchClient.listMetricsPaginator(request)
            .flatMap { response ->
                response.metrics()
            }
            .filter { metric ->
                metric.metricName() in metricNames
            }
    }

    fun getMetricValues(
        metrics: List<Metric>,
        checkedAt: Instant
    ): Map<Metric, MonitoringMetricResponse> {

        if (metrics.isEmpty()) {
            return emptyMap()
        }

        // 각 지표에 대한 조회 조건 생성
        val queries = metrics.mapIndexed { index, metric ->
            MetricDataQuery.builder()
                .id("m$index")
                .metricStat(
                    MetricStat.builder()
                        .metric(metric)
                        .period(60)
                        .stat("Average")
                        .build()
                )
                .returnData(true)
                .build()
        }

        // 최근 1시간의 측정값을 한 번에 조회
        val request = GetMetricDataRequest.builder()
            .startTime(checkedAt.minus(Duration.ofHours(1)))
            .endTime(checkedAt)
            .metricDataQueries(queries)
            .scanBy(ScanBy.TIMESTAMP_ASCENDING)
            .build()

        val response = cloudWatchClient.getMetricData(request)

        // 요청에 붙였던 m0, m1 등의 ID로 결과 구분
        val results = response.metricDataResults()
            .associateBy { result -> result.id() }

        return metrics.mapIndexed { index, metric ->
            val result = results["m$index"]

            if (result == null ||
                result.statusCodeAsString() != "Complete"
            ) {
                throw IllegalStateException(
                    "CloudWatch 지표 조회를 완료하지 못했습니다."
                )
            }

            // 측정 시각과 값을 짝지어 그래프 점으로 변환
            val points = result.timestamps()
                .zip(result.values())
                .map { (time, value) ->
                    MonitoringPointResponse(
                        measuredAt = time,
                        value = value
                    )
                }
                .sortedBy { point -> point.measuredAt }

            val latest = points.lastOrNull()

            // 5분 넘게 갱신되지 않은 값은 현재 사용률로 표시하지 않음
            val isFresh = latest != null &&
                    !latest.measuredAt.isBefore(
                        checkedAt.minus(Duration.ofMinutes(5))
                    )

            metric to MonitoringMetricResponse(
                latestValue = if (isFresh) latest?.value else null,
                latestMeasuredAt = latest?.measuredAt,
                points = points
            )
        }.toMap()
    }
}