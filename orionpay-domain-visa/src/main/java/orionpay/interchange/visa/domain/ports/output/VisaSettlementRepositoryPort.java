package orionpay.interchange.visa.domain.ports.output;

import orionpay.interchange.visa.domain.model.VisaSettlementMaster;

import java.util.List;

public interface VisaSettlementRepositoryPort {

    VisaSettlementMaster save(VisaSettlementMaster settlement);

    /** Liquidações de um arquivo ainda não conciliadas (FIN-15). */
    List<VisaSettlementMaster> findPendingByFileControlId(Long fileControlId);

    /** A venda já tem outra liquidação MATCHED? Uma segunda vira DISPUTED (liquidação duplicada). */
    boolean existsMatchedForTransaction(String transactionId, Long excludingSettlementId);
}
