package com.munim.backend.service;

import com.munim.backend.domain.TranscriptSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Service
public class WhisperTranscriptionService implements TranscriptionService {

    private final String apiKey;
    private final String transcriptionUrl;
    private final String model;
    private final RestClient restClient;

    public WhisperTranscriptionService(
            @Value("${app.ai.whisper.api-key:}") String apiKey,
            @Value("${app.ai.whisper.url:https://api.openai.com/v1/audio/transcriptions}") String transcriptionUrl,
            @Value("${app.ai.whisper.model:whisper-1}") String model
    ) {
        this.apiKey = apiKey;
        this.transcriptionUrl = transcriptionUrl;
        this.model = model;
        this.restClient = RestClient.create();
    }

    @Override
    public TranscriptionResult transcribe(String mediaReference) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "Audio transcription is not configured. Set OPENAI_API_KEY or send fixture text."
            );
        }
        if (mediaReference == null || !(mediaReference.startsWith("https://")
                || mediaReference.startsWith("http://"))) {
            throw new IllegalStateException(
                    "Audio transcription needs a downloadable audio URL in this demo."
            );
        }

        byte[] audio = restClient.get()
                .uri(mediaReference)
                .retrieve()
                .body(byte[].class);
        if (audio == null || audio.length == 0) {
            throw new IllegalStateException("Downloaded audio was empty");
        }

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new ByteArrayResource(audio) {
            @Override
            public String getFilename() {
                return "audio.ogg";
            }
        });
        body.add("model", model);

        @SuppressWarnings("unchecked")
        Map<String, Object> response = restClient.post()
                .uri(transcriptionUrl)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body)
                .retrieve()
                .body(Map.class);

        if (response == null || response.get("text") == null) {
            throw new IllegalStateException("Whisper response did not contain text");
        }

        return new TranscriptionResult(
                String.valueOf(response.get("text")),
                TranscriptSource.WHISPER,
                0.9
        );
    }
}
