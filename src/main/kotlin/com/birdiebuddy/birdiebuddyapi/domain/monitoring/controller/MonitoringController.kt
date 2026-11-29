package com.birdiebuddy.birdiebuddyapi.domain.monitoring.controller

import com.birdiebuddy.birdiebuddyapi.domain.monitoring.MonitoringResponse
import com.birdiebuddy.birdiebuddyapi.domain.monitoring.service.MonitoringService
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/admin/monitoring")
class MonitoringController(
    private val monitoringService: MonitoringService
) {

    @GetMapping
    fun getMonitoring(): ResponseEntity<MonitoringResponse> {
        val result = monitoringService.getMonitoring()

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(result)
    }
}