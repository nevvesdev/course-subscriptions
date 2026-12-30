package br.com.nevvesdev.coursesubs.service.billing;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.reconciliation.enabled", havingValue = "true", matchIfMissing = true)
public class ReconciliationJob {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationJob.class);

    private final ReconciliationService reconciliationService;

    public ReconciliationJob(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @Scheduled(initialDelayString = "${app.reconciliation.interval:PT15M}",
            fixedDelayString = "${app.reconciliation.interval:PT15M}")
    public void executar() {
        int alteradas = reconciliationService.reconciliar();
        log.info("Reconciliação concluída: {} assinatura(s) atualizada(s)", alteradas);
    }
}