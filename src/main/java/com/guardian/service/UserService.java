package com.guardian.service;

import com.guardian.entity.User;
import com.guardian.entity.User.UserRole;
import com.guardian.entity.User.UserStatus;
import com.guardian.entity.UserSession;
import com.guardian.repository.UserRepository;
import com.guardian.repository.UserSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class UserService {
    
    private final UserRepository userRepository;
    private final UserSessionRepository userSessionRepository;
    private final PasswordEncoder passwordEncoder;
    
    @Transactional
    public User registerUser(String username, String email, String password, String clientId) {
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already exists");
        }

        User user = User.builder()
                .username(username)
                .email(email)
                .passwordHash(passwordEncoder.encode(password))
                .clientId(clientId)
                .role(UserRole.USER)
                .status(UserStatus.ACTIVE)
                .build();

        User savedUser = userRepository.save(user);
        log.info("User registered: {} for client: {}", email, clientId);

        return savedUser;
    }

    @Transactional
    public User registerAdminUser(String username, String email, String password, UserRole adminRole) {
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already exists");
        }

        User user = User.builder()
                .username(username)
                .email(email)
                .passwordHash(passwordEncoder.encode(password))
                .clientId("GUARDIAN_SYSTEM") // Admin users belong to the system client
                .role(adminRole)
                .status(UserStatus.ACTIVE)
                .build();

        User savedUser = userRepository.save(user);
        log.info("Admin user registered: {} with role: {}", email, adminRole);

        return savedUser;
    }
    
    @Transactional(readOnly = true)
    public User authenticateUser(String email, String password) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Invalid credentials"));
        
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new RuntimeException("User account is not active");
        }
        
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new RuntimeException("Invalid credentials");
        }
        
        return user;
    }
    
    @Transactional
    public void updateLastLogin(UUID userId, String ipAddress, String location) {
        User user = getUserById(userId);
        user.setLastLoginAt(LocalDateTime.now());
        user.setLastLoginIp(ipAddress);
        user.setLastLoginLocation(location);
        userRepository.save(user);
    }
    
    @Transactional(readOnly = true)
    public User getUserById(UUID id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }
    
    @Transactional(readOnly = true)
    public User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }
    
    @Transactional(readOnly = true)
    public Page<User> getAllUsers(Pageable pageable) {
        return userRepository.findAll(pageable);
    }
    
    @Transactional(readOnly = true)
    public Page<User> searchUsers(String search, Pageable pageable) {
        return userRepository.searchUsers(search, pageable);
    }
    
    @Transactional(readOnly = true)
    public Page<User> getUsersByClient(String clientId, Pageable pageable) {
        return userRepository.findByClientId(clientId, pageable);
    }
    
    @Transactional(readOnly = true)
    public List<UserSession> getUserSessions(UUID userId) {
        return userSessionRepository.findByUserId(userId);
    }
    
    @Transactional(readOnly = true)
    public List<UserSession> getActiveUserSessions(UUID userId) {
        return userSessionRepository.findActiveSessionsByUser(userId, LocalDateTime.now());
    }
    
    @Transactional
    public void blockUser(UUID id) {
        User user = getUserById(id);
        user.setStatus(UserStatus.BLOCKED);
        userRepository.save(user);
        
        // Deactivate all user sessions
        userSessionRepository.deactivateAllUserSessions(id);
        
        log.info("User blocked: {}", user.getEmail());
    }
    
    @Transactional
    public void unblockUser(UUID id) {
        User user = getUserById(id);
        user.setStatus(UserStatus.ACTIVE);
        userRepository.save(user);
        log.info("User unblocked: {}", user.getEmail());
    }
    
    @Transactional(readOnly = true)
    public long getTotalUsers() {
        return userRepository.count();
    }
    
    @Transactional(readOnly = true)
    public long getActiveUsers() {
        return userRepository.countActiveUsers();
    }
    
    @Transactional(readOnly = true)
    public long getUsersByClientCount(String clientId) {
        return userRepository.countByClientId(clientId);
    }
}
