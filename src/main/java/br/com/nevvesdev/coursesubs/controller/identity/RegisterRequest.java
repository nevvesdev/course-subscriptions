package br.com.nevvesdev.coursesubs.controller.identity;

import java.nio.charset.StandardCharsets;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "informe o nome")
        @Size(max = 120, message = "o nome deve ter no máximo 120 caracteres")
        String name,

        @NotBlank(message = "informe o e-mail")
        @Email(message = "e-mail inválido")
        @Size(max = 254, message = "e-mail muito longo")
        String email,

        @NotBlank(message = "informe a senha")
        @Size(min = 8, message = "a senha deve ter pelo menos 8 caracteres")
        String password) {

    @AssertTrue(message = "a senha deve ter no máximo 72 bytes")
    public boolean isPasswordDentroDoLimite() {
        // O BCrypt só aceita até 72 bytes.
        return password == null || password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}