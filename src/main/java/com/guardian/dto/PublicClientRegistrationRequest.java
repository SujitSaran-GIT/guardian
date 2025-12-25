package com.guardian.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PublicClientRegistrationRequest {
    @NotBlank(message = "Client name is required")
    @Size(min = 3, max = 100, message = "Client name must be between 3 and 100 characters")
    private String name;
    
    @Size(max = 1000, message = "Description must not exceed 1000 characters")
    private String description;
    
    @NotBlank(message = "Allowed origins are required")
    private String allowedOrigins;
    
    private Integer idleTimeout;
}
