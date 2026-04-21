package com.queuemanagement.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

// Wrapper returned by GET /api/queues/{queueId}/tokens
// Groups tokens by status for the provider's dashboard view
@Getter
@Builder
public class QueueTokensResponse {
    private List<TokenResponse> waiting;
    private List<TokenResponse> serving;
    private List<TokenResponse> done;
    private List<TokenResponse> skipped;
    private List<TokenResponse> noShow;
}