package com.queuemanagement.controller;

import com.queuemanagement.dto.request.CreateQueueRequest;
import com.queuemanagement.dto.request.UpdateQueueStatusRequest;
import com.queuemanagement.dto.response.OpenQueueResponse;
import com.queuemanagement.dto.response.QueueResponse;
import com.queuemanagement.service.QueueService;
import com.queuemanagement.util.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
//Add this import at the top of QueueController:
import com.queuemanagement.dto.response.QueueStatsResponse;
import com.queuemanagement.service.StatsService;
import java.util.List;
//Add this import:
import com.queuemanagement.dto.request.UpdateQueueSettingsRequest;

@RestController
@RequestMapping("/api/queues")
@RequiredArgsConstructor
public class QueueController {

    private final QueueService queueService;
    
    private final StatsService  statsService;

    // ── PROVIDER endpoints ───────────────────────────────────────────────────

    @PostMapping
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<QueueResponse>> createQueue(
            @Valid @RequestBody CreateQueueRequest request) {

        QueueResponse response = queueService.createQueue(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success("Queue created successfully", response));
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<List<QueueResponse>>> getMyQueues() {

        List<QueueResponse> queues = queueService.getMyQueues();
        return ResponseEntity.ok(
                ApiResponse.success("Queues fetched successfully", queues));
    }

    @PutMapping("/{queueId}/status")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<QueueResponse>> updateQueueStatus(
            @PathVariable Long queueId,
            @Valid @RequestBody UpdateQueueStatusRequest request) {

        QueueResponse response = queueService.updateQueueStatus(queueId, request);
        return ResponseEntity.ok(
                ApiResponse.success("Queue status updated to " + request.getStatus(),
                        response));
    }

    // ── CUSTOMER endpoints ───────────────────────────────────────────────────

    @GetMapping("/open")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<List<OpenQueueResponse>>> getOpenQueues() {

        List<OpenQueueResponse> queues = queueService.getOpenQueues();
        return ResponseEntity.ok(
                ApiResponse.success("Open queues fetched successfully", queues));
    }
    
    
    @GetMapping("/{queueId}/stats")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<QueueStatsResponse>> getQueueStats(
            @PathVariable Long queueId) {

        QueueStatsResponse response = statsService.getTodayStats(queueId);
        return ResponseEntity.ok(
                ApiResponse.success("Stats fetched successfully", response));
    }
 

    // Add this endpoint inside the PROVIDER section:
    @PatchMapping("/{queueId}/settings")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<QueueResponse>> updateQueueSettings(
            @PathVariable Long queueId,
            @Valid @RequestBody UpdateQueueSettingsRequest request) {

        QueueResponse response = queueService.updateQueueSettings(queueId, request);
        return ResponseEntity.ok(
                ApiResponse.success("Queue settings updated successfully", response));
    }
}