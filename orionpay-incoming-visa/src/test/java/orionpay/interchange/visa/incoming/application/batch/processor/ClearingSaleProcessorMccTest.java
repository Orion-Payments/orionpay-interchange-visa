package orionpay.interchange.visa.incoming.application.batch.processor;

import orionpay.interchange.visa.incoming.application.dto.outgoing.ClearingSale;
import orionpay.interchange.visa.properties.BaseIIProperties;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** DB-19: a compensação leva o MCC do cadastro do lojista; o padrão da configuração só para quem ainda não tem. */
class ClearingSaleProcessorMccTest {

    private final ClearingSaleProcessor processor = new ClearingSaleProcessor(null, properties());

    @Test
    void usaOMccDoLojista() {
        assertThat(processor.mccOf(sale("5812"))).isEqualTo("5812");
    }

    @Test
    void lojistaSemMccOuComMccInvalidoUsaOPadrao() {
        assertThat(processor.mccOf(sale(null))).isEqualTo("5999");
        assertThat(processor.mccOf(sale(" "))).isEqualTo("5999");
        assertThat(processor.mccOf(sale("58A2"))).isEqualTo("5999");
    }

    private static BaseIIProperties properties() {
        BaseIIProperties p = new BaseIIProperties();
        p.setDefaultMcc("5999");
        return p;
    }

    private static ClearingSale sale(String mcc) {
        return new ClearingSale(UUID.randomUUID(), new BigDecimal("10.00"), "A1B2C3", "120513000001", "435087", "2776",
                "DEBIT", 1, LocalDateTime.now(), "CONTACTLESS", "Loja", "Sao Paulo", "SP", "01310100", "POS-ORION",
                "12345678000195", mcc);
    }
}
