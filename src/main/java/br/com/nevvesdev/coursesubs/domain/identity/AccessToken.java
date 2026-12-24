package br.com.nevvesdev.coursesubs.domain.identity;

import java.time.Instant;

public record AccessToken(String value, Instant expiresAt) {
}