package com.guardian.controller;

import com.guardian.dto.HealthMetricsDTO;
import com.guardian.service.HealthMonitorService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
public class HealthController {
    
    private final HealthMonitorService healthMonitorService;
    
    @GetMapping("/metrics")
    public ResponseEntity<HealthMetricsDTO> getHealthMetrics() {
        return ResponseEntity.ok(healthMonitorService.getHealthMetrics());
    }
    
    @GetMapping("/status")
    public ResponseEntity<StatusResponse> getStatus() {
        return ResponseEntity.ok(new StatusResponse("OK", "Guardian Auth Platform is running"));
    }
    
    public record StatusResponse(String status, String message) {}
}