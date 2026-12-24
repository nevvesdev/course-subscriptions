package br.com.nevvesdev.coursesubs.controller.identity;

import java.nio.charset.StandardCharsets;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "informe o e-mail") String email,
        @NotBlank(message = "informe a senha") String password) {

    @AssertTrue(message = "a senha deve ter no máximo 72 bytes")
    public boolean isPasswordDentroDoLimite() {
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}