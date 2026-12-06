package orionpay.interchange.visa.incoming.application.dto;

import lombok.Data;

/**
 * Uma linha do arquivo de liquidação da Visa (TC 50), como texto. Posições em gateway-visa/tools/base2/LAYOUT.md.
 */
@Data
public class TC50TCR0Dto {
    private String transactionCode;
    private String cardBin;
    private String cardLastFour;
    private String grossAmount;       // centavos
    private String interchangeAmount; // centavos
    private String authCode;
    private String rrn;
    private String settlementDate;    // yyyyMMdd
    private String transactionDate;   // yyyyMMdd
    private String usageCode;
    private String reasonCode;
    private String rawLine;
}
