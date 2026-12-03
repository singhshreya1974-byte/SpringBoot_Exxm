package com.munim.backend.web;

import com.munim.backend.exception.ApiException;
import com.munim.backend.service.IngestCommand;
import com.munim.backend.service.WhatsAppIngestService;
import com.munim.backend.web.dto.FixtureMessageRequest;
import com.munim.backend.web.dto.IngestResponse;
import com.munim.backend.web.dto.WebhookResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class WhatsAppWebhookController {

    private final WhatsAppIngestService ingestService;
    private final ObjectMapper objectMapper;
    private final String verifyToken;
    private final String appSecret;

    public WhatsAppWebhookController(
            WhatsAppIngestService ingestService,
            ObjectMapper objectMapper,
            @Value("${app.whatsapp.verify-token:munim-demo-verify}") String verifyToken,
            @Value("${app.whatsapp.app-secret:}") String appSecret
    ) {
        this.ingestService = ingestService;
        this.objectMapper = objectMapper;
        this.verifyToken = verifyToken;
        this.appSecret = appSecret;
    }

    @GetMapping("/webhooks/whatsapp")
    public ResponseEntity<String> verify(
            @RequestParam(value = "hub.mode", required = false) String mode,
            @RequestParam(value = "hub.verify_token", required = false) String token,
            @RequestParam(value = "hub.challenge", required = false) String challenge
    ) {
        if ("subscribe".equals(mode) && verifyToken.equals(token) && challenge != null) {
            return ResponseEntity.ok(challenge);
        }
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Verification failed");
    }

    @PostMapping("/webhooks/whatsapp")
    public ResponseEntity<WebhookResponse> receive(
            @RequestBody String rawBody,
            @RequestHeader(value = "X-Hub-Signature-256", required = false) String signature
    ) {
        verifySignature(rawBody, signature);

        JsonNode root;
        try {
            root = objectMapper.readTree(rawBody);
        } catch (JacksonException exception) {
            throw ApiException.badRequest("Webhook body is not valid JSON");
        }

        List<IngestResponse> responses = new ArrayList<>();
        if (root.has("entry")) {
            processMetaPayload(root, rawBody, responses);
        } else if (root.has("messageId")) {
            processNormalizedPayload(root, rawBody, responses);
        } else {
            throw ApiException.badRequest("Unsupported webhook payload");
        }

        return ResponseEntity.ok(new WebhookResponse(responses));
    }

    @PostMapping("/fixtures/whatsapp")
    public ResponseEntity<IngestResponse> fixture(@RequestBody FixtureMessageRequest request) {
        String messageId = request.messageId();
        if (messageId == null || messageId.isBlank()) {
            messageId = "fixture-" + UUID.randomUUID();
        }
        if (request.from() == null || request.from().isBlank()) {
            throw ApiException.badRequest("from is required");
        }
        String type = request.type() == null || request.type().isBlank()
                ? "text"
                : request.type();
        String rawPayload;
        try {
            rawPayload = objectMapper.writeValueAsString(request);
        } catch (JacksonException exception) {
            rawPayload = null;
        }

        IngestResponse response = ingestService.ingest(new IngestCommand(
                messageId,
                request.from(),
                type,
                request.text(),
                request.audioUrl(),
                rawPayload
        )).toResponse();
        return ResponseEntity.ok(response);
    }

    private void processMetaPayload(JsonNode root, String rawBody, List<IngestResponse> responses) {
        for (JsonNode entry : root.path("entry")) {
            for (JsonNode change : entry.path("changes")) {
                JsonNode messages = change.path("value").path("messages");
                if (!messages.isArray()) {
                    continue;
                }
                for (JsonNode message : messages) {
                    String messageId = message.path("id").asText(null);
                    String from = message.path("from").asText(null);
                    if (messageId == null || from == null) {
                        continue;
                    }
                    String type = message.path("type").asText("text");
                    String text = null;
                    String mediaReference = null;
                    if ("text".equals(type)) {
                        text = message.path("text").path("body").asText(null);
                    } else if ("audio".equals(type)) {
                        mediaReference = message.path("audio").path("id").asText(null);
                    }

                    responses.add(ingestService.ingest(new IngestCommand(
                            messageId,
                            from,
                            type,
                            text,
                            mediaReference,
                            rawBody
                    )).toResponse());
                }
            }
        }
    }

    private void processNormalizedPayload(JsonNode root, String rawBody, List<IngestResponse> responses) {
        String messageId = root.path("messageId").asText(null);
        String from = root.path("from").asText(null);
        if (messageId == null || from == null) {
            throw ApiException.badRequest("messageId and from are required");
        }
        String type = root.path("type").asText("text");
        String text = root.path("text").asText(null);
        String mediaReference = root.path("audioUrl").asText(null);
        if (mediaReference == null) {
            mediaReference = root.path("audioId").asText(null);
        }
        responses.add(ingestService.ingest(new IngestCommand(
                messageId,
                from,
                type,
                text,
                mediaReference,
                rawBody
        )).toResponse());
    }

    private void verifySignature(String rawBody, String signature) {
        if (appSecret == null || appSecret.isBlank()) {
            return;
        }
        if (signature == null || !signature.startsWith("sha256=")) {
            throw ApiException.forbidden("Missing X-Hub-Signature-256 header");
        }

        String expected = "sha256=" + hmacSha256(rawBody, appSecret);
        boolean matches = MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8)
        );
        if (!matches) {
            throw ApiException.forbidden("Invalid webhook signature");
        }
    }

    private String hmacSha256(String value, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to verify webhook signature", exception);
        }
    }
}
