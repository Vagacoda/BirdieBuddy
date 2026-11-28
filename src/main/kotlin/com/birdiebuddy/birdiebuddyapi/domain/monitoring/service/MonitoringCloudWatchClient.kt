package com.birdiebuddy.birdiebuddyapi.domain.monitoring.service

import org.springframework.stereotype.Component
import software.amazon.awssdk.services.cloudwatch.CloudWatchClient
import software.amazon.awssdk.services.cloudwatch.model.DimensionFilter
import software.amazon.awssdk.services.cloudwatch.model.ListMetricsRequest
import software.amazon.awssdk.services.cloudwatch.model.Metric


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
}