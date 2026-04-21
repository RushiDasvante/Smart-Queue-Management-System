package com.queuemanagement.controller;

import com.queuemanagement.dto.request.UpdateTokenStatusRequest;
import com.queuemanagement.dto.response.*;
import com.queuemanagement.service.TokenService;
import com.queuemanagement.util.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class TokenController {

    private final TokenService tokenService;

    // ── CUSTOMER endpoints ────────────────────────────────────────────────────

    @PostMapping("/api/queues/{queueId}/join")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<JoinQueueResponse>> joinQueue(
            @PathVariable Long queueId) {

        JoinQueueResponse response = tokenService.joinQueue(queueId);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Joined queue successfully", response));
    }

    @GetMapping("/api/tokens/{tokenId}/position")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<TokenPositionResponse>> getPosition(
            @PathVariable Long tokenId) {

        TokenPositionResponse response = tokenService.getTokenPosition(tokenId);
        return ResponseEntity.ok(
                ApiResponse.success("Position fetched successfully", response));
    }

    @DeleteMapping("/api/tokens/{tokenId}/leave")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<Void>> leaveQueue(
            @PathVariable Long tokenId) {

        tokenService.leaveQueue(tokenId);
        return ResponseEntity.ok(
                ApiResponse.success("Left queue successfully"));
    }

    // ── PROVIDER endpoints ────────────────────────────────────────────────────

    @PutMapping("/api/tokens/{tokenId}/status")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<TokenResponse>> updateTokenStatus(
            @PathVariable Long tokenId,
            @Valid @RequestBody UpdateTokenStatusRequest request) {

        TokenResponse response = tokenService.updateTokenStatus(tokenId, request);
        return ResponseEntity.ok(
                ApiResponse.success("Token status updated to " + request.getStatus(),
                        response));
    }

    @GetMapping("/api/queues/{queueId}/tokens")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<QueueTokensResponse>> getQueueTokens(
            @PathVariable Long queueId) {

        QueueTokensResponse response = tokenService.getQueueTokens(queueId);
        return ResponseEntity.ok(
                ApiResponse.success("Tokens fetched successfully", response));
    }
}