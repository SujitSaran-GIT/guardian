package com.guardian.controller;

import com.guardian.dto.AdminRegistrationRequest;
import com.guardian.dto.UserDTO;
import com.guardian.service.AdminService;
import com.guardian.util.IpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Slf4j
public class AdminController {
    
    private final AdminService adminService;
    
    @PostMapping("/register")
    public ResponseEntity<AdminRegistrationResponse> registerAdmin(
            @Valid @RequestBody AdminRegistrationRequest request,
            HttpServletRequest httpRequest) {
        
        String ipAddress = IpUtil.getClientIpAddress(httpRequest);
        String userAgent = IpUtil.getUserAgent(httpRequest);
        
        var admin = adminService.registerAdmin(
                request.getUsername(),
                request.getEmail(),
                request.getPassword(),
                request.getAdminRole(),
                ipAddress,
                userAgent
        );
        
        log.info("Admin registered: {} with role: {} from IP: {}", 
                 admin.getEmail(), admin.getRole(), ipAddress);
        
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new AdminRegistrationResponse(
                        UserDTO.fromEntity(admin),
                        "Admin account created successfully"
                ));
    }
    
    @GetMapping("/admins/{id}")
    @PreAuthorize("hasAuthority('GUARDIAN_ADMIN')")
    public ResponseEntity<UserDTO> getAdminById(@PathVariable UUID id) {
        var admin = adminService.getAdminById(id);
        return ResponseEntity.ok(UserDTO.fromEntity(admin));
    }
    
    @PutMapping("/admins/{id}/role")
    @PreAuthorize("hasAuthority('GUARDIAN_ADMIN')")
    public ResponseEntity<AdminRoleUpdateResponse> updateAdminRole(
            @PathVariable UUID id,
            @RequestBody AdminRoleUpdateRequest request) {
        
        var admin = adminService.updateAdminRole(id, request.newAdminRole());
        
        return ResponseEntity.ok(new AdminRoleUpdateResponse(
                UserDTO.fromEntity(admin),
                "Admin role updated successfully"
        ));
    }
    
    @PutMapping("/admins/{id}/deactivate")
    @PreAuthorize("hasAuthority('GUARDIAN_ADMIN')")
    public ResponseEntity<MessageResponse> deactivateAdmin(@PathVariable UUID id) {
        adminService.deactivateAdmin(id);
        return ResponseEntity.ok(new MessageResponse("Admin deactivated successfully"));
    }
    
    @PutMapping("/admins/{id}/activate")
    @PreAuthorize("hasAuthority('GUARDIAN_ADMIN')")
    public ResponseEntity<MessageResponse> activateAdmin(@PathVariable UUID id) {
        adminService.activateAdmin(id);
        return ResponseEntity.ok(new MessageResponse("Admin activated successfully"));
    }
    
    public record AdminRegistrationResponse(UserDTO admin, String message) {}
    public record AdminRoleUpdateRequest(String newAdminRole) {}
    public record AdminRoleUpdateResponse(UserDTO admin, String message) {}
    public record MessageResponse(String message) {}
}
