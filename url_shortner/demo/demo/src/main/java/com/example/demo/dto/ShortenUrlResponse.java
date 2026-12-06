package com.example.demo.dto;

import java.time.LocalDateTime;

public record ShortenUrlResponse(
        String shortCode,
        String shortUrl,
        String originalUrl,
        Long clickCount,
        LocalDateTime createdAt
) {
}