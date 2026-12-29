package br.com.nevvesdev.coursesubs.config;

import com.stripe.StripeClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(StripeProperties.class)
public class StripeConfig {

    @Bean
    StripeClient stripeClient(StripeProperties properties) {
        String chave = properties.secretKey();
        // Trava de segurança: este projeto nunca roda com chave de produção.
        // A mensagem não inclui o valor, para a chave não ir parar no log.
        if (!chave.startsWith("sk_test_") && !chave.startsWith("rk_test_")) {
            throw new IllegalStateException("STRIPE_SECRET_KEY deve ser uma chave de teste (sk_test_...)");
        }
        return StripeClient.builder()
                .setApiKey(chave)
                .setConnectTimeout(5_000)
                .setReadTimeout(15_000)
                .setMaxNetworkRetries(2)
                .build();
    }
}