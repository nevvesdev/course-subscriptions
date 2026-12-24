package br.com.nevvesdev.coursesubs.service.catalog;

import java.util.List;

import br.com.nevvesdev.coursesubs.domain.catalog.Plan;
import br.com.nevvesdev.coursesubs.domain.catalog.PlanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlanService {

    private final PlanRepository planRepository;

    public PlanService(PlanRepository planRepository) {
        this.planRepository = planRepository;
    }

    @Transactional(readOnly = true)
    public List<Plan> listarAtivos() {
        return planRepository.findByActiveTrueOrderByPriceCentsAsc();
    }
}