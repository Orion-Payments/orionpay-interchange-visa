package orionpay.interchange.visa.incoming.application.dto.outgoing;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Uma venda pronta para o arquivo de compensação: a linha posicional (TC 05) e os dados que ficam registrados em
 * visa_interchange.visa_clearing_sent.
 */
public record ClearingRecord(UUID transactionId, String rrn, String authorizationCode, BigDecimal amount,
                             long amountCents, String formattedLine) {
}
