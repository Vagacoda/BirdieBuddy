package com.birdiebuddy.birdiebuddyapi.domain.monitoring

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.LockModeType
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.time.Instant

@Entity
@Table(name = "monitoring_metric_state")
class MonitoringMetricStateEntity(

    @Id
    @Column(name = "state_key", length = 80)
    var stateKey: String = "",

    @Column(name = "warning_active", nullable = false)
    var warningActive: Boolean = false,

    @Column(name = "last_measured_at")
    var lastMeasuredAt: Instant? = null
)

interface MonitoringMetricStateRepository :
    JpaRepository<MonitoringMetricStateEntity, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query(
        """
        select s
        from MonitoringMetricStateEntity s
        where s.stateKey = :key
        """
    )
    fun findLocked(
        @Param("key") key: String
    ): MonitoringMetricStateEntity?
}