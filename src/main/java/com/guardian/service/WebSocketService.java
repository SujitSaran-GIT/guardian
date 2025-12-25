package com.guardian.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class WebSocketService {
    
    private final SimpMessagingTemplate messagingTemplate;
    private final HealthMonitorService healthMonitorService;
    
    @Scheduled(fixedDelayString = "${websocket.update-interval}")
    public void sendHealthUpdates() {
        try {
            var metrics = healthMonitorService.getHealthMetrics();
            messagingTemplate.convertAndSend("/topic/health", metrics);
        } catch (Exception e) {
            log.error("Failed to send health updates: {}", e.getMessage());
        }
    }
    
    public void sendAuditUpdate(Object auditLog) {
        try {
            messagingTemplate.convertAndSend("/topic/audit", auditLog);
        } catch (Exception e) {
            log.error("Failed to send audit update: {}", e.getMessage());
        }
    }
}