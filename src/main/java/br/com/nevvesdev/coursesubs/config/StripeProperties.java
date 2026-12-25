package br.com.nevvesdev.coursesubs.config;

import java.util.Map;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.stripe")
public record StripeProperties(
        @NotBlank String secretKey,
        @NotEmpty Map<String, @Pattern(regexp = "price_.+", message = "use o ID do preço (price_...)") String> prices,
        @NotBlank String successUrl,
        @NotBlank String cancelUrl) {
}