package br.com.nevvesdev.coursesubs.controller.identity;

import java.time.Instant;

import br.com.nevvesdev.coursesubs.domain.identity.AccessToken;

public record TokenResponse(String accessToken, String tokenType, Instant expiresAt) {

    static TokenResponse de(AccessToken token) {
        return new TokenResponse(token.value(), "Bearer", token.expiresAt());
    }
}