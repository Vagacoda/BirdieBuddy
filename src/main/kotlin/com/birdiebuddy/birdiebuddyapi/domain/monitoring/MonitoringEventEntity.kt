package com.birdiebuddy.birdiebuddyapi.domain.monitoring

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import java.time.Instant
import org.springframework.data.domain.Pageable

@Entity
@Table(
    name = "monitoring_event",
    indexes = [
        Index(
            name = "idx_monitoring_event_time",
            columnList = "occurred_at"
        )
    ]
)
class MonitoringEventEntity(

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null,

    @Column(name = "instance_id", nullable = false, length = 40)
    var instanceId: String = "",

    @Column(name = "server_name", nullable = false, length = 40)
    var serverName: String = "",

    @Column(name = "metric_name", nullable = false, length = 20)
    var metricName: String = "",

    @Column(name = "event_type", nullable = false, length = 20)
    var eventType: String = "",

    @Column(name = "measured_value", nullable = false)
    var measuredValue: Double = 0.0,

    @Column(name = "occurred_at", nullable = false)
    var occurredAt: Instant = Instant.EPOCH
)

interface MonitoringEventRepository :
    JpaRepository<MonitoringEventEntity, Long> {

    fun findByOccurredAtGreaterThanEqualOrderByOccurredAtDescIdDesc(
        since: Instant,
        pageable: Pageable
    ): List<MonitoringEventEntity>

    fun deleteByOccurredAtBefore(
        before: Instant
    ): Long
}