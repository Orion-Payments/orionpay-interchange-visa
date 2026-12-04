package orionpay.interchange.visa.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record Transaction(
    String id, // Alterado de Long para String
    String responseCode,
    BigDecimal amount,
    String merchantId,
    String terminalId,
    String nsuAdquirer,
    LocalDateTime createdAt
) {}
