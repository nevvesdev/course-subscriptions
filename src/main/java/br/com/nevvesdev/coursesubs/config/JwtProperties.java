package br.com.nevvesdev.coursesubs.config;

import java.time.Duration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.jwt")
public record JwtProperties(
        @NotBlank @Size(min = 32, message = "defina JWT_SECRET com pelo menos 32 caracteres") String secret,
        @NotNull Duration expiration,
        @NotBlank String issuer) {
}