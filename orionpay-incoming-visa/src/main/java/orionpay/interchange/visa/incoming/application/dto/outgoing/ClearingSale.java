package orionpay.interchange.visa.incoming.application.dto.outgoing;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Venda aprovada lida de core.transaction (tabela do merchant-service, só leitura) para entrar na compensação, com o
 * estabelecimento (core.merchant e core.merchant_address) que vai no TC 05.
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
        LocalDateTime createdAt,
        String entryMode,
        String merchantName,
        String merchantCity,
        String merchantState,
        String merchantZip) {
}
