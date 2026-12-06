package orionpay.interchange.visa.domain.service;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import orionpay.interchange.visa.domain.model.InternalTransaction;
import orionpay.interchange.visa.domain.model.VisaReconciliationHistory;
import orionpay.interchange.visa.domain.model.VisaSettlementMaster;
import orionpay.interchange.visa.domain.ports.output.InternalTransactionPort;
import orionpay.interchange.visa.domain.ports.output.VisaReconciliationHistoryPort;
import orionpay.interchange.visa.domain.ports.output.VisaSettlementRepositoryPort;
import orionpay.interchange.visa.domain.vo.ReconciliationStatus;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Concilia a liquidação da Visa (TC 50) com a venda da OrionPay (FIN-15, ADR 0004 do merchant-service).
 * Chave: RRN + código de autorização. O resultado decide se o dinheiro é liberado ao lojista: o settlement-service só
 * paga parcela de venda com liquidação MATCHED.
 * <ul>
 *   <li>sem venda correspondente → UNMATCHED_VISA;</li>
 *   <li>venda que não está aprovada (ex.: estornada) → DISPUTED;</li>
 *   <li>valor diferente → DISPUTED;</li>
 *   <li>venda que já tem outra liquidação MATCHED → DISPUTED (duplicada);</li>
 *   <li>caso contrário → MATCHED.</li>
 * </ul>
 * Fora UNMATCHED_VISA, o id da venda fica gravado na liquidação para a análise da divergência.
 */
@RequiredArgsConstructor
public class FinancialReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(FinancialReconciliationService.class);

    private final VisaSettlementRepositoryPort settlementRepositoryPort;
    private final InternalTransactionPort internalTransactionPort;
    private final VisaReconciliationHistoryPort reconciliationHistoryPort;

    public VisaSettlementMaster reconcile(VisaSettlementMaster settlement) {
        ReconciliationStatus oldStatus = settlement.getReconciliationStatus();
        String rrn = settlement.getRrnNumber();
        String authCode = settlement.getAuthCode();

        ReconciliationStatus newStatus;
        String reason;
        if (rrn == null || rrn.isBlank() || authCode == null || authCode.isBlank()) {
            newStatus = ReconciliationStatus.UNMATCHED_VISA;
            reason = "Liquidação sem RRN ou código de autorização.";
        } else {
            Optional<InternalTransaction> internal = internalTransactionPort.findByRrnAndAuthCode(rrn, authCode);
            if (internal.isEmpty()) {
                newStatus = ReconciliationStatus.UNMATCHED_VISA;
                reason = "Venda não encontrada na OrionPay (RRN " + rrn + ", autorização " + authCode + ").";
            } else {
                InternalTransaction sale = internal.get();
                settlement.setTransactionIdOrionpay(sale.getTransactionId());
                if (!"APPROVED".equals(sale.getStatus())) {
                    newStatus = ReconciliationStatus.DISPUTED;
                    reason = "Venda liquidada pela Visa, mas está " + sale.getStatus() + " na OrionPay.";
                } else if (settlement.getGrossAmount().value().compareTo(sale.getAuthorizedAmount().value()) != 0) {
                    newStatus = ReconciliationStatus.DISPUTED;
                    reason = String.format("Divergência de valor. Visa: %s, OrionPay: %s",
                            settlement.getGrossAmount().value(), sale.getAuthorizedAmount().value());
                } else if (settlementRepositoryPort.existsMatchedForTransaction(sale.getTransactionId(), settlement.getId())) {
                    newStatus = ReconciliationStatus.DISPUTED;
                    reason = "Liquidação duplicada: a venda já tem outra liquidação conciliada.";
                } else {
                    newStatus = ReconciliationStatus.MATCHED;
                    reason = "Valor e venda conferem.";
                }
            }
        }

        settlement.changeReconciliationStatus(newStatus);
        VisaSettlementMaster saved = settlementRepositoryPort.save(settlement);
        reconciliationHistoryPort.save(VisaReconciliationHistory.builder()
                .settlementMasterId(saved.getId())
                .oldStatus(oldStatus)
                .newStatus(newStatus)
                .reason(reason)
                .changedAt(LocalDateTime.now())
                .build());
        log.info("Conciliação da liquidação {} (RRN {}): {} -> {}. {}", saved.getId(), rrn, oldStatus, newStatus, reason);
        return saved;
    }
}
