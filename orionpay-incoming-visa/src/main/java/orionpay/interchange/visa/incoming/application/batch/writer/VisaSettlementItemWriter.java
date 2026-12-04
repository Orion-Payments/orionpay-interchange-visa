package orionpay.interchange.visa.incoming.application.batch.writer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.item.Chunk;
import org.springframework.batch.item.ItemWriter;
import org.springframework.stereotype.Component;
import orionpay.interchange.visa.domain.model.VisaSettlementMaster;
import orionpay.interchange.visa.domain.usecase.ProcessVisaSettlementUseCase;

@Slf4j
@Component
@RequiredArgsConstructor
public class VisaSettlementItemWriter implements ItemWriter<VisaSettlementMaster> {

    private final ProcessVisaSettlementUseCase processVisaSettlementUseCase;

    @Override
    public void write(Chunk<? extends VisaSettlementMaster> chunk) throws Exception {
        log.info("Iniciando escrita de um bloco com {} transações.", chunk.size());

        // Itera sobre o bloco de itens e chama o caso de uso para cada um
        // A transação do chunk garante que ou todos são salvos, ou nenhum é.
        for (VisaSettlementMaster settlement : chunk.getItems()) {
            // A linha bruta (rawLine) pode ser adicionada ao objeto de domínio se necessário para o use case
            processVisaSettlementUseCase.execute(settlement, "rawLine_placeholder");
        }

        log.info("Bloco de {} transações persistido com sucesso.", chunk.size());
    }
}
