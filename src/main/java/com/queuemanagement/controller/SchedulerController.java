package com.queuemanagement.controller;

import com.queuemanagement.scheduler.DailyStatsScheduler;
import com.queuemanagement.scheduler.NoShowScheduler;
import com.queuemanagement.util.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dev/schedulers")
@RequiredArgsConstructor
@Profile({"dev", "default"})
public class SchedulerController {

    private final NoShowScheduler     noShowScheduler;
    private final DailyStatsScheduler dailyStatsScheduler;

    @PostMapping("/no-show")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<Void>> triggerNoShow() {
        noShowScheduler.detectNoShows();
        return ResponseEntity.ok(
                ApiResponse.success("No-show detection triggered successfully"));
    }

    @PostMapping("/daily-stats")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<Void>> triggerDailyStats() {
        dailyStatsScheduler.runNow();
        return ResponseEntity.ok(
                ApiResponse.success("Daily stats scheduler triggered successfully"));
    }
}