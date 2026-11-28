package com.birdiebuddy.birdiebuddyapi.domain.monitoring.service

import org.springframework.stereotype.Component
import software.amazon.awssdk.services.ec2.Ec2Client
import software.amazon.awssdk.services.ec2.model.DescribeInstancesRequest

@Component
class MonitoringEc2Client(
    private val ec2Client: Ec2Client
) {

    fun getInstanceStates(
        instanceIds: List<String>
    ): Map<String, String> {

        // ID 없이 조회하면 전체 인스턴스를 조회할 수 있으므로 방지
        if (instanceIds.isEmpty()) {
            return emptyMap()
        }

        val request = DescribeInstancesRequest.builder()
            .instanceIds(instanceIds)
            .build()

        val response = ec2Client.describeInstances(request)

        // AWS 응답의 묶음을 풀어 서버 목록으로 변환
        val instances = response.reservations()
            .flatMap { reservation ->
                reservation.instances()
            }

        val states = instances.associate { instance ->
            instance.instanceId() to
                    (instance.state()?.nameAsString() ?: "unknown")
        }

        // 요청한 서버가 응답에 없다면 unknown으로 표시
        return instanceIds.associateWith { instanceId ->
            states[instanceId] ?: "unknown"
        }
    }
}