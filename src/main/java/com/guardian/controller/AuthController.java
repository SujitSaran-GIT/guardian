package com.guardian.controller;

import com.guardian.dto.*;
import com.guardian.dto.AdminLoginResponse;
import com.guardian.dto.AdminRegisterRequest;
import com.guardian.entity.User;
import com.guardian.service.AuthService;
import com.guardian.util.IpUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Slf4j
public class AuthController {
    
    private final AuthService authService;
    
    @PostMapping("/register")
    public ResponseEntity<LoginResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest) {

        String ipAddress = IpUtil.getClientIpAddress(httpRequest);
        String userAgent = IpUtil.getUserAgent(httpRequest);

        var result = authService.register(
                request.getUsername(),
                request.getEmail(),
                request.getPassword(),
                request.getClientId(),
                request.getClientKey(),
                ipAddress,
                userAgent
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new LoginResponse(
                        result.accessToken(),
                        result.refreshToken(),
                        UserDTO.fromEntity(result.user())
                ));
    }

    @PostMapping("/register/admin")
    public ResponseEntity<LoginResponse> registerAdmin(
            @Valid @RequestBody AdminRegisterRequest request,
            HttpServletRequest httpRequest) {

        String ipAddress = IpUtil.getClientIpAddress(httpRequest);
        String userAgent = IpUtil.getUserAgent(httpRequest);

        // Convert string role to enum
        User.UserRole adminRole;
        try {
            adminRole = User.UserRole.valueOf(request.getAdminRole());
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Invalid admin role: " + request.getAdminRole());
        }

        var result = authService.registerAdmin(
                request.getUsername(),
                request.getEmail(),
                request.getPassword(),
                adminRole,
                ipAddress,
                userAgent
        );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new LoginResponse(
                        result.accessToken(),
                        result.refreshToken(),
                        UserDTO.fromEntity(result.user())
                ));
    }
    
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {

        String ipAddress = IpUtil.getClientIpAddress(httpRequest);
        String userAgent = IpUtil.getUserAgent(httpRequest);

        var result = authService.login(
                request.getEmail(),
                request.getPassword(),
                request.getClientId(),
                request.getClientKey(),
                ipAddress,
                userAgent
        );

        return ResponseEntity.ok(new LoginResponse(
                result.accessToken(),
                result.refreshToken(),
                UserDTO.fromEntity(result.user())
        ));
    }

    @PostMapping("/login/admin")
    public ResponseEntity<AdminLoginResponse> loginAdmin(
            @Valid @RequestBody AdminLoginRequest request,
            HttpServletRequest httpRequest) {

        String ipAddress = IpUtil.getClientIpAddress(httpRequest);
        String userAgent = IpUtil.getUserAgent(httpRequest);

        var result = authService.loginAdmin(
                request.email(),
                request.password(),
                ipAddress,
                userAgent
        );

        return ResponseEntity.ok(result);
    }
    
    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refreshToken(
            @RequestBody RefreshTokenRequest request,
            HttpServletRequest httpRequest) {
        
        String ipAddress = IpUtil.getClientIpAddress(httpRequest);
        String userAgent = IpUtil.getUserAgent(httpRequest);
        
        var result = authService.refreshToken(
                request.refreshToken(),
                request.clientId(),
                ipAddress,
                userAgent
        );
        
        return ResponseEntity.ok(new TokenResponse(
                result.accessToken(),
                result.refreshToken()
        ));
    }
    
    @PostMapping("/logout")
    public ResponseEntity<MessageResponse> logout(
            @RequestHeader("Authorization") String authHeader,
            HttpServletRequest httpRequest) {
        
        String token = authHeader.substring(7);
        String ipAddress = IpUtil.getClientIpAddress(httpRequest);
        String userAgent = IpUtil.getUserAgent(httpRequest);
        
        authService.logout(token, ipAddress, userAgent);
        
        return ResponseEntity.ok(new MessageResponse("Logout successful"));
    }
    
    // Additional DTO classes needed
    public record AdminLoginRequest(
            @jakarta.validation.constraints.NotBlank(message = "Email is required")
            @jakarta.validation.constraints.Email(message = "Invalid email format")
            String email,
            @jakarta.validation.constraints.NotBlank(message = "Password is required")
            String password) {}
    public record RefreshTokenRequest(String refreshToken, String clientId) {}
    public record MessageResponse(String message) {}
}
