package com.birdiebuddy.birdiebuddyapi.domain.monitoring.controller

import com.birdiebuddy.birdiebuddyapi.domain.monitoring.MonitoringEventResponse
import com.birdiebuddy.birdiebuddyapi.domain.monitoring.service.MonitoringEventService
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/admin/monitoring/events")
class MonitoringEventController(
    private val eventService: MonitoringEventService
) {

    @GetMapping
    fun recent(): ResponseEntity<List<MonitoringEventResponse>> {

        val events = eventService.recent()

        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .body(events)
    }
}