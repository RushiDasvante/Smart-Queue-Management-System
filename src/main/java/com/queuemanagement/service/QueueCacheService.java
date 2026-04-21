//package com.queuemanagement.service;
//
//import com.queuemanagement.entity.Queue;
//import com.queuemanagement.entity.enums.TokenStatus;
//import com.queuemanagement.repository.QueueRepository;
//import com.queuemanagement.repository.TokenRepository;
//import lombok.RequiredArgsConstructor;
//import org.springframework.cache.annotation.CacheEvict;
//import org.springframework.cache.annotation.Cacheable;
//import org.springframework.stereotype.Service;
//
//@Service
//@RequiredArgsConstructor
//public class QueueCacheService {
//
//    private final TokenRepository tokenRepository;
//    private final QueueRepository queueRepository;
//
//    @Cacheable(value = "waiting_count", key = "#queueId")
//    public long getWaitingCount(Long queueId) {
//        System.out.println("DB HIT");
//        return tokenRepository.countByQueueIdAndStatus(
//                queueId, TokenStatus.WAITING);
//    }
//
//    @Cacheable(value = "avg_service_time", key = "#queueId")
//    public int getAvgServiceTime(Long queueId) {
//        return queueRepository.findById(queueId)
//                .map(Queue::getAvgServiceTimeMinutes)
//                .orElse(5);
//    }
//
//    @CacheEvict(
//        value = {"waiting_count","avg_service_time"},
//        key = "#queueId"
//    )
//    public void evictQueueCaches(Long queueId) {
//    }
//}