package com.example.demo.controller;

import com.example.demo.dto.ShortenUrlRequest;
import com.example.demo.dto.ShortenUrlResponse;
import com.example.demo.model.UrlMapping;
import com.example.demo.service.UrlShortenerService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
public class UrlShortenerController {

    private final UrlShortenerService urlShortenerService;

    public UrlShortenerController(UrlShortenerService urlShortenerService) {
        this.urlShortenerService = urlShortenerService;
    }

    @PostMapping("/api/urls")
    public ResponseEntity<ShortenUrlResponse> createShortUrl(
            @Valid @RequestBody ShortenUrlRequest request,
            HttpServletRequest servletRequest
    ) {
        UrlMapping saved = urlShortenerService.shortenUrl(request.originalUrl());
        String baseUrl = buildBaseUrl(servletRequest);

        ShortenUrlResponse response = new ShortenUrlResponse(
                saved.getShortCode(),
                baseUrl + "/" + saved.getShortCode(),
                saved.getOriginalUrl(),
                saved.getClickCount(),
                saved.getCreatedAt()
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // @GetMapping("/{shortCode:[a-zA-Z0-9]{7}}")
    // public ResponseEntity<Void> redirectToOriginalUrl(@PathVariable String shortCode) {
    //     return urlShortenerService.getOriginalUrlAndIncrementClicks(shortCode)
    //             .map(originalUrl -> {
    //                 HttpHeaders headers = new HttpHeaders();
    //                 headers.setLocation(URI.create(originalUrl));
    //                 return new ResponseEntity<Void>(headers, HttpStatus.FOUND);
    //             })
    //             .orElseGet(() -> ResponseEntity.notFound().build());
    // }

    @GetMapping("/{shortCode:[a-zA-Z0-9]{7}}")
    public ResponseEntity<Void> redirectToOriginalUrl(
            @PathVariable String shortCode,
            HttpServletRequest request
    ) {
        String clientIp = extractClientIp(request);
        return urlShortenerService.getOriginalUrlAndIncrementClicks(shortCode, clientIp)
                .map(originalUrl -> {
                    HttpHeaders headers = new HttpHeaders();
                    headers.setLocation(URI.create(originalUrl));
                    return new ResponseEntity<Void>(headers, HttpStatus.FOUND);
                })
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<java.util.Map<String, String>> handleIllegalArgument(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(java.util.Map.of("error", ex.getMessage()));
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    @GetMapping("/api/urls/{shortCode:[a-zA-Z0-9]{7}}/stats")
    public ResponseEntity<ShortenUrlResponse> getStats(
            @PathVariable String shortCode,
            HttpServletRequest servletRequest
    ) {
        String baseUrl = buildBaseUrl(servletRequest);
        return urlShortenerService.getUrlStats(shortCode)
                .map(mapping -> ResponseEntity.ok(new ShortenUrlResponse(
                        mapping.getShortCode(),
                        baseUrl + "/" + mapping.getShortCode(),
                        mapping.getOriginalUrl(),
                        mapping.getClickCount(),
                        mapping.getCreatedAt()
                )))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    private String buildBaseUrl(HttpServletRequest request) {
        String scheme = request.getScheme();
        String serverName = request.getServerName();
        int serverPort = request.getServerPort();

        boolean isDefaultPort = ("http".equals(scheme) && serverPort == 80)
                || ("https".equals(scheme) && serverPort == 443);

        return isDefaultPort
                ? scheme + "://" + serverName
                : scheme + "://" + serverName + ":" + serverPort;
    }

    @GetMapping("/api/urls")
    public ResponseEntity<java.util.List<ShortenUrlResponse>> getAllUrls(HttpServletRequest servletRequest) {
        String baseUrl = buildBaseUrl(servletRequest);
        java.util.List<ShortenUrlResponse> urls = urlShortenerService.getAllUrls()
                .stream()
                .map(mapping -> new ShortenUrlResponse(
                        mapping.getShortCode(),
                        baseUrl + "/" + mapping.getShortCode(),
                        mapping.getOriginalUrl(),
                        mapping.getClickCount(),
                        mapping.getCreatedAt()
                ))
                .toList();
        return ResponseEntity.ok(urls);
    }

    @DeleteMapping("/api/urls/{shortCode:[a-zA-Z0-9]{7}}")
    public ResponseEntity<Void> deleteUrl(@PathVariable String shortCode) {
        boolean deleted = urlShortenerService.deleteByShortCode(shortCode);
        return deleted ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }
}