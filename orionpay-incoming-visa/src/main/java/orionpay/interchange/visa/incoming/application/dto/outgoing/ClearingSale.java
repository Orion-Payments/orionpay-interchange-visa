package orionpay.interchange.visa.incoming.application.dto.outgoing;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Venda aprovada lida de core.transaction (tabela do merchant-service, só leitura) para entrar na compensação.
 */
public record ClearingSale(
        UUID id,
        BigDecimal amount,
        String authorizationCode,
        String rrn,
        String cardBin,
        String cardLastFour,
        String productType,
        int installments,
        LocalDateTime createdAt) {
}
