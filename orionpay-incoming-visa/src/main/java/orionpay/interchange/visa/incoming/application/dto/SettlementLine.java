package orionpay.interchange.visa.incoming.application.dto;

import orionpay.interchange.visa.domain.model.VisaSettlementMaster;

/** Liquidação lida do TC 50 e a linha original, que vai para a auditoria. */
public record SettlementLine(VisaSettlementMaster settlement, String rawLine) {
}
