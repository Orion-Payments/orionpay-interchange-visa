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
 * Leitor do arquivo de liquidação (TC 50 por venda; o resumo TC 46 VSS-110 é conferido no trailer). Contrato de posições: gateway-visa/tools/base2/LAYOUT.md.
 * Pula o cabeçalho (lido pelo ReadVisaHeaderTasklet); TC 46 e trailer passam por aqui e são descartados no processor.
 */
@Configuration
public class VisaTc50ItemReader {

    @Bean
    @StepScope
    public FlatFileItemReader<TC50TCR0Dto> tc50Reader(@Value("#{jobParameters['fileName']}") String fileName) {
        FixedLengthTokenizer tokenizer = new FixedLengthTokenizer();
        tokenizer.setNames("transactionCode", "accountNumber", "arn", "grossAmount", "currencyCode",
                "interchangeAmount", "authCode", "purchaseDate", "settlementDate", "usageCode", "reasonCode", "rawLine");
        tokenizer.setColumns(
                new Range(1, 2),     // TC
                new Range(5, 20),    // número da conta
                new Range(21, 43),   // ARN
                new Range(44, 55),   // valor bruto (centavos)
                new Range(56, 58),   // moeda
                new Range(59, 70),   // intercâmbio (centavos)
                new Range(71, 76),   // código de autorização
                new Range(77, 80),   // data da compra MMDD
                new Range(81, 88),   // data de liquidação yyyyMMdd
                new Range(89, 89),   // uso
                new Range(90, 91),   // motivo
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
