package orionpay.interchange.visa.incoming.application.batch.writer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import orionpay.interchange.visa.domain.usecase.ProcessVisaSettlementUseCase;
import orionpay.interchange.visa.incoming.application.dto.SettlementLine;
import org.springframework.batch.item.Chunk;
import org.springframework.batch.item.ItemWriter;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class VisaSettlementItemWriter implements ItemWriter<SettlementLine> {

    private final ProcessVisaSettlementUseCase processVisaSettlementUseCase;

    @Override
    public void write(Chunk<? extends SettlementLine> chunk) {
        for (SettlementLine line : chunk.getItems()) {
            processVisaSettlementUseCase.execute(line.settlement(), line.rawLine());
        }
        log.info("Liquidação: {} registros TC 50 gravados.", chunk.size());
    }
}
