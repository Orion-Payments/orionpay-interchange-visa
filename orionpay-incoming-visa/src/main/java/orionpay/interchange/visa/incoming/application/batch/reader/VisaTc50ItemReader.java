package orionpay.interchange.visa.incoming.application.batch.reader;

import orionpay.interchange.visa.incoming.application.dto.TC50TCR0Dto;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.batch.item.file.mapping.BeanWrapperFieldSetMapper;
import org.springframework.batch.item.file.transform.FixedLengthTokenizer;
import org.springframework.batch.item.file.transform.Range;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;

/**
 * Leitor do arquivo de liquidação (TC 50). Contrato de posições: gateway-visa/tools/base2/LAYOUT.md.
 * Pula o cabeçalho (lido pelo ReadVisaHeaderTasklet); o trailer passa por aqui e é descartado no processor.
 */
@Configuration
public class VisaTc50ItemReader {

    @Bean
    @StepScope
    public FlatFileItemReader<TC50TCR0Dto> tc50Reader(@Value("#{jobParameters['fileName']}") String fileName) {
        FixedLengthTokenizer tokenizer = new FixedLengthTokenizer();
        tokenizer.setNames("transactionCode", "cardBin", "cardLastFour", "grossAmount", "interchangeAmount",
                "authCode", "rrn", "settlementDate", "transactionDate", "usageCode", "reasonCode", "rawLine");
        tokenizer.setColumns(
                new Range(1, 2),     // TC
                new Range(3, 8),     // BIN
                new Range(9, 12),    // últimos 4
                new Range(31, 42),   // valor bruto (centavos)
                new Range(43, 54),   // intercâmbio (centavos)
                new Range(55, 60),   // código de autorização
                new Range(61, 72),   // RRN
                new Range(75, 82),   // data de liquidação yyyyMMdd
                new Range(83, 90),   // data da venda yyyyMMdd
                new Range(91, 91),   // uso
                new Range(92, 95),   // motivo
                new Range(1, 168));  // linha inteira, para a auditoria
        tokenizer.setStrict(false); // trailer e linhas curtas não quebram a leitura

        BeanWrapperFieldSetMapper<TC50TCR0Dto> mapper = new BeanWrapperFieldSetMapper<>();
        mapper.setTargetType(TC50TCR0Dto.class);
        return new FlatFileItemReaderBuilder<TC50TCR0Dto>()
                .name("visaSettlementReader")
                .resource(new FileSystemResource(fileName))
                .linesToSkip(1)
                .lineTokenizer(tokenizer)
                .fieldSetMapper(mapper)
                .build();
    }
}
