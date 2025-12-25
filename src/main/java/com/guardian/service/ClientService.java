package com.guardian.service;

import com.guardian.entity.Client;
import com.guardian.entity.Client.ClientStatus;
import com.guardian.exception.InvalidClientException;
import com.guardian.repository.ClientRepository;
import com.guardian.util.EncryptionUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class ClientService {
    
    private final ClientRepository clientRepository;
    private final EncryptionUtil encryptionUtil;
    
    @Transactional
    public Client registerClient(String name, String description, 
                                String allowedOrigins, Integer idleTimeout) {
        if (clientRepository.existsByName(name)) {
            throw new IllegalArgumentException("Client name already exists");
        }
        
        String clientId = "CLIENT_" + UUID.randomUUID().toString();
        String clientKey = UUID.randomUUID().toString();
        String encryptedKey = encryptionUtil.encrypt(clientKey);
        
        Client client = Client.builder()
                .clientId(clientId)
                .clientKey(encryptedKey)
                .name(name)
                .description(description)
                .allowedOrigins(allowedOrigins)
                .idleTimeout(idleTimeout != null ? idleTimeout : 1800)
                .status(ClientStatus.ACTIVE)
                .build();
        
        Client savedClient = clientRepository.save(client);
        log.info("Client registered: {} with ID: {}", name, clientId);
        
        // Return plain text key only once during registration
        savedClient.setClientKey(clientKey);
        return savedClient;
    }
    
    @Transactional(readOnly = true)
    public Client validateClient(String clientId, String clientKey) {
        Client client = clientRepository.findByClientId(clientId)
                .orElseThrow(() -> new InvalidClientException("Invalid client credentials"));
        
        if (client.getStatus() != ClientStatus.ACTIVE) {
            throw new InvalidClientException("Client is not active");
        }
        
        String decryptedKey = encryptionUtil.decrypt(client.getClientKey());
        if (!decryptedKey.equals(clientKey)) {
            throw new InvalidClientException("Invalid client credentials");
        }
        
        return client;
    }
    
    @Transactional(readOnly = true)
    public Client getClientById(UUID id) {
        return clientRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Client not found"));
    }
    
    @Transactional(readOnly = true)
    public Client getClientByClientId(String clientId) {
        return clientRepository.findByClientId(clientId)
                .orElseThrow(() -> new RuntimeException("Client not found"));
    }
    
    @Transactional(readOnly = true)
    public List<Client> getAllClients() {
        return clientRepository.findAll();
    }
    
    @Transactional
    public Client updateClient(UUID id, String name, String description, 
                              String allowedOrigins, Integer idleTimeout) {
        Client client = getClientById(id);
        
        if (name != null && !name.equals(client.getName())) {
            if (clientRepository.existsByName(name)) {
                throw new IllegalArgumentException("Client name already exists");
            }
            client.setName(name);
        }
        
        if (description != null) {
            client.setDescription(description);
        }
        
        if (allowedOrigins != null) {
            client.setAllowedOrigins(allowedOrigins);
        }
        
        if (idleTimeout != null) {
            client.setIdleTimeout(idleTimeout);
        }
        
        return clientRepository.save(client);
    }
    
    @Transactional
    public void deactivateClient(UUID id) {
        Client client = getClientById(id);
        client.setStatus(ClientStatus.INACTIVE);
        clientRepository.save(client);
        log.info("Client deactivated: {}", client.getClientId());
    }
    
    @Transactional
    public void activateClient(UUID id) {
        Client client = getClientById(id);
        client.setStatus(ClientStatus.ACTIVE);
        clientRepository.save(client);
        log.info("Client activated: {}", client.getClientId());
    }
    
    @Transactional(readOnly = true)
    public long getTotalClients() {
        return clientRepository.count();
    }
    
    @Transactional(readOnly = true)
    public long getActiveClients() {
        return clientRepository.countActiveClients();
    }
    
    @Transactional
    public Client publicRegisterClient(String name, String description, 
                                       String allowedOrigins, Integer idleTimeout) {
        if (clientRepository.existsByName(name)) {
            throw new IllegalArgumentException("Client name already exists");
        }
        
        String clientId = "CLIENT_" + UUID.randomUUID().toString();
        String clientKey = UUID.randomUUID().toString();
        String encryptedKey = encryptionUtil.encrypt(clientKey);
        
        Client client = Client.builder()
                .clientId(clientId)
                .clientKey(encryptedKey)
                .name(name)
                .description(description)
                .allowedOrigins(allowedOrigins)
                .idleTimeout(idleTimeout != null ? idleTimeout : 1800)
                .status(ClientStatus.ACTIVE)
                .build();
        
        Client savedClient = clientRepository.save(client);
        log.info("Public client registration: {} with ID: {}", name, clientId);
        
        savedClient.setClientKey(clientKey);
        return savedClient;
    }
}