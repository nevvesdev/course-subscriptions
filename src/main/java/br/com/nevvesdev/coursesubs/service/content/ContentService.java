package br.com.nevvesdev.coursesubs.service.content;

import java.util.List;
import java.util.UUID;

import br.com.nevvesdev.coursesubs.domain.billing.Subscription;
import br.com.nevvesdev.coursesubs.domain.billing.SubscriptionRepository;
import br.com.nevvesdev.coursesubs.domain.billing.SubscriptionStatus;
import br.com.nevvesdev.coursesubs.exception.SubscriptionRequiredException;
import org.springframework.stereotype.Service;

@Service
public class ContentService {

    private static final List<String> AULAS = List.of(
            "Aula 1: o que é um webhook",
            "Aula 2: idempotência na prática",
            "Aula 3: eventos fora de ordem");

    private final SubscriptionRepository subscriptions;

    public ContentService(SubscriptionRepository subscriptions) {
        this.subscriptions = subscriptions;
    }

    public List<String> listarAulas(UUID userId) {
        boolean liberado = subscriptions
                .findByUserIdAndStatusNot(userId, SubscriptionStatus.CANCELED)
                .map(Subscription::permiteAcesso)
                .orElse(false);
        if (!liberado) {
            throw new SubscriptionRequiredException();
        }
        return AULAS;
    }
}