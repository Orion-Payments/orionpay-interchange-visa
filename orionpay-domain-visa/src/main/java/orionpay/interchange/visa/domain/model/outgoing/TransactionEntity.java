package orionpay.interchange.visa.domain.model.outgoing;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Entidade que representa a tabela core."transaction", alinhada com o schema real do banco.
 */
@Entity
@Table(name = "transaction", schema = "core")
@Getter
@Setter
public class TransactionEntity {

    @Id
    private UUID id;

    private BigDecimal amount;

    @Column(name = "auth_code")
    private String authCode;

    @Column(name = "card_bin")
    private String cardBin;

    @Column(name = "card_brand")
    private String cardBrand;

    @Column(name = "card_last_four")
    private String cardLastFour;

    private String status;

    @Column(name = "merchant_id")
    private UUID merchantId;

    @Column(name = "created_at")
    private LocalDateTime createdAt;
}
