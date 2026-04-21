package com.queuemanagement.service;

import com.queuemanagement.dto.request.LoginRequest;
import com.queuemanagement.dto.request.RegisterRequest;
import com.queuemanagement.dto.response.AuthResponse;
import com.queuemanagement.entity.User;
import com.queuemanagement.exception.UserAlreadyExistsException;
import com.queuemanagement.repository.UserRepository;
import com.queuemanagement.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UserRepository        userRepository;
    private final PasswordEncoder       passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtUtil               jwtUtil;

    @Transactional
    public AuthResponse register(RegisterRequest request) {

        // Guard: reject duplicate emails before touching the DB write path
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new UserAlreadyExistsException(request.getEmail());
        }

        User user = User.builder()
                .name(request.getName())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .role(request.getRole())
                .build();

        User saved = userRepository.save(user);
        log.info("New user registered: id={} role={}", saved.getId(), saved.getRole());

        String token = jwtUtil.generateToken(
                saved.getEmail(),
                saved.getRole().name(),
                saved.getId()
        );

        return AuthResponse.builder()
                .token(token)
                .role(saved.getRole())
                .userId(saved.getId())
                .build();
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {

        // authenticate() internally calls UserDetailsServiceImpl.loadUserByUsername()
        // and verifies the BCrypt hash. Throws BadCredentialsException on failure —
        // which GlobalExceptionHandler maps to a 401 JSON response.
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.getEmail(),
                        request.getPassword()
                )
        );

        // Auth succeeded — load the full entity to include role + id in the token
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(); // can't be absent — authenticate() just proved it exists

        log.info("User logged in: id={} role={}", user.getId(), user.getRole());

        String token = jwtUtil.generateToken(
                user.getEmail(),
                user.getRole().name(),
                user.getId()
        );

        return AuthResponse.builder()
                .token(token)
                .role(user.getRole())
                .userId(user.getId())
                .build();
    }
}