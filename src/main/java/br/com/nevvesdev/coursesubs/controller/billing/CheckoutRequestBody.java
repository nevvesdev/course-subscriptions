package br.com.nevvesdev.coursesubs.controller.billing;

import jakarta.validation.constraints.NotBlank;

public record CheckoutRequestBody(@NotBlank(message = "informe o plano") String planCode) {
}