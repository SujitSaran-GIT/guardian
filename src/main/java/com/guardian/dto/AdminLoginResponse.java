package com.guardian.dto;

import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class AdminLoginResponse {
    private String email;
    private String password;
    private String accessToken;
    private String refreshToken;
    private UUID id;
}
