package com.guardian.service;

import com.guardian.dto.AdminLoginResponse;
import com.guardian.entity.RefreshToken;
import com.guardian.entity.User;
import com.guardian.entity.UserSession;
import com.guardian.entity.enums.EventType;
import com.guardian.exception.RateLimitExceededException;
import com.guardian.repository.RefreshTokenRepository;
import com.guardian.repository.UserSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuthService {
    
    private final UserService userService;
    private final ClientService clientService;
    private final JwtService jwtService;
    private final AuditService auditService;
    private final RateLimitService rateLimitService;
    private final GeoIpService geoIpService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final UserSessionRepository userSessionRepository;
    
    @Transactional
    public LoginResult login(String email, String password, String clientId,
                           String clientKey, String ipAddress, String userAgent) {
        // Validate client
        var client = clientService.validateClient(clientId, clientKey);

        // Check rate limiting
        if (!rateLimitService.allowLoginAttempt(ipAddress)) {
            auditService.logEvent(EventType.RATE_LIMIT_EXCEEDED, clientId, client.getName(),
                    null, email, ipAddress, userAgent, 429, "Login rate limit exceeded");
            throw new RateLimitExceededException("Too many login attempts. Please try again later.");
        }

        // Check if IP is blocked
        if (rateLimitService.isIpBlocked(ipAddress)) {
            auditService.logEvent(EventType.BRUTE_FORCE_DETECTED, clientId, client.getName(),
                    null, email, ipAddress, userAgent, 403, "IP blocked due to multiple failed attempts");
            throw new RuntimeException("Access denied. Too many failed login attempts.");
        }

        try {
            // Authenticate user
            User user = userService.authenticateUser(email, password);

            // Verify user belongs to the client
            if (!user.getClientId().equals(clientId)) {
                throw new RuntimeException("User does not belong to this client");
            }

            // Get location
            String location = geoIpService.getLocation(ipAddress);

            // Update last login
            userService.updateLastLogin(user.getId(), ipAddress, location);

            // Generate tokens
            String accessToken = jwtService.generateToken(
                    user.getId(), user.getEmail(), clientId, user.getRole().name());
            String refreshToken = jwtService.generateRefreshToken(
                    user.getId(), user.getEmail(), clientId);

            // Save refresh token
            saveRefreshToken(refreshToken, user.getId(), clientId);

            // Create user session
            createUserSession(user.getId(), clientId, accessToken, ipAddress, location, userAgent);

            // Reset failed attempts
            rateLimitService.resetFailedAttempts(ipAddress, "login");

            // Log success
            auditService.logEvent(EventType.LOGIN_SUCCESS, clientId, client.getName(),
                    user.getId(), user.getEmail(), ipAddress, userAgent, 200, "Login successful");

            log.info("User logged in successfully: {} from IP: {}", email, ipAddress);

            return new LoginResult(accessToken, refreshToken, user);

        } catch (Exception e) {
            // Record failed attempt
            rateLimitService.recordFailedLogin(ipAddress);

            // Log failure
            auditService.logEvent(EventType.LOGIN_FAILED, clientId, client.getName(),
                    null, email, ipAddress, userAgent, 401, e.getMessage());

            log.warn("Login failed for {}: {}", email, e.getMessage());
            throw e;
        }
    }

    @Transactional
    public AdminLoginResponse loginAdmin(String email, String password, String ipAddress, String userAgent) {
        // Check rate limiting
        if (!rateLimitService.allowLoginAttempt(ipAddress)) {
            auditService.logEvent(EventType.RATE_LIMIT_EXCEEDED, null, "Guardian System",
                    null, email, ipAddress, userAgent, 429, "Admin login rate limit exceeded");
            throw new RateLimitExceededException("Too many login attempts. Please try again later.");
        }

        // Check if IP is blocked
        if (rateLimitService.isIpBlocked(ipAddress)) {
            auditService.logEvent(EventType.BRUTE_FORCE_DETECTED, null, "Guardian System",
                    null, email, ipAddress, userAgent, 403, "IP blocked due to multiple failed attempts");
            throw new RuntimeException("Access denied. Too many failed login attempts.");
        }

        try {
            // Authenticate admin user
            User user = userService.authenticateUser(email, password);

            // Verify user is a GUARDIAN_ADMIN specifically
            if (user.getRole() != User.UserRole.GUARDIAN_ADMIN) {
                throw new RuntimeException("Access denied. Guardian Admin privileges required.");
            }

            // Get location
            String location = geoIpService.getLocation(ipAddress);

            // Update last login
            userService.updateLastLogin(user.getId(), ipAddress, location);

            // For admin users, use a system client ID
            String systemClientId = "guardian-system";

            // Generate tokens
            String accessToken = jwtService.generateToken(
                    user.getId(), user.getEmail(), systemClientId, user.getRole().name());
            String refreshToken = jwtService.generateRefreshToken(
                    user.getId(), user.getEmail(), systemClientId);

            // Save refresh token
            saveRefreshToken(refreshToken, user.getId(), systemClientId);

            // Create user session
            createUserSession(user.getId(), systemClientId, accessToken, ipAddress, location, userAgent);

            // Reset failed attempts
            rateLimitService.resetFailedAttempts(ipAddress, "login");

            // Log success
            auditService.logEvent(EventType.LOGIN_SUCCESS, systemClientId, "Guardian System",
                    user.getId(), user.getEmail(), ipAddress, userAgent, 200, "Guardian Admin login successful");

            log.info("Guardian Admin logged in successfully: {} from IP: {}", email, ipAddress);

            return new AdminLoginResponse(email, password, accessToken, refreshToken, user.getId());

        } catch (Exception e) {
            // Record failed attempt
            rateLimitService.recordFailedLogin(ipAddress);

            // Log failure
            auditService.logEvent(EventType.LOGIN_FAILED, null, "Guardian System",
                    null, email, ipAddress, userAgent, 401, e.getMessage());

            log.warn("Guardian Admin login failed for {}: {}", email, e.getMessage());
            throw e;
        }
    }
    
    @Transactional
    public RegisterResult register(String username, String email, String password,
                                  String clientId, String clientKey,
                                  String ipAddress, String userAgent) {
        // Validate client
        var client = clientService.validateClient(clientId, clientKey);

        // Check rate limiting for registration
        if (!rateLimitService.allowRegistrationAttempt(ipAddress, false)) {
            auditService.logEvent(EventType.RATE_LIMIT_EXCEEDED, clientId, client.getName(),
                    null, email, ipAddress, userAgent, 429, "Registration rate limit exceeded");
            throw new RateLimitExceededException("Too many registration attempts. Please try again later.");
        }

        try {
            // Register user
            User user = userService.registerUser(username, email, password, clientId);

            // Check rate limit for successful registration
            if (!rateLimitService.allowRegistrationAttempt(ipAddress, true)) {
                // This shouldn't happen, but just in case
                log.warn("Registration rate limit check failed after user creation");
            }

            // Get location
            String location = geoIpService.getLocation(ipAddress);

            // Generate tokens
            String accessToken = jwtService.generateToken(
                    user.getId(), user.getEmail(), clientId, user.getRole().name());
            String refreshToken = jwtService.generateRefreshToken(
                    user.getId(), user.getEmail(), clientId);

            // Save refresh token
            saveRefreshToken(refreshToken, user.getId(), clientId);

            // Create user session
            createUserSession(user.getId(), clientId, accessToken, ipAddress, location, userAgent);

            // Log success
            auditService.logEvent(EventType.USER_REGISTRATION_SUCCESS, clientId, client.getName(),
                    user.getId(), user.getEmail(), ipAddress, userAgent, 201, "Registration successful");

            log.info("User registered successfully: {} for client: {}", email, clientId);

            return new RegisterResult(accessToken, refreshToken, user);

        } catch (Exception e) {
            // Record failed attempt
            rateLimitService.recordFailedRegistration(ipAddress);

            // Log failure
            auditService.logEvent(EventType.USER_REGISTRATION_FAILED, clientId, client.getName(),
                    null, email, ipAddress, userAgent, 400, e.getMessage());

            log.warn("Registration failed for {}: {}", email, e.getMessage());
            throw e;
        }
    }

    @Transactional
    public RegisterResult registerAdmin(String username, String email, String password,
                                       User.UserRole adminRole, String ipAddress, String userAgent) {
        // Check rate limiting for admin registration
        if (!rateLimitService.allowRegistrationAttempt(ipAddress, false)) {
            auditService.logEvent(EventType.RATE_LIMIT_EXCEEDED, null, "Guardian System",
                    null, email, ipAddress, userAgent, 429, "Admin registration rate limit exceeded");
            throw new RateLimitExceededException("Too many registration attempts. Please try again later.");
        }

        try {
            // Register admin user
            User user = userService.registerAdminUser(username, email, password, adminRole);

            // Check rate limit for successful registration
            if (!rateLimitService.allowRegistrationAttempt(ipAddress, true)) {
                log.warn("Admin registration rate limit check failed after user creation");
            }

            // Get location
            String location = geoIpService.getLocation(ipAddress);

            // For admin users, use a system client ID
            String systemClientId = "guardian-system";

            // Generate tokens
            String accessToken = jwtService.generateToken(
                    user.getId(), user.getEmail(), systemClientId, user.getRole().name());
            String refreshToken = jwtService.generateRefreshToken(
                    user.getId(), user.getEmail(), systemClientId);

            // Save refresh token
            saveRefreshToken(refreshToken, user.getId(), systemClientId);

            // Create user session
            createUserSession(user.getId(), systemClientId, accessToken, ipAddress, location, userAgent);

            // Log success
            auditService.logEvent(EventType.USER_REGISTRATION_SUCCESS, systemClientId, "Guardian System",
                    user.getId(), user.getEmail(), ipAddress, userAgent, 201, "Admin registration successful");

            log.info("Admin user registered successfully: {} with role: {}", email, adminRole);

            return new RegisterResult(accessToken, refreshToken, user);

        } catch (Exception e) {
            // Record failed attempt
            rateLimitService.recordFailedRegistration(ipAddress);

            // Log failure
            auditService.logEvent(EventType.USER_REGISTRATION_FAILED, null, "Guardian System",
                    null, email, ipAddress, userAgent, 400, e.getMessage());

            log.warn("Admin registration failed for {}: {}", email, e.getMessage());
            throw e;
        }
    }
    
    @Transactional
    public TokenRefreshResult refreshToken(String refreshToken, String clientId, 
                                          String ipAddress, String userAgent) {
        // Validate refresh token
        RefreshToken token = refreshTokenRepository.findByToken(refreshToken)
                .orElseThrow(() -> new RuntimeException("Invalid refresh token"));
        
        if (token.getRevoked() || token.isExpired()) {
            auditService.logEvent(EventType.TOKEN_INVALID, clientId, null,
                    token.getUserId(), null, ipAddress, userAgent, 401, "Invalid or expired refresh token");
            throw new RuntimeException("Invalid or expired refresh token");
        }
        
        // Verify client
        if (!token.getClientId().equals(clientId)) {
            throw new RuntimeException("Token does not belong to this client");
        }
        
        // Get user
        User user = userService.getUserById(token.getUserId());
        
        // Generate new tokens
        String newAccessToken = jwtService.generateToken(
                user.getId(), user.getEmail(), clientId, user.getRole().name());
        String newRefreshToken = jwtService.generateRefreshToken(
                user.getId(), user.getEmail(), clientId);
        
        // Revoke old refresh token
        token.setRevoked(true);
        refreshTokenRepository.save(token);
        
        // Save new refresh token
        saveRefreshToken(newRefreshToken, user.getId(), clientId);
        
        // Log event
        auditService.logEvent(EventType.TOKEN_REFRESHED, clientId, null,
                user.getId(), user.getEmail(), ipAddress, userAgent, 200, "Token refreshed successfully");
        
        return new TokenRefreshResult(newAccessToken, newRefreshToken);
    }
    
    @Transactional
    public void logout(String token, String ipAddress, String userAgent) {
        try {
            // Extract user info from token
            UUID userId = jwtService.extractUserId(token);
            String email = jwtService.extractEmail(token);
            String clientId = jwtService.extractClientId(token);
            
            // Deactivate session
            userSessionRepository.deactivateSession(token);
            
            // Revoke all refresh tokens for this user
            refreshTokenRepository.revokeAllUserTokens(userId);
            
            // Log logout
            auditService.logEvent(EventType.LOGOUT_SUCCESS, clientId, null,
                    userId, email, ipAddress, userAgent, 200, "Logout successful");
            
            log.info("User logged out: {}", email);
            
        } catch (Exception e) {
            log.error("Logout failed: {}", e.getMessage());
            throw new RuntimeException("Logout failed");
        }
    }
    
    private void saveRefreshToken(String token, UUID userId, String clientId) {
        LocalDateTime expiresAt = LocalDateTime.now().plusDays(7);
        
        RefreshToken refreshToken = RefreshToken.builder()
                .token(token)
                .userId(userId)
                .clientId(clientId)
                .expiresAt(expiresAt)
                .revoked(false)
                .build();
        
        refreshTokenRepository.save(refreshToken);
    }
    
    private void createUserSession(UUID userId, String clientId, String sessionToken,
                                  String ipAddress, String location, String userAgent) {
        LocalDateTime expiresAt = LocalDateTime.now().plusHours(1);
        
        UserSession session = UserSession.builder()
                .userId(userId)
                .clientId(clientId)
                .sessionToken(sessionToken)
                .ipAddress(ipAddress)
                .location(location)
                .userAgent(userAgent)
                .expiresAt(expiresAt)
                .active(true)
                .build();
        
        userSessionRepository.save(session);
    }
    
    // DTOs for return values
    public record LoginResult(String accessToken, String refreshToken, User user) {}
    public record RegisterResult(String accessToken, String refreshToken, User user) {}
    public record TokenRefreshResult(String accessToken, String refreshToken) {}
}
