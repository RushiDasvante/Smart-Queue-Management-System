package com.queuemanagement.util;

import com.queuemanagement.dto.response.JoinQueueResponse;
import com.queuemanagement.dto.response.TokenPositionResponse;
import com.queuemanagement.dto.response.TokenResponse;
import com.queuemanagement.entity.Token;
import com.queuemanagement.entity.enums.QueueStatus;
import org.springframework.stereotype.Component;

@Component
public class TokenMapper {

    public TokenResponse toTokenResponse(Token token,
                                          long position,
                                          int estimatedWait) {
        return TokenResponse.builder()
                .id(token.getId())
                .tokenNumber(token.getTokenNumber())
                .status(token.getStatus())
                .customerName(token.getCustomer().getName())
                .customerId(token.getCustomer().getId())
                .position(position)
                .estimatedWaitMinutes(estimatedWait)
                .joinedAt(token.getJoinedAt())
                .calledAt(token.getCalledAt())
                .completedAt(token.getCompletedAt())
                .build();
    }

    public JoinQueueResponse toJoinResponse(Token token,
                                             long position,
                                             int estimatedWait) {
        return JoinQueueResponse.builder()
                .tokenId(token.getId())
                .tokenNumber(token.getTokenNumber())
                .position(position)
                .estimatedWaitMinutes(estimatedWait)
                .build();
    }

    public TokenPositionResponse toPositionResponse(Token token,
                                                     long tokensAhead,
                                                     int estimatedWait,
                                                     QueueStatus queueStatus) {
        return TokenPositionResponse.builder()
                .tokenNumber(token.getTokenNumber())
                .currentPosition(tokensAhead + 1)
                .estimatedWaitMinutes(estimatedWait)
                .queueStatus(queueStatus)
                .tokenStatus(token.getStatus())
                .tokensAhead(tokensAhead)
                .build();
    }
}