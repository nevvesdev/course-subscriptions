package br.com.nevvesdev.coursesubs.controller.billing;

import java.util.UUID;

import br.com.nevvesdev.coursesubs.service.billing.SubscriptionDetails;
import br.com.nevvesdev.coursesubs.service.billing.SubscriptionService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/subscriptions")
public class SubscriptionController {

    private final SubscriptionService subscriptionService;

    public SubscriptionController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    @PostMapping("/checkout")
    public CheckoutResponse checkout(@AuthenticationPrincipal Jwt jwt,
                                     @Valid @RequestBody CheckoutRequestBody body) {
        return new CheckoutResponse(subscriptionService.iniciarCheckout(
                UUID.fromString(jwt.getSubject()), body.planCode()));
    }

    @GetMapping("/me")
    public SubscriptionDetails me(@AuthenticationPrincipal Jwt jwt) {
        return subscriptionService.consultar(UUID.fromString(jwt.getSubject()));
    }
}