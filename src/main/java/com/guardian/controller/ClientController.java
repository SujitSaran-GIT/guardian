package com.guardian.controller;

import com.guardian.dto.ClientDTO;
import com.guardian.dto.PublicClientRegistrationRequest;
import com.guardian.entity.Client;
import com.guardian.service.ClientService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/clients")
@RequiredArgsConstructor
public class ClientController {
    
    private final ClientService clientService;
    
    @PostMapping
    @PreAuthorize("hasRole('GUARDIAN_ADMIN')")
    public ResponseEntity<ClientRegistrationResponse> registerClient(
            @RequestBody ClientRegistrationRequest request) {
        
        Client client = clientService.registerClient(
                request.name(),
                request.description(),
                request.allowedOrigins(),
                request.idleTimeout()
        );
        
        // Return client credentials (only shown once)
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ClientRegistrationResponse(
                        client.getClientId(),
                        client.getClientKey(), // Plain text key (only available during registration)
                        "Store these credentials securely. The client key cannot be retrieved again."
                ));
    }
    
    @PostMapping("/public-register")
    public ResponseEntity<ClientRegistrationResponse> publicRegisterClient(
            @Valid @RequestBody PublicClientRegistrationRequest request) {
        
        Client client = clientService.publicRegisterClient(
                request.getName(),
                request.getDescription(),
                request.getAllowedOrigins(),
                request.getIdleTimeout()
        );
        
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ClientRegistrationResponse(
                        client.getClientId(),
                        client.getClientKey(),
                        "Store these credentials securely. The client key cannot be retrieved again."
                ));
    }
    
    @GetMapping
    @PreAuthorize("hasRole('GUARDIAN_ADMIN')")
    public ResponseEntity<List<ClientDTO>> getAllClients() {
        List<ClientDTO> clients = clientService.getAllClients().stream()
                .map(ClientDTO::fromEntity)
                .collect(Collectors.toList());
        return ResponseEntity.ok(clients);
    }
    
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('GUARDIAN_ADMIN')")
    public ResponseEntity<ClientDTO> getClientById(@PathVariable UUID id) {
        return ResponseEntity.ok(ClientDTO.fromEntity(clientService.getClientById(id)));
    }
    
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('GUARDIAN_ADMIN')")
    public ResponseEntity<ClientDTO> updateClient(
            @PathVariable UUID id,
            @RequestBody ClientUpdateRequest request) {
        
        Client client = clientService.updateClient(
                id,
                request.name(),
                request.description(),
                request.allowedOrigins(),
                request.idleTimeout()
        );
        
        return ResponseEntity.ok(ClientDTO.fromEntity(client));
    }
    
    @PutMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('GUARDIAN_ADMIN')")
    public ResponseEntity<MessageResponse> deactivateClient(@PathVariable UUID id) {
        clientService.deactivateClient(id);
        return ResponseEntity.ok(new MessageResponse("Client deactivated successfully"));
    }
    
    @PutMapping("/{id}/activate")
    @PreAuthorize("hasRole('GUARDIAN_ADMIN')")
    public ResponseEntity<MessageResponse> activateClient(@PathVariable UUID id) {
        clientService.activateClient(id);
        return ResponseEntity.ok(new MessageResponse("Client activated successfully"));
    }
    
    // DTOs
    public record ClientRegistrationRequest(
            String name, 
            String description, 
            String allowedOrigins, 
            Integer idleTimeout) {}
    
    public record ClientUpdateRequest(
            String name, 
            String description, 
            String allowedOrigins, 
            Integer idleTimeout) {}
    
    public record ClientRegistrationResponse(
            String clientId, 
            String clientKey, 
            String message) {}
    
    public record MessageResponse(String message) {}
}
