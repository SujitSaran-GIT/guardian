package com.guardian.controller;

import com.guardian.dto.UserDTO;
import com.guardian.entity.UserSession;
import com.guardian.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {
    
    private final UserService userService;
    
    @GetMapping
    @PreAuthorize("hasAnyRole('GUARDIAN_ADMIN', 'CLIENT_ADMIN')")
    public ResponseEntity<Page<UserDTO>> getAllUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir) {
        
        Sort sort = sortDir.equalsIgnoreCase("ASC") 
                ? Sort.by(sortBy).ascending() 
                : Sort.by(sortBy).descending();
        
        Page<UserDTO> users = userService.getAllUsers(PageRequest.of(page, size, sort))
                .map(UserDTO::fromEntity);
        
        return ResponseEntity.ok(users);
    }
    
    @GetMapping("/search")
    @PreAuthorize("hasAnyRole('GUARDIAN_ADMIN', 'CLIENT_ADMIN')")
    public ResponseEntity<Page<UserDTO>> searchUsers(
            @RequestParam String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Page<UserDTO> users = userService.searchUsers(query, PageRequest.of(page, size))
                .map(UserDTO::fromEntity);
        
        return ResponseEntity.ok(users);
    }
    
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('GUARDIAN_ADMIN', 'CLIENT_ADMIN')")
    public ResponseEntity<UserDTO> getUserById(@PathVariable UUID id) {
        return ResponseEntity.ok(UserDTO.fromEntity(userService.getUserById(id)));
    }
    
    @GetMapping("/{id}/sessions")
    @PreAuthorize("hasAnyRole('GUARDIAN_ADMIN', 'CLIENT_ADMIN')")
    public ResponseEntity<List<UserSession>> getUserSessions(@PathVariable UUID id) {
        return ResponseEntity.ok(userService.getUserSessions(id));
    }
    
    @PutMapping("/{id}/block")
    @PreAuthorize("hasRole('GUARDIAN_ADMIN')")
    public ResponseEntity<MessageResponse> blockUser(@PathVariable UUID id) {
        userService.blockUser(id);
        return ResponseEntity.ok(new MessageResponse("User blocked successfully"));
    }
    
    @PutMapping("/{id}/unblock")
    @PreAuthorize("hasRole('GUARDIAN_ADMIN')")
    public ResponseEntity<MessageResponse> unblockUser(@PathVariable UUID id) {
        userService.unblockUser(id);
        return ResponseEntity.ok(new MessageResponse("User unblocked successfully"));
    }
    
    public record MessageResponse(String message) {}
}
