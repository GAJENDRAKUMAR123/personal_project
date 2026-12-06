package com.example.demo.service;

import com.example.demo.model.UrlMapping;
import com.example.demo.repository.UrlMappingRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import java.net.InetAddress;
import java.net.URI;

@Service
public class UrlShortenerService {

    private static final String BASE62_CHARS = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final int CODE_LENGTH = 7;
    private static final int MAX_RETRIES = 5;
    private static final String CACHE_PREFIX = "url:";
    private static final Duration CACHE_TTL = Duration.ofHours(24);

    private final SecureRandom secureRandom = new SecureRandom();
    private final UrlMappingRepository urlMappingRepository;
    private final StringRedisTemplate redisTemplate;

    public UrlShortenerService(UrlMappingRepository urlMappingRepository, StringRedisTemplate redisTemplate) {
        this.urlMappingRepository = urlMappingRepository;
        this.redisTemplate = redisTemplate;
    }

    public UrlMapping shortenUrl(String originalUrl) {
        validateSafeExternalUrl(originalUrl);
        Optional<UrlMapping> existing = urlMappingRepository.findFirstByOriginalUrl(originalUrl);
        if (existing.isPresent()) {
            UrlMapping mapping = existing.get();
            cacheUrl(mapping.getShortCode(), mapping.getOriginalUrl());
            return mapping;
        }

        for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
            String shortCode = generateRandomBase62Code();
            UrlMapping mapping = new UrlMapping(shortCode, originalUrl);

            try {
                UrlMapping saved = urlMappingRepository.save(mapping);
                cacheUrl(saved.getShortCode(), saved.getOriginalUrl());
                return saved;
            } catch (DataIntegrityViolationException ex) {
                if (attempt == MAX_RETRIES) {
                    throw new RuntimeException("Failed to generate a unique short code after " + MAX_RETRIES + " attempts", ex);
                }
            }
        }
        throw new IllegalStateException("Unexpected error generating short code");
    }

    // @Transactional
    // public Optional<String> getOriginalUrlAndIncrementClicks(String shortCode) {
    //     String cachedUrl = getCachedUrl(shortCode);
    //     if (cachedUrl != null) {
    //         urlMappingRepository.incrementClickCount(shortCode);
    //         return Optional.of(cachedUrl);
    //     }

    //     Optional<UrlMapping> mappingOpt = urlMappingRepository.findByShortCode(shortCode);
    //     if (mappingOpt.isPresent()) {
    //         String originalUrl = mappingOpt.get().getOriginalUrl();
    //         cacheUrl(shortCode, originalUrl);
    //         urlMappingRepository.incrementClickCount(shortCode);
    //         return Optional.of(originalUrl);
    //     }

    //     return Optional.empty();
    // }

    @Transactional
    public Optional<String> getOriginalUrlAndIncrementClicks(String shortCode, String clientIp) {
        String cachedUrl = getCachedUrl(shortCode);
        if (cachedUrl != null) {
            recordUniqueClick(shortCode, clientIp);
            return Optional.of(cachedUrl);
        }

        Optional<UrlMapping> mappingOpt = urlMappingRepository.findByShortCode(shortCode);
        if (mappingOpt.isPresent()) {
            String originalUrl = mappingOpt.get().getOriginalUrl();
            cacheUrl(shortCode, originalUrl);
            recordUniqueClick(shortCode, clientIp);
            return Optional.of(originalUrl);
        }

        return Optional.empty();
    }

    private void recordUniqueClick(String shortCode, String clientIp) {
        try {
            String dedupKey = "click:" + shortCode + ":" + clientIp;
            // Only returns true the FIRST time this IP clicks this link within 60 seconds
            Boolean isFirstClickInWindow = redisTemplate.opsForValue()
                    .setIfAbsent(dedupKey, "1", Duration.ofSeconds(60));
            if (Boolean.TRUE.equals(isFirstClickInWindow)) {
                urlMappingRepository.incrementClickCount(shortCode);
            }
        } catch (Exception e) {
            // Fallback to counting click if Redis is unavailable
            urlMappingRepository.incrementClickCount(shortCode);
        }
    }

    public Optional<UrlMapping> getUrlStats(String shortCode) {
        return urlMappingRepository.findByShortCode(shortCode);
    }

    public List<UrlMapping> getAllUrls() {
        return urlMappingRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public boolean deleteByShortCode(String shortCode) {
        Optional<UrlMapping> mappingOpt = urlMappingRepository.findByShortCode(shortCode);
        if (mappingOpt.isPresent()) {
            urlMappingRepository.delete(mappingOpt.get());
            evictCachedUrl(shortCode);
            return true;
        }
        return false;
    }

    private void cacheUrl(String shortCode, String originalUrl) {
        try {
            redisTemplate.opsForValue().set(CACHE_PREFIX + shortCode, originalUrl, CACHE_TTL);
        } catch (Exception e) {
            System.err.println("REDIS ERROR (set): " + e.getMessage());
        }
    }

    private String getCachedUrl(String shortCode) {
        try {
            return redisTemplate.opsForValue().get(CACHE_PREFIX + shortCode);
        } catch (Exception e) {
            System.err.println("REDIS ERROR (get): " + e.getMessage());
            return null;
        }
    }

    private void evictCachedUrl(String shortCode) {
        try {
            redisTemplate.delete(CACHE_PREFIX + shortCode);
        } catch (Exception e) {
            System.err.println("REDIS ERROR (delete): " + e.getMessage());
        }
    }

    private String generateRandomBase62Code() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            int randomIndex = secureRandom.nextInt(BASE62_CHARS.length());
            sb.append(BASE62_CHARS.charAt(randomIndex));
        }
        return sb.toString();
    }

    private void validateSafeExternalUrl(String rawUrl) {
        try {
            URI uri = URI.create(rawUrl);
            String host = uri.getHost();
            if (host == null || host.equalsIgnoreCase("localhost")) {
                throw new IllegalArgumentException("Internal or invalid host is not allowed.");
            }
            InetAddress address = InetAddress.getByName(host);
            if (address.isAnyLocalAddress()
                    || address.isLoopbackAddress()
                    || address.isLinkLocalAddress()
                    || address.isSiteLocalAddress()) {
                throw new IllegalArgumentException("Private or local network URLs are blocked.");
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Unable to verify destination host.");
        }
    }
}