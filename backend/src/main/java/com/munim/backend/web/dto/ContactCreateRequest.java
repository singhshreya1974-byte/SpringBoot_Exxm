package com.munim.backend.web.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

public record ContactCreateRequest(
        @NotBlank String name,
        @NotBlank String phone,
        List<String> aliases
) {
}
