package com.queuemanagement.controller;

import com.queuemanagement.util.ApiResponse;
import com.queuemanagement.util.CacheInspector;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Dev-only endpoint — only active when Spring profile is "dev" or "default".
 * Remove or restrict before deploying to production.
 */
@RestController
@RequestMapping("/api/dev/cache")
@RequiredArgsConstructor
@Profile({"dev", "default"})
public class CacheController {

    private final CacheInspector cacheInspector;

    @GetMapping
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> inspectCache(
            @RequestParam(defaultValue = "queue:*") String pattern) {

        Map<String, Object> entries = cacheInspector.inspect(pattern);
        return ResponseEntity.ok(
                ApiResponse.success(
                        "Cache entries for pattern: " + pattern, entries));
    }

    @DeleteMapping("/{key}")
    @PreAuthorize("hasRole('PROVIDER')")
    public ResponseEntity<ApiResponse<Void>> evictKey(
            @PathVariable String key) {

        boolean deleted = cacheInspector.evict(key);
        return ResponseEntity.ok(
                ApiResponse.success(deleted
                        ? "Key evicted: " + key
                        : "Key not found: " + key));
    }
}