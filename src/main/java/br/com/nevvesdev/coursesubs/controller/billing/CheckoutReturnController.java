package br.com.nevvesdev.coursesubs.controller.billing;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Páginas de retorno do Stripe. Apenas informativas: não alteram nenhum estado (ADR 0002). */
@RestController
@RequestMapping("/api/v1/checkout")
public class CheckoutReturnController {

    @GetMapping("/success")
    public Map<String, String> success() {
        return Map.of("message", "Recebemos seu retorno. O acesso é liberado após a confirmação do pagamento.");
    }

    @GetMapping("/cancel")
    public Map<String, String> cancel() {
        return Map.of("message", "Checkout cancelado. Nenhuma cobrança foi feita.");
    }
}