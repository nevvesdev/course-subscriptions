package br.com.nevvesdev.coursesubs.domain.billing;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

    Optional<Subscription> findByUserIdAndStatusNot(UUID userId, SubscriptionStatus status);
}