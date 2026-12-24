package br.com.nevvesdev.coursesubs.controller.catalog;

import java.util.List;

import br.com.nevvesdev.coursesubs.service.catalog.PlanService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/plans")
public class PlanController {

    private final PlanService planService;

    public PlanController(PlanService planService) {
        this.planService = planService;
    }

    @GetMapping
    public List<PlanResponse> listar() {
        return planService.listarAtivos().stream().map(PlanResponse::de).toList();
    }
}