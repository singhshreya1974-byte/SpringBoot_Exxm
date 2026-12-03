package com.munim.backend.web.dto;

import java.util.List;

public record WebhookResponse(List<IngestResponse> messages) {
}
