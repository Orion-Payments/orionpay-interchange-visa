package orionpay.interchange.visa.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import orionpay.interchange.visa.domain.vo.MoneyAmount;

/**
 * A venda da OrionPay (core.transaction, gravada pelo merchant-service) que a liquidação da Visa deve casar.
 */
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InternalTransaction {
    private String transactionId;
    private String rrn;
    private String authCode;
    private MoneyAmount authorizedAmount;
    private String status; // status em core.transaction (APPROVED, REVERSED, ...)
}
