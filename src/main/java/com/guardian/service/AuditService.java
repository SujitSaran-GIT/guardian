package com.guardian.service;

import com.guardian.entity.AuditLog;
import com.guardian.entity.enums.EventType;
import com.guardian.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuditService {
    
    private final AuditLogRepository auditLogRepository;
    private final GeoIpService geoIpService;
    
    @Async
    @Transactional
    public void logEvent(EventType eventType, String clientId, String clientName, 
                        UUID userId, String userEmail, String ipAddress, 
                        String userAgent, Integer statusCode, String details) {
        try {
            String location = geoIpService.getLocation(ipAddress);
            
            AuditLog auditLog = AuditLog.builder()
                    .eventType(eventType)
                    .clientId(clientId)
                    .clientName(clientName)
                    .userId(userId)
                    .userEmail(userEmail)
                    .ipAddress(ipAddress)
                    .location(location)
                    .userAgent(userAgent)
                    .statusCode(statusCode)
                    .details(details)
                    .build();
            
            auditLogRepository.save(auditLog);
            log.debug("Audit log created: {} for user: {}", eventType, userEmail);
        } catch (Exception e) {
            log.error("Failed to create audit log: {}", e.getMessage());
        }
    }
    
    @Transactional(readOnly = true)
    public Page<AuditLog> getAllAudits(Pageable pageable) {
        return auditLogRepository.findAll(pageable);
    }
    
    @Transactional(readOnly = true)
    public Page<AuditLog> getAuditsByClient(String clientId, Pageable pageable) {
        return auditLogRepository.findByClientId(clientId, pageable);
    }
    
    @Transactional(readOnly = true)
    public Page<AuditLog> getAuditsByEventType(EventType eventType, Pageable pageable) {
        return auditLogRepository.findByEventType(eventType, pageable);
    }
    
    @Transactional(readOnly = true)
    public Page<AuditLog> getAuditsByFilters(String clientId, EventType eventType, 
                                             String ipAddress, LocalDateTime startDate, 
                                             LocalDateTime endDate, Pageable pageable) {
        return auditLogRepository.findByFilters(clientId, eventType, ipAddress, 
                                                startDate, endDate, pageable);
    }
    
    @Transactional(readOnly = true)
    public AuditLog getAuditById(UUID id) {
        return auditLogRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Audit log not found"));
    }
    
    @Transactional(readOnly = true)
    public Map<String, Object> getAuditKPIs() {
        Map<String, Object> kpis = new HashMap<>();
        
        long totalEvents = auditLogRepository.count();
        long successfulEvents = auditLogRepository.countSuccessfulEvents();
        long failedEvents = auditLogRepository.countFailedEvents();
        
        double successRate = totalEvents > 0 ? 
            (double) successfulEvents / totalEvents * 100 : 0;
        double failureRate = totalEvents > 0 ? 
            (double) failedEvents / totalEvents * 100 : 0;
        
        kpis.put("totalEvents", totalEvents);
        kpis.put("successfulEvents", successfulEvents);
        kpis.put("failedEvents", failedEvents);
        kpis.put("successRate", Math.round(successRate * 100.0) / 100.0);
        kpis.put("failureRate", Math.round(failureRate * 100.0) / 100.0);
        
        return kpis;
    }
    
    @Transactional(readOnly = true)
    public List<AuditLog> getRecentLogs(int days) {
        LocalDateTime startDate = LocalDateTime.now().minusDays(days);
        return auditLogRepository.findRecentLogs(startDate);
    }
    
    @Transactional(readOnly = true)
    public List<AuditLog> getDailyEventCounts(int days) {
        LocalDateTime startDate = LocalDateTime.now().minusDays(days);
        return auditLogRepository.getDailyEventCounts(startDate);
    }
    
    @Transactional(readOnly = true)
    public List<AuditLog> getEventCountsByClient(int days) {
        LocalDateTime startDate = LocalDateTime.now().minusDays(days);
        return auditLogRepository.getEventCountsByClient(startDate);
    }
}
