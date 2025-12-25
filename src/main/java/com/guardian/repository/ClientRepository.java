package com.guardian.repository;

import com.guardian.entity.Client;
import com.guardian.entity.Client.ClientStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ClientRepository extends JpaRepository<Client, UUID> {
    
    Optional<Client> findByClientId(String clientId);
    
    boolean existsByClientId(String clientId);
    
    boolean existsByName(String name);
    
    long countByStatus(ClientStatus status);
    
    @Query("SELECT COUNT(c) FROM Client c WHERE c.status = 'ACTIVE'")
    long countActiveClients();
}