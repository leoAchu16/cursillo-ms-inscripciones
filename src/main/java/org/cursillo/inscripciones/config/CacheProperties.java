package org.cursillo.inscripciones.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.Map;

@Validated
@ConfigurationProperties(prefix = "cache")
public record CacheProperties(
        @NotBlank String keyPrefix,
        @NotNull Duration defaultTtl,
        @NotEmpty Map<String, @Valid Dominio> domains) {

    public record Dominio(@NotNull Duration ttl) {}
}
