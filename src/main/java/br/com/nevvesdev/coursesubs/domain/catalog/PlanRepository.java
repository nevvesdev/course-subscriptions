package br.com.nevvesdev.coursesubs.domain.catalog;

import java.util.List;
import java.util.UUID;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PlanRepository extends JpaRepository<Plan, UUID> {

    List<Plan> findByActiveTrueOrderByPriceCentsAsc();
    Optional<Plan> findByCodeAndActiveTrue(String code);
}