package com.queuemanagement.dto.response;

import com.queuemanagement.entity.enums.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@AllArgsConstructor
public class AuthResponse {
    private String token;
    private Role   role;
    private Long   userId;
}