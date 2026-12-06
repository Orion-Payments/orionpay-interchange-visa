package orionpay.interchange.visa.incoming.application.batch.tasklet;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import orionpay.interchange.visa.domain.model.VisaSettlementMaster;
import orionpay.interchange.visa.domain.ports.output.VisaSettlementRepositoryPort;
import orionpay.interchange.visa.domain.service.FinancialReconciliationService;
import orionpay.interchange.visa.domain.vo.ReconciliationStatus;
import orionpay.interchange.visa.incoming.application.batch.context.VisaProcessContext;
import org.springframework.batch.core.StepContribution;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.repeat.RepeatStatus;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;

/**
 * Concilia as liquidações PENDING deste arquivo com as vendas reais (FIN-15). Roda só depois que o trailer conferiu:
 * arquivo com totais errados não libera nada.
 */
@Slf4j
@Component
@StepScope
@RequiredArgsConstructor
public class ReconciliationTasklet implements Tasklet {

    private final VisaProcessContext visaProcessContext;
    private final FinancialReconciliationService reconciliationService;
    private final VisaSettlementRepositoryPort settlementRepositoryPort;

    @Override
    public RepeatStatus execute(StepContribution contribution, ChunkContext chunkContext) {
        Long fileControlId = visaProcessContext.getFileControlId();
        Map<ReconciliationStatus, Integer> summary = new EnumMap<>(ReconciliationStatus.class);
        for (VisaSettlementMaster settlement : settlementRepositoryPort.findPendingByFileControlId(fileControlId)) {
            VisaSettlementMaster reconciled = reconciliationService.reconcile(settlement);
            summary.merge(reconciled.getReconciliationStatus(), 1, Integer::sum);
        }
        log.info("Conciliação do arquivo {} concluída: {}", fileControlId, summary);
        return RepeatStatus.FINISHED;
    }
}
