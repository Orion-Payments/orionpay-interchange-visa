package orionpay.interchange.visa.incoming.application.dto.outgoing;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Uma venda pronta para o arquivo de compensação: as linhas do TC 05 (TCR 0, 1, 2 BRA e 5) e os dados que ficam
 * registrados em visa_interchange.visa_clearing_sent, inclusive o ARN pelo qual a liquidação volta.
 */
public record ClearingRecord(UUID transactionId, String arn, String rrn, String authorizationCode, BigDecimal amount,
                             long amountCents, String formattedLines) {

    /** TCRs desta venda no arquivo (TCR 0, 1, 2 BRA e 5), para os trailers. */
    public static final int TCRS_PER_SALE = 4;
}
