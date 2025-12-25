package com.guardian.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Validates configuration on application startup
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class StartupValidator {
    
    private final JwtConfig jwtConfig;
    
    @EventListener(ApplicationReadyEvent.class)
    public void validateConfiguration() {
        log.info("=".repeat(60));
        log.info("Guardian Authentication Platform - Startup Validation");
        log.info("=".repeat(60));
        
        // Validate JWT Secret
        if (!jwtConfig.isSecretValid()) {
            log.warn("⚠️  JWT secret is too short! Must be at least 256 bits (32 bytes)");
            log.warn("⚠️  Current length: {} bytes", jwtConfig.getSecret().getBytes().length);
            log.warn("⚠️  This is a SECURITY RISK in production!");
        } else {
            log.info("✓ JWT secret is valid (>= 256 bits)");
        }
        
        // Log JWT Configuration
        log.info("JWT Configuration:");
        log.info("  - Issuer: {}", jwtConfig.getIssuer());
        log.info("  - Access Token Expiration: {} ms ({} hour(s))", 
                jwtConfig.getExpiration(), 
                jwtConfig.getExpiration() / (1000 * 60 * 60));
        log.info("  - Refresh Token Expiration: {} ms ({} day(s))", 
                jwtConfig.getRefreshExpiration(), 
                jwtConfig.getRefreshExpirationInDays());
        
        // Warn about default secret
        if (jwtConfig.getSecret().contains("change-in-production")) {
            log.warn("⚠️  WARNING: Using default JWT secret!");
            log.warn("⚠️  Please set JWT_SECRET environment variable in production!");
        }
        
        log.info("=".repeat(60));
        log.info("Application is ready to accept requests");
        log.info("=".repeat(60));
    }
}
