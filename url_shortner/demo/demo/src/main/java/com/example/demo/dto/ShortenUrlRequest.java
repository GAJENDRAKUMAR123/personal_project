package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ShortenUrlRequest(
        @NotBlank(message = "URL must not be blank")
        @Pattern(
                regexp = "^(http|https)://.*$",
                message = "URL must start with http:// or https://"
        )
        String originalUrl
) {
}