package orionpay.interchange.visa.incoming.application.dto;

import lombok.Data;

/**
 * Uma linha do arquivo de liquidação da Visa (TC 50 por venda), como texto. Posições em
 * gateway-visa/tools/base2/LAYOUT.md.
 */
@Data
public class TC50TCR0Dto {
    private String transactionCode;
    private String accountNumber;     // como foi na compensação (mascarado)
    private String arn;               // ARN da venda
    private String grossAmount;       // centavos
    private String currencyCode;
    private String interchangeAmount; // centavos
    private String authCode;
    private String purchaseDate;      // MMDD
    private String settlementDate;    // yyyyMMdd
    private String usageCode;
    private String reasonCode;
    private String rawLine;
}
