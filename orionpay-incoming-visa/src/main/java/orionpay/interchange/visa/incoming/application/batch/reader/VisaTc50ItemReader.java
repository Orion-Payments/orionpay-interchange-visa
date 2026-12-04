package orionpay.interchange.visa.incoming.application.batch.reader;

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
import orionpay.interchange.visa.incoming.application.dto.TC50TCR0Dto;

@Configuration
public class VisaTc50ItemReader {

    @Bean
    @StepScope // Essencial para que o reader receba parâmetros do Job (como o nome do arquivo)
    public FlatFileItemReader<TC50TCR0Dto> tc50Reader(
            @Value("#{jobParameters['fileName']}") String fileName) {

        // 1. Define o Tokenizer de Comprimento Fixo para o layout TC50
        FixedLengthTokenizer tokenizer = new FixedLengthTokenizer();
        tokenizer.setNames("transactionCode", "destinationBin", "amount", "settlementDate", "rawLine");
        tokenizer.setColumns(
                new Range(1, 2),      // Código da Transação (TC)
                new Range(3, 8),      // BIN de destino (PAN)
                new Range(31, 42),    // Valor da transação
                new Range(75, 78),    // Data de liquidação (MMDD)
                new Range(1, 168)     // Linha bruta para auditoria
        );
        tokenizer.setStrict(false); // Tolera linhas com comprimentos diferentes (ex: linhas em branco)

        // 2. Constrói o ItemReader
        return new FlatFileItemReaderBuilder<TC50TCR0Dto>()
                .name("visaSettlementReader")
                .resource(new FileSystemResource(fileName))
                .linesToSkip(1) // Pula a primeira linha (cabeçalho TCR90)
                .lineTokenizer(tokenizer)
                .fieldSetMapper(new BeanWrapperFieldSetMapper<>() {{
                    setTargetType(TC50TCR0Dto.class);
                }})
                .build();
    }
}
