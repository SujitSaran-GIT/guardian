package com.guardian.service;

import com.guardian.entity.User;
import com.guardian.entity.User.UserRole;
import com.guardian.entity.User.UserStatus;
import com.guardian.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class AdminService {
    
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    
    @Transactional
    public User registerAdmin(String username, String email, String password, String adminRole, String ipAddress, String userAgent) {
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already exists");
        }
        
        UserRole role = parseAdminRole(adminRole);
        
        String adminClientId = "GUARDIAN_SYSTEM";
        
        User admin = User.builder()
                .username(username)
                .email(email)
                .passwordHash(passwordEncoder.encode(password))
                .clientId(adminClientId)
                .role(role)
                .status(UserStatus.ACTIVE)
                .build();
        
        User savedAdmin = userRepository.save(admin);
        log.info("Admin registered: {} with role: {}", email, role);
        
        auditService.logEvent(
            com.guardian.entity.enums.EventType.ADMIN_CREATED,
            adminClientId,
            "Guardian System",
            savedAdmin.getId(),
            email,
            ipAddress,
            userAgent,
            201,
            "Admin user created: " + email
        );

        log.warn("Saving admin with clientId={}", admin.getClientId());

        
        return savedAdmin;
    }
    
    @Transactional(readOnly = true)
    public User getAdminById(UUID id) {
        User admin = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Admin not found"));
        
        if (admin.getRole() != UserRole.GUARDIAN_ADMIN && admin.getRole() != UserRole.CLIENT_ADMIN) {
            throw new RuntimeException("User is not an admin");
        }
        
        return admin;
    }
    
    @Transactional
    public User updateAdminRole(UUID id, String newAdminRole) {
        User admin = getAdminById(id);
        UserRole newRole = parseAdminRole(newAdminRole);
        
        admin.setRole(newRole);
        User updatedAdmin = userRepository.save(admin);
        
        log.info("Admin role updated for {}: {} -> {}", admin.getEmail(), admin.getRole(), newRole);
        
        return updatedAdmin;
    }
    
    @Transactional
    public void deactivateAdmin(UUID id) {
        User admin = getAdminById(id);
        admin.setStatus(UserStatus.SUSPENDED);
        userRepository.save(admin);
        
        log.info("Admin deactivated: {}", admin.getEmail());
    }
    
    @Transactional
    public void activateAdmin(UUID id) {
        User admin = getAdminById(id);
        admin.setStatus(UserStatus.ACTIVE);
        userRepository.save(admin);
        
        log.info("Admin activated: {}", admin.getEmail());
    }
    
    private UserRole parseAdminRole(String roleString) {
        try {
            UserRole role = UserRole.valueOf(roleString.toUpperCase());
            if (role != UserRole.GUARDIAN_ADMIN && role != UserRole.CLIENT_ADMIN) {
                throw new IllegalArgumentException("Invalid admin role: " + roleString);
            }
            return role;
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid admin role: " + roleString);
        }
    }
}
